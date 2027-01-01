package to.etc.rr.plan;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.Point;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;
import to.etc.rr.geom.Spatial;
import to.etc.rr.topo.PlanarMap;
import to.etc.rr.topo.Search;
import to.etc.rr.topo.Sites;
import to.etc.rr.topo.Site;
import to.etc.rr.topo.TopoState;
import to.etc.rr.util.Num;

/**
 * Why what should be joined is not: for every connection left open and every pad of a plane net
 * left without its plane, what stands in its way, and whether that is something the router put down
 * itself (a wire, a via, a stub: it can give way) or the board's own (it cannot).
 *
 * <p>A connection is asked for its cheapest way in three steps, each allowing more: with room on
 * every gate ({@link Cause#FITS}; {@link Cause#VIA} if the via it needs does not fit; {@link
 * Cause#RULE} if its trace was taken off for a rule it broke), through gates with no room left ({@link Cause#CHANNEL}), across
 * other wires ({@link Cause#CROSSING}); if there is none even then it is walled in ({@link
 * Cause#WALLED}). The gates without room on that way are its tight places ({@link Tight}), each
 * with what stands at its two ends and the wires on it. A plane pad is diagnosed where its via is
 * looked for ({@link Fanout}).
 *
 * <p>Nothing here changes the routing: it reads the states as they are when the routing is done.
 * Only a connection that has room is put in to see whether it goes, and taken out again exactly
 * ({@code Context.record}, {@code undo}).
 */
public final class Diagnosis {
  private Diagnosis() {}

  /** Why something is open. */
  public enum Cause {
    /** A way with room on every gate exists now and goes in: room came after it was last tried. */
    FITS,
    /**
     * A way with room on every gate exists, but the via it needs does not fit where the way allows
     * one ({@link Open#note} says how); the blockers are what the via does not fit beside.
     */
    VIA,
    /**
     * It has room by the count of the gates, but its trace broke a rule there that no repair
     * mended, and it was taken off: {@link Open#note} is the rule, the blockers the traces it
     * broke it with.
     */
    RULE,
    /** A way exists only through gates that have no room for it. */
    CHANNEL,
    /** A way exists only across other wires. */
    CROSSING,
    /** No way at all on the board as it stands. */
    WALLED,
    /** A plane pad: no copper of its plane within reach. */
    NO_PLANE,
    /** A plane pad: its plane is within reach, but there is no place for a via or a stub. */
    NO_PLACE,
    /** The diagnosis itself failed ({@link Open#note}). */
    UNKNOWN
  }

  /** What kind of thing stands in the way. */
  public enum Kind {
    /** A routed connection. */
    WIRE,
    /** The via of a routed connection. */
    VIA,
    /** A via or stub the router put down to join a pad to its plane. */
    PLANE_VIA,
    /** The via or stub of a dog-bone of a routed net. */
    DOGBONE,
    /** The stub of a way out of an area array laid before the routing ({@code Breakout}). */
    WAY_OUT,
    /** A pad of the board. */
    PAD,
    /** Fixed copper or a keepout of the board. */
    COPPER,
    /** The board's edge. */
    EDGE;

    /** Whether the router put it there itself, so that it could give way. */
    public boolean own() {
      return this == WIRE || this == VIA || this == PLANE_VIA || this == DOGBONE || this == WAY_OUT;
    }
  }

  /**
   * Something in the way. {@code id}: the connection of a wire, the pad id of a via or pad, else of
   * no meaning. {@code name}: a pad's name; for a plane via, dog-bone or way out the name of the
   * pad it serves; else empty.
   */
  public record Blocker(Kind kind, int id, int net, String name) {
    /** In words, with the nets' names. */
    public String said(Map<Integer, String> names) {
      String n = names.getOrDefault(net, net < 0 ? "no net" : String.valueOf(net));
      return switch (kind) {
        case WIRE -> "a trace of " + n;
        case VIA -> "a via of " + n;
        case PLANE_VIA -> name.isEmpty() ? "a plane via of " + n : "the plane via of " + name;
        case DOGBONE -> "the dog-bone of " + name;
        case WAY_OUT -> "the way out of " + name;
        case PAD -> "pad " + name;
        case COPPER -> net >= 0 ? "fixed copper of " + n : "a keepout";
        case EDGE -> "the board's edge";
      };
    }
  }

  /**
   * A gate with no room for the connection: where, how many base wires of room it has left and how
   * many the connection takes, how many the rule repair took off it for a rule broken there (0:
   * none), what stands at its two ends (null: open space), and the connections that lie on it.
   */
  public record Tight(
      int layer,
      double x,
      double y,
      double room,
      double need,
      double lost,
      Blocker a,
      Blocker b,
      List<Integer> wires) {
    /** Too narrow for the connection with nothing on it, as the map has it. */
    public boolean narrow() {
      return wires.isEmpty() && lost <= 1e-9;
    }
  }

  /**
   * One thing left open. A connection: its wire id and two pads. A plane pad: wire -1, {@code src}
   * the pad, {@code dst} -1. {@code blockers}: all that stands in its way, the most telling first.
   * {@code far}: for a plane pad, mm to the nearest copper of its plane (NaN: not measured). {@code
   * free}: for a plane pad, the places for its via that only things of the router's own stand in
   * the way of (those come first among the blockers): it would have a place if they gave way.
   * {@code layer}, {@code x}, {@code y}: for a connection whose trace broke a rule ({@link
   * Cause#RULE}), where it broke it ({@code layer} the board's, as a {@link Tight}'s; -1: not
   * known, or another cause). {@code way}: the cheapest way there is for a connection, from pad to
   * pad through the middle of each gate, each point the board's layer, x and y; a via is two points
   * at one place (empty: there is none, or it was not asked for).
   */
  public record Open(
      int wire,
      int net,
      int src,
      int dst,
      Cause cause,
      List<Tight> tight,
      List<Blocker> blockers,
      double far,
      int free,
      String note,
      int layer,
      double x,
      double y,
      List<double[]> way) {
    public Open(
        int wire, int net, int src, int dst, Cause cause, List<Tight> tight, List<Blocker> blockers, double far, int free, String note) {
      this(wire, net, src, dst, cause, tight, blockers, far, free, note, -1, Double.NaN, Double.NaN, List.of());
    }

    Open along(List<double[]> way) {
      return new Open(wire, net, src, dst, cause, tight, blockers, far, free, note, layer, x, y, way);
    }

    public boolean planePad() {
      return wire < 0;
    }
  }

  /**
   * Open things that have the same part in their way: {@code at} is the part whose pads (or whose
   * plane vias and dog-bones) most of their tight places lie between, or where there are none the
   * part the first pad is of; the pads of a plane net with no copper of the plane within reach
   * go together by that net ({@code net} then, else -1). {@code blockers}: what stands in the way of any of them, each with
   * the number of open things it is in the way of, the most first.
   */
  public record Issue(String at, int net, List<Open> open, Map<Blocker, Integer> blockers) {}

  /** The most tight places kept per open thing (the nearest to its pads). */
  static final int MOST = 12;

  /** Why each open connection of {@code ctx} is open, in order of wire id. */
  public static List<Open> connections(Context ctx) {
    Who who = new Who(ctx);
    List<Open> out = new ArrayList<>();
    for (int w : new TreeSet<>(ctx.unrouted)) {
      Connection c = ctx.conns.get(w);
      if (c == null || c.parent != null) {
        continue;
      }
      try {
        out.add(of(ctx, c, who));
      } catch (RuntimeException e) { // (a diagnosis that fails must not cost the routing)
        out.add(new Open(w, c.netId, c.src, c.dst, Cause.UNKNOWN, List.of(), List.of(), Double.NaN, 0, e.toString()));
      }
    }
    return out;
  }

  private static Open of(Context ctx, Connection c, Who who) {
    to.etc.rr.realize.Drc.Violation v = ctx.broke.get(c.wireId);
    if (v != null) {
      List<Blocker> with = new ArrayList<>();
      for (int x : v.wires) {
        Blocker b = wire(ctx, x);
        if (b.id() != c.wireId && !with.contains(b)) {
          with.add(b);
        }
      }
      if (v.kind.equals("outline")) {
        with.add(new Blocker(Kind.EDGE, 0, -1, ""));
      } else if (with.isEmpty() && v.pad != null) {
        // (T117: the pad the check measured against. The nearest pad to the place is the trace's own where it
        // leaves one: "with pad U3-3" for a trace of U3-3 that came too near U3-2.)
        with.add(who.named(v.pad));
      } else if (with.isEmpty() && v.obstacle != null) {
        // (copper that is no pad, a hole or an area: not the pad nearest the place, which may be the trace's own)
        with.add(new Blocker(Kind.COPPER, 0, v.obstacle.wired ? v.obstacle.netId : -1, ""));
      } else if (with.isEmpty() && v.at != null && v.layer >= 0 && v.layer < ctx.layers.size()) {
        Blocker b = who.near(ctx.layers.get(v.layer), v.at[0], v.at[1]); // (the copper it came too near)
        if (b != null) {
          with.add(b);
        }
      }
      String rule = v.kind + " (" + Num.g(Math.round(v.distance * 1e4) / 1e4) + " mm where " + Num.g(v.required) + " is asked)";
      boolean placed = v.at != null && v.layer >= 0 && v.layer < ctx.layers.size();
      return new Open(
          c.wireId, c.netId, c.src, c.dst, Cause.RULE, List.of(), with, Double.NaN, 0, rule,
          placed ? ctx.layers.get(v.layer).index : -1, placed ? v.at[0] : Double.NaN, placed ? v.at[1] : Double.NaN, List.of());
    }
    Plan hard = Paths.find(ctx, c, Paths.how().hardCap(true));
    if (hard != null) {
      return fits(ctx, c, hard, who).along(points(ctx, c, hard));
    }
    Cause cause = Cause.CHANNEL;
    Plan way = Paths.find(ctx, c);
    if (way == null) {
      cause = Cause.CROSSING;
      way = Paths.find(ctx, c, Paths.how().mode("relaxed"));
    }
    List<Tight> tight;
    Set<Blocker> blockers = new LinkedHashSet<>();
    Shut shut = null;
    if (way == null) {
      cause = Cause.WALLED;
      shut = shut(ctx, c, who);
      tight = shut == null ? List.of() : shut.tight();
    } else {
      tight = new ArrayList<>();
      for (Search.Route r : way.routes) {
        Layer l = ctx.layers.get(r.layer);
        for (int e : r.gates()) {
          if (!l.state.fits(e, c.weight, c.netId)) {
            tight.add(tight(ctx, l, e, c, who));
          }
        }
      }
      for (int x : way.blocking()) {
        blockers.add(wire(ctx, x));
      }
    }
    tight = nearest(ctx, c, tight);
    // what could give way first: the router's own at the ends of the tight places, then the wires
    // on them
    for (Tight t : tight) {
      for (Blocker b : new Blocker[] {t.a(), t.b()}) {
        if (b != null && b.kind().own()) {
          blockers.add(b);
        }
      }
    }
    for (Tight t : tight) {
      for (int x : t.wires()) {
        blockers.add(wire(ctx, x));
      }
    }
    for (Tight t : tight) {
      for (Blocker b : new Blocker[] {t.a(), t.b()}) {
        if (b != null && !b.kind().own()) {
          blockers.add(b);
        }
      }
    }
    if (shut != null) { // (what closes the part the end can reach, the router's own first)
      for (boolean own : new boolean[] {true, false}) {
        for (Blocker b : shut.round()) {
          if (b.kind().own() == own) {
            blockers.add(b);
          }
        }
      }
    }
    return new Open(
        c.wireId, c.netId, c.src, c.dst, cause, tight, List.copyOf(blockers), Double.NaN, 0, shut == null ? "" : shut.said())
        .along(way == null ? List.of() : points(ctx, c, way));
  }

  /** A plan's way as points ({@link Open#way}), from the connection's first pad to its second. */
  private static List<double[]> points(Context ctx, Connection c, Plan plan) {
    List<double[]> out = new ArrayList<>();
    for (int i = 0; i < plan.routes.size(); i++) {
      Search.Route r = plan.routes.get(i);
      Layer l = ctx.layers.get(r.layer);
      double[] before = i == 0 || i > plan.joints.size() ? null : joint(ctx, plan.joints.get(i - 1));
      if (before != null) {
        out.add(new double[] {l.index, before[0], before[1]});
      }
      for (int e : r.gates()) {
        out.add(new double[] {l.index, l.pmap.edgeMid[2 * e], l.pmap.edgeMid[2 * e + 1]});
      }
      double[] after = i >= plan.joints.size() ? null : joint(ctx, plan.joints.get(i));
      if (after != null) {
        out.add(new double[] {l.index, after[0], after[1]});
      }
    }
    if (out.isEmpty()) {
      return out;
    }
    double[] a = ctx.padCentre(c.src);
    double[] b = ctx.padCentre(c.dst);
    double[] p = out.get(0);
    double[] q = out.get(out.size() - 1);
    if (Geo.hypot(p[1] - b[0], p[2] - b[1]) + Geo.hypot(q[1] - a[0], q[2] - a[1])
        < Geo.hypot(p[1] - a[0], p[2] - a[1]) + Geo.hypot(q[1] - b[0], q[2] - b[1])) { // (found from the other end)
      java.util.Collections.reverse(out);
    }
    out.add(0, new double[] {out.get(0)[0], a[0], a[1]});
    out.add(new double[] {out.get(out.size() - 1)[0], b[0], b[1]});
    return out;
  }

  private static double[] joint(Context ctx, Plan.Joint j) {
    return j.isVia() ? j.point() : ctx.padCentre(j.pad());
  }

  /**
   * A connection with a way that has room on every gate: it is put in as the router would put it
   * ({@code Ripup.fill}) and taken out again exactly; if it does not go in, why the commits were
   * refused, and what stands where the via did not fit.
   */
  private static Open fits(Context ctx, Connection c, Plan hard, Who who) {
    List<Context.Refusal> said = new ArrayList<>();
    boolean in;
    ctx.refusals = said;
    ctx.record();
    try {
      in = Paths.place(ctx, c, hard, Paths.how().hardCap(true));
    } finally {
      ctx.undo();
      ctx.refusals = null;
    }
    if (in || said.isEmpty()) {
      return new Open(c.wireId, c.netId, c.src, c.dst, Cause.FITS, List.of(), List.of(), Double.NaN, 0, "");
    }
    Set<Blocker> own = new LinkedHashSet<>();
    Set<Blocker> wires = new LinkedHashSet<>();
    Set<Blocker> fixed = new LinkedHashSet<>();
    Set<String> how = new LinkedHashSet<>();
    for (Context.Refusal r : said) {
      how.add(r.why());
      List<Blocker> beside = new ArrayList<>();
      if (r.vertex() >= 0) {
        beside.add(who.at(ctx.layers.get(r.layer()), r.vertex()));
      } else if (r.at() != null) { // (what the place lies between, on every layer)
        for (Layer l : ctx.layers) {
          int t = Paths.locate(l.pmap, r.at()[0], r.at()[1]);
          for (int j = 0; t >= 0 && j < 3; j++) {
            beside.add(who.at(l, l.pmap.triV[3 * t + j]));
          }
        }
      }
      for (Blocker b : beside) {
        if (b != null) {
          (b.kind().own() ? own : fixed).add(b);
        }
      }
      for (int x : r.wires()) {
        Blocker b = wire(ctx, x);
        if (b.id() != c.wireId && ctx.conns.containsKey(b.id())) {
          wires.add(b);
        }
      }
    }
    List<Blocker> blockers = new ArrayList<>(own);
    blockers.addAll(wires);
    blockers.addAll(fixed);
    return new Open(
        c.wireId, c.netId, c.src, c.dst, Cause.VIA, List.of(), blockers, Double.NaN, 0, String.join("; ", how));
  }

  private static Blocker wire(Context ctx, int w) {
    Connection c = ctx.conns.get(w);
    int whole = c == null ? w : c.whole();
    Connection top = ctx.conns.get(whole);
    return new Blocker(Kind.WIRE, whole, top == null ? -1 : top.netId, "");
  }

  private static Tight tight(Context ctx, Layer l, int e, Connection c, Who who) {
    PlanarMap m = l.pmap;
    TopoState s = l.state;
    Set<Integer> wires = new TreeSet<>();
    for (int o : s.gateOrder.get(e).toArray()) {
      Connection oc = ctx.conns.get(o);
      wires.add(oc == null ? o : oc.whole());
    }
    return new Tight(
        l.index,
        m.edgeMid[2 * e],
        m.edgeMid[2 * e + 1],
        s.cap[e] - s.load[e],
        s.on(e, c.weight, c.netId),
        // (against its room by its width with the vias that stand at its ends: what a via keeps
        // clear is no narrowing)
        m.edgeKind[e] == PlanarMap.WALL_EDGE ? 0.0 : Math.max(0.0, Sites.capacityOf(m, e) - s.cap[e]),
        who.at(l, m.edgeV[2 * e]),
        who.at(l, m.edgeV[2 * e + 1]),
        List.copyOf(wires));
  }

  /** The {@link #MOST} of them nearest to either pad of the connection, in that order. */
  private static List<Tight> nearest(Context ctx, Connection c, List<Tight> tight) {
    if (tight.size() <= MOST) {
      return List.copyOf(tight);
    }
    double[] a = ctx.padCentre(c.src);
    double[] b = ctx.padCentre(c.dst);
    List<Tight> sorted = new ArrayList<>(tight);
    sorted.sort( // (stable: of two as near, the earlier on the way)
        Comparator.comparingDouble(
            t -> Math.min(Geo.hypot(t.x() - a[0], t.y() - a[1]), Geo.hypot(t.x() - b[0], t.y() - b[1]))));
    return List.copyOf(sorted.subList(0, MOST));
  }

  /**
   * The end of a connection that is shut in: its pad's name and what it can reach, in words; the
   * gates round that too narrow for its trace with nothing on them; and what stands round it, the
   * nearest to the pad first.
   */
  private record Shut(String said, List<Tight> tight, List<Blocker> round) {}

  /**
   * What walls a connection in that has no way even across other wires. Either of its ends reaches
   * some part of each layer it stands on; the one that reaches the least is the one shut in (the
   * other may reach most of the board, whose narrow gaps anywhere say nothing: Glasgow, 2026-12-17).
   * Where copper closes round it there is no gate at all, only the outlines: they are told as what
   * stands round it. Null if neither end is on a layer traces run on.
   */
  private static Shut shut(Context ctx, Connection c, Who who) {
    Shut least = null;
    double leastArea = Double.POSITIVE_INFINITY;
    for (int[] ends : new int[][] {{c.src, c.dst}, {c.dst, c.src}}) {
      double[] goal = ctx.padCentre(ends[1]);
      double[] from = ctx.padCentre(ends[0]);
      double area = 0.0;
      List<String> on = new ArrayList<>();
      List<Tight> tight = new ArrayList<>();
      Map<Blocker, Double> round = new LinkedHashMap<>(); // (-> how far from the pad)
      for (Layer l : ctx.layers) {
        PlanarMap m = l.pmap;
        if (!ctx.board.traces(l.index, c.netId) || !m.padEdges.containsKey(ends[0])) {
          continue;
        }
        on.add(l.name);
        Search.Found f =
            Search.search(
                m,
                l.state,
                ends[0],
                ends[1],
                Search.options()
                    .params(ctx.params)
                    .weight(c.weight)
                    .net(c.netId)
                    .reach(true)
                    .target(goal)
                    .through(true)
                    .mode("relaxed"));
        if (f.reach() == null) {
          continue;
        }
        Search.Reach got = f.reach();
        Set<Integer> seen = new TreeSet<>();
        for (int t : got.tris) {
          if (t >= m.numTriangles) {
            break;
          }
          int a = m.triV[3 * t];
          int b = m.triV[3 * t + 1];
          int d = m.triV[3 * t + 2];
          area += Math.abs((m.vx[b] - m.vx[a]) * (m.vy[d] - m.vy[a]) - (m.vx[d] - m.vx[a]) * (m.vy[b] - m.vy[a])) / 2.0;
          for (int j = 0; j < 3; j++) {
            int e = m.triE[3 * t + j];
            int n = m.triN[3 * t + j];
            if (e < 0 || (n >= 0 && got.best(n) != Double.POSITIVE_INFINITY)) {
              continue;
            }
            if (n >= 0
                && m.edgeKind[e] == PlanarMap.GATE
                && l.state.cap[e] + 1e-9 < l.state.on(e, c.weight, c.netId)
                && seen.add(e)) {
              tight.add(tight(ctx, l, e, c, who));
            }
            double far = Geo.hypot(m.edgeMid[2 * e] - from[0], m.edgeMid[2 * e + 1] - from[1]);
            for (int k = 0; k < 2; k++) {
              Blocker w = who.at(l, m.edgeV[2 * e + k], c.netId);
              if (w != null && w.net() != c.netId) {
                round.merge(w, far, Math::min);
              }
            }
          }
        }
      }
      if (on.isEmpty() || area >= leastArea) {
        continue;
      }
      leastArea = area;
      List<Map.Entry<Blocker, Double>> near = new ArrayList<>(round.entrySet());
      near.sort(Map.Entry.comparingByValue()); // (stable)
      List<Blocker> first = new ArrayList<>();
      for (var e : near.subList(0, Math.min(MOST, near.size()))) {
        first.add(e.getKey());
      }
      least = new Shut(
          who.name(ends[0]) + " reaches " + to.etc.rr.util.Num.fixed(area, 2) + " mm2 on " + String.join(" and ", on),
          tight,
          first);
    }
    return least;
  }

  /**
   * Each gate of a wire's way, a line each: its layer, kind and length, its capacity and load, the
   * room its width gives, what the wire puts on it, how many wires cross it, and what bounds it at
   * either end with where (the redraw's {@code -Dwe.t9.redraw.net}).
   */
  public static List<String> gatesOf(Context ctx, int wire) {
    Who who = new Who(ctx);
    List<String> out = new ArrayList<>();
    Connection c = ctx.conns.get(wire);
    for (Layer l : ctx.layers) {
      List<to.etc.rr.topo.Step> path = l.state.wirePath.get(wire);
      if (path == null) {
        continue;
      }
      for (to.etc.rr.topo.Step st : path) {
        int e = st.edge();
        PlanarMap m = l.pmap;
        out.add(l.name + " edge " + e + " kind " + m.edgeKind[e] + " len " + to.etc.rr.util.Num.fixed(m.edgeLen[e], 4)
            + " cap " + to.etc.rr.util.Num.fixed(l.state.cap[e], 3) + " load " + to.etc.rr.util.Num.fixed(l.state.load[e], 3)
            + " capacityOf " + to.etc.rr.util.Num.fixed(Sites.capacityOf(m, e), 3)
            + " on " + (c == null ? "?" : to.etc.rr.util.Num.fixed(l.state.on(e, c.weight, c.netId), 3))
            + " wires " + l.state.gateOrder.get(e).size()
            + " | " + who.at(l, m.edgeV[2 * e]) + " at " + to.etc.rr.util.Num.fixed(m.vx[m.edgeV[2 * e]], 3) + " " + to.etc.rr.util.Num.fixed(m.vy[m.edgeV[2 * e]], 3)
            + " | " + who.at(l, m.edgeV[2 * e + 1]) + " at " + to.etc.rr.util.Num.fixed(m.vx[m.edgeV[2 * e + 1]], 3) + " " + to.etc.rr.util.Num.fixed(m.vy[m.edgeV[2 * e + 1]], 3));
      }
    }
    return out;
  }

  /** What stands at a vertex of a layer's map. */
  static final class Who {
    private final Context ctx;
    private final List<Spatial.Tree> trees = new ArrayList<>();
    private final List<List<Pad>> pads = new ArrayList<>();
    private final Map<Integer, Pad> byId = new LinkedHashMap<>();
    private final double near;
    private final Geometry edge;

    /** By layer, the board's obstacles there in their order, by where they lie: with a routing kept as copper there are many. */
    private final List<List<to.etc.rr.board.Obstacle>> copper = new ArrayList<>();

    private final List<Spatial.Tree> copperTrees = new ArrayList<>();

    Who(Context ctx) {
      this.ctx = ctx;
      edge = ctx.board.outline.getBoundary();
      Rules rules = ctx.board.rules;
      // (a vertex stands on its obstacle's outline drawn out by what a trace keeps from it)
      near = rules.widestAny() + rules.baseWidth() + 0.05;
      for (Pad p : ctx.board.pads) {
        byId.put(p.padId, p);
      }
      for (Layer l : ctx.layers) {
        List<Pad> on = new ArrayList<>();
        List<Geometry> shapes = new ArrayList<>();
        for (Pad p : ctx.board.pads) {
          if (p.on(l.index)) {
            on.add(p);
            shapes.add(p.shape);
          }
        }
        pads.add(on);
        trees.add(shapes.isEmpty() ? null : new Spatial.Tree(shapes));
        List<to.etc.rr.board.Obstacle> fixed = new ArrayList<>();
        List<Geometry> theirs = new ArrayList<>();
        for (to.etc.rr.board.Obstacle o : ctx.board.obstacles) {
          if (o.on(l.index)) {
            fixed.add(o);
            theirs.add(o.shape);
          }
        }
        copper.add(fixed);
        copperTrees.add(theirs.isEmpty() ? null : new Spatial.Tree(theirs));
      }
    }

    /** What the obstacle of vertex {@code v} of layer {@code l} is (null: none, open space). */
    Blocker at(Layer l, int v) {
      return at(l, v, -1);
    }

    /** {@link #at(Layer, int)}, for a connection of {@code net}: the pads of its own net are not in its way. */
    Blocker at(Layer l, int v, int net) {
      PlanarMap m = l.pmap;
      Site s = m.siteOfVertex.get(v);
      if (s != null) {
        return s.net < 0 ? null : new Blocker(Kind.VIA, s.pad, s.net, "");
      }
      int obs = m.vObs[v];
      if (obs < 0) {
        return null;
      }
      Point at = Geo.point(m.vx[v], m.vy[v]);
      if (obs == 0) {
        // (the rim of the free space: the board's edge, or what touches it; the rim of a pocket is whatever closes
        // it off, pads and the pairs laid first above all)
        return edge.distance(at) <= near ? new Blocker(Kind.EDGE, 0, -1, "") : rim(l, at, net);
      }
      Blocker pad = pad(l, at, near);
      return pad == null ? new Blocker(Kind.COPPER, obs, kept(l, at), "") : pad;
    }

    /** What stands at a point of the rim: the nearest of the pads, the kept copper and the keepouts, not of {@code net}. */
    private Blocker rim(Layer l, Point at, int net) {
      double least = near;
      Blocker best = new Blocker(Kind.COPPER, 0, -1, "");
      for (to.etc.rr.board.Obstacle o : beside(l, at)) {
        if ((net < 0 || o.netId != net)
            && o.shape.getEnvelopeInternal().distance(at.getEnvelopeInternal()) < least) {
          double d = o.shape.distance(at);
          if (d < least) {
            least = d;
            best = new Blocker(Kind.COPPER, 0, o.wired ? o.netId : -1, "");
          }
        }
      }
      Spatial.Tree t = trees.get(l.index);
      for (int i : t == null ? new int[0] : t.dwithin(at, least)) {
        Pad p = pads.get(l.index).get(i);
        double d = t.geom(i).distance(at);
        if (d < least && (net < 0 || p.netId != net)) {
          least = d;
          best = of(ctx.board, p, byId);
        }
      }
      return best;
    }

    /** The board's obstacles on layer {@code l} within {@link #near} of a point, in the board's order. */
    private List<to.etc.rr.board.Obstacle> beside(Layer l, Point at) {
      Spatial.Tree t = copperTrees.get(l.index);
      if (t == null) {
        return List.of();
      }
      int[] found = t.dwithin(at, near);
      java.util.Arrays.sort(found);
      List<to.etc.rr.board.Obstacle> out = new ArrayList<>(found.length);
      for (int i : found) {
        out.add(copper.get(l.index).get(i));
      }
      return out;
    }

    /** The net of the kept trace or via nearest to a point (a pair laid first, a locked trace), or -1. */
    private int kept(Layer l, Point at) {
      int net = -1;
      double least = near;
      for (to.etc.rr.board.Obstacle o : beside(l, at)) {
        if (o.wired && o.netId >= 0 && o.shape.getEnvelopeInternal().distance(at.getEnvelopeInternal()) < least) {
          double d = o.shape.distance(at);
          if (d < least) {
            least = d;
            net = o.netId;
          }
        }
      }
      return net;
    }

    /** The name of a pad; of a dog-bone's via or a way out's end that of the ball it stands for. */
    String name(int pad) {
      Pad p = byId.get(pad);
      Pad of = p != null && p.boneOf >= 0 ? byId.get(p.boneOf) : p;
      return of == null ? "via" + pad : of.name;
    }

    /** A pad as something in the way. */
    Blocker named(Pad p) {
      return of(ctx.board, p, byId);
    }

    /** The pad of layer {@code l} nearest to a point where a trace came too near copper, or null. */
    Blocker near(Layer l, double x, double y) {
      return pad(l, Geo.point(x, y), 2 * near);
    }

    private Blocker pad(Layer l, Point at, double within) {
      Spatial.Tree t = trees.get(l.index);
      Pad best = null;
      if (t != null) {
        double least = within;
        for (int i : t.dwithin(at, within)) {
          double d = t.geom(i).distance(at);
          if (d < least) {
            least = d;
            best = pads.get(l.index).get(i);
          }
        }
      }
      return best == null ? null : of(ctx.board, best, byId);
    }
  }

  /** A pad as something in the way: the board's, or one the router put down for another. */
  static Blocker of(Board board, Pad p, Map<Integer, Pad> byId) {
    if (p.boneOf >= 0) {
      Pad served = byId.get(p.boneOf);
      Pad stands = served == null ? null : byId.get(served.boned);
      boolean wayOut = p.stubEnd || (stands != null && stands.stubEnd);
      return new Blocker(
          board.planeNets.contains(p.netId) ? Kind.PLANE_VIA : wayOut ? Kind.WAY_OUT : Kind.DOGBONE,
          p.padId,
          p.netId,
          served == null ? "" : served.name);
    }
    if (p.fanout) {
      return new Blocker(Kind.PLANE_VIA, p.padId, p.netId, "");
    }
    return new Blocker(Kind.PAD, p.padId, p.netId, p.name);
  }

  /** The part a pad is of by its name ("U1-A3": "U1"; a name with no dash: itself). */
  public static String part(String padName) {
    int dash = padName.lastIndexOf('-');
    return dash > 0 ? padName.substring(0, dash) : padName;
  }

  /**
   * The open things by the part that is in their way ({@link Issue}), those with most open things
   * first, of two alike the one whose part's name comes first. {@code pads}: the board's pads by
   * id.
   */
  public static List<Issue> issues(List<Open> open, Map<Integer, Pad> pads) {
    Map<String, List<Open>> by = new TreeMap<>();
    for (Open o : open) {
      // (a key that sorts the planes after the parts, by net)
      String key = o.cause() == Cause.NO_PLANE ? String.format("~%09d", o.net()) : at(o, pads);
      by.computeIfAbsent(key, k -> new ArrayList<>()).add(o);
    }
    List<Issue> out = new ArrayList<>();
    for (var e : by.entrySet()) {
      Map<Blocker, Integer> count = new LinkedHashMap<>();
      for (Open o : e.getValue()) {
        for (Blocker b : o.blockers()) {
          // (a plane pad: the router's own where a place would be free but for them; else they
          // are beside the point, and the board's own are what leave it no place)
          if (!o.planePad() || b.kind().own() == (o.free() > 0)) {
            count.merge(b, 1, Integer::sum);
          }
        }
      }
      List<Map.Entry<Blocker, Integer>> sorted = new ArrayList<>(count.entrySet());
      sorted.sort((x, y) -> Integer.compare(y.getValue(), x.getValue())); // (stable)
      Map<Blocker, Integer> blockers = new LinkedHashMap<>();
      for (var b : sorted) {
        blockers.put(b.getKey(), b.getValue());
      }
      boolean plane = e.getKey().startsWith("~");
      out.add(
          new Issue(
              plane ? "" : e.getKey(), plane ? e.getValue().get(0).net() : -1, List.copyOf(e.getValue()), blockers));
    }
    out.sort((x, y) -> Integer.compare(y.open().size(), x.open().size())); // (stable)
    return out;
  }

  /** The part most of the tight places of {@code o} lie at, or that of its first pad. */
  private static String at(Open o, Map<Integer, Pad> pads) {
    if (o.cause() == Cause.WALLED && !o.note().isEmpty()) { // (the end that is shut in)
      return part(o.note().substring(0, o.note().indexOf(" reaches ")));
    }
    Map<String, Integer> count = new TreeMap<>();
    for (Tight t : o.tight()) {
      Set<String> parts = new TreeSet<>();
      for (Blocker b : new Blocker[] {t.a(), t.b()}) {
        if (b != null && !b.name().isEmpty()) {
          parts.add(part(b.name()));
        }
      }
      for (String p : parts) {
        count.merge(p, 1, Integer::sum);
      }
    }
    if (count.isEmpty() && o.planePad()) { // (by what refuses its via a place)
      for (Blocker x : o.blockers()) {
        if (!x.name().isEmpty()) {
          count.merge(part(x.name()), 1, Integer::sum);
        }
      }
    }
    String best = null;
    for (var e : count.entrySet()) {
      if (best == null || e.getValue() > count.get(best)) {
        best = e.getKey();
      }
    }
    if (best != null) {
      return best;
    }
    Pad p = pads.get(o.src());
    if (p != null && p.boneOf >= 0 && pads.containsKey(p.boneOf)) {
      p = pads.get(p.boneOf); // (a dog-bone's via: its ball)
    }
    return p == null ? "?" : part(p.name);
  }
}
