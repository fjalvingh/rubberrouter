package to.etc.rr;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.Polygon;
import to.etc.rr.board.Board;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pair;
import to.etc.rr.board.Pour;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;
import to.etc.rr.io.Dsn;
import to.etc.rr.io.Ses;
import to.etc.rr.plan.Connection;
import to.etc.rr.plan.Context;
import to.etc.rr.plan.Diagnosis;
import to.etc.rr.plan.Options;
import to.etc.rr.plan.Planes;
import to.etc.rr.plan.Ripup;
import to.etc.rr.realize.Drc;
import to.etc.rr.realize.LastCheck;
import to.etc.rr.realize.Relax;
import to.etc.rr.realize.Relax.Realized;
import to.etc.rr.topo.CostParams;

/**
 * T17 ({@code -Dwe.lastTry}, on since 2026-12-26): one more try for the connections left open, round the copper as
 * it is finally drawn.
 *
 * <p>The routing judges room by the capacity of the gaps between pads, where the traces have no
 * exact place yet. When it is drawn and tidied, there may be room it did not count. Here all the
 * finished copper is held as it is, as a locked trace is; a new map is made round it, and each open
 * connection that fits is laid ({@link Ripup#fill}). Nothing that was there moves. What breaks a
 * rule or parts a pour ({@link LastCheck}) is taken off again, and the others are tried without it.
 */
public final class LastTry {
  private LastTry() {}

  /** On since 2026-12-26; {@code -Dwe.lastTry=false} is the way back. */
  static final boolean ON = !"false".equals(System.getProperty("we.lastTry"));

  /** An open connection: its net and the two pads. */
  public record Open(int net, int src, int dst) {}

  /** A routing with more copper, as {@link LastCheck} and the session take it. */
  public record Drawn(
      Board board, Map<Integer, List<double[]>> polylines, Map<Integer, Integer> wireNet, Map<Integer, Integer> wireLayer,
      Map<Integer, Double> wireCap, Map<Integer, Double> wireWidth, Map<Integer, Integer> widthNet, List<Pad> vias,
      Map<Integer, List<List<double[]>>> teardrops) implements Ses.Routed {}

  /**
   * What was laid: the traces under wire numbers of their own (with the pads each ends on), the vias
   * under pad numbers of their own, and which of the open connections (indices) are open no more.
   */
  public record Added(
      Map<Integer, List<double[]>> lines, Map<Integer, Integer> nets, Map<Integer, Integer> layers, Map<Integer, int[]> pads,
      List<Pad> vias, Set<Integer> closed) {
    Set<Integer> of() {
      return new TreeSet<>(nets.values());
    }
  }

  /** {@code r}, the routing of {@code given} (the board as read), with what could still be laid; {@code r} itself where nothing could. */
  static RoutingResult apply(Board given, RoutingResult r, Router.Args a, Options options) {
    if (r.stopped || r.unrouted.isEmpty()) {
      return r;
    }
    long t0 = System.nanoTime();
    Set<Integer> pairs = new HashSet<>();
    for (Pair p : given.pairs) { // (a pair's trace is laid with its other, or not at all)
      pairs.add(p.p());
      pairs.add(p.n());
    }
    List<Open> open = new ArrayList<>();
    List<Integer> wires = new ArrayList<>();
    for (int w : r.unrouted) {
      Connection c = r.connections.get(w);
      if (c != null && !r.board.planeNets.contains(c.netId) && !pairs.contains(c.netId)) {
        open.add(new Open(c.netId, c.src, c.dst));
        wires.add(w);
      }
    }
    int next = 0;
    for (int w : r.polylines.keySet()) {
      next = Math.max(next, w + 1);
    }
    for (int w : r.connections.keySet()) {
      next = Math.max(next, w + 1);
    }
    Added got = add(given, r, open, next, a);
    if (got == null) {
      say(String.format(Locale.ROOT, "none of %d open connections could be laid; %.1f s", open.size(), (System.nanoTime() - t0) / 1e9));
      return r;
    }
    RoutingResult res = with(r, got, wires);
    res = drawn(given, res, options, got.of());
    double took = (System.nanoTime() - t0) / 1e9;
    res.stats.timeTotal += took;
    say(
        String.format(
            Locale.ROOT, "%d of %d open connections laid (%s), %d vias; %.1f s", got.closed().size(), open.size(),
            String.join(", ", got.of().stream().map(n -> name(given, n)).toList()), got.vias().size(), took));
    return res;
  }

  /**
   * What of {@code open} can be laid beside the copper of {@code r}, a routing of {@code given},
   * nothing of which moves; null where nothing can. The new traces are numbered from {@code next}.
   */
  public static Added add(Board given, Ses.Routed r, List<Open> open, int next, Router.Args a) {
    if (open.isEmpty()) {
      return null;
    }
    int workers = a.workers != null ? a.workers : Runtime.getRuntime().availableProcessors();
    Board b = r.board().shallowCopy();
    b.pads = given.pads;
    b.obstacles = new ArrayList<>(given.obstacles);
    b.obstacles.addAll(copper(r));
    var layers = Router.layers(b, workers, a.maps);
    Context.Decomposed d = Context.decompose(b, layers);
    Set<Integer> nets = new HashSet<>();
    open.forEach(o -> nets.add(o.net()));
    if (d.pairs().stream().noneMatch(p -> nets.contains(p.net()))) {
      return null;
    }
    Options options = (a.options != null ? a.options : new Options()).copy();
    options.pairs = false;
    CostParams params = a.params != null ? a.params.copy() : CostParams.forMap(layers.get(0).pmap, a.overrides);
    if (a.params != null) {
      a.overrides.forEach(params::set);
    }
    Router.planeLayers(b, given, layers);
    Context ctx = new Context(b, layers, d.pairs(), params, options, a.seed, workers, null, null);
    ctx.stop = a.stop;
    ctx.given = given;
    Set<Integer> hold = new TreeSet<>(); // (connections not to be laid)
    for (int w : ctx.unrouted) {
      if (!nets.contains(ctx.conns.get(w).netId)) {
        hold.add(w);
      }
    }
    List<LastCheck.Fault> had = null;
    Map<Integer, Integer> planes = null;
    while (true) { // (each time round at least one more is held)
      List<Integer> before = new ArrayList<>(ctx.unrouted);
      if (Ripup.fill(ctx, hold) == 0) {
        return null;
      }
      List<Integer> placed = new ArrayList<>();
      for (int w : before) {
        if (!ctx.unrouted.contains(w)) {
          placed.add(w);
        }
      }
      Realized now = Router.realize(ctx);
      Set<Integer> out = new TreeSet<>();
      for (Drc.Violation v : now.violations()) {
        say(
            String.format(
                Locale.ROOT, "taken off again, it does not draw: %s, %.4f mm where %.4f is asked", v.kind, v.distance, v.required));
        for (int w : v.wires) {
          Connection c = ctx.conns.get(w);
          if (c != null && placed.contains(c.whole())) {
            out.add(c.whole());
          }
        }
        if (out.isEmpty()) {
          out.addAll(placed);
        }
      }
      if (out.isEmpty()) {
        Added got = added(given, r, ctx, placed, now, open, next);
        for (int w : placed) { // (joined already in the routing's own reckoning: nothing gained by it)
          int net = ctx.conns.get(w).netId;
          if (got.closed().stream().noneMatch(i -> open.get(i).net() == net)) {
            out.add(w);
          }
        }
        if (out.isEmpty()) {
          if (had == null) {
            had = LastCheck.faults(given, r);
            planes = LastCheck.open(given, r);
          }
          Drawn t = drawn(r, got);
          for (LastCheck.Fault f : LastCheck.fresh(had, LastCheck.faults(given, t))) {
            say("taken off again, it breaks a rule: " + f.said(given));
            of(ctx, placed, Set.of(f.a(), f.b() == f.a() ? -2 : f.b()), out);
          }
          Set<Integer> parted = LastCheck.parted(planes, LastCheck.open(given, t));
          if (!parted.isEmpty()) {
            Set<Integer> by = across(given, got, parted);
            say(
                "taken off again, the pour of " + String.join(", ", parted.stream().map(n -> name(given, n)).toList()) + " is parted: "
                    + String.join(", ", by.stream().map(n -> name(given, n)).toList()));
            of(ctx, placed, by, out);
          }
          if (out.isEmpty()) {
            return got;
          }
        }
      }
      hold.addAll(out);
      for (int w : placed) {
        ctx.rip(w);
      }
    }
  }

  /** The copper of {@code r} as locked copper. */
  public static List<Obstacle> copper(Ses.Routed r) {
    return copper(r, wires(r), r.vias());
  }

  /**
   * The traces {@code wires} and {@code vias} as locked copper: each trace one shape for each stretch of one width
   * and one set of rule areas. (Not one a segment, as the pairs' copper is kept: on a finished board that is tens of
   * thousands, minutes to make a map of, and each a little larger at its ends than the trace.)
   */
  private static List<Obstacle> copper(Ses.Routed r, List<Integer> wires, List<Pad> vias) {
    Rules rules = r.board().rules;
    List<Obstacle> out = new ArrayList<>();
    for (int w : wires) {
      int net = r.wireNet().get(w);
      int layer = r.wireLayer().get(w);
      for (PairsFirst.Run run : PairsFirst.runs(r, rules, w)) {
        List<double[]> pts = run.points();
        double half = run.width() / 2.0;
        int from = 0;
        long[] areas = null;
        for (int k = 0; k + 1 < pts.size() && rules.local(); k++) {
          long[] in = rules.locals.ofSegment(pts.get(k), pts.get(k + 1), half, layer);
          if (areas != null && !Arrays.equals(in, areas)) {
            add(out, Dsn.pathCopper(pts.subList(from, k + 1), half, Pad.FLAT_ON_AXES), net, layer);
            from = k;
          }
          areas = in;
        }
        add(out, Dsn.pathCopper(pts.subList(from, pts.size()), half, Pad.FLAT_ON_AXES), net, layer);
      }
      for (List<double[]> poly : r.teardrops().getOrDefault(w, List.of())) {
        if (poly.size() >= 3) {
          add(out, Geo.buffer(Geo.polygon(poly), 0), net, layer);
        }
      }
    }
    for (Pad v : vias) {
      double d = v.radius != null ? 2.0 * v.radius : rules.viaDiameter(v.netId);
      double drill = rules.viaDrill(v);
      double[] c = v.centre();
      // (round it, with 32 corners: the 16 of Pad.circlePolygon stand out four times as far, 8 um on a via of 0.8 mm)
      for (Polygon p : Geo.polygons(Geo.buffer(Geo.point(c[0], c[1]), d / 2.0 / Math.cos(Math.PI / 32.0), 8))) {
        Obstacle o = new Obstacle(p, v.netId, null);
        o.wired = true;
        o.viaDiameter = d;
        o.viaDrill = drill;
        o.clearance = rules.viaClearanceFor(d, drill);
        out.add(o);
      }
    }
    return out;
  }

  private static void add(List<Obstacle> out, Geometry g, int net, int layer) {
    for (Polygon p : Geo.polygons(g)) {
      Obstacle o = new Obstacle(p, net, Set.of(layer));
      o.wired = true;
      out.add(o);
    }
  }

  /** The traces of {@code r} that are copper: on a layer, and of some length. */
  private static List<Integer> wires(Ses.Routed r) {
    List<Integer> out = new ArrayList<>();
    for (int w : new TreeSet<>(r.polylines().keySet())) {
      if (r.wireLayer().get(w) != null && r.wireNet().get(w) != null && r.polylines().get(w).size() >= 2) {
        out.add(w);
      }
    }
    return out;
  }

  /** Those of {@code placed} of the nets {@code nets}, into {@code out}; all of them where there is none. */
  private static void of(Context ctx, List<Integer> placed, Set<Integer> nets, Set<Integer> out) {
    int n = 0;
    for (int w : placed) {
      if (nets.contains(ctx.conns.get(w).netId)) {
        out.add(w);
        n++;
      }
    }
    if (n == 0) {
      out.addAll(placed);
    }
  }

  /** The nets of what was laid across a pour of {@code nets}: a trace on its layer, or a via anywhere in it. */
  private static Set<Integer> across(Board given, Added got, Set<Integer> nets) {
    List<Pour> pours = new ArrayList<>(given.pours);
    pours.addAll(given.loosePours);
    Set<Integer> out = new TreeSet<>();
    for (Pour p : pours) {
      if (!nets.contains(p.net())) {
        continue;
      }
      for (var e : got.lines().entrySet()) {
        if (got.layers().get(e.getKey()) == p.layer() && p.outline().intersects(Geo.line(e.getValue()))) {
          out.add(got.nets().get(e.getKey()));
        }
      }
      for (Pad v : got.vias()) {
        if (p.outline().intersects(v.shape)) {
          out.add(v.netId);
        }
      }
    }
    return out;
  }

  private static Added added(Board given, Ses.Routed r, Context ctx, List<Integer> placed, Realized now, List<Open> open, int next) {
    int pad = 0;
    for (List<Pad> pads : List.of(given.pads, r.board().pads, r.vias())) {
      for (Pad p : pads) {
        pad = Math.max(pad, p.padId + 1);
      }
    }
    Set<Integer> sites = new HashSet<>();
    for (int w : placed) {
      for (int s : ctx.conns.get(w).sites) {
        sites.add(s);
      }
    }
    Map<Integer, Integer> as = new HashMap<>(); // (a via's number here -> in the result)
    List<Pad> vias = new ArrayList<>();
    for (Pad p : ctx.boardWithVias().pads) {
      if (p.isVia && sites.contains(p.padId)) {
        Pad v = p.copy();
        v.padId = pad++;
        as.put(p.padId, v.padId);
        vias.add(v);
      }
    }
    Map<Integer, List<double[]>> lines = new LinkedHashMap<>();
    Map<Integer, Integer> nets = new LinkedHashMap<>();
    Map<Integer, Integer> layers = new LinkedHashMap<>();
    Map<Integer, int[]> ends = new LinkedHashMap<>();
    for (int w : new TreeSet<>(now.polylines().keySet())) {
      Connection c = ctx.conns.get(w);
      List<double[]> line = now.polylines().get(w);
      if (c == null || c.layer == null || !placed.contains(c.whole()) || Relax.polylineLength(line) < 1e-9) {
        continue;
      }
      lines.put(next, line);
      nets.put(next, c.netId);
      layers.put(next, c.layer);
      ends.put(next++, new int[] {as.getOrDefault(c.src, c.src), as.getOrDefault(c.dst, c.dst)});
    }
    Added got = new Added(lines, nets, layers, ends, vias, new TreeSet<>());
    closed(given, r, got, open);
    return got;
  }

  /** Which of {@code open} have both their pads on one piece of copper now, or would once those before them are laid. */
  private static void closed(Board given, Ses.Routed r, Added got, List<Open> open) {
    Map<Integer, Integer> ball = new HashMap<>(); // (what stands for a ball -> the ball)
    for (Pad p : r.board().pads) {
      if (p.boneOf >= 0) {
        ball.put(p.padId, p.boneOf);
      }
    }
    Drawn t = drawn(r, got);
    for (int net : got.of()) {
      List<Integer> wires = new ArrayList<>();
      for (var e : t.wireNet().entrySet()) {
        if (e.getValue() == net && t.polylines().getOrDefault(e.getKey(), List.of()).size() >= 2 && t.wireLayer().get(e.getKey()) != null) {
          wires.add(e.getKey());
        }
      }
      List<Obstacle> copper = new ArrayList<>();
      for (Obstacle o : given.obstacles) {
        if (o.wired && o.netId == net) {
          copper.add(o);
        }
      }
      copper.addAll(copper(t, wires, t.vias().stream().filter(v -> v.netId == net).toList()));
      Map<Integer, Integer> group = Context.keptGroups(given, net, copper);
      for (int i = 0; i < open.size(); i++) {
        Open o = open.get(i);
        Integer x = o.net() == net ? group.get(ball.getOrDefault(o.src(), o.src())) : null;
        Integer y = o.net() == net ? group.get(ball.getOrDefault(o.dst(), o.dst())) : null;
        if (x == null || y == null) {
          continue;
        }
        if (x.equals(y)) {
          got.closed().add(i);
        } else {
          group.replaceAll((p, g) -> g.equals(y) ? x : g); // (this one stays open; another between the same two pieces does not count twice)
        }
      }
    }
  }

  /** {@code r} with {@code got} added. */
  public static Drawn drawn(Ses.Routed r, Added got) {
    Map<Integer, List<double[]>> lines = new LinkedHashMap<>(r.polylines());
    lines.putAll(got.lines());
    Map<Integer, Integer> nets = new LinkedHashMap<>(r.wireNet());
    nets.putAll(got.nets());
    Map<Integer, Integer> layers = new LinkedHashMap<>(r.wireLayer());
    layers.putAll(got.layers());
    List<Pad> vias = new ArrayList<>(r.vias());
    vias.addAll(got.vias());
    Board board = r.board().shallowCopy();
    board.pads = new ArrayList<>(board.pads);
    board.pads.addAll(got.vias());
    return new Drawn(board, lines, nets, layers, r.wireCap(), r.wireWidth(), r.widthNet(), vias, r.teardrops());
  }

  /** The result with {@code got} in it and its numbers brought up to date; {@code wires}: the open connections the indices are of. */
  private static RoutingResult with(RoutingResult r, Added got, List<Integer> wires) {
    Drawn t = drawn(r, got);
    Set<Integer> gone = new HashSet<>();
    Map<Integer, Connection> conns = new LinkedHashMap<>(r.connections);
    for (int i : got.closed()) {
      int w = wires.get(i);
      gone.add(w);
      Connection c = conns.get(w).copy();
      for (var e : got.nets().entrySet()) {
        if (e.getValue() == c.netId && c.layer == null) {
          c.layer = got.layers().get(e.getKey());
        }
      }
      conns.put(w, c);
    }
    RoutingResult res =
        new RoutingResult(
            t.board(), r.layers, conns, t.polylines(), t.wireNet(), t.wireLayer(), r.violations,
            new ArrayList<>(r.unrouted.stream().filter(w -> !gone.contains(w)).toList()), t.vias(), r.teardrops, r.stats);
    res.takeFrom(r);
    res.wireCap = r.wireCap;
    res.wireWidth = r.wireWidth;
    res.widthNet = r.widthNet;
    res.wirePads = new LinkedHashMap<>(r.wirePads);
    res.wirePads.putAll(got.pads());
    res.escapes = r.escapes.stream().filter(m -> !gone.contains(m.conn())).toList();
    res.stuck = r.stuck.stream().filter(m -> !gone.contains(m.conn())).toList();
    res.why = r.why.stream().filter((Diagnosis.Open o) -> o.planePad() || !gone.contains(o.wire())).toList();
    RoutingResult.Stats s = res.stats;
    s.routed += gone.size();
    s.completion = s.connections == 0 ? 1.0 : (double) s.routed / s.connections;
    s.vias = res.vias.size();
    for (var e : got.lines().entrySet()) {
      double length = Relax.polylineLength(e.getValue());
      s.wires++;
      s.length += length;
      s.copper += length;
      s.wiresPerLayer.merge(res.board.layers.get(got.layers().get(e.getKey())), 1, Integer::sum);
    }
    s.lengthRatio = s.airwireLength != 0.0 ? s.length / s.airwireLength : Double.NaN;
    return res;
  }

  /** The new traces tidied and given their teardrops, as the rest was ({@link PeepholePass}); the planes counted again. */
  private static RoutingResult drawn(Board given, RoutingResult r, Options options, Set<Integer> nets) {
    if (options.tidy && options.tidyPass) {
      return PeepholePass.only(given, r, options, nets);
    }
    if (Router.PLANES) {
      r.planes = List.copyOf(Planes.count(given, r.board, r.polylines, r.wireNet, r.wireLayer, r.wireCap));
    }
    return r;
  }

  private static String name(Board given, int net) {
    return given.netNames.getOrDefault(net, "net " + net);
  }

  private static void say(String line) {
    System.err.println("last try: " + line);
  }
}
