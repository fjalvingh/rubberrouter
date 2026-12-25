package to.etc.rr;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.index.quadtree.Quadtree;
import to.etc.rr.board.Board;
import to.etc.rr.board.Locals;
import to.etc.rr.board.Pair;
import to.etc.rr.board.Pour;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;
import to.etc.rr.io.Ses;
import to.etc.rr.plan.Thin;
import to.etc.rr.realize.Drc;
import to.etc.rr.realize.LastCheck;

/**
 * T16 ({@code -Dwe.widen=false} off): the narrowed stretches of the wide nets made as wide as there is room for, when the
 * board is finished.
 *
 * <p>Before the routing a wide net is narrowed near each pad narrower than its trace ({@link Router#ends}), without
 * knowing what will come to lie there: nothing, often. That narrowing is needed while the routing is on (what is
 * routed past the pad must not count on room the wide end takes), and mostly not after it. So here each piece drawn
 * narrower than its net's class gets the width its place allows: the class's, or as much as every other net's copper,
 * the board's edge and the rules there leave. Nothing moves, and no piece gets narrower. A branch to parts that draw
 * little ({@link to.etc.rr.plan.Draws}: a divider's resistor, a small capacitor) stays as it is, and one to a single ball
 * of an area array gets the ball's width: more would only make them harder to solder and take the pours' room.
 *
 * <p>What comes of it is checked as a whole ({@link LastCheck}): a trace that breaks a rule, or lies in a pour it
 * parts, is left as it was. The pairs are left alone (their width is their impedance).
 */
public final class Widen {
  private Widen() {}

  /** On unless {@code -Dwe.widen=false} (the default since 2026-12-25). */
  public static final boolean ON = !"false".equals(System.getProperty("we.widen"));

  /** mm: a trace is looked at in pieces of at most this length: a narrow place narrows it there only. */
  static final double STEP = 0.25;

  /** mm: widths are given in steps of this, rounded down. */
  static final double GRAIN = 0.05;

  /** What was done: per trace its pieces with their widths (one it does not name is as it was), and the lengths (mm). */
  record Wider(Map<Integer, List<Piece>> pieces, double narrow, double full, double more) {}

  /** A stretch of a trace, and the width it is to have. */
  record Piece(List<double[]> line, double width) {}

  /** {@code r}, the routing of {@code given} (the board as read), widened; {@code r} itself where nothing was. */
  static RoutingResult apply(Board given, RoutingResult r) {
    long t0 = System.nanoTime();
    LastTry.Drawn was =
        new LastTry.Drawn(r.board, r.polylines, r.wireNet, r.wireLayer, r.wireCap, r.wireWidth, r.widthNet, r.vias, r.teardrops);
    LastTry.Drawn is = widened(given, was);
    System.err.println(String.format(Locale.ROOT, "widen: %.1f s", (System.nanoTime() - t0) / 1e9));
    if (is == was) {
      return r;
    }
    RoutingResult res = r.redrawn(r.board, is.polylines(), is.wireNet(), is.wireLayer(), r.vias, r.teardrops);
    res.wireCap = is.wireCap();
    res.wireWidth = is.wireWidth();
    res.widthNet = is.widthNet();
    res.wirePads = new LinkedHashMap<>(r.wirePads);
    res.wirePads.keySet().removeIf(w -> is.polylines().get(w) != r.polylines.get(w)); // (in pieces now)
    res.stats.timeTotal += (System.nanoTime() - t0) / 1e9;
    return res;
  }

  /** {@code r} widened and checked; {@code r} itself where nothing was. */
  public static LastTry.Drawn widened(Board given, LastTry.Drawn r) {
    List<LastCheck.Fault> had = null;
    Map<Integer, Integer> open = null;
    Set<Integer> leave = new HashSet<>();
    while (true) {
      Wider w = widen(given, r, leave);
      if (w.pieces().isEmpty()) {
        System.err.println(String.format(Locale.ROOT, "widen: %.1f mm of the wide nets narrower than what hangs on them asks, none with room for more", w.narrow()));
        return r;
      }
      if (had == null) {
        had = LastCheck.faults(given, r);
        open = LastCheck.open(given, r);
      }
      Map<Integer, Integer> from = new LinkedHashMap<>(); // (a piece's wire -> the wire it was)
      LastTry.Drawn t = with(r, w, from);
      Set<Integer> bad = new TreeSet<>();
      for (LastCheck.Fault f : LastCheck.fresh(had, LastCheck.faults(given, t))) {
        System.err.println("widen: broken by the pass: " + f.said(given));
        for (int x : new int[] {f.wireA(), f.wireB()}) {
          if (from.containsKey(x)) {
            bad.add(from.get(x));
          }
        }
      }
      List<Pour> pours = new ArrayList<>(given.pours);
      pours.addAll(given.loosePours);
      for (int net : LastCheck.parted(open, LastCheck.open(given, t))) {
        System.err.println("widen: parted by the pass: the plane of " + given.netNames.getOrDefault(net, "net " + net));
        for (int x : w.pieces().keySet()) {
          int layer = r.wireLayer().get(x);
          if (r.wireNet().get(x) != net
              && pours.stream().anyMatch(p -> p.net() == net && p.layer() == layer && p.outline().intersects(Geo.line(r.polylines().get(x))))) {
            bad.add(x);
          }
        }
      }
      if (bad.isEmpty()) {
        System.err.println(
            String.format(
                Locale.ROOT, "widen: %.1f mm of the wide nets narrower than what hangs on them asks: %.1f mm now as wide as that, %.1f mm wider than before", w.narrow(), w.full(), w.more()));
        return t;
      }
      if (!leave.addAll(bad)) {
        System.err.println("widen: WARNING: the routing is left as it was, the pass breaks a rule or parts a plane each time");
        return r;
      }
    }
  }

  /** The routing with the pieces: the first of a trace keeps its number (and with it its teardrops), the others get new ones. */
  private static LastTry.Drawn with(LastTry.Drawn r, Wider w, Map<Integer, Integer> from) {
    Map<Integer, List<double[]>> lines = new LinkedHashMap<>(r.polylines());
    Map<Integer, Integer> nets = new LinkedHashMap<>(r.wireNet());
    Map<Integer, Integer> layers = new LinkedHashMap<>(r.wireLayer());
    Map<Integer, Double> widths = new LinkedHashMap<>(r.wireWidth());
    Map<Integer, Double> caps = new LinkedHashMap<>(r.wireCap());
    Map<Integer, Integer> as = new LinkedHashMap<>(r.widthNet());
    int next = 0;
    for (int x : lines.keySet()) {
      next = Math.max(next, x + 1);
    }
    for (var e : w.pieces().entrySet()) {
      int x = e.getKey();
      caps.remove(x);
      as.remove(x);
      int k = x;
      for (Piece p : e.getValue()) {
        lines.put(k, p.line());
        nets.put(k, r.wireNet().get(x));
        layers.put(k, r.wireLayer().get(x));
        widths.put(k, p.width());
        from.put(k, x);
        k = next++;
      }
    }
    return new LastTry.Drawn(r.board(), lines, nets, layers, caps, widths, as, r.vias(), r.teardrops());
  }

  /** The pieces of the wide nets' traces that can be wider, but those of the traces {@code leave}. */
  static Wider widen(Board given, Ses.Routed r, Set<Integer> leave) {
    Rules rules = r.board().rules;
    Rules full = rules; // (the rules without the narrowing the router made: a pad's end, a part's neck)
    if (rules.local()) {
      full = rules.copy();
      full.locals = rules.locals.copy();
      full.locals.ends.clear();
      full.locals.necks.clear();
    }
    Set<Integer> not = new HashSet<>();
    for (Pair p : given.pairs) {
      not.add(p.p());
      not.add(p.n());
    }
    Board board = LastCheck.board(given, r);
    Map<Integer, Map<Integer, Double>> enough = Thin.enough(given, Thin.pieces(r, r.board()), r.vias());
    double edge = rules.outlineInset() - rules.baseWidth() / 2.0;
    Geometry rim = board.outline.getBoundary();
    Map<Integer, List<Piece>> out = new LinkedHashMap<>();
    double narrow = 0.0;
    double whole = 0.0;
    double more = 0.0;
    for (int layer = 0; layer < board.layers.size(); layer++) {
      List<Integer> wide = new ArrayList<>();
      Quadtree drawn = new Quadtree();
      double[] widest = {rules.baseWidth()};
      for (int w : new TreeSet<>(r.polylines().keySet())) {
        Integer on = r.wireLayer().get(w);
        Integer net = r.wireNet().get(w);
        if (on == null || on != layer || net == null || r.polylines().get(w).size() < 2) {
          continue;
        }
        for (LastCheck.Piece p : LastCheck.pieces(rules, r, w, layer)) {
          drawn.insert(p.line().getEnvelopeInternal(), p);
          widest[0] = Math.max(widest[0], 2.0 * p.half());
        }
        if (rules.width(net) > rules.baseWidth() + 1e-9 && !not.contains(net) && !leave.contains(w)) {
          wide.add(w);
        }
      }
      if (wide.isEmpty()) {
        continue;
      }
      // (the widest nets first: what is widened is in the way of the next)
      wide.sort((a, b) -> {
        int c = Double.compare(rules.width(r.wireNet().get(b)), rules.width(r.wireNet().get(a)));
        return c != 0 ? c : Integer.compare(a, b);
      });
      Drc.Fixed fixed = Drc.fixed(board, layer);
      for (int w : wide) {
        int net = r.wireNet().get(w);
        int as = r.widthNet().getOrDefault(w, net);
        double cap = r.wireCap().getOrDefault(w, Double.POSITIVE_INFINITY);
        Double own = r.wireWidth().get(w);
        List<double[]> line = rules.split(Map.of(w, r.polylines().get(w)), layer).get(w); // (as Thin.pieces has it)
        Map<Integer, Double> need = enough.getOrDefault(w, Map.of());
        List<Piece> pieces = new ArrayList<>();
        List<double[]> now = new ArrayList<>(List.of(line.get(0)));
        double width = Double.NaN;
        boolean any = false;
        for (int s = 0; s + 1 < line.size(); s++) {
          double[] a = line.get(s);
          double[] b = line.get(s + 1);
          double length = Geo.hypot(b[0] - a[0], b[1] - a[1]);
          if (length < 1e-9) {
            continue;
          }
          long mask = rules.local() ? rules.maskAt((a[0] + b[0]) / 2.0, (a[1] + b[1]) / 2.0, layer) : 0L;
          double had = own != null ? own : rules.cappedIn(as, layer, mask, cap);
          double most = Math.min(full.drawnIn(net, layer, mask), Math.floor(need.getOrDefault(s, Double.POSITIVE_INFINITY) / GRAIN + 1e-9) * GRAIN);
          int n = had < most - GRAIN / 2.0 ? (int) Math.ceil(length / STEP - 1e-9) : 1;
          for (int i = 0; i < n; i++) {
            double[] p = at(a, b, (double) i / n);
            double[] q = at(a, b, (double) (i + 1) / n);
            double is = had;
            if (had < most - GRAIN / 2.0) {
              narrow += length / n;
              double room = 2.0 * room(rules, fixed, drawn, widest[0], rim, edge, net, layer, p, q, most / 2.0);
              is = room >= most - 1e-6 ? most : Math.max(had, Math.floor(room / GRAIN + 1e-9) * GRAIN);
              if (is < had + GRAIN / 2.0) {
                is = had;
              } else {
                any = true;
                more += length / n;
                whole += is == most ? length / n : 0.0;
              }
            }
            if (Double.isNaN(width)) {
              width = is;
            } else if (Math.abs(is - width) > 1e-9) {
              now.add(p);
              pieces.add(new Piece(clean(now), width));
              now = new ArrayList<>(List.of(p));
              width = is;
            } else if (i == 0) {
              now.add(p);
            }
          }
        }
        now.add(line.get(line.size() - 1));
        pieces.add(new Piece(clean(now), width));
        if (!any) {
          continue;
        }
        out.put(w, pieces);
        for (Piece p : pieces) {
          for (int k = 0; k + 1 < p.line().size(); k++) {
            double[] a = p.line().get(k);
            double[] b = p.line().get(k + 1);
            LineString l = Geo.line(a, b);
            drawn.insert(l.getEnvelopeInternal(), new LastCheck.Piece(w, net, l, p.width() / 2.0, Rules.side(net, Locals.TRACK, layer, in(rules, a, b, p.width() / 2.0, layer))));
          }
          widest[0] = Math.max(widest[0], p.width());
        }
      }
    }
    return new Wider(out, narrow, whole, more);
  }

  /** The half width, at most {@code half}, that a trace of {@code net} from {@code a} to {@code b} may have for what lies round it. */
  private static double room(
      Rules rules, Drc.Fixed fixed, Quadtree drawn, double widest, Geometry rim, double edge, int net, int layer, double[] a, double[] b, double half) {
    LineString l = Geo.line(a, b);
    Locals.Side side = Rules.side(net, Locals.TRACK, layer, in(rules, a, b, half, layer));
    double best = Math.min(half, l.distance(rim) - edge);
    if (!fixed.copper().isEmpty()) {
      for (int c : fixed.tree().dwithin(l, fixed.far() + half)) {
        Drc.Copper o = fixed.copper().get(c);
        if (o.net() < 0 || o.net() != net) {
          best = Math.min(best, LastCheck.to(l, o) - Drc.need(rules, side, o.side(), o.own()));
        }
      }
    }
    Envelope e = l.getEnvelopeInternal();
    e.expandBy(half + rules.widestAny() + rules.margin + widest / 2.0);
    for (Object x : drawn.query(e)) {
      LastCheck.Piece o = (LastCheck.Piece) x;
      if (o.net() != net && e.intersects(o.line().getEnvelopeInternal())) {
        best = Math.min(best, l.distance(o.line()) - o.half() - rules.pair(side, o.side()));
      }
    }
    return best;
  }

  private static long[] in(Rules rules, double[] a, double[] b, double half, int layer) {
    return rules.local() ? rules.locals.ofSegment(a, b, half, layer) : new long[] {0L, 0L};
  }

  private static double[] at(double[] a, double[] b, double t) {
    return t <= 0.0 ? a : t >= 1.0 ? b : new double[] {a[0] + t * (b[0] - a[0]), a[1] + t * (b[1] - a[1])};
  }

  /** Without a point twice. */
  private static List<double[]> clean(List<double[]> line) {
    List<double[]> out = new ArrayList<>();
    for (double[] p : line) {
      if (out.isEmpty() || Geo.hypot(p[0] - out.get(out.size() - 1)[0], p[1] - out.get(out.size() - 1)[1]) > 1e-9) {
        out.add(p);
      }
    }
    return out;
  }
}
