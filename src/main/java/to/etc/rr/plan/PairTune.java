package to.etc.rr.plan;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.LineString;
import to.etc.rr.board.Board;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;

/**
 * The skew of a pair laid as one (T8 step 5; {@code -Dwe.pairs.tune}, on with pairs): where the two
 * traces of a pair differ in length by more than the pair's limit, the shorter is lengthened by
 * a meander on a straight stretch of it, as many bumps outward (away from its partner) as needed,
 * each as high as makes the two lengths equal. A bump goes where its copper keeps the clearance
 * from all other copper of the finished routing: the traces and teardrops of other nets, the pads,
 * the vias, the keepouts and the board's edge. Where no stretch has the room, the pair stays as it
 * is (its skew reported).
 */
public final class PairTune {
  private PairTune() {}

  /** Whether the skew is tuned ({@code -Dwe.pairs.tune}, on). */
  public static final boolean ON = !"false".equals(System.getProperty("we.pairs.tune"));

  /** mm: the highest bump. */
  static final double MOST_HIGH = Double.parseDouble(System.getProperty("we.pairs.tune.high", "1.0"));

  /** mm: the lowest bump worth drawing (a lower one is no meander). */
  static final double LEAST_HIGH = 0.1;

  /** Bumps on one stretch, at most. */
  static final int MOST_BUMPS = 12;

  /** mm: the step along a stretch at which a place for the bumps is tried. */
  static final double STEP = 0.05;

  /**
   * Whether a bump's corners are rounded ({@code -Dwe.pairs.tune.round}, on): each of its four corners
   * a quarter circle of radius half the legs' pitch (or half the bump's height where that is less), so
   * the tops and the turns between bumps are half circles. Off: square bumps.
   */
  static final boolean ROUND = !"false".equals(System.getProperty("we.pairs.tune.round"));

  /**
   * Whether a meander has low and long bumps, as many as that takes, and stands as near as it can to
   * where the two lengths come apart ({@code -Dwe.pairs.tune.low}, on). Off: as few and as high
   * bumps as fit, on the first stretch with the room.
   */
  static final boolean LOW = !"false".equals(System.getProperty("we.pairs.tune.low"));

  /** How high a low bump is at most, in gaps of the pair; and how long, in widths of its trace. */
  static final double LOW_HIGH = 2.0;

  static final double LOW_LONG = 3.0;

  /** Straight pieces a rounded corner (a quarter circle) is drawn with (the session writes them as arcs: {@code io.Arcs}). */
  static final int ARC_PIECES = 8;

  /**
   * The length of a net's traces among {@code wires}.
   */
  static double length(List<Integer> wires, Map<Integer, List<double[]>> lines) {
    double sum = 0.0;
    for (int w : wires) {
      List<double[]> l = lines.get(w);
      for (int i = 0; i + 1 < l.size(); i++) {
        sum += Math.hypot(l.get(i + 1)[0] - l.get(i)[0], l.get(i + 1)[1] - l.get(i)[1]);
      }
    }
    return sum;
  }

  /**
   * Lengthens the shorter of a pair's two nets by {@code by} mm: one of {@code shortWires} (the wires
   * of the pair's width) gets the bumps. {@code partner}: the other net's wires. Returns how much
   * was added (0 where nothing fits). A skew too small for one bump of the lowest height ({@link
   * #LEAST_HIGH}) gets one of that height when what it adds too much is within {@code limit} (a skew
   * between the limit and twice the lowest height was never tuned before: mainboard ETH_TRD2 at
   * 0.165 mm, limit 0.15, 2026-12-12). {@code arises}: where along the pair the two lengths come apart, or
   * null where that is not known.
   */
  static double lengthen(
      Board given,
      int net,
      int other,
      double width,
      double clearance,
      double skew,
      double limit,
      List<Integer> shortWires,
      List<Integer> partner,
      Map<Integer, List<double[]>> lines,
      Map<Integer, Integer> wireNet,
      Map<Integer, Integer> wireLayer,
      Map<Integer, Double> widths,
      Map<Integer, List<List<double[]>>> drops,
      List<Pad> vias,
      Arises arises) {
    if (LOW && Boolean.getBoolean("we.pairs.debug")) {
      // (for the log: what the high bumps on the first stretch with room would have been here)
      lengthen(false, given, net, other, width, clearance, skew, limit, shortWires, partner, new java.util.HashMap<>(lines), wireNet, wireLayer, widths, drops, vias, arises);
    }
    return lengthen(LOW, given, net, other, width, clearance, skew, limit, shortWires, partner, lines, wireNet, wireLayer, widths, drops, vias, arises);
  }

  /** The same, with low and long bumps where the lengths come apart ({@link #LOW}) or not. */
  static double lengthen(
      boolean lowOnes,
      Board given,
      int net,
      int other,
      double width,
      double clearance,
      double skew,
      double limit,
      List<Integer> shortWires,
      List<Integer> partner,
      Map<Integer, List<double[]>> lines,
      Map<Integer, Integer> wireNet,
      Map<Integer, Integer> wireLayer,
      Map<Integer, Double> widths,
      Map<Integer, List<List<double[]>>> drops,
      List<Pad> vias,
      Arises arises) {
    Rules rules = given.rules;
    double by = skew < 2.0 * LEAST_HIGH && 2.0 * LEAST_HIGH - skew <= limit ? 2.0 * LEAST_HIGH : skew;
    // legs apart by a trace and its clearance (to itself, a hair more)
    double s = width + clearance + 1e-3;
    // the net's own pads and vias: a bump on them KiCad does not count (a trace inside its pad or via
    // counts straight from the centre, CadLength): mainboard ETH_TRD0 met at J1601-10, 1.5 mm across,
    // its first bump inside the pad, 0.31 mm short
    List<Pad> own = new ArrayList<>();
    for (Pad q : given.pads) {
      if (q.netId == net) {
        own.add(q);
      }
    }
    for (Pad q : vias) {
      if (q.netId == net) {
        own.add(q);
      }
    }
    for (Shape shape : lowOnes ? low(by, width, clearance) : tall(by, s)) {
      int n = shape.n();
      double wide = shape.wide();
      double h0 = by / (2.0 * n);
      // rounded: the corners' radius, and the height that makes up for the length the arcs cut off
      // (the added length grows by 2 n a mm of height while the radius stays: solved in one step)
      double r = ROUND ? Math.min(s / 2.0, h0 / 2.0) : 0.0;
      double h = h0;
      if (r > 0.0) {
        h = h0 + (by - added(bumps(new double[] {0, 0}, new double[] {1, 0}, new double[] {0, 1}, wide, n, wide, h0, r), wide, n)) / (2.0 * n);
        if (h > MOST_HIGH + 1e-9 && n < MOST_BUMPS) {
          continue;
        }
      }
      double span = (2 * n - 1) * wide; // (n bumps, n - 1 gaps)
      List<Place> places = new ArrayList<>();
      for (int w : shortWires) {
        List<double[]> l = lines.get(w);
        double along = 0.0;
        for (int i = 0; i + 1 < l.size(); i++) {
          double[] a = l.get(i);
          double[] b = l.get(i + 1);
          double len = Math.hypot(b[0] - a[0], b[1] - a[1]);
          // (a stretch's ends stay clear, by s: where it bends, its partner bends too)
          for (double t = s; t + span <= len - s + 1e-9; t += STEP) {
            places.add(new Place(w, i, t, arises == null || !lowOnes ? 0.0 : arises.uneven(w, along + t + span / 2.0)));
          }
          along += len;
        }
      }
      // (a stable sort: places as good as each other in the order of the wires)
      places.sort(java.util.Comparator.comparingDouble(Place::uneven));
      Map<List<Integer>, List<Geometry>> nears = new java.util.HashMap<>();
      for (Place place : places) {
        int w = place.wire();
        int i = place.piece();
        List<double[]> l = lines.get(w);
        int layer = wireLayer.get(w);
        double[] a = l.get(i);
        double[] b = l.get(i + 1);
        double len = Math.hypot(b[0] - a[0], b[1] - a[1]);
        double[] u = {(b[0] - a[0]) / len, (b[1] - a[1]) / len};
        double[] v = outward(a, b, u, partner, lines, wireLayer, layer);
        if (v == null) {
          continue;
        }
        List<Geometry> near = nears.get(List.of(w, i));
        if (near == null) {
          // (no wide trace is left when the skew is tuned: every pair is split or taken out by then)
          near = near(given, net, layer, a, b, h + width + clearance + 1.0, lines, wireNet, wireLayer, widths, Map.of(), drops, vias, rules, w, true);
          // the wire's own other stretches, as far from a bump as its legs are from each other: the
          // shorter trace is the one inside the turns, where outward points into the turn, and a
          // bump that reached the stretch before or after would short the length it adds. (Their
          // ends flat: a round end at this stretch's own end would reach along the stretch itself,
          // past the margin, and move every meander for nothing.)
          if (i >= 1) {
            near.add(ownStretch(l.subList(0, i + 1), width / 2.0 + clearance));
          }
          if (i + 2 < l.size()) {
            near.add(ownStretch(l.subList(i + 1, l.size()), width / 2.0 + clearance));
          }
          nears.put(List.of(w, i), near);
        }
        List<double[]> bumps = bumps(a, u, v, place.t(), n, wide, h, r);
        LineString path = Geo.line(bumps);
        if (!fits(given, path, width, clearance, layer, near, rules) || onOwn(path, own, layer)) {
          continue;
        }
        if (Boolean.getBoolean("we.pairs.debug")) {
          double before = 0.0;
          for (int k = 0; k < i; k++) {
            before += Math.hypot(l.get(k + 1)[0] - l.get(k)[0], l.get(k + 1)[1] - l.get(k)[1]);
          }
          System.out.println(String.format(java.util.Locale.ROOT,
              "meander%s: net %d, skew %.3f, width %.3f, gap %.3f: %d bumps %.3f high, %.3f long, at %.3f, %.3f on layer %d; ",
              lowOnes ? " low" : "", net, skew, width, clearance, n, h, wide, a[0] + u[0] * place.t(), a[1] + u[1] * place.t(), layer)
              + (arises == null ? "" : arises.said(w, before + place.t() + span / 2.0)));
        }
        List<double[]> out = new ArrayList<>(l.subList(0, i + 1));
        out.addAll(bumps);
        out.addAll(l.subList(i + 1, l.size()));
        lines.put(w, out);
        return r > 0.0 ? added(bumps, wide, n) : 2.0 * n * h;
      }
    }
    return 0.0;
  }

  /** A meander's shape: {@code n} bumps, each and the gaps between them {@code wide} mm along the trace, middle to middle of its legs. */
  private record Shape(int n, double wide) {}

  /** A place for a meander: {@code t} mm along piece {@code piece} of {@code wire}; {@code uneven}: {@link Arises#uneven}. */
  private record Place(int wire, int piece, double t, double uneven) {}

  /** The shapes that add {@code by} mm, the fewest and so the highest bumps first, their legs {@code s} apart. */
  private static List<Shape> tall(double by, double s) {
    List<Shape> out = new ArrayList<>();
    for (int n = Math.max(1, (int) Math.ceil(by / (2.0 * MOST_HIGH) - 1e-9)); n <= MOST_BUMPS && by / (2.0 * n) >= LEAST_HIGH; n++) {
      out.add(new Shape(n, s));
    }
    return out;
  }

  /**
   * The shapes that add {@code by} mm, low and long bumps first ({@link #LOW}): so many that none is
   * higher than twice the pair's gap, each three trace widths long; then the same with the legs as
   * near as the rule lets them; then fewer and higher ones, each number both ways; last, where
   * nothing had the room to its side, still lower ones. Every shape of {@link #tall} is among them.
   */
  private static List<Shape> low(double by, double width, double clearance) {
    double s = width + clearance + 1e-3;
    double wide = Math.max(s, LOW_LONG * width);
    int most = Math.min(MOST_BUMPS, Math.max(1, (int) Math.ceil(by / (2.0 * Math.max(LEAST_HIGH, LOW_HIGH * clearance)) - 1e-9)));
    List<Shape> out = new ArrayList<>();
    for (int n = most; n >= 1; n--) {
      if (by / (2.0 * n) < LEAST_HIGH || by / (2.0 * n) > MOST_HIGH && n < MOST_BUMPS) {
        continue;
      }
      if (wide > s) {
        out.add(new Shape(n, wide));
      }
      out.add(new Shape(n, s));
    }
    for (int n = most + 1; n <= MOST_BUMPS && by / (2.0 * n) >= LEAST_HIGH; n++) {
      out.add(new Shape(n, s));
    }
    return out;
  }

  /**
   * Where along a pair its lengths come apart: at every place along the shorter side, how much
   * longer the other side is from the pair's one end up to there. A meander is best where that
   * difference arises: before it and after it the two signals then run level.
   */
  static final class Arises {
    /** mm: the step at which the two sides are compared. */
    private static final double FINE = 0.1;

    private final double by;
    private final Map<Integer, Double> start = new java.util.HashMap<>(); // wire -> mm along the shorter side
    private final List<double[]> at = new ArrayList<>(); // {mm along, difference, sum of |difference| so far, sum of |difference - by| so far}

    /**
     * {@code shorter}, {@code longer}: the two sides' wires from the pair's one end to the other, a
     * list for each layer it runs on in turn, each wire's points in that order. {@code before}: how
     * much longer the longer side is already where these begin (its lead to the pad); {@code by}: in
     * all.
     */
    Arises(List<List<Integer>> shorter, List<List<Integer>> longer, double before, double by, Map<Integer, List<double[]>> lines) {
      this.by = by;
      double x = 0.0;
      double y = 0.0;
      for (int k = 0; k < shorter.size(); k++) {
        List<double[]> partner = new ArrayList<>();
        for (int w : longer.get(k)) {
          partner.addAll(lines.get(w));
        }
        double on = 0.0; // (mm along the partner on this layer: never back)
        for (int w : shorter.get(k)) {
          start.put(w, x);
          List<double[]> l = lines.get(w);
          for (int i = 0; i + 1 < l.size(); i++) {
            double[] a = l.get(i);
            double[] b = l.get(i + 1);
            double len = Math.hypot(b[0] - a[0], b[1] - a[1]);
            int steps = Math.max(1, (int) Math.ceil(len / FINE));
            for (int m = 1; m <= steps; m++) {
              double f = (double) m / steps;
              on = Math.max(on, beside(partner, a[0] + f * (b[0] - a[0]), a[1] + f * (b[1] - a[1])));
              add(x + f * len, before + y + on - (x + f * len));
            }
            x += len;
          }
        }
        for (int i = 0; i + 1 < partner.size(); i++) {
          y += Math.hypot(partner.get(i + 1)[0] - partner.get(i)[0], partner.get(i + 1)[1] - partner.get(i)[1]);
        }
      }
    }

    private void add(double x, double d) {
      double[] last = at.isEmpty() ? new double[4] : at.get(at.size() - 1);
      double dx = x - last[0];
      at.add(new double[] {x, d, last[2] + dx * Math.abs(d), last[3] + dx * Math.abs(d - by)});
    }

    /** How far along {@code line} its point nearest to (px, py) is. */
    private static double beside(List<double[]> line, double px, double py) {
      double best = Double.POSITIVE_INFINITY;
      double where = 0.0;
      double sum = 0.0;
      for (int i = 0; i + 1 < line.size(); i++) {
        double[] a = line.get(i);
        double[] b = line.get(i + 1);
        double dx = b[0] - a[0];
        double dy = b[1] - a[1];
        double len = Math.hypot(dx, dy);
        double f = len < 1e-12 ? 0.0 : Math.max(0.0, Math.min(1.0, ((px - a[0]) * dx + (py - a[1]) * dy) / (len * len)));
        double d = Math.hypot(a[0] + f * dx - px, a[1] + f * dy - py);
        if (d < best - 1e-9) {
          best = d;
          where = sum + f * len;
        }
        sum += len;
      }
      return where;
    }

    /**
     * How uneven the pair runs with its meander's middle {@code t} mm along {@code wire}: the
     * difference of the two lengths up to a place, added up over all places (mm times mm).
     */
    double uneven(int wire, double t) {
      Double from = start.get(wire);
      return from == null || at.isEmpty() ? Double.MAX_VALUE : uneven(from + t);
    }

    private double uneven(double x) {
      int lo = 0;
      int hi = at.size() - 1;
      while (lo < hi) {
        int mid = (lo + hi) >>> 1;
        if (at.get(mid)[0] < x) {
          lo = mid + 1;
        } else {
          hi = mid;
        }
      }
      return at.get(lo)[2] + at.get(at.size() - 1)[3] - at.get(lo)[3];
    }

    /** For the log: the mean difference along the pair with the meander there, at the best place whatever is in the way, and without it. */
    String said(int wire, double t) {
      double best = Double.POSITIVE_INFINITY;
      double where = 0.0;
      for (double[] p : at) {
        double u = uneven(p[0]);
        if (u < best) {
          best = u;
          where = p[0];
        }
      }
      double all = at.isEmpty() ? 1.0 : at.get(at.size() - 1)[0];
      return String.format(java.util.Locale.ROOT, "%.1f mm along of %.1f, best at %.1f; mean difference %.3f mm, at best %.3f, with none %.3f",
          start.getOrDefault(wire, Double.NaN) + t, all, where, uneven(wire, t) / all, best / all, at.isEmpty() ? 0.0 : at.get(at.size() - 1)[2] / all);
    }
  }

  /** {@code points} grown by {@code d} to the sides and not past its two ends. */
  private static Geometry ownStretch(List<double[]> points, double d) {
    return Geo.buffer(
        Geo.line(points),
        d,
        Geo.QUAD_SEGS,
        org.locationtech.jts.operation.buffer.BufferParameters.CAP_FLAT,
        org.locationtech.jts.operation.buffer.BufferParameters.JOIN_ROUND,
        5.0);
  }

  /** Whether {@code path} (a meander's bumps) touches copper of its own net on {@code layer}. */
  private static boolean onOwn(LineString path, List<Pad> own, int layer) {
    for (Pad q : own) {
      if (q.on(layer) && path.intersects(q.shape)) {
        return true;
      }
    }
    return false;
  }

  /**
   * The length {@code bumps} adds to the stretch they replace: from {@code r} before the first leg to
   * {@code r} after the last, {@code (2n - 1) s + 2r} along the stretch.
   */
  static double added(List<double[]> bumps, double s, int n) {
    double sum = 0.0;
    for (int i = 0; i + 1 < bumps.size(); i++) {
      sum += Math.hypot(bumps.get(i + 1)[0] - bumps.get(i)[0], bumps.get(i + 1)[1] - bumps.get(i)[1]);
    }
    double[] f = bumps.get(0);
    double[] l = bumps.get(bumps.size() - 1);
    return sum - Math.hypot(l[0] - f[0], l[1] - f[1]);
  }

  /**
   * The bumps' points: from {@code t} along the stretch, out by h, along s, back, along s, ... With
   * {@code r > 0} each corner is a quarter circle of radius r (the first starting r before t, the last
   * ending r after the last leg; r at most s / 2 and h / 2).
   */
  static List<double[]> bumps(double[] a, double[] u, double[] v, double t, int n, double s, double h, double r) {
    List<double[]> out = new ArrayList<>();
    for (int k = 0; k < n; k++) {
      double t0 = t + 2 * k * s;
      double t1 = t0 + s;
      if (r <= 0.0) {
        out.add(at(a, u, v, t0, 0));
        out.add(at(a, u, v, t0, h));
        out.add(at(a, u, v, t1, h));
        out.add(at(a, u, v, t1, 0));
        continue;
      }
      // (in the stretch's frame: x along u, y along v; each corner from its first point to its last,
      // round its centre; a corner's start equal to the last point drawn is not drawn twice)
      corner(out, a, u, v, t0 - r, r, -Math.PI / 2, 0.0, r);
      corner(out, a, u, v, t0 + r, h - r, Math.PI, Math.PI / 2, r);
      corner(out, a, u, v, t1 - r, h - r, Math.PI / 2, 0.0, r);
      corner(out, a, u, v, t1 + r, r, Math.PI, 3 * Math.PI / 2, r);
    }
    return out;
  }

  /** Appends the quarter circle round (cx, cy) (the stretch's frame) from angle {@code from} to {@code to}. */
  private static void corner(List<double[]> out, double[] a, double[] u, double[] v, double cx, double cy, double from, double to, double r) {
    for (int i = 0; i <= ARC_PIECES; i++) {
      double th = from + (to - from) * i / ARC_PIECES;
      double[] p = at(a, u, v, cx + r * Math.cos(th), cy + r * Math.sin(th));
      if (!out.isEmpty()) {
        double[] q = out.get(out.size() - 1);
        if (Math.abs(q[0] - p[0]) < 1e-9 && Math.abs(q[1] - p[1]) < 1e-9) {
          continue;
        }
      }
      out.add(p);
    }
  }

  /** The point x along u and y along v from a. */
  private static double[] at(double[] a, double[] u, double[] v, double x, double y) {
    return new double[] {a[0] + u[0] * x + v[0] * y, a[1] + u[1] * x + v[1] * y};
  }

  /** The side of the stretch a to b away from the partner's traces on its layer, or null if none is near. */
  private static double[] outward(double[] a, double[] b, double[] u, List<Integer> partner, Map<Integer, List<double[]>> lines, Map<Integer, Integer> wireLayer, int layer) {
    double[] left = {-u[1], u[0]};
    double[] m = {(a[0] + b[0]) / 2.0, (a[1] + b[1]) / 2.0};
    double dl = Double.POSITIVE_INFINITY;
    double dr = Double.POSITIVE_INFINITY;
    for (int w : partner) {
      if (wireLayer.get(w) != layer) {
        continue;
      }
      LineString pl = Geo.line(lines.get(w));
      dl = Math.min(dl, pl.distance(Geo.point(m[0] + left[0] * 0.05, m[1] + left[1] * 0.05)));
      dr = Math.min(dr, pl.distance(Geo.point(m[0] - left[0] * 0.05, m[1] - left[1] * 0.05)));
    }
    if (Double.isInfinite(dl)) {
      return null;
    }
    return dl > dr ? left : new double[] {-left[0], -left[1]};
  }

  /**
   * The copper near a stretch that a bump must keep its clearance from, each grown by that
   * clearance and its own half-width: the traces of other nets on the layer (and the net's own
   * other wires, so a bump does not run into them), the teardrops, pads and vias of other nets.
   * {@code wides}: the wide nets of the pairs not yet split, by net, each drawn as it was routed.
   */
  private static List<Geometry> near(
      Board given,
      int net,
      int layer,
      double[] a,
      double[] b,
      double reach,
      Map<Integer, List<double[]>> lines,
      Map<Integer, Integer> wireNet,
      Map<Integer, Integer> wireLayer,
      Map<Integer, Double> widths,
      Map<Integer, PairNets.Fat> wides,
      Map<Integer, List<List<double[]>>> drops,
      List<Pad> vias,
      Rules rules,
      int self,
      boolean ownBlocks) {
    Envelope env = new Envelope(a[0], b[0], a[1], b[1]);
    env.expandBy(reach);
    List<Geometry> out = new ArrayList<>();
    for (var e : lines.entrySet()) {
      int w = e.getKey();
      if (w == self || wireLayer.get(w) != layer) {
        continue;
      }
      LineString l = Geo.line(e.getValue());
      if (!env.intersects(l.getEnvelopeInternal())) {
        continue;
      }
      int on = wireNet.get(w);
      if (on == net && !ownBlocks) {
        continue;
      }
      PairNets.Fat wide = wides.get(on);
      if (wide != null && !wide.necks().isEmpty()) {
        // another pair's wide trace, not yet split: narrow where it was routed narrow, in its necks'
        // cores (as PairCheck.breaks draws it; at its full width there it would refuse copper that
        // is clear of it)
        List<double[]> cut = PairNets.cutAt(e.getValue(), PairNets.neckShapes(wide, layer, true));
        for (int c = 0; c + 1 < cut.size(); c++) {
          double[] p = cut.get(c);
          double[] q = cut.get(c + 1);
          double wd = PairNets.wideAt(wide, new double[] {(p[0] + q[0]) / 2.0, (p[1] + q[1]) / 2.0}, layer);
          out.add(Geo.buffer(Geo.line(p, q), wd / 2.0 + rules.between(net, on)));
        }
      } else {
        double wd = widths.containsKey(w) ? widths.get(w) : rules.width(on);
        out.add(Geo.buffer(l, wd / 2.0 + (on == net ? 0.0 : rules.between(net, on))));
      }
      for (List<double[]> d : drops.getOrDefault(w, List.of())) {
        if (on != net && d.size() >= 4) {
          out.add(Geo.buffer(Geo.polygon(d), rules.between(net, on)));
        }
      }
    }
    for (Pad p : given.pads) {
      if (p.on(layer) && p.netId != net && env.intersects(p.shape.getEnvelopeInternal())) {
        out.add(Geo.buffer(p.shape, Math.max(rules.between(net, p.netId), rules.apart(p.netId, p.clearance))));
      }
    }
    for (Pad v : vias) {
      if (v.on(layer) && v.netId != net && env.intersects(v.shape.getEnvelopeInternal())) {
        // (what the via asks where its ring is narrow, the hole clearance: Rules.viaClearance)
        out.add(Geo.buffer(v.shape, Math.max(rules.between(net, v.netId), rules.apart(v.netId, rules.viaClearance(v)))));
      }
    }
    for (Obstacle o : given.obstacles) {
      if (o.on(layer) && env.intersects(o.shape.getEnvelopeInternal())) {
        out.add(Geo.buffer(o.shape, o.netId == net ? 0.0 : Math.max(rules.clearance(net), o.clearance)));
      }
    }
    return out;
  }

  /**
   * Whether copper of {@code net} on {@code layer} keeps its clearance from all other copper of the
   * routing as it stands (traces, teardrops, the given board's pads, vias, keepouts, the edge); the
   * net's own copper may touch it. For copper of a pair laid outside the room its routing kept.
   * {@code wides}: the wide nets of the pairs not yet split, by net.
   */
  public static boolean clear(
      Board given,
      Geometry copper,
      int net,
      int layer,
      Map<Integer, List<double[]>> lines,
      Map<Integer, Integer> wireNet,
      Map<Integer, Integer> wireLayer,
      Map<Integer, Double> widths,
      Map<Integer, PairNets.Fat> wides,
      Map<Integer, List<List<double[]>>> drops,
      List<Pad> vias) {
    if (copper.isEmpty()) {
      return true;
    }
    Envelope e = copper.getEnvelopeInternal();
    double[] a = {e.getMinX(), e.getMinY()};
    double[] b = {e.getMaxX(), e.getMaxY()};
    List<Geometry> near = near(given, net, layer, a, b, 1.0, lines, wireNet, wireLayer, widths, wides, drops, vias, given.rules, -1, false);
    // (0.5 um slack, as everywhere the pair's copper is checked)
    Geometry c = Geo.buffer(copper, -5e-4);
    if (c.isEmpty()) {
      return true;
    }
    if (given.outline != null && !given.outline.buffer(-given.rules.edgeClearanceOrDefault()).covers(c)) {
      return false;
    }
    for (Geometry g : near) {
      if (g.intersects(c)) {
        return false;
      }
    }
    return true;
  }

  private static boolean fits(Board given, LineString path, double width, double clearance, int layer, List<Geometry> near, Rules rules) {
    // (0.5 um thinner: the base of the bumps runs at exactly the gap along the partner, and the
    // buffers' polygons would overlap by a sliver; the clearances hold the margin)
    Geometry copper = Geo.buffer(path, width / 2.0 - 5e-4);
    if (given.outline != null && !given.outline.buffer(-rules.edgeClearanceOrDefault()).covers(copper)) {
      return false;
    }
    for (Geometry g : near) {
      if (g.intersects(copper)) {
        return false;
      }
    }
    return true;
  }
}
