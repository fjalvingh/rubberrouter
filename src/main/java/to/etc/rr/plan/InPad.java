package to.etc.rr.plan;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.Polygon;
import to.etc.rr.board.Board;
import to.etc.rr.board.Component;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;

/**
 * A via inside a pad that no trace can leave on its own layer: the large pad in the middle of a part
 * (the exposed pad of a QFN), with the part's pins all round it.
 *
 * <p>The pins stand closer together than a trace and its clearances are wide, so the pad and the room
 * between it and the pins are a pocket. A trace from the pad ends there, and a via does not fit in
 * the pocket beside the pad. Every connection of the pad then stays open, whatever the routing does.
 * A designer joins such a pad by a via in the pad itself, and so does this, before the routing, as
 * {@link Dogbone} gives a ball its via: the via stands for the pad in its net's connections ({@link
 * Pad#boned}), joined to it by a stub that lies inside the pad, and is left off again when no trace
 * ends on it.
 *
 * <p>Only a pad of a routed net (a plane net's pad gets its via from {@link Fanout}), on one layer,
 * that holds the whole via and is either several times a via across or lies in the middle of its
 * part; and only where the pocket holds no other pad of its net, since a trace on the pad's layer
 * cannot end on a via that lies inside the pad.
 *
 * <p>A small pad in such a pocket of the board's own pads (a ball of a fine ball grid with no room
 * for a via between the balls and none for a trace) can be joined only by a via on the pad itself,
 * which the board's maker has to fill and cap. That is the board owner's choice ({@link #VIA_IN_PAD}): allowed, each such pad
 * gets a via on its middle where one may stand; refused, the pads stay as they are and their
 * connections open; not said, the run ends before anything is routed and names them ({@link #check}).
 */
public final class InPad {
  /** On ({@code -Dwe.inPadVias=false} off). */
  static final boolean ON = !"false".equals(System.getProperty("we.inPadVias"));

  /**
   * {@code -Dwe.viaInPad}: a via on a small pad that no trace can leave. {@code true}: placed; {@code false}: not, the
   * pad's connections stay open; not given: a board that has such pads is not routed ({@link #check}).
   */
  static final String VIA_IN_PAD = System.getProperty("we.viaInPad", "");

  /** Rays from a pad's middle: one of them clear as far as {@link #LOOK} and the pad is in no pocket. */
  static final int RAYS = 16;

  /** mm: how far round the pad the pocket is looked for; one that goes on beyond is no pocket. */
  static final double LOOK = 3.0;

  /** Pads a part has at least beside the one in its middle. */
  static final int RING = 4;

  private InPad() {}

  /**
   * The vias inside the closed-in pads of {@code board}. The board returned is a copy with them and
   * their stubs as pads, each pad that got one copied with {@link Pad#boned} set; the input is not
   * changed, and is returned as it is when there is none.
   */
  public static Dogbone.Result place(Board board) {
    return scan(board, VIA_IN_PAD.equals("true")).result();
  }

  /** TRIAL T127 ({@code -Dwe.x.onPads=array,balls,all,plane}), with {@link #VIA_IN_PAD} true. */
  static final Set<String> X = VIA_IN_PAD.equals("true") ? Set.of(System.getProperty("we.x.onPads", "none").split(",")) : Set.of();

  /** TRIAL: the board with the vias on pads, those of routed nets and those down to planes. */
  public record First(Board board, List<Dogbone.Bone> routed, List<Dogbone.Bone> plane, String said) {}

  /** TRIAL: the vias on pads before any way out is laid. */
  public static First first(Board board) {
    java.util.Set<Integer> balls = new java.util.HashSet<>();
    java.util.Set<Integer> outer = new java.util.HashSet<>();
    for (Dogbone.Field f : Dogbone.fields(board)) {
      for (int k = 0; k < f.balls().size(); k++) {
        if (!(X.contains("array") || X.contains("outer")) || f.ring(k) >= 2) {
          balls.add(f.balls().get(k).padId);
        } else {
          outer.add(f.balls().get(k).padId);
        }
      }
    }
    List<Dogbone.Bone> routed = new ArrayList<>();
    List<Dogbone.Bone> plane = new ArrayList<>();
    List<String> said = new ArrayList<>();
    if (X.contains("all") || X.contains("balls") || X.contains("array")) {
      Dogbone.Result r = scan(board, true, p -> balls.contains(p.padId)).result();
      board = r.board();
      routed.addAll(r.bones());
      said.add(r.said());
    }
    if (X.contains("plane")) {
      Dogbone.Result r = Fanout.onPads(board);
      board = r.board();
      plane.addAll(r.bones());
    }
    if (X.contains("all")) {
      Dogbone.Result r = scan(board, true, p -> !balls.contains(p.padId) && !(X.contains("outer") && outer.contains(p.padId))).result();
      board = r.board();
      routed.addAll(r.bones());
      said.add(r.said());
      if (X.contains("outer") && !X.contains("bare")) { // the outer balls of the nets that have no via yet
        java.util.Set<Integer> has = new java.util.HashSet<>();
        for (Dogbone.Bone b : routed) {
          has.add(b.net());
        }
        r = scan(board, true, p -> outer.contains(p.padId) && !has.contains(p.netId)).result();
        board = r.board();
        routed.addAll(r.bones());
        said.add(r.said());
      }
    }
    said.removeIf(String::isEmpty);
    return new First(board, routed, plane, String.join("; ", said));
  }

  /** What {@link #scan} gives: the board with its vias, and the small pads only a via on the pad itself would join. */
  record Found(Dogbone.Result result, List<Pad> small) {}

  /**
   * Ends the run, before anything is routed, on a board with pads that only a via on the pad itself can join, when
   * it was not said whether such vias may be made ({@link #VIA_IN_PAD}): routing it would leave their connections
   * open whatever it did, and that is known now. {@code board}: as it is read.
   */
  public static void check(Board board, Options options) {
    if (!ON || !VIA_IN_PAD.isEmpty() || !options.vias) {
      return;
    }
    // (the router's own steps before this one, on the board as it is read: the ways out, the dog-bones)
    Board b = board;
    if (options.breakout) {
      b = Breakout.place(b, options.dogbone ? options.dogboneDepth : Integer.MAX_VALUE).board();
    }
    if (options.dogbone) {
      Dogbone.Result boned = Dogbone.place(b, options.dogboneDepth);
      b = boned.board();
      if (options.breakout && options.breakoutBack && !boned.bones().isEmpty()) {
        b = Breakout.back(b).board();
      }
    }
    List<Pad> small = new ArrayList<>(scan(b, false).small());
    small.addAll(Fanout.wanting(b)); // (the plane nets' pads, which get their vias from the fan-out)
    if (small.isEmpty()) {
      return;
    }
    Map<Integer, String> refOf = new HashMap<>();
    for (Component c : board.components) {
      for (int id : c.pads) {
        refOf.put(id, c.reference);
      }
    }
    Map<String, List<String>> byPart = new java.util.TreeMap<>();
    for (Pad p : small) {
      byPart.computeIfAbsent(refOf.getOrDefault(p.padId, "no part"), k -> new ArrayList<>()).add(p.name);
    }
    List<String> parts = new ArrayList<>();
    for (var e : byPart.entrySet()) {
      List<String> names = e.getValue();
      parts.add(e.getKey() + ": " + names.size() + " (" + String.join(", ", names.subList(0, Math.min(6, names.size()))) + (names.size() > 6 ? ", ..." : "") + ")");
    }
    int n = small.size();
    throw new to.etc.rr.board.BadInput(
        n + (n == 1 ? " pad of this board can" : " pads of this board can") + " be joined only by a via on the pad itself: no trace can leave "
            + (n == 1 ? "it" : "them") + " between the pads round " + (n == 1 ? "it" : "them") + ", and no via fits beside " + (n == 1 ? "it" : "them")
            + " (" + String.join("; ", parts) + "). A via on a pad that a pin is soldered to must be filled and capped by the board's maker."
            + " Say which it is to be: -Dwe.viaInPad=true makes these vias; -Dwe.viaInPad=false routes the board without them, and the connections of these pads stay open."
            + " (Or change the board: a narrower trace or a smaller clearance for these nets in its rules may let a trace through.)");
  }

  /**
   * {@link #place}; {@code small}: the small pads in a pocket get a via on their middle too. Not so, they are listed
   * ({@link Found#small}: those a via may stand on) unless vias on pads are refused.
   */
  static Found scan(Board board, boolean small) {
    return scan(board, small, null);
  }

  private static Found scan(Board board, boolean small, java.util.function.Predicate<Pad> every) {
    Rules rules = board.rules;
    int nlayers = board.layers.size();
    if (!ON || nlayers < 2 || !(rules.viaDiameter > 0)) {
      return new Found(new Dogbone.Result(board, List.of(), ""), List.of());
    }
    Set<Integer> routed = board.nets().keySet();
    double r = rules.viaDiameter / 2.0; // (the board's smallest, as a ball's)
    Map<Integer, Component> partOf = new HashMap<>();
    for (Component c : board.components) {
      for (int id : c.pads) {
        partOf.put(id, c);
      }
    }
    Map<Integer, Pad> byId = new HashMap<>();
    int nextId = 0;
    for (Pad p : board.pads) {
      byId.put(p.padId, p);
      nextId = Math.max(nextId, p.padId + 1);
    }
    List<Pad> wants = new ArrayList<>();
    List<Pad> smalls = new ArrayList<>(); // (too small for a via inside: one on the pad, if such are made)
    boolean look = !VIA_IN_PAD.equals("false");
    for (Pad p : board.pads) {
      if (p.netId < 0 || !routed.contains(p.netId) || p.isVia || p.boneOf >= 0 || p.boned >= 0 || p.layers == null || p.layers.size() != 1) {
        continue;
      }
      double cap = new org.locationtech.jts.algorithm.MinimumDiameter(p.shape).getLength();
      if (Geo.buffer(p.shape, -(r + Fanout.GAP)).isEmpty() || !(cap > Fanout.IN_PAD_WIDE * r || middle(p, partOf.get(p.padId), byId))) {
        if (look) {
          smalls.add(p);
        }
        continue;
      }
      wants.add(p);
    }
    Map<Integer, Integer> ring = null;
    if (every != null) {
      wants.clear();
      smalls.removeIf(p -> !every.test(p));
      // (the arrays' balls first, the inner rings before the outer)
      ring = new HashMap<>();
      for (Dogbone.Field f : Dogbone.fields(board)) {
        for (int k = 0; k < f.balls().size(); k++) {
          ring.put(f.balls().get(k).padId, f.ring(k));
        }
      }
      final Map<Integer, Integer> ringF = ring;
      smalls.sort(Comparator.comparingInt((Pad p) -> -ringF.getOrDefault(p.padId, 0)));
    }
    if (wants.isEmpty() && smalls.isEmpty()) {
      return new Found(new Dogbone.Result(board, List.of(), ""), List.of());
    }
    // (the largest first: of several pads of one net that lie on each other, the one that holds the others)
    wants.sort(Comparator.comparingDouble((Pad p) -> -p.shape.getArea()).thenComparingInt(p -> p.padId));

    boolean local = rules.local();
    double edge = rules.edgeClearanceOrDefault();
    Geometry inside = Room.viaCentres(board, r, edge);
    Geometry inEdge = Geo.buffer(board.outline, -edge);
    Geometry margin = null;
    if (!board.margin.isEmpty()) {
      List<Geometry> ms = new ArrayList<>();
      for (Geometry m : board.margin) {
        ms.add(Geo.buffer(m, edge));
      }
      margin = Geo.union(ms);
    }
    Room room = new Room(board);
    room.measure();
    for (int net : routed) {
      room.widest = Math.max(room.widest, room.keepOf(net));
    }

    List<Pad> pads = new ArrayList<>(board.pads);
    Map<Integer, Integer> index = new HashMap<>();
    for (int k = 0; k < pads.size(); k++) {
      index.put(pads.get(k).padId, k);
    }
    List<Dogbone.Bone> bones = new ArrayList<>();
    List<Pad> done = new ArrayList<>();
    List<String> said = new ArrayList<>();
    for (Pad want : wants) {
      int net = want.netId;
      int layer = want.layers.iterator().next();
      boolean covered = false;
      for (Pad d : done) { // (one via for pads that are one piece of copper)
        covered |= d.netId == net && d.on(layer) && d.shape.intersects(want.shape);
      }
      if (covered || !pocket(board, want, layer)) {
        continue;
      }
      double[] from = want.centre();
      double keep = rules.apart(net, rules.viaClearance);
      double half = (local ? rules.drawnIn(net, layer, rules.maskAt(from[0], from[1], layer)) : rules.drawn(net)) / 2.0;
      final Geometry marginF = margin;
      Geometry[] got = new Geometry[2];
      double[] at =
          Fanout.inPadSpot(
              want,
              r,
              (x, y) -> {
                Point pt = Geo.point(x, y);
                if (!Room.in(inside, pt)) {
                  return false;
                }
                Geometry disc = Pad.circlePolygon(x, y, r);
                if (marginF != null && disc.intersects(marginF)) {
                  return false;
                }
                for (int i = 0; i < nlayers; i++) {
                  if (!room.clear(disc, net, i, keep, true)) {
                    return false;
                  }
                }
                Geometry stub = Room.stub(rules, local, net, layer, List.of(from, new double[] {x, y}), half);
                if (Geo.polygons(stub).size() != 1 || !inEdge.contains(stub) || !room.clear(stub, net, layer, rules.clearance(net), false)) {
                  return false;
                }
                got[0] = stub;
                got[1] = disc;
                return true;
              });
      if (at == null) {
        continue;
      }
      List<Polygon> parts = Geo.polygons(got[0]);
      Pad ball = want.copy();
      Pad stub = new Pad(nextId++, net, parts.get(0), ball.name + "~", Set.of(layer));
      stub.boneOf = ball.padId;
      Pad via = Pad.circle(nextId++, at[0], at[1], r, net, "via" + (nextId - 1), null, true);
      via.boneOf = ball.padId;
      if (r != rules.viaDiameter(net) / 2.0) {
        via.drill = rules.viaDrill; // (not its class's)
      }
      via.clearance = rules.viaClearance(via);
      ball.boned = via.padId;
      pads.set(index.get(ball.padId), ball);
      pads.add(stub);
      pads.add(via);
      room.addTrack(got[0], net, layer);
      room.addVia(via);
      bones.add(new Dogbone.Bone(ball.padId, stub.padId, via.padId, net, layer, List.of(from, via.centre())));
      done.add(want);
      said.add(want.name);
    }
    // the small pads: a via on the pad's middle, where one may stand
    List<Pad> need = new ArrayList<>();
    List<String> saidSmall = new ArrayList<>();
    if (!smalls.isEmpty()) {
      List<org.locationtech.jts.index.strtree.STRtree> trees = new ArrayList<>();
      for (int i = 0; i < nlayers; i++) {
        org.locationtech.jts.index.strtree.STRtree t = new org.locationtech.jts.index.strtree.STRtree();
        for (Pad q : board.pads) {
          if (q.on(i)) {
            t.insert(q.shape.getEnvelopeInternal(), q);
          }
        }
        trees.add(t);
      }
      final Geometry marginF = margin;
      for (Pad want : smalls) {
        int net = want.netId;
        int layer = want.layers.iterator().next();
        boolean covered = false;
        for (Pad d : done) {
          covered |= d.netId == net && d.on(layer) && d.shape.intersects(want.shape);
        }
        if (covered || (every == null && (open(board, want, layer, trees.get(layer)) || !pocket(board, want, layer, true, true)))) {
          continue;
        }
        if (every != null && !ring.containsKey(want.padId) && X.contains("need")) {
          boolean has = false;
          for (Pad d : done) {
            has |= d.netId == net;
          }
          if (has) {
            Board now = board.shallowCopy();
            now.pads = pads;
            if (open(now, want, layer) || !pocket(now, want, layer, false, false)) {
              continue;
            }
          }
        }
        if (every != null && !ring.containsKey(want.padId) && X.contains("shut")) {
          Board now = board.shallowCopy();
          now.pads = pads;
          if (open(now, want, layer) || !pocket(now, want, layer, false, false)) {
            continue;
          }
        }
        double[] at = null;
        for (double[] q : spots(want, r, every != null)) {
          if (Room.in(inside, Geo.point(q[0], q[1])) && !(marginF != null && Pad.circlePolygon(q[0], q[1], r).intersects(marginF))
              && room.refusersOnPad(q, r, net).isEmpty()) {
            at = q;
            break;
          }
        }
        if (at == null && X.contains("say")) {
          double[] q = want.centre();
          StringBuilder t = new StringBuilder("X no via on " + want.name + " in=" + Room.in(inside, Geo.point(q[0], q[1])));
          for (Room.Thing th : room.refusersOnPad(q, r, net)) {
            t.append(" | " + th.blocker().name() + " " + th.net() + String.format(java.util.Locale.ROOT, " %.4f", th.shape().distance(Geo.point(q[0], q[1])) - r));
          }
          System.out.println(t);
        }
        if (at == null) {
          continue; // (no via may stand on it either: it stays open both ways)
        }
        if (!small) {
          need.add(want);
          continue;
        }
        Pad ball = want.copy();
        Pad via = Pad.circle(nextId++, at[0], at[1], r, net, "via" + (nextId - 1), null, true);
        via.boneOf = ball.padId;
        if (r != rules.viaDiameter(net) / 2.0) {
          via.drill = rules.viaDrill; // (not its class's)
        }
        via.clearance = rules.viaClearance(via);
        ball.boned = via.padId;
        pads.set(index.get(ball.padId), ball);
        pads.add(via);
        room.addVia(via);
        bones.add(new Dogbone.Bone(ball.padId, -1, via.padId, net, layer, List.of(at))); // (no stub: the via lies on the pad)
        done.add(want);
        saidSmall.add(want.name);
      }
    }
    if (bones.isEmpty()) {
      return new Found(new Dogbone.Result(board, List.of(), ""), need);
    }
    Board out = board.shallowCopy();
    out.pads = pads;
    List<String> lines = new ArrayList<>();
    if (!said.isEmpty()) {
      lines.add("a via inside " + String.join(", ", said) + " (no trace can leave " + (said.size() == 1 ? "it" : "them") + " between the part's pins)");
    }
    if (!saidSmall.isEmpty()) {
      int n = saidSmall.size();
      lines.add(n + (n == 1 ? " via on a pad" : " vias on pads") + " that no trace can leave, to be filled and capped (-Dwe.viaInPad): "
          + String.join(", ", saidSmall.subList(0, Math.min(12, n))) + (n > 12 ? " and " + (n - 12) + " more" : ""));
    }
    return new Found(new Dogbone.Result(out, bones, String.join("; ", lines)), need);
  }

  /** mm: the steps in which a place for a via is looked for on a small pad. */
  static final double STEP = 0.025;

  /** Where on a small pad its via may stand, its middle first and then ever farther from it: every place with the via's centre on the pad ({@code over}), or its middle alone. */
  static List<double[]> spots(Pad pad, double r, boolean over) {
    double[] c = pad.centre();
    List<double[]> out = new ArrayList<>();
    if (over) {
      double[] b = Geo.bounds(pad.shape);
      int nx = (int) Math.floor((b[2] - b[0]) / 2.0 / STEP);
      int ny = (int) Math.floor((b[3] - b[1]) / 2.0 / STEP);
      for (int i = -nx; i <= nx; i++) {
        for (int j = -ny; j <= ny; j++) {
          double[] q = {c[0] + i * STEP, c[1] + j * STEP};
          if ((i != 0 || j != 0) && pad.shape.covers(Geo.point(q[0], q[1]))) {
            out.add(q);
          }
        }
      }
      out.sort(Comparator.comparingDouble((double[] q) -> Math.rint(1e6 * Math.hypot(q[0] - c[0], q[1] - c[1]))).thenComparingDouble(q -> q[0]).thenComparingDouble(q -> q[1]));
    }
    out.add(0, c);
    return out;
  }

  /**
   * The narrowest a trace is where it leaves {@code pad}: its net's width there, no wider than the pad (a wide net's
   * trace is narrowed at a small pad), and the board's least width where a part's pads are reached by nothing wider.
   */
  static double narrowest(Rules rules, Pad pad, int layer) {
    double[] c = pad.centre();
    long here = rules.maskAt(c[0], c[1], layer);
    double cap = new org.locationtech.jts.algorithm.MinimumDiameter(pad.shape).getLength();
    double w = Math.min(rules.widthIn(pad.netId, layer, here), rules.cappedIn(pad.netId, layer, here, cap));
    double least = rules.leastIn(pad.netId, layer, here);
    return least > 0 ? Math.min(w, least) : w;
  }

  /**
   * How far the middle line of a trace of {@code net} stays from pad {@code q} of another net on {@code layer}: the
   * clearance the rules ask between the two where {@code q} lies (an area's own, where the board has areas), and half
   * the trace's width there, at most {@code half}.
   */
  static double wall(Rules rules, int net, int layer, Pad q, double half) {
    double[] c = q.centre();
    long here = rules.maskAt(c[0], c[1], layer);
    double need =
        to.etc.rr.realize.Drc.need(
            rules,
            Rules.track(net, layer, here),
            Rules.side(q.netId, q.isVia ? to.etc.rr.board.Locals.VIA : to.etc.rr.board.Locals.PAD, layer, rules.maskOf(q.shape, layer)),
            q.clearance);
    double least = rules.leastIn(net, layer, here);
    double there = least > 0 ? Math.min(least, rules.widthIn(net, layer, here)) : rules.widthIn(net, layer, here);
    return need + Math.min(half, there / 2.0) - to.etc.rr.geom.Exits.SLACK;
  }

  /**
   * Whether a straight line from the middle of {@code pad} gets away from it on {@code layer}: one of {@link #RAYS}
   * directions along which a trace's middle line keeps its distance from every pad of another net as far as {@link
   * #LOOK} beyond the pad. Then the pad is in no pocket, found without {@link #pocket}'s work.
   */
  static boolean open(Board board, Pad pad, int layer, org.locationtech.jts.index.strtree.STRtree tree) {
    Rules rules = board.rules;
    int net = pad.netId;
    double[] c = pad.centre();
    double[] b = Geo.bounds(pad.shape);
    double far = LOOK + Math.hypot(b[2] - b[0], b[3] - b[1]);
    double half = narrowest(rules, pad, layer) / 2.0;
    for (int k = 0; k < RAYS; k++) {
      double a = 2 * Math.PI * k / RAYS;
      org.locationtech.jts.geom.LineString ray = Geo.line(c, new double[] {c[0] + far * Math.cos(a), c[1] + far * Math.sin(a)});
      org.locationtech.jts.geom.Envelope env = new org.locationtech.jts.geom.Envelope(ray.getEnvelopeInternal());
      env.expandBy(1.0);
      boolean clear = true;
      for (Object o : tree.query(env)) {
        Pad q = (Pad) o;
        if (q.netId == net || q.boneOf >= 0) {
          continue; // (its own net's, or the router's own: see pocket)
        }
        if (ray.isWithinDistance(q.shape, wall(rules, net, layer, q, half))) {
          clear = false;
          break;
        }
      }
      if (clear) {
        return true;
      }
    }
    return false;
  }

  /** TRIAL: {@link #open(Board, Pad, int, org.locationtech.jts.index.strtree.STRtree)} with the router's own copper in the way too. */
  static boolean open(Board board, Pad pad, int layer) {
    org.locationtech.jts.index.strtree.STRtree t = new org.locationtech.jts.index.strtree.STRtree();
    for (Pad q : board.pads) {
      if (q.on(layer)) {
        if (q.boneOf >= 0) {
          q = q.copy();
          q.boneOf = -1;
        }
        t.insert(q.shape.getEnvelopeInternal(), q);
      }
    }
    return open(board, pad, layer, t);
  }

  /** Whether {@code pad} lies in the middle of its part: its centre inside the box of the part's other pads. */
  static boolean middle(Pad pad, Component part, Map<Integer, Pad> byId) {
    if (part == null) {
      return false;
    }
    double minx = Double.POSITIVE_INFINITY;
    double miny = Double.POSITIVE_INFINITY;
    double maxx = Double.NEGATIVE_INFINITY;
    double maxy = Double.NEGATIVE_INFINITY;
    int others = 0;
    for (int id : part.pads) {
      Pad q = byId.get(id);
      if (q == null || q == pad || q.shape.intersects(pad.shape)) {
        continue; // (not the pad's own pieces)
      }
      double[] c = q.centre();
      minx = Math.min(minx, c[0]);
      miny = Math.min(miny, c[1]);
      maxx = Math.max(maxx, c[0]);
      maxy = Math.max(maxy, c[1]);
      others++;
    }
    double[] c = pad.centre();
    return others >= RING && c[0] > minx && c[0] < maxx && c[1] > miny && c[1] < maxy;
  }

  /**
   * Whether the room a trace of {@code pad}'s net has on {@code layer} from the pad is a pocket: the
   * part of the layer its middle line can reach from the pad, past the copper of other nets each
   * with the clearance and half the trace's width round it, ends within {@link #LOOK} of the pad,
   * and holds no other pad of the net (but those lying on this one).
   */
  static boolean pocket(Board board, Pad pad, int layer) {
    return pocket(board, pad, layer, false, true);
  }

  /**
   * A plane pad's: shut in by the board's own pads, as {@link #pocket(Board, Pad, int, boolean, boolean)} has it,
   * whatever other pads of its net the pocket holds (each pad of a plane net needs its own way to the plane).
   */
  static boolean shut(Board board, Pad pad, int layer) {
    return pocket(board, pad, layer, true, false);
  }

  /**
   * {@link #pocket(Board, Pad, int)}; {@code own}: shut in by the board's own pads alone, not by what the router
   * added before (a neighbour's dog-bone via, a way out): those it could have placed otherwise, so they make no pad
   * one that only a via on it can join. {@code alone}: and the pocket holds no other pad of the net.
   */
  static boolean pocket(Board board, Pad pad, int layer, boolean own, boolean alone) {
    Rules rules = board.rules;
    int net = pad.netId;
    double[] c = pad.centre();
    double[] b = Geo.bounds(pad.shape);
    Polygon box = Geo.box(b[0] - LOOK, b[1] - LOOK, b[2] + LOOK, b[3] + LOOK);
    double half = narrowest(rules, pad, layer) / 2.0;
    List<Geometry> walls = new ArrayList<>();
    for (Pad q : board.pads) {
      if (q.netId == net || !q.on(layer) || (own && q.boneOf >= 0) || !q.shape.getEnvelopeInternal().intersects(box.getEnvelopeInternal())) {
        continue;
      }
      walls.add(Geo.buffer(q.shape, wall(rules, net, layer, q, half)));
    }
    if (walls.isEmpty()) {
      return false;
    }
    // (the pad itself is copper of the net: a trace starts anywhere on it)
    Geometry free = Geo.union(List.of(Geo.difference(box, Geo.union(walls)), pad.shape));
    Point centre = Geo.point(c[0], c[1]);
    Polygon mine = null;
    for (Polygon p : Geo.polygons(free)) {
      if (p.intersects(centre)) {
        mine = p;
      }
    }
    if (mine == null) {
      return false;
    }
    if (mine.getExteriorRing().intersects(box.getExteriorRing())) {
      return false; // (it goes on beyond)
    }
    for (Pad q : board.pads) {
      if (alone && q != pad && q.netId == net && q.on(layer) && !q.shape.intersects(pad.shape) && mine.intersects(q.shape)) {
        return false;
      }
    }
    return true;
  }
}
