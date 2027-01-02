package to.etc.rr.realize;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.LineString;
import to.etc.rr.board.Board;
import to.etc.rr.board.Locals;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pour;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;
import to.etc.rr.geom.Spatial;
import to.etc.rr.io.Ses;
import to.etc.rr.plan.Planes;

/**
 * The rules checked on a whole routing as the session will have it: every trace at the width it is
 * written with, the traces that fill its teardrops, every via. For the passes that change the
 * copper after the routing's own last check ({@code PeepholePass}, {@code SpokeTraces}): what one of
 * them broke is what is broken after it and was not before ({@link #fresh}).
 *
 * <p>Measured against the board's own rules, the routing margin taken off, and apart from the code of
 * those passes: each stretch of one width and one set of areas against the pads, the fixed copper,
 * the board's edge and the other traces; each via against foreign copper and other holes.
 */
public final class LastCheck {
  private LastCheck() {}

  /**
   * mm: what may be short of a rule. KiCad objects from just over 0.5 um on ({@link to.etc.rr.io.Check#TOLERANCE}), and the
   * writing takes up to 0.1 um more, so 0.4 is the most that is safe (T119; at 0.6 a trace 0.57 um short was let through on
   * the mainboard, an error there).
   */
  static final double SLACK = 4e-4;

  /** mm: two faults of the same nets this near each other are one. */
  static final double SAME = 0.5;

  /** Traces a piece holds at most this many segments of: long ones have boxes that reach everything. */
  private static final int CHUNK = 24;

  /**
   * One rule broken: "trace-copper", "trace-edge", "trace-trace", "via-copper", "holes" or
   * "trace-layer" (a trace on a layer a rule closes to its net: no gap); the two
   * nets ({@code b} -1: none) and traces (-1: no trace), the gap there is and the one asked, and where.
   */
  public record Fault(String kind, int layer, int a, int b, int wireA, int wireB, double gap, double need, double[] at) {
    /** Said with the names of {@code board}. */
    public String said(Board board) {
      if (kind.equals("trace-layer")) {
        return String.format(Locale.ROOT, "trace of %s on %s at (%.3f, %.3f), which a rule closes to it", board.netNames.getOrDefault(a, "no net"),
            board.layers.get(layer), at[0], at[1]);
      }
      return String.format(
          Locale.ROOT, "%s of %s%s on %s at (%.3f, %.3f): %.4f mm where %.4f is asked", kind, board.netNames.getOrDefault(a, "no net"),
          b < 0 ? "" : " and " + board.netNames.getOrDefault(b, "net " + b), board.layers.get(layer), at[0], at[1], gap, need);
    }
  }

  /** A stretch of a trace of one width and one set of areas. */
  public record Piece(int wire, int net, LineString line, double half, Locals.Side side) {}

  /** What is broken in {@code r}, a routing of {@code given} (the board as read), layer by layer. */
  public static List<Fault> faults(Board given, Ses.Routed r) {
    Judged j = judged(given, r);
    if (j.faults == null) {
      j.faults = List.copyOf(findFaults(given, r));
    }
    return new ArrayList<>(j.faults);
  }

  private static List<Fault> findFaults(Board given, Ses.Routed r) {
    List<Fault> out = new ArrayList<>();
    Board board = board(given, r);
    Rules rules = board.rules;
    List<Pad> vias = board.pads.subList(given.pads.size(), board.pads.size());
    for (int layer = 0; layer < board.layers.size(); layer++) {
      List<Piece> pieces = new ArrayList<>();
      for (var e : r.polylines().entrySet()) {
        Integer on = r.wireLayer().get(e.getKey());
        if (on != null && on == layer) {
          pieces(rules, r, e.getKey(), layer, e.getValue(), pieces);
        }
      }
      Drc.Fixed fixed = Drc.fixed(board, layer);
      traces(board, layer, pieces, fixed, out);
      vias(board, layer, vias, fixed, out);
    }
    holes(board, vias, out);
    return out;
  }

  /**
   * T72: a routing and what was found of it. The passes that end a run come one after the other, and each judges what it is
   * given and what it made; what it is given is nearly always what the pass before it made and judged (on the mainboard 2 s
   * and more each time). Kept by what the routing holds, copied, so that one changed since is judged anew.
   */
  private static final class Judged {
    final java.lang.ref.WeakReference<Board> given;
    final java.lang.ref.WeakReference<Rules> rules;
    final long[] holds;
    List<Fault> faults;
    Map<Integer, Integer> open;

    Judged(Board given, Rules rules, long[] holds) {
      this.given = new java.lang.ref.WeakReference<>(given);
      this.rules = new java.lang.ref.WeakReference<>(rules);
      this.holds = holds;
    }
  }

  /** The last few judged, the newest first (a thread's own: two runs beside each other do not meet); null but in {@link #oneRun}. */
  private static final ThreadLocal<java.util.ArrayDeque<Judged>> LAST = new ThreadLocal<>();

  private static final int KEPT = 3;

  /**
   * Runs {@code passes}, the last ones of a run: what they judge is kept from one to the next. The board as read and the rules
   * of a routing must stay as they are meanwhile (elsewhere everything is judged anew each time).
   */
  public static <T> T oneRun(java.util.function.Supplier<T> passes) {
    java.util.ArrayDeque<Judged> before = LAST.get();
    LAST.set(new java.util.ArrayDeque<>());
    try {
      return passes.get();
    } finally {
      LAST.set(before);
    }
  }

  private static Judged judged(Board given, Ses.Routed r) {
    java.util.ArrayDeque<Judged> last = LAST.get();
    if (last == null) {
      return new Judged(given, r.board().rules, null);
    }
    long[] holds = holds(r);
    for (Judged j : last) {
      if (j.given.get() == given && j.rules.get() == r.board().rules && java.util.Arrays.equals(j.holds, holds)) {
        return j;
      }
    }
    Judged j = new Judged(given, r.board().rules, holds);
    last.addFirst(j);
    if (last.size() > KEPT) {
      last.removeLast();
    }
    return j;
  }

  /** All of {@code r} that {@link #faults} and {@link #open} read, but for its rules, in its order. */
  static long[] holds(Ses.Routed r) {
    java.util.stream.LongStream.Builder b = java.util.stream.LongStream.builder();
    r.polylines().forEach((w, line) -> points(b.add(w), line));
    for (Map<Integer, Integer> m : List.of(r.wireNet(), r.wireLayer(), r.widthNet())) {
      b.add(m.size());
      m.forEach((w, n) -> b.add(w).add(n == null ? Long.MIN_VALUE : n));
    }
    for (Map<Integer, Double> m : List.of(r.wireCap(), r.wireWidth())) {
      b.add(m.size());
      m.forEach((w, d) -> b.add(w).add(bits(d)));
    }
    b.add(r.teardrops().size());
    r.teardrops().forEach((w, all) -> {
      b.add(w).add(all.size());
      all.forEach(one -> points(b, one));
    });
    for (Pad v : r.vias()) {
      b.add(v.padId).add(v.netId).add(bits(v.clearance)).add(bits(v.radius)).add(bits(v.drill)).add(bits(v.override));
      b.add((v.isVia ? 1 : 0) + (v.stubEnd ? 2 : 0) + (v.island ? 4 : 0) + (v.fanout ? 8 : 0)).add(v.boneOf);
      b.add(v.layers == null ? -1 : v.layers.size());
      if (v.layers != null) {
        v.layers.forEach(b::add);
      }
      for (org.locationtech.jts.geom.Coordinate c : v.shape.getCoordinates()) {
        b.add(bits(c.x)).add(bits(c.y));
      }
    }
    return b.build().toArray();
  }

  private static void points(java.util.stream.LongStream.Builder b, List<double[]> line) {
    b.add(line.size());
    for (double[] p : line) {
      b.add(bits(p[0])).add(bits(p[1]));
    }
  }

  private static long bits(Double d) {
    return d == null ? Long.MIN_VALUE : Double.doubleToRawLongBits(d);
  }

  /** {@code given} with the rules the routing has and its vias as pads, after the board's own. */
  public static Board board(Board given, Ses.Routed r) {
    Board board = given.shallowCopy();
    board.rules = r.board().rules;
    board.pads = new ArrayList<>(given.pads);
    Set<Integer> in = new HashSet<>();
    for (Pad p : given.pads) {
      in.add(p.padId);
    }
    for (Pad v : r.vias()) {
      if (!in.contains(v.padId)) {
        Pad c = v.copy();
        c.clearance = Math.max(c.clearance, board.rules.viaClearance(c)); // (what its hole asks beyond its ring)
        board.pads.add(c);
      }
    }
    return board;
  }

  /**
   * How many connections {@code r} leaves open in each net that has a pour, by the stricter estimate
   * of the fills ({@link Planes#strict}).
   */
  public static Map<Integer, Integer> open(Board given, Ses.Routed r) {
    Judged j = judged(given, r);
    if (j.open == null) {
      j.open = countOpen(given, r);
    }
    return new TreeMap<>(j.open);
  }

  private static Map<Integer, Integer> countOpen(Board given, Ses.Routed r) {
    Board as = given.shallowCopy();
    as.pours = new ArrayList<>(given.pours);
    as.pours.addAll(given.loosePours);
    Set<Integer> poured = new TreeSet<>();
    for (Pour p : as.pours) {
      poured.add(p.net());
    }
    Map<Integer, Integer> out = new TreeMap<>();
    if (poured.isEmpty()) {
      return out;
    }
    Map<Integer, Double> caps = new HashMap<>(r.wireCap());
    caps.putAll(r.wireWidth());
    for (Planes.Count c : Planes.strict(as, board(given, r), r.polylines(), r.wireNet(), r.wireLayer(), caps, poured)) {
      out.put(c.net(), c.open());
    }
    return out;
  }

  /** The nets with more open in {@code now} than in {@code before}. */
  public static Set<Integer> parted(Map<Integer, Integer> before, Map<Integer, Integer> now) {
    Set<Integer> out = new TreeSet<>();
    now.forEach((net, n) -> {
      if (n > before.getOrDefault(net, 0)) {
        out.add(net);
      }
    });
    return out;
  }

  /** Those of {@code now} that were not in {@code before}: none of the same kind and nets near them, or none nearly as bad. */
  public static List<Fault> fresh(List<Fault> before, List<Fault> now) {
    List<Fault> out = new ArrayList<>();
    for (Fault f : now) {
      boolean had = false;
      for (Fault g : before) {
        had |= g.layer() == f.layer() && g.kind().equals(f.kind()) && Set.of(g.a(), g.b() == g.a() ? -2 : g.b()).equals(Set.of(f.a(), f.b() == f.a() ? -2 : f.b()))
            && Math.hypot(g.at()[0] - f.at()[0], g.at()[1] - f.at()[1]) < SAME && f.need() - f.gap() < g.need() - g.gap() + SLACK;
      }
      if (!had) {
        out.add(f);
      }
    }
    return out;
  }

  /** The trace {@code w} of {@code r} on {@code layer} as it is written, its teardrops' fill too, in pieces of one width and one set of areas. */
  public static List<Piece> pieces(Rules rules, Ses.Routed r, int w, int layer) {
    List<Piece> out = new ArrayList<>();
    pieces(rules, r, w, layer, r.polylines().get(w), out);
    return out;
  }

  /** The trace {@code w} as it is written ({@link Ses#writeSes}), its teardrops' fill too, in pieces of one width and one set of areas. */
  private static void pieces(Rules rules, Ses.Routed r, int w, int layer, List<double[]> pts, List<Piece> out) {
    int net = r.wireNet().getOrDefault(w, -1);
    int as = r.widthNet().getOrDefault(w, net);
    double cap = r.wireCap().getOrDefault(w, Double.POSITIVE_INFINITY);
    Double own = r.wireWidth().get(w);
    List<double[]> line = rules.local() ? rules.locals.split(pts, layer) : pts;
    double half = 0.0;
    long[] areas = null;
    int from = 0;
    for (int s = 0; s + 1 < line.size(); s++) {
      double[] a = line.get(s);
      double[] b = line.get(s + 1);
      long mask = rules.local() ? rules.maskAt((a[0] + b[0]) / 2.0, (a[1] + b[1]) / 2.0, layer) : 0L;
      double h = (own != null ? own : rules.cappedIn(as, layer, mask, cap)) / 2.0;
      long[] in = rules.local() ? rules.locals.ofSegment(a, b, h, layer) : new long[] {0L, 0L};
      if (areas != null && (h != half || in[0] != areas[0] || in[1] != areas[1] || s - from >= CHUNK)) {
        add(w, net, line.subList(from, s + 1), half, areas, layer, out);
        from = s;
      }
      half = h;
      areas = in;
    }
    if (areas != null) {
      add(w, net, line.subList(from, line.size()), half, areas, layer, out);
    }
    for (List<double[]> poly : r.teardrops().getOrDefault(w, List.of())) {
      double[] at = poly.get(0);
      double drawn = rules.local() ? rules.drawnIn(as, layer, rules.maskAt(at[0], at[1], layer)) : rules.drawn(as);
      for (Ses.Track t : Ses.teardropTracks(poly, drawn)) {
        long[] in = rules.local() ? rules.locals.ofSegment(t.start(), t.end(), t.width() / 2.0, layer) : new long[] {0L, 0L};
        add(w, net, List.of(t.start(), t.end()), t.width() / 2.0, in, layer, out);
      }
    }
  }

  private static void add(int wire, int net, List<double[]> pts, double half, long[] areas, int layer, List<Piece> out) {
    LineString l = Geo.line(pts);
    if (l.getLength() > 0.0) {
      out.add(new Piece(wire, net, l, half, Rules.side(net, Locals.TRACK, layer, areas)));
    }
  }

  private static void traces(Board board, int layer, List<Piece> pieces, Drc.Fixed fixed, List<Fault> out) {
    if (pieces.isEmpty()) {
      return;
    }
    Rules rules = board.rules;
    Geometry rim = board.outline.getBoundary();
    double edge = rules.edgeClearanceOrDefault() - rules.margin;
    double widest = 0.0;
    List<LineString> lines = new ArrayList<>();
    for (Piece p : pieces) {
      widest = Math.max(widest, p.half());
      lines.add(p.line());
    }
    Spatial.Tree tree = new Spatial.Tree(lines);
    for (int i = 0; i < pieces.size(); i++) {
      Piece p = pieces.get(i);
      if (rules.closed(p.net(), layer) && (i == 0 || pieces.get(i - 1).wire() != p.wire())) {
        out.add(new Fault("trace-layer", layer, p.net(), -1, p.wire(), -1, 0.0, 0.0,
            new double[] {p.line().getCoordinateN(0).x, p.line().getCoordinateN(0).y}));
      }
      if (!fixed.copper().isEmpty()) {
        for (int c : fixed.tree().dwithin(p.line(), fixed.far() + p.half())) {
          Drc.Copper o = fixed.copper().get(c);
          if (o.net() >= 0 && o.net() == p.net()) {
            continue;
          }
          double need = area(o) ? 0.0 : Drc.need(rules, p.side(), o.side(), o.own()) - rules.margin;
          double gap = to(p.line(), o) - p.half();
          if (gap < need - SLACK) {
            out.add(new Fault("trace-copper", layer, p.net(), o.net(), p.wire(), -1, gap, need, Drc.closest(p.line(), o.shape())));
          }
        }
      }
      double gap = p.line().distance(rim) - p.half();
      if (gap < edge - SLACK || !board.outline.covers(p.line())) {
        out.add(new Fault("trace-edge", layer, p.net(), -1, p.wire(), -1, gap, edge, Drc.closest(p.line(), rim)));
      }
      for (int j : tree.dwithin(p.line(), rules.widestAny() + p.half() + widest, i + 1)) {
        Piece q = pieces.get(j);
        if (q.net() == p.net()) {
          continue;
        }
        double need = rules.pair(p.side(), q.side()) - rules.margin;
        double apart = p.line().distance(q.line()) - p.half() - q.half();
        if (apart < need - SLACK) {
          out.add(new Fault("trace-trace", layer, p.net(), q.net(), p.wire(), q.wire(), apart, need, Drc.closest(p.line(), q.line())));
        }
      }
    }
  }

  /** An area that keeps copper out: nothing may lie in it, beside it anything may (the router itself keeps further off). */
  private static boolean area(Drc.Copper o) {
    return o.obstacle() != null && o.net() < 0 && !o.obstacle().copper && o.own() <= 0.0;
  }

  /** The distance of {@code g} from a pad, a via or other fixed copper. */
  public static double to(Geometry g, Drc.Copper o) {
    if (o.pad() != null && o.pad().radius != null) { // (round, as the CAD tool measures it)
      return Math.max(0.0, g.distance(Geo.point(o.pad().centre()[0], o.pad().centre()[1])) - o.pad().radius);
    }
    return g.distance(o.shape());
  }

  private static void vias(Board board, int layer, List<Pad> vias, Drc.Fixed fixed, List<Fault> out) {
    Rules rules = board.rules;
    for (Pad v : vias) {
      if (!v.on(layer)) {
        continue;
      }
      double[] c = v.centre();
      Geometry at = Geo.point(c[0], c[1]);
      Locals.Side side = Rules.side(v.netId, Locals.VIA, layer, rules.maskOf(v.shape, layer));
      for (int k : fixed.tree().dwithin(at, v.radius + fixed.far())) {
        Drc.Copper o = fixed.copper().get(k);
        if ((o.net() >= 0 && o.net() == v.netId) || o.pad() == v || (o.pad() != null && o.pad().isVia && o.pad().padId < v.padId)) {
          continue; // (two vias once)
        }
        if (o.obstacle() != null && o.obstacle().tracesOnly) {
          continue;
        }
double need = area(o) ? 0.0 : Drc.need(rules, side, o.side(), Math.max(o.own(), v.clearance)) - rules.margin;
        double gap = to(at, o) - v.radius;
        if (gap < need - SLACK) {
          out.add(new Fault("via-copper", layer, v.netId, o.net(), -1, -1, gap, need, c));
        }
      }
    }
  }

  /** The holes of the vias against each other's, whatever their nets. */
  private static void holes(Board board, List<Pad> vias, List<Fault> out) {
    List<Geometry> at = new ArrayList<>();
    double most = 0.0;
    for (Pad v : vias) {
      at.add(Geo.point(v.centre()[0], v.centre()[1]));
      most = Math.max(most, board.rules.viaDrill(v));
    }
    if (at.isEmpty()) {
      return;
    }
    Spatial.Tree tree = new Spatial.Tree(at);
    for (int i = 0; i < vias.size(); i++) {
      for (int j : tree.dwithin(at.get(i), board.rules.holeToHole + most, i + 1)) {
        double gap = at.get(i).distance(at.get(j)) - (board.rules.viaDrill(vias.get(i)) + board.rules.viaDrill(vias.get(j))) / 2.0;
        if (gap < board.rules.holeToHole - SLACK) {
          out.add(new Fault("holes", 0, vias.get(i).netId, vias.get(j).netId, -1, -1, gap, board.rules.holeToHole, vias.get(i).centre()));
        }
      }
    }
  }
}
