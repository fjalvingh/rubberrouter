package to.etc.weaveengine.plan;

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
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Pad;
import to.etc.weaveengine.board.Rules;
import to.etc.weaveengine.geom.Geo;
import to.etc.weaveengine.geom.Spatial;
import to.etc.weaveengine.topo.PlanarMap;
import to.etc.weaveengine.topo.Search;
import to.etc.weaveengine.topo.Site;
import to.etc.weaveengine.topo.TopoState;
import to.etc.weaveengine.util.Num;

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
    /** A pad of the board. */
    PAD,
    /** Fixed copper or a keepout of the board. */
    COPPER,
    /** The board's edge. */
    EDGE;

    /** Whether the router put it there itself, so that it could give way. */
    public boolean own() {
      return this == WIRE || this == VIA || this == PLANE_VIA || this == DOGBONE;
    }
  }

  /**
   * Something in the way. {@code id}: the connection of a wire, the pad id of a via or pad, else of
   * no meaning. {@code name}: a pad's name; for a plane via or dog-bone the name of the pad it
   * serves; else empty.
   */
  public record Blocker(Kind kind, int id, int net, String name) {}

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
      String note) {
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
    to.etc.weaveengine.realize.Drc.Violation v = ctx.broke.get(c.wireId);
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
      } else if (with.isEmpty() && v.at != null && v.layer >= 0 && v.layer < ctx.layers.size()) {
        Blocker b = who.near(ctx.layers.get(v.layer), v.at[0], v.at[1]); // (the copper it came too near)
        if (b != null) {
          with.add(b);
        }
      }
      String rule = v.kind + " (" + Num.g(Math.round(v.distance * 1e4) / 1e4) + " mm where " + Num.g(v.required) + " is asked)";
      return new Open(c.wireId, c.netId, c.src, c.dst, Cause.RULE, List.of(), with, Double.NaN, 0, rule);
    }
    Plan hard = Paths.find(ctx, c, Paths.how().hardCap(true));
    if (hard != null) {
      return fits(ctx, c, hard, who);
    }
    Cause cause = Cause.CHANNEL;
    Plan way = Paths.find(ctx, c);
    if (way == null) {
      cause = Cause.CROSSING;
      way = Paths.find(ctx, c, Paths.how().mode("relaxed"));
    }
    List<Tight> tight;
    Set<Blocker> blockers = new LinkedHashSet<>();
    if (way == null) {
      cause = Cause.WALLED;
      tight = walls(ctx, c, who);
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
    return new Open(c.wireId, c.netId, c.src, c.dst, cause, tight, List.copyOf(blockers), Double.NaN, 0, "");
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
        m.edgeKind[e] == PlanarMap.WALL_EDGE ? 0.0 : Math.max(0.0, m.capacity(e, m.edgeWidth[e]) - s.cap[e]),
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
   * What walls a connection in that has no way even across other wires: round what either pad
   * reaches on each layer, the gates that are too narrow for its trace with nothing on them.
   */
  private static List<Tight> walls(Context ctx, Connection c, Who who) {
    List<Tight> out = new ArrayList<>();
    for (int[] ends : new int[][] {{c.src, c.dst}, {c.dst, c.src}}) {
      double[] goal = ctx.padCentre(ends[1]);
      for (Layer l : ctx.layers) {
        PlanarMap m = l.pmap;
        if (!ctx.board.traces(l.index) || !m.padEdges.containsKey(ends[0])) {
          continue;
        }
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
        double[] best = f.reach().best;
        Set<Integer> seen = new TreeSet<>();
        for (int t = 0; t < m.numTriangles && t < best.length; t++) {
          if (best[t] == Double.POSITIVE_INFINITY) {
            continue;
          }
          for (int j = 0; j < 3; j++) {
            int e = m.triE[3 * t + j];
            int n = m.triN[3 * t + j];
            if (e < 0 || n < 0 || n >= best.length || best[n] != Double.POSITIVE_INFINITY) {
              continue;
            }
            if (m.edgeKind[e] == PlanarMap.GATE
                && l.state.cap[e] + 1e-9 < l.state.on(e, c.weight, c.netId)
                && seen.add(e)) {
              out.add(tight(ctx, l, e, c, who));
            }
          }
        }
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
      }
    }

    /** What the obstacle of vertex {@code v} of layer {@code l} is (null: none, open space). */
    Blocker at(Layer l, int v) {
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
        // (the rim of the free space: the board's edge, or a keepout or fixed copper that touches it)
        return edge.distance(at) <= near
            ? new Blocker(Kind.EDGE, 0, -1, "")
            : new Blocker(Kind.COPPER, 0, -1, "");
      }
      Blocker pad = pad(l, at, near);
      return pad == null ? new Blocker(Kind.COPPER, obs, -1, "") : pad;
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
      return new Blocker(
          board.planeNets.contains(p.netId) ? Kind.PLANE_VIA : Kind.DOGBONE,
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

  // TEMPORARY (2026-11-20): what each rule violation looks like to the map, with -Dwe.trace.pass=true.
  public static void traceBroken(Context ctx, List<to.etc.weaveengine.realize.Drc.Violation> vs, Map<Integer, List<double[]>> lines) {
    Who who = new Who(ctx);
    Board shown = ctx.boardWithVias();
    Map<Integer, to.etc.weaveengine.realize.Relax.Report> raw = new LinkedHashMap<>();
    Map<Integer, Map<Integer, List<double[]>>> rawLines = new LinkedHashMap<>();
    for (to.etc.weaveengine.realize.Drc.Violation v : vs) {
      Layer layer = ctx.layers.get(v.layer);
      PlanarMap m = layer.pmap;
      TopoState st = layer.state;
      StringBuilder sb = new StringBuilder();
      sb.append("v").append(ctx.variant).append(" BROKE ").append(v.kind)
          .append(String.format(" %.4f/%.4f L%d (%.3f, %.3f)", v.distance, v.required, v.layer, v.at[0], v.at[1]));
      for (int w : v.wires) {
        Connection c = ctx.conns.get(w);
        to.etc.weaveengine.topo.Runs.GatePath path = layer.paths.get(w);
        sb.append("\n      wire ").append(w);
        if (c != null) {
          double[] a = ctx.padCentre(c.src);
          double[] b = ctx.padCentre(c.dst);
          double da = Geo.hypot(a[0] - v.at[0], a[1] - v.at[1]);
          double db = Geo.hypot(b[0] - v.at[0], b[1] - v.at[1]);
          sb.append(" ").append(ctx.board.netNames.get(c.netId)).append(String.format(" w %.2f, end %.3f away", c.weight, Math.min(da, db)));
        }
        if (path == null) {
          continue;
        }
        int g = -1;
        double best = Double.MAX_VALUE;
        for (int e : path.gates) {
          int u = m.edgeU(e);
          int vv = m.edgeVv(e);
          double dx = m.vx[vv] - m.vx[u];
          double dy = m.vy[vv] - m.vy[u];
          double t = ((v.at[0] - m.vx[u]) * dx + (v.at[1] - m.vy[u]) * dy) / (dx * dx + dy * dy);
          t = Math.min(1.0, Math.max(0.0, t));
          double d = Geo.hypot(v.at[0] - m.vx[u] - t * dx, v.at[1] - m.vy[u] - t * dy);
          if (d < best) {
            best = d;
            g = e;
          }
        }
        if (g >= 0) {
          Blocker a = who.at(layer, m.edgeU(g));
          Blocker b = who.at(layer, m.edgeVv(g));
          sb.append(String.format("; gate %d %.3f away, kind %d, len %.3f, width %.3f, cap %.2f, load %.2f, wires %d, ends %s | %s, gates %d",
              g, best, m.edgeKind[g], m.edgeLen[g], m.edgeWidth[g], st.cap[g], st.load[g], st.usage(g),
              a == null ? "free" : a.kind() + ":" + a.name(), b == null ? "free" : b.kind() + ":" + b.name(), path.gates.length));
        }
      }
      if (v.kind.equals("clearance")) {
        Point at = Geo.point(v.at[0], v.at[1]);
        Pad best = null;
        double bd = Double.MAX_VALUE;
        Connection c0 = ctx.conns.get(v.wires[0]);
        for (Pad p : shown.padsOn(v.layer)) {
          if (c0 != null && p.netId == c0.netId) {
            continue;
          }
          double d = p.shape.distance(at);
          if (d < bd) {
            bd = d;
            best = p;
          }
        }
        if (best != null) {
          double[] pc = best.centre();
          sb.append(String.format("\n      nearest copper: pad %d %s net %s, %.3f away, via %b, fanout %b, boneOf %d, boned %d, centre (%.3f, %.3f), area %.4f, in map %b",
              best.padId, best.name, ctx.board.netNames.get(best.netId), bd, best.isVia, best.fanout, best.boneOf, best.boned,
              pc[0], pc[1], best.shape.getArea(), layer.pmap.padCentre.containsKey(best.padId)));
        }
      }
      if (v.distance < 2.0 * v.required) {
        for (int w : v.wires) {
          List<double[]> line = lines.get(w);
          to.etc.weaveengine.topo.Runs.GatePath path = layer.paths.get(w);
          {
            to.etc.weaveengine.realize.Relax.Report rep = raw.computeIfAbsent(v.layer, k -> new to.etc.weaveengine.realize.Relax.Report());
            if (rep.touched == null) {
              rawLines.put(v.layer, to.etc.weaveengine.realize.Relax.relax(st, shown, new LinkedHashMap<>(), rep));
            }
            sb.append("\n      RAW wire ").append(w).append(" touched:");
            List<to.etc.weaveengine.realize.Relax.Touch> ts = rep.touched == null ? null : rep.touched.get(w);
            if (ts != null) {
              for (to.etc.weaveengine.realize.Relax.Touch t : ts) {
                if (Geo.hypot(t.x() - v.at[0], t.y() - v.at[1]) < 2.5) {
                  sb.append(String.format(" {place %d (%.3f, %.3f) r %.3f on %d come (%.3f, %.3f) go (%.3f, %.3f)}",
                      t.place(), t.x(), t.y(), t.r(), t.on(), t.come()[0], t.come()[1], t.go()[0], t.go()[1]));
                }
              }
            }
            List<to.etc.weaveengine.realize.Relax.Disc> ds = to.etc.weaveengine.realize.Relax.discsOf(st, shown, w);
            sb.append("\n      DISCS wire ").append(w).append(":");
            if (ds != null) {
              for (to.etc.weaveengine.realize.Relax.Disc dd : ds) {
                if (Geo.hypot(dd.x() - v.at[0], dd.y() - v.at[1]) < 1.5) {
                  sb.append(String.format(" {%d (%.3f, %.3f) r %.3f swept %.0f %s vertex %d (%.3f, %.3f) gate %d k %d}", dd.place(), dd.x(), dd.y(), dd.r(), Math.toDegrees(dd.swept()),
                      dd.left() ? "L" : "R", dd.vertex(), dd.vertex() < 0 ? 0 : m.vx[dd.vertex()], dd.vertex() < 0 ? 0 : m.vy[dd.vertex()], dd.e(), dd.k()));
                }
              }
            }
            if (ds != null && v.distance < 0.01) {
              sb.append("\n      ALLDISCS ").append(w).append(":");
              for (to.etc.weaveengine.realize.Relax.Disc dd : ds) {
                sb.append(String.format(java.util.Locale.ROOT, " %.6f,%.6f,%.6f,%d,%.6f,%d", dd.x(), dd.y(), dd.r(), dd.left() ? 1 : 0, dd.swept(), dd.vertex()));
              }
              List<double[]> all = rawLines.get(v.layer).get(w);
              sb.append("\n      ALLRAW ").append(w).append(":");
              if (all != null) {
                for (double[] q : all) {
                  sb.append(String.format(java.util.Locale.ROOT, " %.6f,%.6f", q[0], q[1]));
                }
              }
              sb.append("\n      ALLTOUCH ").append(w).append(":");
              if (ts != null) {
                for (to.etc.weaveengine.realize.Relax.Touch t : ts) {
                  sb.append(String.format(java.util.Locale.ROOT, " %d,%.6f,%.6f,%.6f,%d", t.place(), t.x(), t.y(), t.r(), t.on()));
                }
              }
            }
            sb.append("\n      SITES:");
            for (Site site : m.sites.values()) {
              if (Geo.hypot(site.centre[0] - v.at[0], site.centre[1] - v.at[1]) < 1.5) {
                sb.append(String.format(" {pad %d centre (%.3f, %.3f) net %d keep %.3f verts", site.pad, site.centre[0], site.centre[1], site.net, site.keep));
                for (int q : site.verts) {
                  Site o = m.siteOfVertex.get(q);
                  sb.append(String.format(" %d(%.3f, %.3f)->%s", q, m.vx[q], m.vy[q], o == null ? "none" : String.valueOf(o.pad)));
                }
                sb.append("}");
              }
            }
            List<double[]> rl = rawLines.get(v.layer).get(w);
            sb.append("\n      RAW wire ").append(w).append(" line:");
            if (rl != null) {
              for (int i = 0; i < rl.size(); i++) {
                double[] q = rl.get(i);
                if (Geo.hypot(q[0] - v.at[0], q[1] - v.at[1]) < 2.5) {
                  sb.append(String.format(" [%d](%.3f, %.3f)", i, q[0], q[1]));
                }
              }
            }
          }
          sb.append("\n      DUMP wire ").append(w).append(" line:");
          if (line != null) {
            for (int i = 0; i < line.size(); i++) {
              double[] q = line.get(i);
              boolean near = Geo.hypot(q[0] - v.at[0], q[1] - v.at[1]) < 2.5;
              boolean nb = (i > 0 && Geo.hypot(line.get(i - 1)[0] - v.at[0], line.get(i - 1)[1] - v.at[1]) < 2.5)
                  || (i + 1 < line.size() && Geo.hypot(line.get(i + 1)[0] - v.at[0], line.get(i + 1)[1] - v.at[1]) < 2.5);
              if (near || nb) {
                sb.append(String.format(" [%d](%.3f, %.3f)", i, q[0], q[1]));
              }
            }
          }
          if (path != null) {
            for (int i = 0; i < path.gates.length; i++) {
              int e = path.gates[i];
              int u = m.edgeU(e);
              int vv = m.edgeVv(e);
              double mx = (m.vx[u] + m.vx[vv]) / 2;
              double my = (m.vy[u] + m.vy[vv]) / 2;
              if (Geo.hypot(mx - v.at[0], my - v.at[1]) < 2.5 + m.edgeLen[e] / 2) {
                Blocker a = who.at(layer, u);
                Blocker b = who.at(layer, vv);
                sb.append(String.format("\n        gate[%d] %d kind %d (%.3f, %.3f)%s - (%.3f, %.3f)%s place %d of %d, cap %.2f load %.2f",
                    i, e, m.edgeKind[e], m.vx[u], m.vy[u], a == null ? "free" : a.kind() + ":" + a.name() + "#" + a.id(),
                    m.vx[vv], m.vy[vv], b == null ? "free" : b.kind() + ":" + b.name() + "#" + b.id(),
                    st.gateOrder.get(e).index(w), st.gateOrder.get(e).size(), st.cap[e], st.load[e]));
              }
            }
          }
        }
      }
      System.err.println(sb);
    }
  }
}
