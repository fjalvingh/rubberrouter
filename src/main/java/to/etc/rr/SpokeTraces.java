package to.etc.rr;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.prep.PreparedGeometry;
import to.etc.rr.board.Board;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pour;
import to.etc.rr.geom.Geo;
import to.etc.rr.io.Ses;
import to.etc.rr.plan.Planes;
import to.etc.rr.realize.Drc;
import to.etc.rr.realize.LastCheck;
import to.etc.rr.realize.Relax;

/**
 * T38 ({@code -Dwe.planes.spokeTraces}): a pad of a poured net that the fill will join by fewer
 * spokes than the CAD tool asks gets short traces of its net from its middle into the fill, which
 * the CAD tool counts as spokes. The last thing done to a result; nothing of the routing moves.
 *
 * <p>Which pads are short, and where the fill is, is the router's own estimate ({@link
 * Planes#starved}). A pad is given a trace on each layer it is short on, as many as it lacks: a
 * straight one, as wide as its net's traces, from the pad's middle out in one of 24 directions
 * (the shortest first), across at least {@link #ACROSS} of the gap round the pad (not along a
 * spoke it has) to {@link #INTO} inside the fill, at most {@link #REACH} beyond the pad's rim; clear
 * of every other net's copper and the board's edge by the router's own check, the safety margin
 * included; two of one pad at least 40 degrees apart.
 */
public final class SpokeTraces {
  private SpokeTraces() {}

  /** On unless {@code -Dwe.planes.spokeTraces=false} (the default since 2026-12-22). */
  public static final boolean ON = !"false".equals(System.getProperty("we.planes.spokeTraces"));

  /** How far a trace reaches beyond the pad's rim, at most (mm). */
  static final double REACH = 1.5;

  /** How far into the fill a trace ends (mm). */
  static final double INTO = 0.1;

  /**
   * How far inside the fill a trace's end lies every way, at least (mm): along the trace alone it may
   * still be near the fill's edge (a neck, a slant), where the CAD tool's fill may end a little sooner.
   */
  static final double DEEP = 0.05;

  /** How much of a trace must lie outside the fill between the pad and its end (mm): copper is added. */
  static final double ACROSS = 0.1;

  /** The directions tried. */
  static final int DIRECTIONS = 24;

  /** The least angle between two traces of one pad (radians). */
  static final double APART = Math.toRadians(40.0);

  /** The least angle (radians) between a trace and one the pad has already: closer, the CAD tool finds a sliver of copper between them (it looks for angles under 20 degrees). */
  static final double BESIDE = Math.toRadians(25.0);

  /** One trace laid: its pad, layer and line. */
  public record Laid(Pad pad, int layer, List<double[]> line) {}

  /** {@code r}, the routing of {@code given} (the board as read), with the traces; {@code r} itself where none is laid. */
  static RoutingResult apply(Board given, RoutingResult r) {
    long t0 = System.nanoTime();
    Board work = board(given, r);
    Map<Integer, List<double[]>> lines = new LinkedHashMap<>();
    Map<Integer, Integer> nets = new LinkedHashMap<>();
    Map<Integer, Integer> layers = new LinkedHashMap<>();
    Map<Integer, Double> caps = new LinkedHashMap<>();
    int next = next(r);
    for (var e : r.polylines.entrySet()) {
      Integer net = r.wireNet.get(e.getKey());
      Integer layer = r.wireLayer.get(e.getKey());
      if (net == null || layer == null) {
        continue;
      }
      lines.put(e.getKey(), e.getValue());
      nets.put(e.getKey(), net);
      layers.put(e.getKey(), layer);
      Double cap = r.wireCap.get(e.getKey());
      if (cap != null) {
        caps.put(e.getKey(), cap);
      }
    }
    // (the teardrops as the session has them: traces, which the CAD tool counts as it counts any)
    Map<Integer, List<double[]>> counted = new LinkedHashMap<>(lines);
    Map<Integer, Integer> countedNet = new LinkedHashMap<>(nets);
    Map<Integer, Integer> countedLayer = new LinkedHashMap<>(layers);
    int k = next;
    for (var e : r.teardrops.entrySet()) {
      Integer net = r.wireNet.get(e.getKey());
      Integer layer = r.wireLayer.get(e.getKey());
      if (net == null || layer == null) {
        continue;
      }
      for (List<double[]> poly : e.getValue()) {
        for (Ses.Track t : Ses.teardropTracks(poly, work.rules.drawn(net))) {
          counted.put(k, List.of(t.start(), t.end()));
          countedNet.put(k, net);
          countedLayer.put(k++, layer);
        }
      }
    }
    List<Planes.Starved> starved = Planes.starved(given, work, counted, countedNet, countedLayer, caps);
    if (starved.isEmpty()) {
      System.err.println("spoke traces: no pad short of spokes");
      return r;
    }
    List<Laid> laid = lay(work, starved, lines, nets, layers);

    int lacking = 0;
    for (Planes.Starved s : starved) {
      lacking += Planes.LEAST_SPOKES - s.spokes();
    }
    RoutingResult res = guarded(given, r, laid, next);
    double more = 0.0;
    Set<Integer> pads = new HashSet<>();
    for (Laid l : laid) {
      more += Relax.polylineLength(l.line());
      pads.add(l.pad().padId);
    }
    System.err.println(
        String.format(
            Locale.ROOT,
            "spoke traces: %s short of spokes on a layer (%s lacking); %s laid at %s, %.1f mm; %.1f s",
            some(starved.size(), "pad"), some(lacking, "spoke"), some(laid.size(), "trace"), some(pads.size(), "pad"), more,
            (System.nanoTime() - t0) / 1e9));
    if (laid.isEmpty()) {
      return r;
    }
    res.stats.copper += more;
    if (Router.PLANES) {
      Map<Integer, List<double[]>> all = new LinkedHashMap<>(lines);
      Map<Integer, Integer> allNet = new LinkedHashMap<>(nets);
      Map<Integer, Integer> allLayer = new LinkedHashMap<>(layers);
      for (var e : res.polylines.entrySet()) {
        if (!all.containsKey(e.getKey()) && res.wireLayer.get(e.getKey()) != null) {
          all.put(e.getKey(), e.getValue());
          allNet.put(e.getKey(), res.wireNet.get(e.getKey()));
          allLayer.put(e.getKey(), res.wireLayer.get(e.getKey()));
        }
      }
      res.planes = List.copyOf(Planes.count(given, work, all, allNet, allLayer, caps));
    }
    res.stats.timeTotal += (System.nanoTime() - t0) / 1e9;
    return res;
  }

  /**
   * {@code r} with the traces {@code laid} (wires from {@code next} on), checked ({@link LastCheck}):
   * one that breaks a rule is taken out of {@code laid}, and where the plane of a net is parted every
   * one that lies in a pour of it on its layer.
   */
  static RoutingResult guarded(Board given, RoutingResult r, List<Laid> laid, int next) {
    if (laid.isEmpty()) {
      return r;
    }
    List<LastCheck.Fault> had = LastCheck.faults(given, r);
    Map<Integer, Integer> open = LastCheck.open(given, r);
    while (!laid.isEmpty()) {
      RoutingResult res = with(r, laid, next);
      Set<Laid> out = Collections.newSetFromMap(new IdentityHashMap<>());
      for (LastCheck.Fault f : LastCheck.fresh(had, LastCheck.faults(given, res))) {
        for (int w : new int[] {f.wireA(), f.wireB()}) {
          if (w >= next) {
            out.add(laid.get(w - next));
          }
        }
      }
      int broke = out.size();
      List<Pour> pours = new ArrayList<>(given.pours);
      pours.addAll(given.loosePours);
      for (int net : LastCheck.parted(open, LastCheck.open(given, res))) {
        for (Laid l : laid) {
          if (l.pad().netId != net && pours.stream().anyMatch(p -> p.net() == net && p.layer() == l.layer() && p.outline().intersects(Geo.line(l.line())))) {
            out.add(l);
          }
        }
      }
      if (out.isEmpty()) {
        return res;
      }
      System.err.println("spoke traces: " + some(out.size(), "trace") + " taken out again (" + broke + " broke a rule, " + (out.size() - broke) + " may part a plane)");
      laid.removeIf(out::contains);
    }
    return r;
  }

  private static RoutingResult with(RoutingResult r, List<Laid> laid, int next) {
    Map<Integer, List<double[]>> polylines = new LinkedHashMap<>(r.polylines);
    Map<Integer, Integer> wireNet = new LinkedHashMap<>(r.wireNet);
    Map<Integer, Integer> wireLayer = new LinkedHashMap<>(r.wireLayer);
    int w = next;
    for (Laid l : laid) {
      polylines.put(w, l.line());
      wireNet.put(w, l.pad().netId);
      wireLayer.put(w++, l.layer());
    }
    RoutingResult res = r.redrawn(r.board, polylines, wireNet, wireLayer, r.vias, r.teardrops);
    res.wireCap = r.wireCap;
    res.wireWidth = r.wireWidth;
    res.widthNet = r.widthNet;
    res.wirePads = r.wirePads;
    return res;
  }

  /**
   * The traces for the pads {@code starved}, checked against {@code work}'s copper and the traces
   * {@code lines} (which those laid join).
   */
  static List<Laid> lay(
      Board work, List<Planes.Starved> starved, Map<Integer, List<double[]>> lines, Map<Integer, Integer> nets, Map<Integer, Integer> layers) {
    List<Laid> out = new ArrayList<>();
    Map<Integer, Map<Integer, List<double[]>>> on = new LinkedHashMap<>(); // layer -> its traces
    Map<Integer, Drc.Fixed> fixed = new LinkedHashMap<>();
    int probe = -1; // (the wire number of the trace being tried; the ones laid get their own below it)
    for (var e : lines.entrySet()) {
      on.computeIfAbsent(layers.get(e.getKey()), x -> new LinkedHashMap<>()).put(e.getKey(), e.getValue());
    }
    Map<Integer, Integer> wireNet = new LinkedHashMap<>(nets);
    for (Planes.Starved s : starved) {
      Pad p = s.pad();
      int layer = s.layer();
      Map<Integer, List<double[]>> here = on.computeIfAbsent(layer, x -> new LinkedHashMap<>());
      Drc.Fixed f = fixed.computeIfAbsent(layer, x -> Drc.fixed(work, x));
      double[] c = p.anchor != null ? p.anchor : p.centre();
      List<double[]> tries = new ArrayList<>(); // {angle, length, 1 if its end lies DEEP inside}
      for (int d = 0; d < DIRECTIONS; d++) {
        double a = 2.0 * Math.PI * d / DIRECTIONS;
        double[] len = reach(p, s.fill(), c, a);
        if (len != null) {
          tries.add(new double[] {a, len[0], len[1]});
        }
      }
      // (the ways whose end lies deep in the fill first, the shortest first; then the others)
      tries.sort((x, y) -> x[2] != y[2] ? Double.compare(y[2], x[2]) : Double.compare(x[1], y[1]));
      // (the ways the pad's own traces leave it: a trace laid close beside one leaves a sliver of
      // copper between them, which the CAD tool reports)
      List<Double> leaving = new ArrayList<>();
      for (var e : here.entrySet()) {
        if (!Integer.valueOf(p.netId).equals(wireNet.get(e.getKey()))) {
          continue;
        }
        List<double[]> pts = e.getValue();
        for (int i = 0; i + 1 < pts.size(); i++) {
          double[] u = pts.get(i);
          double[] v = pts.get(i + 1);
          boolean inU = p.shape.covers(Geo.point(u[0], u[1]));
          boolean inV = p.shape.covers(Geo.point(v[0], v[1]));
          if (inU != inV) {
            double[] from = inU ? u : v;
            double[] to = inU ? v : u;
            leaving.add(Math.atan2(to[1] - from[1], to[0] - from[0]));
          }
        }
      }
      List<Double> taken = new ArrayList<>();
      int want = Planes.LEAST_SPOKES - s.spokes();
      for (double[] t : tries) {
        if (taken.size() >= want) {
          break;
        }
        boolean near = false;
        for (double a : leaving) {
          double d = Math.abs(Math.IEEEremainder(a - t[0], 2.0 * Math.PI));
          near |= d < BESIDE;
        }
        for (double a : taken) {
          double d = Math.abs(Math.IEEEremainder(a - t[0], 2.0 * Math.PI));
          near |= d < APART;
        }
        if (near) {
          continue;
        }
        List<double[]> line = List.of(c.clone(), new double[] {c[0] + Math.cos(t[0]) * t[1], c[1] + Math.sin(t[0]) * t[1]});
        here.put(probe, line);
        wireNet.put(probe, p.netId);
        boolean clear = Drc.checkFor(work, here, wireNet, layer, Set.of(probe), f).isEmpty();
        here.remove(probe);
        if (!clear) {
          continue;
        }
        int w = probe - 1 - out.size(); // (kept on the layer, so later traces keep clear of it)
        here.put(w, line);
        wireNet.put(w, p.netId);
        out.add(new Laid(p, layer, line));
        taken.add(t[0]);
      }
    }
    return out;
  }

  /**
   * How long a trace from {@code c} at angle {@code a} must be to end {@link #INTO} inside the fill,
   * after at least {@link #ACROSS} outside it beyond the pad's rim, and whether its end then lies
   * {@link #DEEP} inside it every way: {length, 1 or 0}; the first length at which it does, if the
   * fill holds on that far, else the first; null where the fill is not reached within {@link #REACH}
   * of the rim that way.
   */
  static double[] reach(Pad p, PreparedGeometry fill, double[] c, double a) {
    double dx = Math.cos(a);
    double dy = Math.sin(a);
    double step = 0.01;
    double rim = 0.0;
    while (rim < 50.0 && p.shape.covers(Geo.point(c[0] + dx * rim, c[1] + dy * rim))) {
      rim += step;
    }
    double outside = 0.0;
    for (double t = rim; t <= rim + REACH; t += step) {
      if (!fill.covers(Geo.point(c[0] + dx * t, c[1] + dy * t))) {
        outside += step;
        continue;
      }
      if (outside < ACROSS - 1e-9) {
        return null; // (the fill, or a spoke, runs onto the pad this way)
      }
      double end = t + INTO;
      for (double u = t; u <= rim + REACH + INTO + 1e-9; u += step) {
        Geometry q = Geo.point(c[0] + dx * u, c[1] + dy * u);
        if (!fill.covers(q)) {
          return u > end ? new double[] {end, 0.0} : null; // (null: too thin a piece of fill here)
        }
        if (u >= end - 1e-9 && fill.covers(Geo.buffer(q, DEEP, 4))) {
          return new double[] {u, 1.0};
        }
      }
      return new double[] {end, 0.0};
    }
    return null;
  }

  /** The board as given, with every via of the routing a pad and its teardrops as copper. */
  private static Board board(Board given, RoutingResult r) {
    // (the board as given, not the result's: a stage of the routing may have put copper of its own
    // on that one as obstacles, the pairs laid first with the clearances they were laid at, which
    // the result's traces and vias have already)
    Board work = given.shallowCopy();
    work.pads = new ArrayList<>(given.pads);
    work.obstacles = new ArrayList<>(given.obstacles);
    Set<Integer> in = new HashSet<>();
    for (Pad q : given.pads) {
      in.add(q.padId);
    }
    for (Pad v : r.vias) {
      if (!in.contains(v.padId)) {
        // (with what the hole clearance asks of it, as the router's own vias have it)
        Pad c = v.copy();
        c.clearance = Math.max(c.clearance, given.rules.viaClearance(c));
        work.pads.add(c);
      }
    }
    for (var e : r.teardrops.entrySet()) {
      Integer layer = r.wireLayer.get(e.getKey());
      Integer net = r.wireNet.get(e.getKey());
      if (layer == null || net == null) {
        continue;
      }
      for (List<double[]> poly : e.getValue()) {
        if (poly.size() >= 5) {
          for (var shape : Geo.polygons(Geo.buffer(Geo.polygon(poly.subList(0, 5)), 0.0))) {
            work.obstacles.add(new Obstacle(shape, net, Set.of(layer)));
          }
        }
      }
    }
    return work;
  }

  private static String some(int n, String what) {
    return n + " " + what + (n == 1 ? "" : "s");
  }

  private static int next(RoutingResult r) {
    int next = 0;
    for (int w : r.polylines.keySet()) {
      next = Math.max(next, w + 1);
    }
    for (int w : r.connections.keySet()) {
      next = Math.max(next, w + 1);
    }
    return next;
  }
}
