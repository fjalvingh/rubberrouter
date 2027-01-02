package to.etc.rr.plan;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.Polygon;
import to.etc.rr.board.Board;
import to.etc.rr.board.Locals;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;
import to.etc.rr.geom.Spatial;
import to.etc.rr.realize.Drc;

/**
 * Everything on each layer that new copper put down by itself (a via and the stub to it: {@link
 * Fanout}, {@link Dogbone}) must keep clear of, and the test of whether it does: the board's pads,
 * keepouts and fixed copper, then what is added (traces, teardrops, the new vias and stubs).
 */
final class Room {
  /** Net -2: a keepout. */
  static final int KEEPOUT = -2;

  /** Net -3: an area that keeps traces out and lets vias through ({@code Obstacle.tracesOnly}). */
  static final int TRACES_OUT = -3;

  /**
   * Something on a layer to keep clear of: shape, net (-2: keepout), what it asks of foreign copper,
   * and for the local rules, what it asks of its own ({@link Rules#apart}) and what it is to them.
   */
  record Thing(Geometry shape, int net, double asks, double own, Locals.Side side, Diagnosis.Blocker from) {
    Thing(Geometry shape, int net, double asks) {
      this(shape, net, asks, 0.0, null, null);
    }

    /** What it is, for the diagnosis of a place it refuses ({@link Diagnosis}). */
    Diagnosis.Blocker blocker() {
      if (from != null) {
        return from;
      }
      return new Diagnosis.Blocker(net == KEEPOUT || net == TRACES_OUT ? Diagnosis.Kind.COPPER : Diagnosis.Kind.WIRE, -1, net, "");
    }
  }

  final Rules rules;
  final boolean local;
  final int nlayers;
  final List<List<Thing>> things = new ArrayList<>();
  private final List<Spatial.Tree> trees = new ArrayList<>();
  private final boolean[] stale;

  /**
   * The through-hole pads (a drill a via keeps {@code rules.holeToHole} from, even within the net;
   * the pad's copper stands for its hole, whose size the board does not give).
   */
  private final Set<Geometry> through = new HashSet<>();

  /** The vias, the board's, its kept ones ({@link Obstacle#viaDrill}) and the added ones: a new via's hole keeps {@code rules.holeToHole} from theirs. */
  private final Map<Geometry, Double> vias = new IdentityHashMap<>(); // (-> its drill)

  /** mm: the largest drill of the board's kept vias, whose sizes are not the rules'. */
  private double keptDrill;

  /** mm: the largest clearance of any class or rule ({@link #mostApart}). */
  private final double widestRule;

  /** mm: the most anything asks (what a test looks round a shape for). */
  double widest;

  /** The pads and obstacles of {@code board}. */
  Room(Board board) {
    rules = board.rules;
    local = rules.local();
    nlayers = board.layers.size();
    stale = new boolean[nlayers];
    inTree = new int[nlayers];
    widestRule = rules.widestAny();
    for (int i = 0; i < nlayers; i++) {
      things.add(new ArrayList<>());
      trees.add(null);
      stale[i] = true;
    }
    Map<Integer, Pad> byId = new java.util.HashMap<>();
    for (Pad p : board.pads) {
      byId.put(p.padId, p);
    }
    for (Pad p : board.pads) {
      Diagnosis.Blocker from = Diagnosis.of(board, p, byId);
      for (int i = 0; i < nlayers; i++) {
        if (p.on(i)) {
          double own = p.isVia ? rules.viaClearance(p) : p.clearance;
          things.get(i).add(
              new Thing(p.shape, p.netId, p.isVia ? rules.apart(p.netId, rules.viaClearance(p)) : rules.apart(p.netId, p.clearance), own,
                  local ? Rules.side(p.netId, p.isVia ? Locals.VIA : Locals.PAD, i, rules.maskOf(p.shape, i)) : null,
                  from));
        }
      }
    }
    for (int k = 0; k < board.obstacles.size(); k++) {
      Obstacle o = board.obstacles.get(k);
      Diagnosis.Blocker from = new Diagnosis.Blocker(Diagnosis.Kind.COPPER, k, o.netId, "");
      for (int i = 0; i < nlayers; i++) {
        if (o.on(i)) {
          things.get(i).add(
              new Thing(o.shape, (o.copper || o.netId >= 0) ? o.netId : o.tracesOnly ? TRACES_OUT : KEEPOUT, rules.apart(o.netId, o.clearance), o.clearance,
                  local ? Rules.side(o.netId, Locals.OTHER, i, rules.maskOf(o.shape, i)) : null,
                  from));
        }
      }
    }
    for (Pad p : board.pads) {
      if (p.isVia) {
        vias.put(p.shape, rules.viaDrill(p));
      } else if (p.layers == null || (p.layers.size() == nlayers && nlayers > 1)) {
        through.add(p.shape);
      }
    }
    for (Obstacle o : board.obstacles) {
      if (o.viaDrill > 0.0) { // (a kept via: a locked one, or one of a pair laid first)
        vias.put(o.shape, o.viaDrill);
        keptDrill = Math.max(keptDrill, o.viaDrill);
      }
    }
  }

  /**
   * Where the centre of a new via may be for the board's edge and its via keepouts: {@code r} the
   * via's radius, {@code edge} what copper keeps from the edge.
   */
  static Geometry viaCentres(Board board, double r, double edge) {
    Geometry inside = Geo.buffer(board.outline, -(edge + r));
    Geometry none = board.noVias(r);
    Geometry out = none == null ? inside : Geo.difference(inside, none);
    // (asked point by point, thousands of times: with hundreds of pads that keep vias off, the plain test walks
    // every one of them each time; {@link #in} asks the index kept here)
    if (out instanceof org.locationtech.jts.geom.Polygonal && !out.isEmpty()) {
      out.setUserData(new org.locationtech.jts.algorithm.locate.IndexedPointInAreaLocator(out));
    }
    return out;
  }

  /** Whether {@code pt} lies inside {@code centres} (of {@link #viaCentres}), not on its edge: what {@code contains} says of a point. */
  static boolean in(Geometry centres, org.locationtech.jts.geom.Point pt) {
    return centres.getUserData() instanceof org.locationtech.jts.algorithm.locate.IndexedPointInAreaLocator index
        ? index.locate(pt.getCoordinate()) == org.locationtech.jts.geom.Location.INTERIOR
        : centres.contains(pt);
  }

  /** What a via of {@code net} keeps from foreign copper. */
  double keepOf(int net) {
    return rules.apart(net, rules.viaClearance(net));
  }

  /** The traces {@code lines} (wire -> points), at the width they are drawn at where they are. */
  void addLines(Map<Integer, List<double[]>> lines, Map<Integer, Integer> wireNet, Map<Integer, Integer> wireLayer) {
    for (var e : lines.entrySet()) {
      int w = e.getKey();
      List<double[]> line = e.getValue();
      if (line.size() >= 2 && wireLayer.containsKey(w)) {
        int net = wireNet.get(w);
        int at = wireLayer.get(w);
        Diagnosis.Blocker from = new Diagnosis.Blocker(Diagnosis.Kind.WIRE, w, net, "");
        if (!local) {
          add(at, new Thing(stroke(line, rules.drawn(net) / 2.0), net, rules.clearance(net), 0.0, null, from));
        } else {
          for (var piece : Drc.pieces(rules, w, net, line, at)) {
            List<double[]> pts = new ArrayList<>();
            for (Coordinate c : piece.line().getCoordinates()) {
              pts.add(new double[] {c.x, c.y});
            }
            double drawn = rules.drawnIn(net, at, piece.side().in());
            add(at, new Thing(stroke(pts, drawn / 2.0), net, rules.clearance(net), 0.0, piece.side(), from));
          }
        }
      }
    }
  }

  /** Other copper of {@code net} on {@code layer} that is like a trace (a teardrop, a stub). */
  void addTrack(Geometry shape, int net, int layer) {
    addTrack(shape, net, layer, null);
  }

  /** The same, {@code from} saying what it is to a diagnosis (null: a part of some wire). */
  void addTrack(Geometry shape, int net, int layer, Diagnosis.Blocker from) {
    add(layer, new Thing(shape, net, rules.clearance(net), 0.0,
        local ? Rules.side(net, Locals.TRACK, layer, rules.maskOf(shape, layer)) : null, from));
  }

  /** A via of {@code net}, on every layer. */
  void addVia(Pad via) {
    addVia(via, null);
  }

  /** The same, {@code from} saying what it is to a diagnosis. */
  void addVia(Pad via, Diagnosis.Blocker from) {
    vias.put(via.shape, rules.viaDrill(via));
    for (int i = 0; i < nlayers; i++) {
      add(i, new Thing(via.shape, via.netId, rules.apart(via.netId, rules.viaClearance(via)), rules.viaClearance(via),
          local ? Rules.side(via.netId, Locals.VIA, i, rules.maskOf(via.shape, i)) : null, from));
    }
  }

  void add(int layer, Thing t) {
    things.get(layer).add(t);
    stale[layer] = true;
  }

  /** The largest drill of any via of the rules and of the kept ones: how far a new hole looks for others. */
  private double biggestDrill() {
    double d = Math.max(rules.viaDrill, keptDrill);
    for (double[] v : rules.netVia.values()) {
      d = Math.max(d, v[1]);
    }
    return d;
  }

  /** {@link #widest} as the board's own things and the rules make it. */
  void measure() {
    double keepMost =
        Math.max(rules.widestAny(), rules.mostViaClearance() > 0 ? rules.mostViaClearance() + rules.margin : 0.0);
    double w = keepMost;
    for (List<Thing> ts : things) {
      for (Thing t : ts) {
        w = Math.max(w, t.asks());
      }
    }
    widest = w;
  }

  /** How many of a layer's things its tree holds, the first ones; {@link #near} asks the others one by one. */
  private final int[] inTree;

  /** The most things of a layer that stand outside its tree before {@link #near} builds it anew. */
  private static final int LOOSE = 64;

  /**
   * The things of {@code layer} within {@code look} of {@code shape}, by their index, ascending: what {@code
   * tree(layer).dwithin} gives. Vias are placed one by one with a question between any two, and the tree of a whole
   * layer was built anew for each; a few new things are asked by themselves (T72).
   */
  private int[] near(Geometry shape, double look, int layer) {
    List<Thing> ts = things.get(layer);
    if (trees.get(layer) == null || ts.size() - inTree[layer] > LOOSE) {
      if (tree(layer) == null) {
        return new int[0];
      }
    }
    int[] in = trees.get(layer).dwithin(shape, look);
    int from = inTree[layer];
    if (from == ts.size()) {
      return in;
    }
    org.locationtech.jts.geom.Envelope box = new org.locationtech.jts.geom.Envelope(shape.getEnvelopeInternal());
    box.expandBy(look);
    int[] out = java.util.Arrays.copyOf(in, in.length + ts.size() - from);
    int n = in.length;
    for (int i = from; i < ts.size(); i++) {
      Geometry g = ts.get(i).shape();
      if (g != null && !g.isEmpty() && box.intersects(g.getEnvelopeInternal()) && shape.isWithinDistance(g, look)) {
        out[n++] = i;
      }
    }
    return java.util.Arrays.copyOf(out, n);
  }

  /**
   * No less than {@link #viaApart} gives for vias of these two nets, wherever they stand: two farther apart than this
   * need not be asked. Where local rules hold, the areas of both and every rule are gone through for the answer itself.
   */
  double mostApart(int net, int other) {
    if (other == net) {
      return 0.0;
    }
    return local
        ? Math.max(widestRule, Math.max(rules.viaClearance(net), rules.viaClearance(other)) + rules.margin)
        : Math.max(keepOf(net), keepOf(other));
  }

  /** The tree of a layer's things (null: none). */
  Spatial.Tree tree(int layer) {
    if (stale[layer]) {
      List<Thing> ts = things.get(layer);
      if (ts.isEmpty()) {
        trees.set(layer, null);
      } else {
        List<Geometry> g = new ArrayList<>(ts.size());
        for (Thing t : ts) {
          g.add(t.shape());
        }
        trees.set(layer, new Spatial.Tree(g));
      }
      inTree[layer] = ts.size();
      stale[layer] = false;
    }
    return trees.get(layer);
  }

  /**
   * Whether {@code shape} (copper of {@code net}) keeps {@code need} from everything foreign on
   * {@code layer}, and, if {@code drilled} (a via), its hole {@code rules.holeToHole} from the hole
   * of every through-hole pad and every via, of its own net too: copper of one net may touch, two
   * holes may not.
   * Where local rules hold, the pair's clearance by the rules: the new copper as a via or a trace
   * where it is, what it asks of its own beyond them as {@code need} does.
   */
  boolean clear(Geometry shape, int net, int layer, double need, boolean drilled) {
    return refuser(shape, net, layer, need, drilled) == null;
  }

  /**
   * {@link #clear} for a via that is not of its net's class's size (a ball's, which is the board's smallest): {@code own} is
   * what this via asks beyond the clearance. Its class's larger ring would hide that its hole asks more.
   */
  boolean clearVia(Geometry disc, int net, int layer, double own) {
    return refuser(disc, net, layer, rules.apart(net, own), true, own, null) == null;
  }

  /** What a via of {@code net}, {@code r} its radius, asks beyond the clearance: its class's, or the default's where it is of that size. */
  private double ownOf(int net, double r) {
    return Math.abs(2.0 * r - rules.viaDiameter(net)) > 1e-9 && Math.abs(2.0 * r - rules.viaDiameter) < 1e-9
        ? rules.viaClearance
        : rules.viaClearance(net);
  }

  /**
   * By how much the foreign copper on {@code layer} stands nearer to {@code shape} than a trace of {@code net} there
   * has to keep from it (the most of them; negative: all of it stands farther). Areas that keep out are not counted.
   */
  double shortOf(Geometry shape, int net, int layer, double need) {
    Locals.Side mine = local ? Rules.side(net, Locals.TRACK, layer, rules.maskOf(shape, layer)) : null;
    double most = Double.NEGATIVE_INFINITY;
    for (int i : near(shape, widest + need, layer)) {
      Thing th = things.get(layer).get(i);
      if (th.net() == net || th.net() == KEEPOUT || th.net() == TRACES_OUT) {
        continue;
      }
      double asked = local ? fromHere(mine, th, 0.0) : Math.max(need, th.asks());
      most = Math.max(most, asked - shape.distance(th.shape()));
    }
    return most;
  }

  /** Everything on {@code layer} that {@link #clear} fails by (empty: it is clear), for a diagnosis. */
  List<Thing> refusers(Geometry shape, int net, int layer, double need, boolean drilled) {
    List<Thing> all = new ArrayList<>();
    refuser(shape, net, layer, need, drilled, drilled ? rules.viaClearance(net) : 0.0, all);
    return all;
  }

  /** A circle or an oval drawn as a polygon round it: the ends of its middle line and its half width; null for any other shape. */
  static double[] oval(Geometry shape) {
    if (!(shape instanceof Polygon p) || p.getNumPoints() < 13 || p.getNumInteriorRing() > 0) {
      return null;
    }
    Coordinate[] q = org.locationtech.jts.algorithm.MinimumDiameter.getMinimumRectangle(p).getCoordinates();
    double a = q[0].distance(q[1]);
    double b = q[1].distance(q[2]);
    double w = Math.min(a, b);
    double l = Math.max(a, b);
    double area = w * (l - w) + Math.PI * w * w / 4.0;
    if (!(Math.abs(p.getArea() - area) < 0.02 * Math.PI * w * w / 4.0)) {
      return null;
    }
    Coordinate f = a >= b ? q[0] : q[1];
    Coordinate t = a >= b ? q[1] : q[2];
    Coordinate c = p.getEnvelopeInternal().centre();
    double ux = (t.x - f.x) / l * (l - w) / 2.0;
    double uy = (t.y - f.y) / l * (l - w) / 2.0;
    return new double[] {c.x - ux, c.y - uy, c.x + ux, c.y + uy, w / 2.0};
  }

  /** mm: how much nearer than its rule KiCad lets two items stand. */
  static final double KICAD = 0.0005;

  /**
   * What keeps a via of {@code net}, radius {@code r}, from standing at {@code at} on a pad, by the rules themselves: no
   * margin, and round copper measured as the circle or the oval it is, not as the polygon drawn round it. The balls of a
   * fine ball grid stand at the very pitch the rules let their vias have, and the margin or the polygon would let no two
   * neighbours have one. ({@link #clear}, with both, is for copper that could as well stand a little farther off.)
   */
  List<Thing> refusersOnPad(double[] at, double r, int net) {
    List<Thing> out = new ArrayList<>();
    Coordinate mid = new Coordinate(at[0], at[1]);
    Geometry point = Geo.point(at[0], at[1]);
    Geometry disc = Pad.circlePolygon(at[0], at[1], r);
    double drill = rules.viaDrill(net);
    double own = ownOf(net, r);
    double need = rules.apart(net, own);
    for (int layer = 0; layer < nlayers; layer++) {
      Locals.Side mine = local ? Rules.side(net, Locals.VIA, layer, rules.maskOf(disc, layer)) : null;
      List<Thing> near = new ArrayList<>();
      refuser(disc, net, layer, need, true, own, near);
      for (Thing th : near) { // (what the stricter test refuses is asked again)
        boolean holes = vias.containsKey(th.shape())
            && mid.distance(th.shape().getEnvelopeInternal().centre()) < (drill + vias.get(th.shape())) / 2.0 + rules.holeToHole - 1e-9;
        if (holes || th.net() == net || th.net() == KEEPOUT || th.net() == TRACES_OUT) {
          out.add(th);
          continue;
        }
        double[] oval = oval(th.shape());
        double far = oval == null
            ? point.distance(th.shape())
            : new org.locationtech.jts.geom.LineSegment(oval[0], oval[1], oval[2], oval[3]).distance(mid) - oval[4];
        double asked = local ? fromHere(mine, th, own) : Math.max(need, th.asks());
        if (far - r < asked - rules.margin - KICAD) {
          out.add(th);
        }
      }
    }
    return out;
  }

  /** The first thing on {@code layer} that {@link #clear} fails by, or null: it is clear. */
  Thing refuser(Geometry shape, int net, int layer, double need, boolean drilled) {
    return refuser(shape, net, layer, need, drilled, drilled ? rules.viaClearance(net) : 0.0, null);
  }

  /**
   * The same; {@code own}: what the shape asks beyond the clearance, a via by its hole ({@link Rules#viaClearance}), 0 for a
   * trace; with {@code all} not null every such thing is put into it, and null returned.
   */
  private Thing refuser(Geometry shape, int net, int layer, double need, boolean drilled, double own, List<Thing> all) {
    Locals.Side mine =
        local ? Rules.side(net, drilled ? Locals.VIA : Locals.TRACK, layer, rules.maskOf(shape, layer)) : null;
    if (things.get(layer).isEmpty()) {
      return null;
    }
    Coordinate at = drilled ? shape.getEnvelopeInternal().centre() : null;
    double drill = drilled ? rules.viaDrill(net) : 0.0;
    double look = Math.max(widest + need, drilled ? (drill + biggestDrill()) / 2.0 + rules.holeToHole : 0.0);
    for (int i : near(shape, look, layer)) {
      Thing th = things.get(layer).get(i);
      if (drilled
          && vias.containsKey(th.shape())
          && at.distance(th.shape().getEnvelopeInternal().centre())
              < (drill + vias.get(th.shape())) / 2.0 + rules.holeToHole - 1e-9) {
        if (all == null) {
          return th; // (hole to hole)
        }
        all.add(th);
        continue;
      }
      if (th.net() == net) {
        if (drilled
            && through.contains(th.shape())
            && shape.distance(th.shape()) < rules.holeToHole - 1e-9) {
          if (all == null) {
            return th; // (drill to drill, even within the net)
          }
          all.add(th);
        }
        continue;
      }
      if (th.net() == KEEPOUT || th.net() == TRACES_OUT) {
        if (!(drilled && th.net() == TRACES_OUT) && shape.intersects(th.shape())) { // (a via passes an area that keeps traces out)
          if (all == null) {
            return th;
          }
          all.add(th);
        }
      } else if (shape.distance(th.shape()) < (local ? fromHere(mine, th, own) : Math.max(need, th.asks())) - 1e-9) {
        if (all == null) {
          return th;
        }
        all.add(th);
      }
    }
    return null;
  }

  /**
   * What new copper ({@code mine}, a via or a trace) keeps from a thing where local rules hold: the
   * rules' clearance for the two, or what either asks of its own if more ({@code own}: the new copper, 0 for a trace).
   */
  private double fromHere(Locals.Side mine, Thing th, double own) {
    double c = Drc.need(rules, mine, th.side(), th.own());
    return own > 0 ? Math.max(c, own + rules.margin) : c;
  }

  /**
   * How far apart two vias of {@code net} and {@code other} (at {@code mine} and {@code theirs})
   * stand at least beyond their radii: nothing within a net.
   */
  double viaApart(int net, Geometry mine, int other, Geometry theirs) {
    if (other == net) {
      return 0.0;
    }
    if (local) {
      double apart = 0.0;
      for (int i = 0; i < nlayers; i++) {
        Locals.Side a = Rules.side(net, Locals.VIA, i, rules.maskOf(mine, i));
        Locals.Side b = Rules.side(other, Locals.VIA, i, rules.maskOf(theirs, i));
        apart = Math.max(apart, Drc.need(rules, a, b, Math.max(rules.viaClearance(net), rules.viaClearance(other))));
      }
      return apart;
    }
    return Math.max(keepOf(net), keepOf(other));
  }

  /**
   * A trace's copper, {@code half} its width either side, as a polygon that holds all of it and is
   * no wider across ({@link Geo#stroke}): a buffer's round ends cut inside the circle by up to 2 % of
   * the radius (19 um at the end of a 2 mm trace), and fixed copper is kept clear of as this polygon
   * while the file has the round end.
   */
  static Geometry stroke(List<double[]> line, double half) {
    return Geo.stroke(line, half);
  }

  /**
   * A stub's copper as it is written: with local rules each part has the width of where it lies
   * (io.Ses writes it so), which past the edge of an area may be more than at the pad it starts
   * from; else one stroke of {@code half}.
   */
  static Geometry stub(Rules rules, boolean local, int net, int layer, List<double[]> line, double half) {
    return stub(rules, local, net, layer, line, half, Double.POSITIVE_INFINITY);
  }

  /** The same for a stub no wider than {@code cap} where the rules allow that ({@code Rules.cappedIn}). */
  static Geometry stub(
      Rules rules, boolean local, int net, int layer, List<double[]> line, double half, double cap) {
    if (!local) {
      return stroke(line, half);
    }
    List<double[]> pts = rules.locals.split(line, layer);
    List<Geometry> parts = new ArrayList<>();
    for (int k = 0; k + 1 < pts.size(); k++) {
      double[] a = pts.get(k);
      double[] b = pts.get(k + 1);
      double w = rules.cappedIn(net, layer, rules.maskAt((a[0] + b[0]) / 2.0, (a[1] + b[1]) / 2.0, layer), cap);
      parts.add(stroke(List.of(a, b), w / 2.0));
    }
    return parts.isEmpty() ? stroke(line, half) : Geo.union(parts);
  }
}
