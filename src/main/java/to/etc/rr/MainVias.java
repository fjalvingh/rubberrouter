package to.etc.rr;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pair;
import to.etc.rr.board.Pour;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;
import to.etc.rr.plan.Fanout;
import to.etc.rr.plan.Planes;
import to.etc.rr.plan.Stitch;
import to.etc.rr.plan.Thin;
import to.etc.rr.realize.LastCheck;

/**
 * T4 ({@code we.planes.mainVias}, the default since 2026-12-25): as many vias as its width asks where a main path of a wide net goes into a
 * plane or changes layer, when the board is finished.
 *
 * <p>{@link Stitch} does that while the board is drawn, but it needs copper to put them in, and the ends of the wide traces
 * are narrow then. Asked again after {@link Widen} there is copper. Only on the main paths ({@link Thin#main}): a pull-up
 * needs no second via. Nothing moves; vias are added where they fit.
 *
 * <p>Checked as a whole ({@link LastCheck}): an added via that breaks a rule is taken out, and one in a plane it parts.
 */
public final class MainVias {
  private MainVias() {}

  /** On unless {@code -Dwe.planes.mainVias=false}. */
  public static final boolean ON = !"false".equals(System.getProperty("we.planes.mainVias"));

  /** {@code r}, the routing of {@code given} (the board as read), with the vias; {@code r} itself where none is added. */
  static RoutingResult apply(Board given, RoutingResult r) {
    long t0 = System.nanoTime();
    LastTry.Drawn was =
        new LastTry.Drawn(r.board, r.polylines, r.wireNet, r.wireLayer, r.wireCap, r.wireWidth, r.widthNet, r.vias, r.teardrops);
    LastTry.Drawn is = added(given, was);
    double took = (System.nanoTime() - t0) / 1e9;
    System.err.println(String.format(Locale.ROOT, "main vias: %.1f s", took));
    if (is == was) {
      return r;
    }
    RoutingResult res = r.redrawn(is.board(), r.polylines, r.wireNet, r.wireLayer, is.vias(), r.teardrops);
    res.wireCap = r.wireCap;
    res.wireWidth = r.wireWidth;
    res.widthNet = r.widthNet;
    res.wirePads = r.wirePads;
    res.stats.vias = is.vias().size();
    res.stats.timeTotal += took;
    if (Router.PLANES) {
      Map<Integer, Double> caps = new LinkedHashMap<>(r.wireCap);
      caps.putAll(r.wireWidth);
      res.planes = List.copyOf(Planes.count(given, res.board, r.polylines, r.wireNet, r.wireLayer, caps));
    }
    return res;
  }

  /** {@code r} with the vias, checked; {@code r} itself where none is added. */
  public static LastTry.Drawn added(Board given, LastTry.Drawn r) {
    Board full = r.board().shallowCopy();
    Rules rules = r.board().rules;
    if (rules.local()) { // (without the narrowing the router made: the traces have their widths by now)
      full.rules = rules.copy();
      full.rules.locals = rules.locals.copy();
      full.rules.locals.ends.clear();
      full.rules.locals.necks.clear();
    }
    int next = 0;
    Set<Integer> in = new HashSet<>();
    for (Pad p : full.pads) {
      in.add(p.padId);
    }
    full.pads = new ArrayList<>(full.pads);
    for (Pad v : r.vias()) {
      if (in.add(v.padId)) {
        full.pads.add(v);
      }
    }
    for (int p : in) {
      next = Math.max(next, p + 1);
    }
    Map<Integer, Double> widths = new LinkedHashMap<>();
    Map<Integer, List<double[]>> lines = new LinkedHashMap<>();
    Map<Integer, Map<Integer, Boolean>> main = Thin.main(given, Thin.pieces(r, r.board()), r.vias());
    for (Pair p : given.pairs) {
      for (Pad v : r.vias()) {
        if (v.netId == p.p() || v.netId == p.n()) {
          main.remove(v.padId);
        }
      }
    }
    List<Fanout.Shape> shapes = new ArrayList<>();
    for (var e : r.polylines().entrySet()) {
      int w = e.getKey();
      Integer layer = r.wireLayer().get(w);
      Integer net = r.wireNet().get(w);
      if (layer == null || net == null || e.getValue().size() < 2) {
        continue;
      }
      lines.put(w, e.getValue());
      Double own = r.wireWidth().get(w);
      double cap = r.wireCap().getOrDefault(w, Double.POSITIVE_INFINITY);
      if (own != null) {
        widths.put(w, own);
      } else {
        // (the least it has anywhere: it may be cut where areas begin)
        double least = Double.POSITIVE_INFINITY;
        for (double[] p : e.getValue()) {
          least = Math.min(least, rules.cappedIn(r.widthNet().getOrDefault(w, net), layer, rules.local() ? rules.maskAt(p[0], p[1], layer) : 0L, cap));
        }
        widths.put(w, least);
      }
      for (List<double[]> poly : r.teardrops().getOrDefault(w, List.of())) {
        if (poly.size() >= 5) {
          shapes.add(new Fanout.Shape(Geo.buffer(Geo.polygon(poly.subList(0, 5)), 0.0), net, layer));
        }
      }
    }
    Stitch.Result st = Stitch.stitch(full, lines, r.wireNet(), r.wireLayer(), widths, main, shapes, r.vias(), next);
    if (!st.said().isEmpty()) {
      System.err.println("main vias: " + st.said());
    }
    List<Pad> more = new ArrayList<>(st.vias());
    if (more.isEmpty()) {
      return r;
    }
    List<LastCheck.Fault> had = LastCheck.faults(given, r);
    Map<Integer, Integer> open = LastCheck.open(given, r);
    List<Pour> pours = new ArrayList<>(given.pours);
    pours.addAll(given.loosePours);
    while (!more.isEmpty()) {
      LastTry.Drawn t = with(r, more);
      Set<Pad> out = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
      List<LastCheck.Fault> fresh = LastCheck.fresh(had, LastCheck.faults(given, t));
      for (LastCheck.Fault f : fresh) {
        System.err.println("main vias: broken by one: " + f.said(given));
        for (Pad v : more) { // (the nearest of its nets)
          if ((v.netId == f.a() || v.netId == f.b()) && Geo.hypot(v.centre()[0] - f.at()[0], v.centre()[1] - f.at()[1]) < 2.0 * v.radius + rules.widestAny()) {
            out.add(v);
          }
        }
      }
      for (int net : LastCheck.parted(open, LastCheck.open(given, t))) {
        System.err.println("main vias: parted by them: the plane of " + given.netNames.getOrDefault(net, "net " + net));
        for (Pad v : more) {
          if (v.netId != net && pours.stream().anyMatch(p -> p.net() == net && p.outline().contains(Geo.point(v.centre()[0], v.centre()[1])))) {
            out.add(v);
          }
        }
      }
      if (out.isEmpty()) {
        System.err.println("main vias: " + more.size() + " added");
        return fresh.isEmpty() ? t : r;
      }
      more.removeIf(out::contains);
    }
    return r;
  }

  private static LastTry.Drawn with(LastTry.Drawn r, List<Pad> more) {
    Board board = r.board().shallowCopy();
    board.pads = new ArrayList<>(board.pads);
    board.pads.addAll(more);
    List<Pad> vias = new ArrayList<>(r.vias());
    vias.addAll(more);
    return new LastTry.Drawn(
        board, r.polylines(), r.wireNet(), r.wireLayer(), r.wireCap(), r.wireWidth(), r.widthNet(), vias, r.teardrops());
  }
}
