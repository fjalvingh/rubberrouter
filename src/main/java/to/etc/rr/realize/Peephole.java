package to.etc.rr.realize;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.index.quadtree.Quadtree;
import to.etc.rr.plan.Fanout;
import to.etc.rr.board.Board;
import to.etc.rr.board.Locals;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pour;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;
import to.etc.rr.plan.ViaRoom;

/**
 * The finished routing tidied, a small place at a time, with nothing routed again (T35).
 *
 * <p>The traces of the drawing are taken apart into runs: copper two connections share once, a run
 * from one pad, via or branch to the next, the pieces it was drawn in joined. Then, in this order:
 *
 * <ol>
 *   <li>runs that end at nothing are left out, and vias whose copper is all on one layer (not of a
 *       net with a connection open: what ends there is where routing by hand starts);
 *   <li>a run between two vias is laid on the layer its ends are on already, where it fits there,
 *       and the vias it needed are left out;
 *   <li>a run is pulled straight: any stretch of it replaced by a straight piece that fits and is
 *       shorter;
 *   <li>the corners are rounded, now also where two pieces of a trace met.
 * </ol>
 *
 * <p>Everything new keeps the rules' clearances with their margin. Differential pairs stay as they
 * are (their lengths are made equal), as do traces drawn at another width than their net's there.
 */
public final class Peephole {
  private static final boolean SAY = Boolean.getBoolean("we.peephole.say");

  /** mm: copper of a net this near to other copper of it on the layer is the same trace. */
  static final double SAME = 0.02;

  /** mm: two ends this near are one place. */
  static final double NEAR = 2e-3;

  /** mm: what new copper may fall short of a clearance by: rounding only (KiCad measures it exactly). */
  static final double TOL = 1e-6;

  /** mm: the least a straight piece must save. */
  static final double LEAST = 0.02;

  /** mm between a via and a pad it was moved off. */
  static final double OFF = 0.05;

  /** mm: the farthest a via is moved to get off a pad. */
  static final double OFF_MOST = 1.5;

  /** mm: the longest stretch one straight piece replaces. */
  static final double LOOK = 25.0;

  /** mm: the step along a run at which a straight piece may start or end (and at its corners). */
  static final double STEP = 0.25;

  /** mm: how exactly the place is found where a straight piece touches what is in its way. */
  static final double FINE = 1e-3;

  /** Segments: the most one piece of a run has in the index of what is drawn. */
  static final int CHUNK = 8;

  /** The ends tried for a straight piece from a place: each this many times nearer than the one before. */
  static final double NEARER = 1.15;

  /** Times a run is gone over for straight pieces. */
  static final int PASSES = 4;

  /**
   * A trace as drawn: at its net's width where it is, but at most {@code cap} ({@code
   * Rules.cappedIn}; infinite: none); or, not null, {@code widths}, a width a segment.
   */
  public record Trace(int net, int layer, List<double[]> points, double cap, double[] widths) {}

  /** The routing after: the traces, per trace the pads or vias it ends on (-1: none), the vias, what was done. */
  public record Result(List<Trace> traces, List<int[]> ends, List<Pad> vias, List<String> said, List<OnPad> onPads) {}

  /**
   * A via that stands on a pad of its own net ({@link #onPads}): solder runs off into it unless it
   * is filled and capped. {@code why}: why it was not moved off the pad ("": not tried).
   */
  public record OnPad(Pad via, Pad pad, String why) {}

  /**
   * The vias of {@code vias} that overlap a pad of their own net among {@code pads}, a pad on one
   * side only of a board of {@code layers} layers; not a via wholly on a pad several times its
   * size (a part's thermal pad), which is where it is meant to be. {@code why}: by via, why it
   * stayed.
   */
  public static List<OnPad> onPads(List<Pad> pads, List<Pad> vias, int layers, Map<Integer, String> why) {
    List<OnPad> out = new ArrayList<>();
    for (Pad v : vias) {
      List<Pad> on = on(pads, v, layers);
      if (!on.isEmpty() && on.stream().noneMatch(p -> roomy(p, v))) {
        out.add(new OnPad(v, on.get(0), why.getOrDefault(v.padId, "")));
      }
    }
    return out;
  }

  private static List<Pad> on(List<Pad> pads, Pad v, int layers) {
    List<Pad> on = new ArrayList<>();
    for (Pad p : pads) {
      if (p.netId == v.netId && !p.isVia && p.layers != null && p.layers.size() < layers && p.shape.getEnvelopeInternal().intersects(v.shape.getEnvelopeInternal())
          && p.shape.distance(Geo.point(v.centre()[0], v.centre()[1])) < v.radius - 1e-3) {
        on.add(p);
      }
    }
    return on;
  }

  /** A place where runs of a net end on a layer. */
  private static final class Node {
    final double[] at;
    final List<Pad> on = new ArrayList<>(); // the pads and vias it stands on
    final Set<Run> runs = new LinkedHashSet<>();

    Node(double[] at) {
      this.at = at;
    }
  }

  private static final class Run {
    final int id;
    final int net;
    int layer;
    List<double[]> pts;
    final double cap;
    final double[] widths;
    final boolean fixed;
    Node a;
    Node b;
    List<Piece> pieces;

    Run(int id, int net, int layer, List<double[]> pts, double cap, double[] widths, boolean fixed) {
      this.id = id;
      this.net = net;
      this.layer = layer;
      this.pts = pts;
      this.cap = cap;
      this.widths = widths;
      this.fixed = fixed;
    }
  }

  /** A stretch of a run of one width and one set of rules. */
  private record Piece(Run run, LineString line, double half, Locals.Side side) {}

  private final Board given; // (as read: every pour of it)
  private final Board board;
  private final Rules rules;
  private final Set<Integer> not;
  private final List<Pad> vias;
  private final Set<Run> runs = new LinkedHashSet<>();
  private final List<Quadtree> index = new ArrayList<>();
  private final Set<Integer> planes = new HashSet<>();
  private Drc.Fixed[] fixed;
  private Board with;
  /** Vias that were moved since {@link #fixed} was made (which has them where they were). */
  private final List<Pad> placed = new ArrayList<>();
  /**
   * The vias that stand in the copper of a trace wider than they are, and that no trace ends on:
   * those added beside the via a wide trace changes layer at ({@code plan.Stitch}). They are no
   * place where a run ends, they stay where they are, and so does the run they stand in.
   */
  private final Set<Pad> beside = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
  /** By via: why it stays on a pad of its net ({@link OnPad#why}). */
  private final Map<Integer, String> stays = new HashMap<>();
  private Geometry rim;
  private double widest; // (half the widest trace)
  private int nextId;
  private final List<String> said = new ArrayList<>();

  private Peephole(Board given, Board board, List<Pad> vias, Set<Integer> not) {
    this.given = given.shallowCopy();
    this.given.pours = new ArrayList<>(given.pours);
    this.given.pours.addAll(given.loosePours);
    this.board = board;
    this.rules = board.rules;
    this.not = not;
    this.vias = new ArrayList<>(vias);
    planes.addAll(board.planeNets);
    for (Pour p : this.given.pours) {
      planes.add(p.net());
    }
  }

  /** {@code traces} and {@code vias} of {@code board} tidied ({@code given}: the board as read, with every pour); the nets {@code not} (the pairs') left as they are. */
  public static Result tidy(Board given, Board board, List<Trace> traces, List<Pad> vias, Set<Integer> not) {
    return tidy(given, board, traces, vias, not, true);
  }

  /** The same; without {@code hops} no run is laid on another layer. */
  public static Result tidy(Board given, Board board, List<Trace> traces, List<Pad> vias, Set<Integer> not, boolean hops) {
    Peephole p = new Peephole(given, board, vias, not);
    long t = System.nanoTime();
    p.take(traces);
    p.refix();
    t = took("the runs", t);
    p.leftovers();
    t = took("leftovers", t);
    if (hops) {
      p.hops();
    }
    p.refix();
    t = took("layers", t);
    p.offPads();
    p.refix();
    t = took("vias off pads", t);
    Map<Integer, Integer> open = p.planesOpen(null);
    t = took("planes", t);
    p.straighten();
    t = took("straight pieces", t);
    p.round();
    t = took("corners", t);
    p.keepPlanes(open);
    took("planes kept", t);
    return p.result();
  }

  private static long took(String what, long since) {
    long now = System.nanoTime();
    if (SAY) {
      System.out.printf(java.util.Locale.ROOT, "    %s: %.1f s%n", what, (now - since) / 1e9);
    }
    return now;
  }

  // ---- the runs

  private static double dist(double[] a, double[] b) {
    return Math.hypot(a[0] - b[0], a[1] - b[1]);
  }

  private static double length(List<double[]> l) {
    return Relax.polylineLength(l);
  }

  /** The runs of the traces: each copper once, cut where others join it or it passes a pad or via of its net. */
  private void take(List<Trace> traces) {
    Map<Long, List<Trace>> groups = new TreeMap<>();
    for (Trace t : traces) {
      if (t.points().size() >= 2 && length(t.points()) > 1e-6) {
        groups.computeIfAbsent(((long) t.net() << 8) | t.layer(), k -> new ArrayList<>()).add(t);
      }
    }
    int given = traces.size();
    for (Pad v : vias) {
      boolean ends = false;
      boolean in = false;
      for (Trace t : traces) {
        if (t.net() != v.netId || !v.on(t.layer()) || t.points().size() < 2) {
          continue;
        }
        ends |= dist(t.points().get(0), v.centre()) < v.radius || dist(t.points().get(t.points().size() - 1), v.centre()) < v.radius;
        in |= stands(v, t.layer(), t.points(), t.cap(), t.widths());
      }
      if (in && !ends) {
        beside.add(v);
      }
    }
    for (List<Trace> group : groups.values()) {
      takeGroup(group);
    }
    said.add(given + " traces are " + runs.size() + " runs");
  }

  /** Whether {@code v}'s middle is in the copper of the trace {@code pts}, which is wider than the via. */
  private boolean stands(Pad v, int layer, List<double[]> pts, double cap, double[] widths) {
    double half = rules.widthIn(v.netId, layer, 0L) / 2.0;
    if (widths != null) {
      half = 0.0;
      for (double w : widths) {
        half = Math.max(half, w / 2.0);
      }
    } else if (cap < Double.POSITIVE_INFINITY) {
      half = Math.min(half, rules.cappedIn(v.netId, layer, 0L, cap) / 2.0);
    }
    return half > v.radius + 1e-9 && Geo.line(pts).distance(Geo.point(v.centre()[0], v.centre()[1])) < half;
  }

  private void takeGroup(List<Trace> group) {
    int net = group.get(0).net();
    int layer = group.get(0).layer();
    List<Run> mine = new ArrayList<>();
    if (not.contains(net)) {
      for (Trace t : group) {
        mine.add(new Run(nextId++, net, layer, t.points(), t.cap(), t.widths(), true));
      }
    } else {
      List<Trace> order = new ArrayList<>(group);
      order.sort(Comparator.comparing((Trace t) -> t.widths() != null).thenComparingDouble(t -> -t.cap()).thenComparingDouble(t -> -length(t.points())));
      Geometry covered = null;
      for (Trace t : order) {
        LineString line = Geo.line(t.points());
        List<List<double[]>> left = new ArrayList<>();
        if (t.widths() != null || covered == null || line.distance(covered) > 0.0) {
          left.add(t.points());
        } else {
          Geometry rest = line.difference(covered);
          for (int i = 0; i < rest.getNumGeometries(); i++) {
            if (rest.getGeometryN(i) instanceof LineString s && s.getNumPoints() >= 2) {
              List<double[]> pts = new ArrayList<>();
              for (var c : s.getCoordinates()) {
                pts.add(new double[] {c.x, c.y});
              }
              if (length(pts) > 2.5 * SAME) {
                left.add(pts);
              }
            }
          }
          for (List<double[]> pts : left) { // (each end that met the covered copper, on to its middle)
            onto(pts, true, mine);
            onto(pts, false, mine);
          }
        }
        for (List<double[]> pts : left) {
          mine.add(new Run(nextId++, net, layer, pts, t.cap(), t.widths(), t.widths() != null));
          Geometry c = Geo.line(pts).buffer(SAME, 8);
          covered = covered == null ? c : covered.union(c);
        }
      }
    }
    // cut where another ends on it, and where it passes a pad or via of the net
    List<double[]> cuts = new ArrayList<>();
    for (Run r : mine) {
      cuts.add(r.pts.get(0));
      cuts.add(r.pts.get(r.pts.size() - 1));
    }
    List<Pad> pads = new ArrayList<>();
    for (Pad p : board.padsOn(layer)) {
      if (p.netId == net) {
        pads.add(p);
      }
    }
    List<Pad> in = new ArrayList<>();
    for (Pad v : vias) {
      if (v.netId == net && v.on(layer)) {
        (beside.contains(v) ? in : pads).add(v);
      }
    }
    List<Node> nodes = new ArrayList<>();
    for (Run r : mine) {
      for (List<double[]> part : r.fixed ? List.of(r.pts) : cut(r.pts, cuts, pads)) {
        boolean held = false; // (a via stands in its copper: it stays as it is)
        for (Pad v : in) {
          held |= !r.fixed && stands(v, layer, part, r.cap, null);
        }
        Run q = r.fixed ? r : new Run(nextId++, net, layer, part, r.cap, null, held);
        q.a = node(nodes, part.get(0), pads, layer);
        q.b = node(nodes, part.get(part.size() - 1), pads, layer);
        if (!q.fixed) {
          q.pts = new ArrayList<>(part);
          q.pts.set(0, q.a.at);
          q.pts.set(q.pts.size() - 1, q.b.at);
          if (q.a == q.b && length(q.pts) < 4 * SAME) {
            continue;
          }
        }
        q.a.runs.add(q);
        q.b.runs.add(q);
        runs.add(q);
      }
    }
    for (Node n : nodes) {
      join(n);
    }
  }

  /** Carries an end of {@code pts} on to the nearest point of the runs there are, where it was cut off at them. */
  private static void onto(List<double[]> pts, boolean first, List<Run> mine) {
    double[] e = pts.get(first ? 0 : pts.size() - 1);
    double best = 1.5 * SAME;
    double[] to = null;
    Point p = Geo.point(e[0], e[1]);
    for (Run r : mine) {
      LineString l = Geo.line(r.pts);
      double d = l.distance(p);
      if (d < best) {
        best = d;
        var c = org.locationtech.jts.operation.distance.DistanceOp.nearestPoints(l, p)[0];
        to = new double[] {c.x, c.y};
        for (double[] end : List.of(r.pts.get(0), r.pts.get(r.pts.size() - 1))) {
          if (dist(end, to) < 2 * SAME) {
            to = end;
          }
        }
      }
    }
    if (to != null && dist(to, e) > 1e-9) {
      pts.add(first ? 0 : pts.size(), to);
    }
  }

  private List<List<double[]>> cut(List<double[]> line, List<double[]> cuts, List<Pad> pads) {
    double total = length(line);
    TreeSet<Double> at = new TreeSet<>();
    LineString l = Geo.line(line);
    for (double[] c : cuts) {
      if (l.distance(Geo.point(c[0], c[1])) < NEAR) {
        at.add(along(line, c));
      }
    }
    for (Pad p : pads) {
      double[] c = p.centre();
      if (p.isVia ? l.distance(Geo.point(c[0], c[1])) < p.radius : l.intersects(p.shape)) {
        double s = along(line, c);
        // (not where it only leaves or reaches the pad it ends on)
        if (!p.shape.contains(Geo.point(line.get(0)[0], line.get(0)[1])) && !p.shape.contains(Geo.point(line.get(line.size() - 1)[0], line.get(line.size() - 1)[1]))) {
          at.add(s);
        }
      }
    }
    List<List<double[]>> out = new ArrayList<>();
    double from = 0.0;
    for (double s : at) {
      if (s > from + NEAR && s < total - NEAR) {
        out.add(Tidy.between(line, from, s));
        from = s;
      }
    }
    out.add(Tidy.between(line, from, total));
    return out;
  }

  static double along(List<double[]> line, double[] q) {
    double best = Double.POSITIVE_INFINITY;
    double at = 0.0;
    double s = 0.0;
    for (int i = 0; i + 1 < line.size(); i++) {
      double[] a = line.get(i);
      double[] c = line.get(i + 1);
      double dx = c[0] - a[0];
      double dy = c[1] - a[1];
      double len2 = dx * dx + dy * dy;
      double t = len2 < 1e-18 ? 0.0 : Math.max(0.0, Math.min(1.0, ((q[0] - a[0]) * dx + (q[1] - a[1]) * dy) / len2));
      double d = Math.hypot(a[0] + dx * t - q[0], a[1] + dy * t - q[1]);
      if (d < best - 1e-12) {
        best = d;
        at = s + t * Math.sqrt(len2);
      }
      s += Math.sqrt(len2);
    }
    return at;
  }

  private Node node(List<Node> nodes, double[] at, List<Pad> pads, int layer) {
    for (Node n : nodes) {
      if (dist(n.at, at) < NEAR) {
        return n;
      }
    }
    Node n = new Node(at);
    Point p = Geo.point(at[0], at[1]);
    for (Pad q : pads) {
      if (q.isVia ? dist(q.centre(), at) < q.radius : q.shape.distance(p) < NEAR) {
        n.on.add(q);
      }
    }
    nodes.add(n);
    return n;
  }

  /** The two runs that meet at {@code n}, and nothing else does, made one. */
  private void join(Node n) {
    if (!n.on.isEmpty() || n.runs.size() != 2) {
      return;
    }
    var it = n.runs.iterator();
    Run p = it.next();
    Run q = it.next();
    if (p.fixed || q.fixed || p.layer != q.layer || p.cap != q.cap || p.a == p.b || q.a == q.b) {
      return;
    }
    List<double[]> one = new ArrayList<>(p.pts);
    if (p.a == n) {
      Collections.reverse(one);
    }
    List<double[]> two = new ArrayList<>(q.pts);
    if (q.b == n) {
      Collections.reverse(two);
    }
    one.addAll(two.subList(1, two.size()));
    Run r = new Run(nextId++, p.net, p.layer, one, p.cap, null, false);
    r.a = p.a == n ? p.b : p.a;
    r.b = q.a == n ? q.b : q.a;
    drop(p);
    drop(q);
    add(r);
  }

  private void add(Run r) {
    r.a.runs.add(r);
    r.b.runs.add(r);
    runs.add(r);
    if (!index.isEmpty()) {
      enter(r);
    }
  }

  private void drop(Run r) {
    r.a.runs.remove(r);
    r.b.runs.remove(r);
    runs.remove(r);
    if (!index.isEmpty()) {
      leave(r);
    }
  }

  private void enter(Run r) {
    r.pieces = pieces(r, r.net, r.layer, r.pts, r.cap, r.widths);
    for (Piece p : r.pieces) {
      widest = Math.max(widest, p.half());
      index.get(r.layer).insert(p.line().getEnvelopeInternal(), p);
    }
  }

  private void leave(Run r) {
    last = null;
    for (Piece p : r.pieces) {
      index.get(r.layer).remove(p.line().getEnvelopeInternal(), p);
    }
  }

  private List<Piece> pieces(Run r, int net, int layer, List<double[]> pts, double cap, double[] widths) {
    List<Piece> out = new ArrayList<>();
    if (widths == null) {
      if (rules.local() && pts.size() == 2) { // (a straight piece far from every area with rules of its own: one piece, under the board's rules)
        double[] a = pts.get(0);
        double[] b = pts.get(1);
        double half = rules.widthIn(net, layer, 0L) / 2.0;
        Envelope box = new Envelope(a[0], b[0], a[1], b[1]);
        box.expandBy(half);
        if ((a[0] != b[0] || a[1] != b[1]) && rules.locals.none(box, layer)) {
          double is = cap < Double.POSITIVE_INFINITY ? Math.min(half, rules.cappedIn(net, layer, 0L, cap) / 2.0) : half;
          out.add(new Piece(r, Geo.line(pts), is, Rules.side(net, Locals.TRACK, layer, new long[] {0L, 0L})));
          return out;
        }
      }
      for (Drc.Piece p : Drc.pieces(rules, 0, net, pts, layer)) {
        double half = p.half();
        if (cap < Double.POSITIVE_INFINITY) { // (as it is written: Rules.cappedIn, by the place of its middle)
          org.locationtech.jts.geom.Coordinate m = p.line().getCoordinateN(0);
          org.locationtech.jts.geom.Coordinate n = p.line().getCoordinateN(1);
          half = Math.min(half, rules.cappedIn(net, layer, rules.maskAt((m.x + n.x) / 2.0, (m.y + n.y) / 2.0, layer), cap) / 2.0);
        }
        // (a long stretch in short ones: what is measured against it is measured against what is near)
        org.locationtech.jts.geom.Coordinate[] cs = p.line().getCoordinates();
        if (cs.length <= CHUNK + 1) {
          out.add(new Piece(r, p.line(), half, p.side()));
          continue;
        }
        for (int from = 0; from + 1 < cs.length; from += CHUNK) {
          int to = Math.min(cs.length - 1, from + CHUNK);
          out.add(new Piece(r, p.line().getFactory().createLineString(java.util.Arrays.copyOfRange(cs, from, to + 1)), half, p.side()));
        }
      }
      return out;
    }
    for (int i = 0; i + 1 < pts.size(); i++) {
      if (dist(pts.get(i), pts.get(i + 1)) < 1e-9) {
        continue;
      }
      LineString l = Geo.line(List.of(pts.get(i), pts.get(i + 1)));
      double half = widths[i] / 2.0;
      out.add(new Piece(r, l, half, Rules.side(net, Locals.TRACK, layer, rules.maskOf(Geo.buffer(l, half), layer))));
    }
    return out;
  }

  /** The fixed copper (pads, vias, obstacles) and the runs' index made again. */
  private void refix() {
    with = board.shallowCopy();
    with.pads = new ArrayList<>(board.pads);
    with.pads.addAll(vias);
    placed.clear();
    rim = board.outline.getBoundary();
    last = null;
    widest = 0.0;
    int n = board.layers.size();
    fixed = new Drc.Fixed[n];
    index.clear();
    for (int i = 0; i < n; i++) {
      fixed[i] = Drc.fixed(with, i);
      index.add(new Quadtree());
    }
    for (Run r : runs) {
      enter(r);
    }
  }

  // ---- the rules

  /** What the last line that did not fit was too near to: tried first for the next one, often beside it. */
  private Object last;

  private int lastLayer;

  /** Whether {@code line} as a trace of {@code net} keeps every rule, and touches no other run of its net but those of {@code may}. */
  private boolean clear(int net, int layer, double cap, List<double[]> line, Set<Run> may) {
    if (line.size() == 2 && last != null && lastLayer == layer && overLast(line.get(0), line.get(1), net, may)) {
      return false; // (most that do not fit are refused here, with nothing made of the line)
    }
    if (over(net, layer, line, may)) {
      return false;
    }
    double edge = rules.outlineInset() - rules.baseWidth() / 2.0;
    List<Piece> pieces = pieces(null, net, layer, line, cap, null);
    if (last != null) {
      for (Piece p : pieces) {
        if (last instanceof Piece o ? o.run().layer == layer && runs.contains(o.run()) && near(p, o, net, may) : lastLayer == layer && near(rules, p, (Drc.Copper) last, net)) {
          return false;
        }
      }
      last = null;
    }
    for (Piece p : pieces) {
      Envelope box = p.line().getEnvelopeInternal();
      Drc.Fixed f = fixed[layer];
      if (!f.copper().isEmpty()) {
        Envelope e = new Envelope(box);
        e.expandBy(f.far() + p.half());
        for (int c : f.tree().candidates(e)) {
          if (near(rules, p, f.copper().get(c), net)) {
            last = f.copper().get(c);
            lastLayer = layer;
            return false;
          }
        }
      }
      for (Pad v : placed) {
        if (v.netId != net && p.line().getEnvelopeInternal().distance(v.shape.getEnvelopeInternal()) < rules.widestAny() + rules.mostViaClearance() + p.half()
            && p.line().distance(Geo.point(v.centre()[0], v.centre()[1]))
                < Drc.need(rules, p.side(), Rules.side(v.netId, Locals.VIA, layer, rules.maskOf(v.shape, layer)), rules.viaClearance(v)) + p.half() + v.radius - TOL - slip) {
          return false;
        }
      }
      if (p.line().distance(rim) < edge + p.half() - TOL || !board.outline.contains(p.line())) {
        return false;
      }
      Envelope e = new Envelope(box);
      double far = rules.widestAny() + p.half() + widest;
      e.expandBy(far);
      for (Object x : index.get(layer).query(e)) {
        Piece o = (Piece) x;
        if (e.intersects(o.line().getEnvelopeInternal()) && near(p, o, net, may)) {
          last = o;
          lastLayer = layer;
          return false;
        }
      }
    }
    return true;
  }

  /** {@link #over} for the piece from {@code a} to {@code b} and {@link #last} alone, in plain arithmetic. */
  private boolean overLast(double[] a, double[] b, int net, Set<Run> may) {
    if (last instanceof Piece o) {
      if ((o.run().net == net && may.contains(o.run())) || !runs.contains(o.run())) {
        return false;
      }
      org.locationtech.jts.geom.CoordinateSequence cs = o.line().getCoordinateSequence();
      double d = o.half() - 1e-6;
      for (int i = 0; i + 1 < cs.size(); i++) {
        if (apart(a[0], a[1], b[0], b[1], cs.getX(i), cs.getY(i), cs.getX(i + 1), cs.getY(i + 1)) <= d) {
          return true;
        }
      }
      return false;
    }
    Drc.Copper o = (Drc.Copper) last;
    if ((o.net() >= 0 && o.net() == net) || o.pad() == null || o.pad().radius == null) {
      return false; // (not known here: the full test says)
    }
    double[] c = o.pad().centre();
    return toSegment(c[0], c[1], a[0], a[1], b[0], b[1]) <= o.pad().radius - 1e-6;
  }

  /** The distance from (px, py) to the segment a-b. */
  private static double toSegment(double px, double py, double ax, double ay, double bx, double by) {
    double dx = bx - ax;
    double dy = by - ay;
    double len = dx * dx + dy * dy;
    double t = len <= 0.0 ? 0.0 : Math.max(0.0, Math.min(1.0, ((px - ax) * dx + (py - ay) * dy) / len));
    return Math.hypot(px - (ax + t * dx), py - (ay + t * dy));
  }

  /** The distance between the segments a-b and c-d: 0 where they cross. */
  private static double apart(double ax, double ay, double bx, double by, double cx, double cy, double dx, double dy) {
    double o1 = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax);
    double o2 = (bx - ax) * (dy - ay) - (by - ay) * (dx - ax);
    double o3 = (dx - cx) * (ay - cy) - (dy - cy) * (ax - cx);
    double o4 = (dx - cx) * (by - cy) - (dy - cy) * (bx - cx);
    if (((o1 > 0.0 && o2 < 0.0) || (o1 < 0.0 && o2 > 0.0)) && ((o3 > 0.0 && o4 < 0.0) || (o3 < 0.0 && o4 > 0.0))) {
      return 0.0;
    }
    return Math.min(
        Math.min(toSegment(ax, ay, cx, cy, dx, dy), toSegment(bx, by, cx, cy, dx, dy)),
        Math.min(toSegment(cx, cy, ax, ay, bx, by), toSegment(dx, dy, ax, ay, bx, by)));
  }

  /**
   * Whether the middle of {@code line} runs over other copper: quick, and it refuses most of what
   * does not fit, before the line is cut up by the places where local rules hold.
   */
  private boolean over(int net, int layer, List<double[]> line, Set<Run> may) {
    LineString l = Geo.line(line);
    if (last != null && lastLayer == layer && over(l, last, net, may)) {
      return true;
    }
    Envelope box = l.getEnvelopeInternal();
    if (!fixed[layer].copper().isEmpty()) {
      for (int c : fixed[layer].tree().candidates(box)) {
        Drc.Copper o = fixed[layer].copper().get(c);
        if (over(l, o, net, may)) {
          last = o;
          lastLayer = layer;
          return true;
        }
      }
    }
    Envelope e = new Envelope(box);
    e.expandBy(widest);
    for (Object x : index.get(layer).query(e)) {
      if (e.intersects(((Piece) x).line().getEnvelopeInternal()) && over(l, x, net, may)) {
        last = x;
        lastLayer = layer;
        return true;
      }
    }
    return false;
  }

  private boolean over(LineString l, Object other, int net, Set<Run> may) {
    if (other instanceof Piece o) {
      return (o.run().net == net ? !may.contains(o.run()) : true) && runs.contains(o.run())
          && within(l, o.line(), o.half() - 1e-6);
    }
    Drc.Copper o = (Drc.Copper) other;
    if (o.net() >= 0 && o.net() == net) {
      return false;
    }
    if (o.pad() != null && o.pad().radius != null) {
      org.locationtech.jts.geom.Coordinate c = new org.locationtech.jts.geom.Coordinate(o.pad().centre()[0], o.pad().centre()[1]);
      for (int i = 0; i + 1 < l.getNumPoints(); i++) {
        if (org.locationtech.jts.algorithm.Distance.pointToSegment(c, l.getCoordinateN(i), l.getCoordinateN(i + 1)) <= o.pad().radius - 1e-6) {
          return true;
        }
      }
      return false;
    }
    return l.intersects(o.shape());
  }

  /** Whether two lines come within {@code d} of each other: segment by segment, with no more made of them than that. */
  private static boolean within(LineString a, LineString b, double d) {
    int n = a.getNumPoints();
    int m = b.getNumPoints();
    for (int i = 0; i + 1 < n; i++) {
      org.locationtech.jts.geom.Coordinate p = a.getCoordinateN(i);
      org.locationtech.jts.geom.Coordinate q = a.getCoordinateN(i + 1);
      for (int k = 0; k + 1 < m; k++) {
        if (org.locationtech.jts.algorithm.Distance.segmentToSegment(p, q, b.getCoordinateN(k), b.getCoordinateN(k + 1)) <= d) {
          return true;
        }
      }
    }
    return false;
  }

  private boolean near(Piece p, Piece o, int net, Set<Run> may) {
    if (o.run().net == net) {
      return !may.contains(o.run()) && p.line().distance(o.line()) < p.half() + o.half();
    }
    return p.line().distance(o.line()) < rules.pair(p.side(), o.side()) + p.half() + o.half() - TOL - slip;
  }

  private boolean near(Rules rules, Piece p, Drc.Copper o, int net) {
    if (o.net() >= 0 && o.net() == net) {
      return false;
    }
    double d = o.pad() != null && o.pad().radius != null && rules.atRule
        ? p.line().distance(Geo.point(o.pad().centre()[0], o.pad().centre()[1])) - o.pad().radius
        : p.line().distance(o.shape());
    return d < Drc.need(rules, p.side(), o.side(), o.own()) + p.half() - TOL - slip;
  }

  // ---- what leads nowhere

  /** The nets with a connection open: not all of their pads joined by their runs and vias. */
  private Set<Integer> open() {
    Map<Object, Object> up = new java.util.IdentityHashMap<>();
    java.util.function.UnaryOperator<Object> top = x -> {
      while (up.containsKey(x)) {
        x = up.get(x);
      }
      return x;
    };
    java.util.function.BiConsumer<Object, Object> unite = (x, y) -> {
      Object a = top.apply(x);
      Object b = top.apply(y);
      if (a != b) {
        up.put(a, b);
      }
    };
    for (Run r : runs) {
      for (Node n : List.of(r.a, r.b)) {
        unite.accept(r, n);
        for (Pad p : n.on) {
          unite.accept(n, p);
        }
      }
    }
    Map<Integer, List<Pad>> of = new TreeMap<>();
    for (Pad p : with.pads) {
      of.computeIfAbsent(p.netId, k -> new ArrayList<>()).add(p);
    }
    Set<Pad> mine = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
    mine.addAll(vias);
    Set<Integer> out = new TreeSet<>();
    for (var e : of.entrySet()) {
      List<Pad> pads = e.getValue();
      for (int i = 0; i < pads.size(); i++) {
        for (int k = i + 1; k < pads.size(); k++) {
          if (meet(pads.get(i), pads.get(k))) {
            unite.accept(pads.get(i), pads.get(k));
          }
        }
      }
      Set<Object> parts = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
      for (Pad p : pads) {
        if (!mine.contains(p)) {
          parts.add(top.apply(p));
        }
      }
      if (parts.size() > 1) {
        out.add(e.getKey());
      }
    }
    return out;
  }

  private static boolean meet(Pad a, Pad b) {
    return (a.layers == null || b.layers == null || !Collections.disjoint(a.layers, b.layers))
        && a.shape.getEnvelopeInternal().intersects(b.shape.getEnvelopeInternal()) && a.shape.intersects(b.shape);
  }

  /** The layers copper of its net joins {@code via} on: its runs' and the pads' it touches. */
  private Set<Integer> layersAt(Pad via) {
    Set<Integer> on = new TreeSet<>();
    Envelope e = new Envelope(via.shape.getEnvelopeInternal());
    for (int l = 0; l < board.layers.size(); l++) {
      Envelope q = new Envelope(e);
      q.expandBy(2.5);
      for (Object x : index.get(l).query(q)) {
        Piece p = (Piece) x;
        if (p.run().net == via.netId && p.line().distance(Geo.point(via.centre()[0], via.centre()[1])) < via.radius + p.half() - 1e-3) {
          on.add(l);
        }
      }
    }
    for (Pad p : board.pads) {
      if (p.netId == via.netId && p.shape.getEnvelopeInternal().intersects(e) && p.shape.intersects(via.shape)) {
        for (int l = 0; l < board.layers.size(); l++) {
          if (p.on(l)) {
            on.add(l);
          }
        }
      }
    }
    return on;
  }

  private void leave(Pad via) {
    vias.remove(via);
    Set<Node> at = new LinkedHashSet<>();
    for (Run r : runs) {
      for (Node n : List.of(r.a, r.b)) {
        if (n.on.contains(via)) {
          at.add(n);
        }
      }
    }
    for (Node n : at) {
      n.on.remove(via);
    }
    for (Node n : at) {
      join(n);
    }
  }

  private void leftovers() {
    Set<Integer> keep = open();
    keep.addAll(planes);
    keep.addAll(not);
    int ends = 0;
    int idle = 0;
    double mm = 0.0;
    boolean more = true;
    while (more) {
      more = false;
      for (Run r : new ArrayList<>(runs)) {
        if (!runs.contains(r) || r.fixed || keep.contains(r.net)) {
          continue;
        }
        for (Node n : List.of(r.a, r.b)) {
          if (n.on.isEmpty() && n.runs.size() == 1) {
            Node other = n == r.a ? r.b : r.a;
            ends++;
            mm += length(r.pts);
            drop(r);
            join(other);
            more = true;
            break;
          }
        }
      }
      for (Pad v : new ArrayList<>(vias)) {
        if (!keep.contains(v.netId) && !beside.contains(v) && layersAt(v).size() < 2) {
          leave(v);
          idle++;
          more = true;
        }
      }
    }
    said.add(ends + " ends that lead nowhere left out (" + to.etc.rr.util.Num.fixed(mm, 1) + " mm), " + idle + " vias used on one layer left out");
  }

  // ---- layer changes that are not needed

  private void hops() {
    int moved = 0;
    int before = vias.size();
    for (Run r : new ArrayList<>(runs)) {
      if (!runs.contains(r) || r.fixed) {
        continue;
      }
      for (int to = 0; to < board.layers.size(); to++) {
        if (to == r.layer || !board.traces(to, r.net) || !reaches(r.a, to) || !reaches(r.b, to)) {
          continue;
        }
        List<Pad> spare = new ArrayList<>();
        for (Node n : List.of(r.a, r.b)) {
          for (Pad v : n.on) {
            if (vias.contains(v) && !spare.contains(v) && only(v, r, to)) {
              spare.add(v);
            }
          }
        }
        if (spare.isEmpty()) {
          continue;
        }
        Set<Run> may = new HashSet<>();
        for (Pad v : spare) {
          may.addAll(at(v));
        }
        for (Node n : List.of(r.a, r.b)) {
          for (Pad p : n.on) {
            may.addAll(at(p));
          }
        }
        List<double[]> line = null;
        for (List<double[]> t : List.of(List.of(r.a.at, r.b.at), r.pts)) {
          if (dist(r.a.at, r.b.at) > 1e-6 && clear(r.net, to, r.cap, t, may)) {
            line = t;
            break;
          }
        }
        if (SAY) {
          System.out.printf(java.util.Locale.ROOT, "    %s (%.2f, %.2f) to (%.2f, %.2f), %.1f mm, %s to %s: %s%n", board.netNames.get(r.net), r.a.at[0], r.a.at[1],
              r.b.at[0], r.b.at[1], length(r.pts), board.layers.get(r.layer), board.layers.get(to), line != null ? "laid" : "no room");
        }
        if (line == null) {
          continue;
        }
        relayer(r, to, line);
        for (Pad v : spare) {
          leave(v);
        }
        moved++;
        break;
      }
    }
    said.add(moved + " runs laid on the layer their ends are on, " + (before - vias.size()) + " vias fewer");
  }

  /** Whether {@code via} may join a plane of its net. */
  private boolean inPlane(Pad via) {
    for (Pour p : given.pours) {
      if (p.net() == via.netId && p.outline().intersects(via.shape)) {
        return true;
      }
    }
    return board.planeNets.contains(via.netId) && given.pours.stream().noneMatch(p -> p.net() == via.netId);
  }

  private static boolean reaches(Node n, int layer) {
    return n.on.stream().anyMatch(p -> p.on(layer));
  }

  private List<Run> at(Pad p) {
    List<Run> out = new ArrayList<>();
    for (Run r : runs) {
      if (r.net == p.netId && (r.a.on.contains(p) || r.b.on.contains(p))) {
        out.add(r);
      }
    }
    return out;
  }

  /** Whether {@code via} joins nothing but {@code r} and copper on layer {@code to}. */
  private boolean only(Pad via, Run r, int to) {
    if (inPlane(via)) {
      return false;
    }
    for (Run q : at(via)) {
      if (q != r && q.layer != to) {
        return false;
      }
    }
    for (int l : layersAt(via)) {
      if (l != to && l != r.layer) {
        return false;
      }
    }
    for (Pad p : board.pads) {
      if (p.netId == via.netId && !p.on(to) && p.shape.intersects(via.shape)) {
        return false;
      }
    }
    return true;
  }

  /** {@code r} on another layer: its ends are the places of its net's runs there, at the same pads and vias. */
  private void relayer(Run r, int to, List<double[]> line) {
    Node a = nodeOn(r.a, to);
    Node b = nodeOn(r.b, to);
    drop(r);
    List<double[]> pts = new ArrayList<>(line);
    if (dist(a.at, pts.get(0)) > 1e-9) {
      pts.add(0, a.at);
    }
    if (dist(b.at, pts.get(pts.size() - 1)) > 1e-9) {
      pts.add(b.at);
    }
    Run q = new Run(nextId++, r.net, to, pts, r.cap, null, false);
    q.a = a;
    q.b = b;
    add(q);
  }

  private Node nodeOn(Node n, int layer) {
    for (Run q : runs) {
      if (q.layer == layer) {
        for (Node m : List.of(q.a, q.b)) {
          if (dist(m.at, n.at) < NEAR && !Collections.disjoint(m.on, n.on)) {
            return m;
          }
        }
      }
    }
    Node m = new Node(n.at);
    for (Pad p : n.on) {
      if (p.on(layer)) {
        m.on.add(p);
      }
    }
    return m;
  }

  // ---- vias off the pads

  /** A net's trace ending on a via that may be moved, and a place on it from where it goes to the new one. */
  private record Arm(Run run, boolean first, List<double[]> line) {}

  /**
   * Vias that overlap a pad of their own net beside it, solder would run off into: each moved to the
   * nearest place off every pad where it has room with all the rest left as it is, and from where a
   * straight piece joins each trace that came to it, and the pad. Not those wholly on a pad much
   * larger than they are (a part's thermal pad).
   */
  private void offPads() {
    Map<Integer, Integer> open = planesOpen(null);
    Set<Integer> apart = open();
    ViaRoom room = new ViaRoom(with);
    int found = 0;
    List<Runnable> undo = new ArrayList<>();
    List<Integer> ids = new ArrayList<>();
    for (Pad v : new ArrayList<>(vias)) {
      List<Pad> on = on(board.pads, v, board.layers.size());
      if (on.isEmpty() || on.stream().anyMatch(p -> roomy(p, v))) {
        continue;
      }
      if (not.contains(v.netId) || beside.contains(v)) {
        stays.put(v.padId, not.contains(v.netId) ? "it is a via of a differential pair, which is left as it was laid" : "it stands in a wide trace, beside the via the trace changes layer at");
        continue;
      }
      found++;
      Runnable back = move(v, on, room);
      if (back != null) {
        undo.add(back);
        ids.add(v.padId);
      }
    }
    int moved = undo.size();
    while (!undo.isEmpty()) { // (none may cut a plane, or part a net)
      boolean good = open().equals(apart);
      if (good) {
        for (var e : planesOpen(null).entrySet()) {
          good &= e.getValue() <= open.getOrDefault(e.getKey(), 0);
        }
      }
      if (good) {
        break;
      }
      undo.remove(undo.size() - 1).run();
      stays.put(ids.remove(ids.size() - 1), "off the pad it would cut a plane of its net in two");
    }
    said.add(found + " vias on a pad of their net, " + undo.size() + " moved off" + (moved > undo.size() ? " (" + (moved - undo.size()) + " more put back, not to cut a plane)" : ""));
  }

  /** Whether {@code p} is a pad on one side only. */
  private boolean surface(Pad p) {
    return p.layers != null && p.layers.size() < board.layers.size();
  }

  private static boolean roomy(Pad p, Pad v) {
    return p.shape.contains(v.shape) && new org.locationtech.jts.algorithm.MinimumDiameter(p.shape).getLength() > 3.0 * 2.0 * v.radius;
  }

  private Runnable move(Pad v, List<Pad> on, ViaRoom room) {
    double[] c = v.centre();
    List<Run> ending = new ArrayList<>();
    for (Run r : at(v)) { // (those that end at the via itself; one that ends on a pad under it stays the pad's)
      boolean a = atVia(r.a, v);
      boolean b = atVia(r.b, v);
      if (!a && !b) {
        continue;
      }
      if (r.fixed || (a && b)) {
        why(v, on, r.fixed ? "a trace of a width of its own ends on it" : "a trace leaves it and comes back to it", null);
        return null;
      }
      ending.add(r);
    }
    List<Geometry> in = new ArrayList<>();
    for (Pour p : given.pours) {
      if (p.net() == v.netId && p.outline().contains(Geo.point(c[0], c[1]))) {
        in.add(p.outline());
      }
    }
    Map<String, Integer> tally = new TreeMap<>();
    Set<Run> may = new HashSet<>(ending);
    for (Run r : ending) {
      for (Node n : List.of(r.a, r.b)) {
        may.addAll(n.runs);
        for (Pad p : n.on) {
          may.addAll(at(p));
        }
      }
    }
    for (Pad p : on) {
      may.addAll(at(p));
    }
    List<Pad> by = padsBy(v);
    for (int ring = 1; ring * 0.05 <= OFF_MOST + 1e-9; ring++) {
      for (int k = 0; k < 72; k++) {
        double[] q = {c[0] + ring * 0.05 * Math.cos(k * Math.PI / 36), c[1] + ring * 0.05 * Math.sin(k * Math.PI / 36)};
        Pad to = Pad.circle(v.padId, q[0], q[1], v.radius, v.netId, v.name, v.layers, true);
        to.drill = v.drill;
        to.fanout = v.fanout;
        to.clearance = v.clearance;
        to.override = v.override;
        to.boneOf = v.boneOf;
        String no = !offEveryPad(to, by) ? "pad" : !in.isEmpty() && in.stream().noneMatch(g -> g.contains(to.shape)) ? "plane"
            : !room.fits(v, q[0], q[1]) ? "via by pads and vias" : !clearOfRuns(to) ? "via by traces" : null;
        if (no != null) {
          tally.merge(no, 1, Integer::sum);
          continue;
        }
        List<Arm> arms = new ArrayList<>();
        boolean good = true;
        Set<Pad> joined = new HashSet<>();
        for (Run r : ending) {
          boolean first = atVia(r.a, v);
          Node far = first ? r.b : r.a;
          List<double[]> line = arm(r, first, q, may);
          if (line == null) {
            good = false;
            tally.merge("trace on " + board.layers.get(r.layer), 1, Integer::sum);
            break;
          }
          arms.add(new Arm(r, first, line));
          joined.addAll(far.on);
        }
        // the pads it lay on that no trace joins it to
        List<Run> more = new ArrayList<>();
        for (Pad p : on) {
          if (!good || joined.contains(p)) {
            continue;
          }
          int layer = p.layers.iterator().next();
          double cap = Fanout.stubCap(board, p);
          List<double[]> line = List.of(p.centre(), q);
          if (!clear(v.netId, layer, cap, line, may)) {
            good = false;
            tally.merge("stub to " + p.name, 1, Integer::sum);
          } else {
            more.add(new Run(nextId++, v.netId, layer, line, cap, null, false));
          }
        }
        if (good) {
          return put(v, to, on, arms, more, room);
        }
      }
    }
    why(v, on, "no place", tally);
    return null;
  }

  /** Whether {@code n} is where traces end on {@code v} itself: at its middle, or on it and on no pad. */
  private static boolean atVia(Node n, Pad v) {
    return n.on.contains(v) && (dist(n.at, v.centre()) < 0.01 || n.on.size() == 1);
  }

  private void why(Pad v, List<Pad> on, String what, Map<String, Integer> tally) {
    String most = null; // (what refused the most of the places tried)
    for (var e : tally == null ? Map.<String, Integer>of().entrySet() : tally.entrySet()) {
      most = most == null || e.getValue() > tally.get(most) ? e.getKey() : most;
    }
    String by = most == null ? "" : most.equals("pad") ? ": pads of its net lie all round" : most.equals("plane") ? ": it would leave the pour of its plane"
        : most.equals("via by pads and vias") ? ": no room among the pads and vias there" : most.equals("via by traces") ? ": traces are in the way"
        : most.startsWith("trace on ") ? ": its " + most + " cannot follow it" : ": no straight piece back " + most.substring(5) + " fits";
    stays.put(v.padId, tally == null ? what : "no free place within " + to.etc.rr.util.Num.g(OFF_MOST) + " mm" + by);
    if (SAY) {
      System.out.printf(java.util.Locale.ROOT, "    via of %s on %s at (%.2f, %.2f) stays: %s%s%n", board.netNames.get(v.netId), on.get(0).name, v.centre()[0], v.centre()[1], what, tally == null ? "" : " " + tally);
    }
  }

  private boolean offEveryPad(Pad via) {
    return offEveryPad(via, board.pads);
  }

  /** The pads of {@code via}'s net on one side that a place within {@link #OFF_MOST} of it could be too near to. */
  private List<Pad> padsBy(Pad via) {
    List<Pad> out = new ArrayList<>();
    Envelope e = new Envelope(via.shape.getEnvelopeInternal());
    e.expandBy(OFF_MOST + OFF);
    for (Pad p : board.pads) {
      if (surface(p) && p.netId == via.netId && p.shape.getEnvelopeInternal().intersects(e)) {
        out.add(p);
      }
    }
    return out;
  }

  private boolean offEveryPad(Pad via, List<Pad> pads) {
    for (Pad p : pads) {
      if (surface(p) && p.netId == via.netId && p.shape.getEnvelopeInternal().distance(via.shape.getEnvelopeInternal()) < OFF
          && p.shape.distance(via.shape) < OFF) {
        return false;
      }
    }
    return true;
  }

  private boolean clearOfRuns(Pad via) {
    Point q = Geo.point(via.centre()[0], via.centre()[1]);
    for (int l = 0; l < board.layers.size(); l++) {
      Locals.Side side = Rules.side(via.netId, Locals.VIA, l, rules.maskOf(via.shape, l));
      Envelope e = new Envelope(via.shape.getEnvelopeInternal());
      e.expandBy(rules.widestAny() + rules.mostViaClearance() + rules.margin + widest);
      for (Object x : index.get(l).query(e)) {
        Piece o = (Piece) x;
        if (o.run().net != via.netId && e.intersects(o.line().getEnvelopeInternal())
            && o.line().distance(q) < Drc.need(rules, side, o.side(), rules.viaClearance(via)) + o.half() + via.radius - TOL) {
          return false;
        }
      }
    }
    return true;
  }

  /** {@code r} led to {@code q} instead of to its one end: kept from its other end as far as a straight piece from there fits. */
  private List<double[]> arm(Run r, boolean first, double[] q, Set<Run> may) {
    List<double[]> line = new ArrayList<>(r.pts);
    if (first) {
      Collections.reverse(line); // (from the far end to the via)
    }
    double total = length(line);
    for (double back = 0.0; back < Math.min(total, 5.0) + 0.25; back += 0.25) {
      double s = Math.max(0.0, total - back);
      double[] from = s <= 0.0 ? line.get(0) : s >= total ? line.get(line.size() - 1) : Teardrop.pointAt(line, s);
      if (from == null || dist(from, q) < 1e-6) {
        continue;
      }
      if (back == 0.0 && dist(from, q) > 1e-6) {
        continue; // (not out to where the via was and on from there)
      }
      if (clear(r.net, r.layer, r.cap, List.of(from, q), may) && beforeFits(r, line, s, 0.0, may)) {
        List<double[]> out = s <= 0.0 ? new ArrayList<>(List.of(from)) : new ArrayList<>(Tidy.between(line, 0.0, s));
        out.add(q);
        if (first) {
          Collections.reverse(out);
        }
        return out;
      }
    }
    return null;
  }

  /** {@code v} stands at {@code to} now: {@code arms}, its traces as they go there; {@code more}, the pieces from the pads it lay on. Returns what puts everything back. */
  private Runnable put(Pad v, Pad to, List<Pad> on, List<Arm> arms, List<Run> more, ViaRoom room) {
    Map<Integer, Node> nodes = new HashMap<>(); // layer -> the place of the via there
    java.util.function.IntFunction<Node> place = layer -> nodes.computeIfAbsent(layer, l -> new Node(to.centre()));
    List<Run> was = new ArrayList<>();
    List<Run> is = new ArrayList<>();
    for (Arm a : arms) {
      Run r = a.run();
      Node at = place.apply(r.layer);
      Run q = new Run(nextId++, r.net, r.layer, a.line(), r.cap, null, false);
      q.a = a.first() ? at : r.a;
      q.b = a.first() ? r.b : at;
      was.add(r);
      is.add(q);
    }
    for (Run q : more) {
      Node pad = null;
      for (Run r : runs) {
        for (Node n : List.of(r.a, r.b)) {
          if (r.layer == q.layer && r.net == q.net && dist(n.at, q.pts.get(0)) < NEAR) {
            pad = n;
          }
        }
      }
      if (pad == null) {
        pad = new Node(q.pts.get(0));
        for (Pad p : on) {
          if (p.on(q.layer) && p.shape.distance(Geo.point(pad.at[0], pad.at[1])) < NEAR) {
            pad.on.add(p);
          }
        }
      }
      q.a = pad;
      q.b = place.apply(q.layer);
      is.add(q);
    }
    nodes.values().forEach(n -> n.on.add(to));
    was.forEach(this::drop);
    Set<Node> under = new LinkedHashSet<>(); // (the ends on a pad under the via: no longer on it)
    for (Run r : runs) {
      for (Node n : List.of(r.a, r.b)) {
        if (n.on.contains(v)) {
          under.add(n);
        }
      }
    }
    for (Run q : is) {
      for (Node n : List.of(q.a, q.b)) {
        if (n.on.contains(v)) {
          under.add(n);
        }
      }
    }
    under.forEach(n -> n.on.remove(v));
    is.forEach(this::add);
    swap(v, to);
    room.moved(v, to);
    return () -> {
      is.forEach(this::drop);
      under.forEach(n -> n.on.add(v));
      was.forEach(this::add);
      swap(to, v);
      room.moved(to, v);
    };
  }

  private void swap(Pad v, Pad to) {
    vias.set(vias.indexOf(v), to);
    with.pads.set(with.pads.indexOf(v), to);
    if (!placed.remove(v)) {
      placed.add(to);
    }
  }

  // ---- straight pieces

  /** Run id -> its points before it was straightened or rounded. */
  private final Map<Integer, List<double[]>> was = new HashMap<>();

  private void straighten() {
    for (Run r : runs) {
      was.put(r.id, r.pts);
    }
    int pieces = 0;
    int big = 0;
    double won = 0.0;
    List<Run> order = new ArrayList<>(runs);
    // (where runs changed, in order; and per run how many had when a walk along it last found nothing:
    // with nothing changed near it since, the next walk would find nothing again)
    List<Envelope> changed = new ArrayList<>();
    Map<Integer, Integer> nothing = new HashMap<>();
    double reach = rules.widestAny() + rules.mostViaClearance() + 2.0 * widest + 0.5;
    for (int round = 0; round < 2; round++) { // (one pulled away can make room for the next)
      for (Run r : order) {
        if (r.fixed || !runs.contains(r) || r.pts.size() < 3) {
          continue;
        }
        Integer since = nothing.get(r.id);
        if (since != null) {
          Envelope mine = Geo.line(r.pts).getEnvelopeInternal();
          mine.expandBy(reach);
          boolean near = false;
          for (int k = since; k < changed.size() && !near; k++) {
            near = mine.intersects(changed.get(k));
          }
          if (!near) {
            continue;
          }
        }
        for (int pass = 0; pass < PASSES; pass++) {
          double had = length(r.pts);
          Envelope box = Geo.line(r.pts).getEnvelopeInternal();
          int n = pull(r);
          if (n == 0) {
            nothing.put(r.id, changed.size());
            break;
          }
          if (!runs.contains(r)) { // (a loop that joined nothing: taken out)
            changed.add(box);
            pieces += n;
            won += had;
            big += had > 0.5 ? 1 : 0;
            break;
          }
          box.expandToInclude(Geo.line(r.pts).getEnvelopeInternal());
          changed.add(box);
          double got = had - length(r.pts);
          pieces += n;
          won += got;
          big += got > 0.5 ? 1 : 0;
        }
      }
    }
    said.add(pieces + " straight pieces, " + to.etc.rr.util.Num.fixed(won, 1) + " mm shorter, " + big + " times over 0.5 mm at once");
  }

  /**
   * T119: whether a segment of {@code r} may end at {@code cut}, a place on it, what is left of it running from
   * {@code stays}, its other end. The areas with rules of their own are asked segment by segment (as KiCad asks a track),
   * so a shorter segment may no longer reach into an area its whole reached into, and then keep more than the whole
   * did: on the mainboard a trace past U1 was left 0.5 um inside the rule that way. The rest is measured where it
   * is in other areas than the whole; one whose whole did not keep its rules either (the drawing's own slack) may be cut.
   */
  private boolean restFits(Run r, double[] stays, double[] cut, double[] end, Set<Run> may) {
    if (!rules.local() || dist(stays, cut) < 1e-9 || dist(cut, end) < 1e-9) {
      return true;
    }
    double half = rules.widthIn(r.net, r.layer, rules.maskAt((stays[0] + cut[0]) / 2.0, (stays[1] + cut[1]) / 2.0, r.layer)) / 2.0;
    if (Arrays.equals(rules.locals.ofSegment(stays, cut, half, r.layer), rules.locals.ofSegment(stays, end, half, r.layer))) {
      return true;
    }
    return clear(r.net, r.layer, r.cap, List.of(stays, cut), may) || !clear(r.net, r.layer, r.cap, List.of(stays, end), may);
  }

  /** {@link #restFits} for {@code line} cut {@code at} mm along it, what is before the cut staying, from {@code from} mm on. */
  private boolean beforeFits(Run r, List<double[]> line, double at, double from, Set<Run> may) {
    double s = 0.0;
    for (int i = 0; rules.local() && i + 1 < line.size() && s < at - 1e-9; i++) {
      double d = dist(line.get(i), line.get(i + 1));
      if (at < s + d - 1e-9) {
        return restFits(r, from > s + 1e-9 ? Teardrop.pointAt(line, from) : line.get(i), Teardrop.pointAt(line, at), line.get(i + 1), may);
      }
      s += d;
    }
    return true;
  }

  /** {@link #restFits} for {@code line} cut {@code at} mm along it, what is after the cut staying. */
  private boolean afterFits(Run r, List<double[]> line, double at, Set<Run> may) {
    double s = 0.0;
    for (int i = 0; rules.local() && i + 1 < line.size() && s < at - 1e-9; i++) {
      double d = dist(line.get(i), line.get(i + 1));
      if (at < s + d - 1e-9) {
        return restFits(r, line.get(i + 1), Teardrop.pointAt(line, at), line.get(i), may);
      }
      s += d;
    }
    return true;
  }

  /** One walk along {@code r}: from each place the longest straight piece that fits and saves length. */
  private int pull(Run r) {
    Set<Run> may = mayOf(r);
    List<double[]> line = r.pts;
    double total = length(line);
    TreeSet<Double> stops = new TreeSet<>();
    double s = 0.0;
    stops.add(0.0);
    for (int i = 1; i < line.size(); i++) {
      s += dist(line.get(i), line.get(i - 1));
      stops.add(Math.min(s, total));
    }
    for (int k = 1; k * STEP < total; k++) {
      stops.add(k * STEP);
    }
    double[] at = stops.stream().mapToDouble(x -> x).toArray();
    double[][] pt = new double[at.length][];
    for (int i = 0; i < at.length; i++) {
      double[] q = i == at.length - 1 ? null : Teardrop.pointAt(line, at[i]);
      pt[i] = q != null ? q : line.get(line.size() - 1);
    }
    List<double[]> out = new ArrayList<>(line);
    List<double[]> build = new ArrayList<>();
    build.add(line.get(0));
    int made = 0;
    int i = 0;
    int far = 0;
    boolean pulled = false; // (the piece before ends where this one starts)
    double end = 0.0; // (where the last straight piece ended)
    while (i < at.length - 1) {
      // The farther a piece from here ends, the more it saves. The ends are tried from the farthest
      // (LOOK) down, ever closer together towards here, as far as one still saves; the first that
      // fits is taken on, stop by stop, as far as it still fits short of the one that did not.
      far = Math.max(far, i + 1);
      while (far + 1 < at.length && at[far + 1] - at[i] <= LOOK) {
        far++;
      }
      int to = -1;
      int not = -1;
      boolean from = i == 0 || pulled || beforeFits(r, line, at[i], end, may);
      for (int k = far; from && k > i + 1; k = i + Math.max(2, Math.min(k - i - 1, (int) ((k - i) / NEARER)))) {
        if (at[k] - at[i] - dist(pt[i], pt[k]) <= LEAST) {
          break;
        }
        if (clear(r.net, r.layer, r.cap, List.of(pt[i], pt[k]), may) && afterFits(r, line, at[k], may)) {
          to = k;
          break;
        }
        not = k;
        if (k == i + 2) {
          break;
        }
      }
      while (to > 0 && not - to > 1) {
        int mid = (to + not) / 2;
        if (clear(r.net, r.layer, r.cap, List.of(pt[i], pt[mid]), may) && afterFits(r, line, at[mid], may)) {
          to = mid;
        } else {
          not = mid;
        }
      }
      if (to > 0) {
        made++;
        build.add(pt[to]);
        // T70: on to where it touches what is in its way, past LOOK too, and back to where it leaves
        // it: short of those a small piece stayed at an angle between it and the arc round the obstacle
        for (int step = 1; not < 0 && to + 1 < at.length; step *= 2) {
          int k = Math.min(at.length - 1, to + step);
          if (clear(r.net, r.layer, r.cap, List.of(pt[i], pt[k]), may) && afterFits(r, line, at[k], may)) {
            to = k;
          } else {
            not = k;
          }
        }
        while (not - to > 1) {
          int mid = (to + not) / 2;
          if (clear(r.net, r.layer, r.cap, List.of(pt[i], pt[mid]), may) && afterFits(r, line, at[mid], may)) {
            to = mid;
          } else {
            not = mid;
          }
        }
        if (not > 0) {
          double last = touch(r, line, at[to], at[not], pt[i], may, x -> afterFits(r, line, x, may));
          if (last != at[to]) {
            at[to] = last; // (the walk goes on from there)
            pt[to] = Teardrop.pointAt(line, last);
          }
        }
        build.set(build.size() - 1, pt[to]);
        if (i > 0 && !pulled) {
          double since = end;
          double start = touch(r, line, at[i], at[i - 1], pt[to], may, x -> beforeFits(r, line, x, since, may));
          if (start != at[i]) {
            build.set(build.size() - 2, Teardrop.pointAt(line, start));
          }
        }
        pulled = true;
        end = at[to];
        i = to;
      } else {
        build.add(pt[i + 1]);
        pulled = false;
        i++;
      }
    }
    if (made == 0) {
      return 0;
    }
    out = Relax.simplify(Tidy.distinct(build));
    if (out.size() < 2) {
      // Pulled straight it has no length: a loop that leaves a place and comes back to it (two traces from a pad to one free
      // end, joined there into one run). It joins nothing, so it goes; a run between two places is left as it was.
      if (r.a != r.b) {
        return 0;
      }
      drop(r);
      return made;
    }
    leave(r);
    r.pts = out;
    enter(r);
    return made;
  }

  /**
   * How far along {@code line} from {@code fits} towards {@code not} the end of a straight piece from
   * {@code other} can go, to {@link #FINE}: it fits at {@code fits} and does not at {@code not}; {@code rest}: whether what
   * the cut leaves of the line fits too.
   */
  private double touch(Run r, List<double[]> line, double fits, double not, double[] other, Set<Run> may, java.util.function.DoublePredicate rest) {
    while (Math.abs(not - fits) > FINE) {
      double mid = (fits + not) / 2.0;
      double[] q = Teardrop.pointAt(line, mid);
      if (q != null && clear(r.net, r.layer, r.cap, List.of(q, other), may) && rest.test(mid)) {
        fits = mid;
      } else {
        not = mid;
      }
    }
    return fits;
  }

  // ---- the end

  private void round() {
    int before = corners();
    int back = 0;
    List<Run> all = new ArrayList<>(runs);
    Map<Integer, Run> byId = new LinkedHashMap<>();
    for (int layer = 0; layer < board.layers.size(); layer++) {
      Map<Integer, List<double[]>> lines = new LinkedHashMap<>();
      Map<Integer, Integer> nets = new HashMap<>();
      for (Run r : all) {
        if (r.layer == layer) {
          lines.put(r.id, r.pts);
          nets.put(r.id, r.net);
          byId.put(r.id, r);
        }
      }
      if (lines.isEmpty()) {
        continue;
      }
      Smooth.Result got = Smooth.smooth(with, lines, nets, layer);
      for (var e : got.polylines().entrySet()) {
        Run r = byId.get(e.getKey());
        if (r.fixed || Arrays.deepEquals(r.pts.toArray(), e.getValue().toArray())) {
          continue;
        }
        Set<Run> may = new HashSet<>();
        for (Run q : all) {
          if (q.net == r.net) {
            may.add(q);
          }
        }
        if (clear(r.net, layer, r.cap, e.getValue(), may) || !clear(r.net, layer, r.cap, r.pts, may)) {
          leave(r);
          r.pts = e.getValue();
          enter(r);
        } else {
          back++;
        }
      }
    }
    soften();
    for (Run r : new ArrayList<>(runs)) { // (the curves as they will be written, not some way outside that)
      if (!r.fixed && r.pts.size() >= 4) {
        List<double[]> exact = to.etc.rr.io.Arcs.exact(r.pts, EXACT);
        if (exact != r.pts) {
          leave(r);
          r.pts = exact;
          enter(r);
        }
      }
    }
    List<Envelope> by = null; // (one arc can make the room for the one beside it: once more near what changed)
    for (int pass = 0; pass < PASSES && (by == null || !by.isEmpty()); pass++) {
      by = gather(by);
    }
    finer();
    int sharp = corners();
    said.add((before - sharp) + " corners rounded, " + sharp + " left sharp" + (back == 0 ? "" : ", " + back + " runs as they were"));
  }

  /** The corners of the runs the pass may change: where one turns by more than the rounding leaves alone. */
  private int corners() {
    int n = 0;
    for (Run r : runs) {
      if (r.fixed) {
        continue;
      }
      for (int i = 1; i + 1 < r.pts.size(); i++) {
        double[] a = r.pts.get(i - 1);
        double[] b = r.pts.get(i);
        double[] c = r.pts.get(i + 1);
        double la = dist(a, b);
        double lc = dist(b, c);
        if (la > 1e-9 && lc > 1e-9) {
          double cos = ((b[0] - a[0]) * (c[0] - b[0]) + (b[1] - a[1]) * (c[1] - b[1])) / (la * lc);
          n += Math.acos(Math.max(-1.0, Math.min(1.0, cos))) >= Smooth.MIN_TURN ? 1 : 0;
        }
      }
    }
    return n;
  }

  /**
   * Degrees: a corner that turns more than this and was left as it is (the rounding leaves those under
   * {@link Smooth#MIN_TURN} alone) is tried again by the pass's own measure, unless it is one of a curve's.
   */
  static final double KINK = 1.5;

  /** mm: the least of each run at a corner that an arc there must take to be worth drawing. */
  static final double ARC_LEAST = 0.05;

  /**
   * The corners the rounding left sharp, tried again. It keeps a little beyond every clearance and
   * takes a round pad for the polygon drawn of it, so a corner between two pieces that the pass
   * laid at the limit gets no arc from it; here the arc is measured as those pieces were.
   */
  private int soften() {
    int made = 0;
    for (Run r : new ArrayList<>(runs)) {
      if (r.fixed || r.pts.size() < 3) {
        continue;
      }
      Set<Run> may = null;
      List<double[]> pts = r.pts;
      List<double[]> fresh = new ArrayList<>();
      fresh.add(pts.get(0));
      int mine = 0;
      for (int i = 1; i + 1 < pts.size(); i++) {
        double[] a = pts.get(i - 1);
        double[] b = pts.get(i);
        double[] c = pts.get(i + 1);
        double la = dist(a, b);
        double lc = dist(b, c);
        List<double[]> arc = null;
        if (la > 1e-9 && lc > 1e-9) {
          double turn = turn(pts, i);
          if (Math.toDegrees(Math.abs(turn)) > KINK && !alike(turn, turn(pts, i - 1)) && !alike(turn, turn(pts, i + 1))) {
            if (may == null) {
              may = mayOf(r);
            }
            for (double part : Smooth.TRIES) {
              double d = Smooth.SHARE * Math.min(la, lc) * part;
              if (d < ARC_LEAST) {
                break;
              }
              List<double[]> tried = Smooth.arc(a, b, c, d);
              if (tried != null && tried.size() >= 2 && clear(r.net, r.layer, r.cap, tried, may) && clear(r.net, r.layer, r.cap, inside(tried), may)
                  && restFits(r, fresh.get(fresh.size() - 1), tried.get(0), b, may) && restFits(r, c, tried.get(tried.size() - 1), b, may)) {
                arc = tried;
                break;
              }
            }
          }
        }
        if (arc == null) {
          fresh.add(b);
        } else {
          fresh.addAll(arc);
          mine++;
        }
      }
      if (mine > 0) {
        fresh.add(pts.get(pts.size() - 1));
        leave(r);
        r.pts = fresh;
        enter(r);
        made += mine;
      }
    }
    return made;
  }

  /**
   * The points in which the chords of {@code arc} touch the true arc, as a line: it lies inside the arc,
   * as the arc lies inside the chords. (The session has the true arc, up to a thousandth nearer to what
   * the corner goes round than the chords are.)
   */
  private static List<double[]> inside(List<double[]> arc) {
    List<double[]> out = new ArrayList<>();
    out.add(arc.get(0));
    for (int i = 1; i + 2 < arc.size(); i++) {
      out.add(new double[] {(arc.get(i)[0] + arc.get(i + 1)[0]) / 2.0, (arc.get(i)[1] + arc.get(i + 1)[1]) / 2.0});
    }
    out.add(arc.get(arc.size() - 1));
    return out;
  }

  /** mm: a piece this long that is no chord of a curve is one of the two that a turn is drawn between. */
  static final double LONG = 0.3;

  /**
   * What part of the safety margin beyond every clearance (Rules.margin) the one arc of a turn may take. Between two
   * neighbours the chords of an arc, drawn a little outside it, are in the way where the arc itself is not; two
   * such arcs side by side still keep the clearance.
   */
  static final double SLIP = 0.1;

  /** mm: how far the chords of a curve may stand outside it where one curve is measured against another. */
  static final double EXACT = 5e-5;

  /** mm: what {@link #clear} lets a line come nearer than it asks: by {@link #SLIP} while that arc is tried, else 0. */
  private double slip = 0.0;

  /** Degrees: two pieces that turn by more than this are given no single arc: their lines meet too far off. */
  static final double MOST_TURN = 150.0;

  /**
   * One arc for a turn drawn in several: small arcs and pieces between two longer straight ones, left
   * where the pieces were pulled straight against a curve that was there. The two straight pieces are
   * drawn on to where their lines meet, and the widest arc that fits is put there.
   *
   * @param by only turns near these are looked at; null for all.
   * @return where an arc was put.
   */
  private List<Envelope> gather(List<Envelope> by) {
    List<Envelope> made = new ArrayList<>();
    for (Run r : new ArrayList<>(runs)) {
      if (r.fixed || r.pts.size() < 4) {
        continue;
      }
      Set<Run> may = null;
      List<double[]> pts = new ArrayList<>(r.pts);
      int mine = 0;
      int from = -1; // (the straight piece before: from this point to the next)
      for (int i = 0; i + 1 < pts.size(); i++) {
        if (dist(pts.get(i), pts.get(i + 1)) < LONG || chord(pts, i)) {
          continue;
        }
        if (from >= 0 && i - from >= 2) {
          if (may == null) {
            may = mayOf(r);
          }
          Envelope box = Geo.line(pts.subList(from + 1, i + 1)).getEnvelopeInternal();
          box.expandBy(2.0 * (rules.widestAny() + widest));
          List<double[]> arc = by == null || by.stream().anyMatch(box::intersects) ? oneArc(r, pts.subList(from, i + 2), may) : null;
          if (arc != null) {
            made.add(box);
            pts.subList(from + 1, i + 1).clear();
            pts.addAll(from + 1, arc);
            i = from + arc.size();
            mine++;
          }
        }
        from = i;
      }
      if (mine > 0) {
        leave(r);
        r.pts = pts;
        enter(r);
      }
    }
    return made;
  }

  /** Whether the piece from point {@code i} is a chord of a curve: it turns alike at both ends. */
  private static boolean chord(List<double[]> pts, int i) {
    double a = turn(pts, i);
    return Math.toDegrees(Math.abs(a)) > 0.05 && alike(a, turn(pts, i + 1));
  }

  /** The arc in place of all between the first and the last piece of {@code part}; null where none fits or it is no simpler. */
  private List<double[]> oneArc(Run r, List<double[]> part, Set<Run> may) {
    int n = part.size();
    double[] a = part.get(0);
    double[] b = part.get(1);
    double[] c = part.get(n - 2);
    double[] d = part.get(n - 1);
    int had = to.etc.rr.io.Arcs.count(part);
    if (had <= 3) {
      return null;
    }
    double ux = b[0] - a[0];
    double uy = b[1] - a[1];
    double vx = d[0] - c[0];
    double vy = d[1] - c[1];
    double cross = ux * vy - uy * vx;
    double turn = Math.toDegrees(Math.abs(Math.atan2(cross, ux * vx + uy * vy)));
    if (turn < KINK || turn > MOST_TURN) {
      return null;
    }
    double t = ((c[0] - a[0]) * vy - (c[1] - a[1]) * vx) / cross;
    double[] x = {a[0] + t * ux, a[1] + t * uy};
    double back = ((d[0] - x[0]) * vx + (d[1] - x[1]) * vy) / Math.hypot(vx, vy);
    double before = t * Math.hypot(ux, uy);
    double most = Math.min(Math.min(before, back) * 0.98, 2.0 * Math.max(dist(x, b), dist(x, c)));
    double was = length(part);
    double not = 0.0;
    double fits = 0.0;
    for (double q = most; q >= ARC_LEAST && fits == 0.0; q *= 0.85) {
      if (arcFits(r, a, x, d, q, was, may) != null) {
        fits = q;
      } else {
        not = q;
      }
    }
    if (fits == 0.0) {
      return round(r, part, turn, was, had, may);
    }
    while (not - fits > FINE) {
      double mid = (fits + not) / 2.0;
      if (arcFits(r, a, x, d, mid, was, may) != null) {
        fits = mid;
      } else {
        not = mid;
      }
    }
    List<double[]> arc = arcFits(r, a, x, d, fits, was, may);
    return to.etc.rr.io.Arcs.count(withEnds(a, arc, d)) < had ? arc : null;
  }

  /**
   * The turn of {@code part} taken by one of the arcs it has, from the two far ends straight on to it. Between
   * neighbours on both sides only this one may fit, which no search by steps finds.
   */
  private List<double[]> round(Run r, List<double[]> part, double turn, double was, int had, Set<Run> may) {
    double[] a = part.get(0);
    double[] d = part.get(part.size() - 1);
    double way = Math.signum((part.get(1)[0] - a[0]) * (d[1] - a[1]) - (part.get(1)[1] - a[1]) * (d[0] - a[0]));
    for (double[] o : to.etc.rr.io.Arcs.circles(part)) {
      double[] p = tangent(a, o, way);
      double[] q = tangent(d, o, -way);
      if (p == null || q == null) {
        continue;
      }
      // (where the two tangents meet: the corner this arc rounds)
      double ux = p[0] - a[0];
      double uy = p[1] - a[1];
      double vx = d[0] - q[0];
      double vy = d[1] - q[1];
      double cross = ux * vy - uy * vx;
      double now = Math.toDegrees(Math.atan2(cross, ux * vx + uy * vy)) * way;
      if (now < KINK || Math.abs(now - turn) > KINK) {
        continue;
      }
      double t = ((q[0] - a[0]) * vy - (q[1] - a[1]) * vx) / cross;
      double[] x = {a[0] + t * ux, a[1] + t * uy};
      List<double[]> arc = arcFits(r, a, x, d, dist(p, x), was, may);
      if (arc != null && to.etc.rr.io.Arcs.count(withEnds(a, arc, d)) < had) {
        return arc;
      }
    }
    return null;
  }

  /** Where the line from {@code a} touches the circle {@code o} (centre, radius), which it leaves to its left for {@code way} 1. */
  private static double[] tangent(double[] a, double[] o, double way) {
    double dx = o[0] - a[0];
    double dy = o[1] - a[1];
    double far = Math.hypot(dx, dy);
    if (far <= o[2]) {
      return null;
    }
    double turned = Math.atan2(dy, dx) - way * Math.asin(o[2] / far);
    double on = Math.sqrt(far * far - o[2] * o[2]);
    return new double[] {a[0] + on * Math.cos(turned), a[1] + on * Math.sin(turned)};
  }

  private List<double[]> arcFits(Run r, double[] a, double[] x, double[] d, double q, double was, Set<Run> may) {
    List<double[]> coarse = Smooth.arc(a, x, d, q);
    if (coarse == null) {
      return null;
    }
    List<double[]> arc = fine(coarse, x);
    List<double[]> all = withEnds(a, arc, d);
    if (length(all) > was + LEAST) {
      return null;
    }
    slip = SLIP * rules.margin;
    try {
      return clear(r.net, r.layer, r.cap, arc, may) && clear(r.net, r.layer, r.cap, all, may) ? arc : null; // (the arc alone first: it is short)
    } finally {
      slip = 0.0;
    }
  }

  /** The arc {@code arc} round the corner {@code x} in chords that stand off it by {@link #EXACT} at most. */
  private static List<double[]> fine(List<double[]> arc, double[] x) {
    double[] p = arc.get(0);
    double[] q = arc.get(arc.size() - 1);
    double ux = x[0] - p[0];
    double uy = x[1] - p[1];
    double vx = q[0] - x[0];
    double vy = q[1] - x[1];
    double turn = Math.atan2(ux * vy - uy * vx, ux * vx + uy * vy);
    double radius = Math.hypot(ux, uy) / Math.tan(Math.abs(turn) / 2.0);
    double by = Math.signum(turn) * radius / Math.hypot(ux, uy);
    double cx = p[0] - uy * by;
    double cy = p[1] + ux * by;
    int n = Math.max(2, (int) Math.ceil(Math.abs(turn) / Math.min(Smooth.ARC_STEP, 2.0 * Math.acos(radius / (radius + EXACT)))));
    double grown = radius / Math.cos(Math.abs(turn) / n / 2.0);
    double from = Math.atan2(p[1] - cy, p[0] - cx);
    List<double[]> out = new ArrayList<>(n + 2);
    out.add(p);
    for (int i = 0; i < n; i++) {
      double at = from + turn * (i + 0.5) / n;
      out.add(new double[] {cx + grown * Math.cos(at), cy + grown * Math.sin(at)});
    }
    out.add(q);
    return out;
  }

  private static List<double[]> withEnds(double[] a, List<double[]> arc, double[] d) {
    List<double[]> all = new ArrayList<>(arc.size() + 2);
    all.add(a);
    all.addAll(arc);
    all.add(d);
    return all;
  }

  /** mm: a wide curve whose corners stand off its arc by up to this is cut finer, to be written as an arc. */
  static final double WIDE = 0.02;

  /** The wide curves cut finer where that fits ({@link to.etc.rr.io.Arcs#finer}). */
  private void finer() {
    for (Run r : new ArrayList<>(runs)) {
      if (r.fixed || r.pts.size() < 4) {
        continue;
      }
      List<double[]> fine = to.etc.rr.io.Arcs.finer(r.pts, WIDE);
      if (fine != null && clear(r.net, r.layer, r.cap, fine, mayOf(r))) {
        leave(r);
        r.pts = fine;
        enter(r);
      }
    }
  }

  /** How far {@code pts} turns at point {@code i}, in radians, counter-clockwise positive; 0 at its ends. */
  private static double turn(List<double[]> pts, int i) {
    if (i < 1 || i + 1 >= pts.size()) {
      return 0.0;
    }
    double[] a = pts.get(i - 1);
    double[] b = pts.get(i);
    double[] c = pts.get(i + 1);
    double ux = b[0] - a[0];
    double uy = b[1] - a[1];
    double vx = c[0] - b[0];
    double vy = c[1] - b[1];
    return Math.atan2(ux * vy - uy * vx, ux * vx + uy * vy);
  }

  /** Whether two corners side by side turn as those of one curve drawn in chords do. */
  private static boolean alike(double turn, double beside) {
    return turn * beside > 0.0 && Math.abs(turn) < 1.1 * Smooth.ARC_STEP && Math.abs(turn - beside) < 0.02 * Math.abs(turn);
  }

  /** The runs of its net that a new piece of {@code r} may touch: itself, those it meets at its ends and those on the pads and vias there. */
  private Set<Run> mayOf(Run r) {
    Set<Run> may = new HashSet<>(Set.of(r));
    may.addAll(r.a.runs);
    may.addAll(r.b.runs);
    for (Node n : List.of(r.a, r.b)) {
      for (Pad p : n.on) {
        may.addAll(at(p));
      }
    }
    return may;
  }

  /** The connections open in the plane nets by the estimate of their fill: net -> count ({@code only}: these nets; null: all). */
  private Map<Integer, Integer> planesOpen(Set<Integer> only) {
    Set<Integer> of = only;
    if (of == null) {
      of = new TreeSet<>();
      for (Pour p : given.pours) {
        of.add(p.net());
      }
    }
    Map<Integer, List<double[]>> lines = new LinkedHashMap<>();
    Map<Integer, Integer> nets = new HashMap<>();
    Map<Integer, Integer> layers = new HashMap<>();
    Map<Integer, Double> caps = new HashMap<>();
    for (Run r : runs) {
      lines.put(r.id, r.pts);
      nets.put(r.id, r.net);
      layers.put(r.id, r.layer);
      double cap = r.cap;
      if (r.widths != null) {
        cap = Arrays.stream(r.widths).max().orElse(cap);
      }
      caps.put(r.id, cap);
    }
    Map<Integer, Integer> out = new TreeMap<>();
    for (var c : to.etc.rr.plan.Planes.count(given, with, lines, nets, layers, caps, of)) {
      out.put(c.net(), c.open());
    }
    return out;
  }

  /**
   * A trace laid elsewhere can cut a plane's fill in two. Where a plane net has more open than
   * before ({@code open}), the runs that did it are looked for by halves and put back as they were.
   */
  private void keepPlanes(Map<Integer, Integer> open) {
    Set<Integer> back = new TreeSet<>();
    List<String> still = new ArrayList<>();
    for (var e : planesOpen(null).entrySet()) {
      int net = e.getKey();
      int had = open.getOrDefault(net, 0);
      if (e.getValue() <= had) {
        continue;
      }
      List<Integer> changed = new ArrayList<>();
      for (Run r : runs) {
        if (was.containsKey(r.id) && was.get(r.id) != r.pts && inPour(r, net)) {
          changed.add(r.id);
        }
      }
      if (!mends(net, had, changed, null)) {
        still.add(board.netNames.get(net));
        continue;
      }
      while (changed.size() > 1) {
        List<Integer> one = changed.subList(0, changed.size() / 2);
        List<Integer> two = changed.subList(changed.size() / 2, changed.size());
        if (mends(net, had, one, null)) {
          changed = one;
        } else if (mends(net, had, two, null)) {
          changed = two;
        } else {
          break;
        }
      }
      mends(net, had, changed, back);
    }
    if (!back.isEmpty() || !still.isEmpty()) {
      said.add(back.size() + " runs put back, not to cut a plane" + (still.isEmpty() ? "" : "; cut all the same: " + String.join(", ", still)));
    }
  }

  private boolean inPour(Run r, int net) {
    for (Pour p : given.pours) {
      if (p.net() == net && p.layer() == r.layer
          && (p.outline().isWithinDistance(Geo.line(r.pts), widest + rules.widestAny()) || p.outline().isWithinDistance(Geo.line(was.get(r.id)), widest + rules.widestAny()))) {
        return true;
      }
    }
    return false;
  }

  /**
   * Whether {@code net} has no more than {@code had} open with the runs {@code ids} as they were,
   * and with them those that now stand where they were. Left so with {@code back} (they are added
   * to it), else undone.
   */
  private boolean mends(int net, int had, List<Integer> ids, Set<Integer> back) {
    Map<Integer, Run> byId = new HashMap<>();
    for (Run r : runs) {
      byId.put(r.id, r);
    }
    Map<Run, List<double[]>> now = new LinkedHashMap<>();
    java.util.ArrayDeque<Run> todo = new java.util.ArrayDeque<>();
    for (int i : ids) {
      todo.add(byId.get(i));
    }
    while (!todo.isEmpty()) {
      Run r = todo.poll();
      if (now.containsKey(r)) {
        continue;
      }
      now.put(r, r.pts);
      set(r, was.get(r.id));
      for (Piece p : r.pieces) {
        Envelope e = new Envelope(p.line().getEnvelopeInternal());
        e.expandBy(rules.widestAny() + p.half() + widest);
        for (Object x : index.get(r.layer).query(e)) {
          Piece o = (Piece) x;
          Run q = o.run();
          if (q.net != r.net && !now.containsKey(q) && was.containsKey(q.id) && was.get(q.id) != q.pts
              && e.intersects(o.line().getEnvelopeInternal()) && near(p, o, r.net, Set.of())) {
            todo.add(q);
          }
        }
      }
    }
    boolean good = planesOpen(Set.of(net)).getOrDefault(net, 0) <= had;
    if (back == null) {
      now.forEach(this::set);
    } else {
      now.keySet().forEach(r -> back.add(r.id));
    }
    return good;
  }

  private void set(Run r, List<double[]> pts) {
    leave(r);
    r.pts = pts;
    enter(r);
  }

  private Result result() {
    List<Trace> traces = new ArrayList<>();
    List<int[]> ends = new ArrayList<>();
    for (Run r : runs) {
      traces.add(new Trace(r.net, r.layer, r.widths == null ? rules.split(Map.of(0, r.pts), r.layer).get(0) : r.pts, r.cap, r.widths));
      ends.add(new int[] {end(r.a), end(r.b)});
    }
    return new Result(traces, ends, vias, said, onPads(board.pads, vias, board.layers.size(), stays));
  }

  /** The pad or via a run ends on at its middle; -1: none. */
  private static int end(Node n) {
    for (Pad p : n.on) {
      if (dist(p.centre(), n.at) < 0.01) {
        return p.padId;
      }
    }
    return -1;
  }
}
