package to.etc.rr.plan;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import to.etc.rr.board.Board;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pair;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;

/**
 * The two vias by which a pair that ends in the channel of a two-row part comes up to its pins ({@link
 * PairNets#channelPort}; {@code -Dwe.pairs.channelVias}). The pair runs under the near row and stops
 * between the rows; from there each of its nets goes by a lead to a via of its own beside the pins, and
 * by a short trace on the pins' layer to its pin. The places are sought here, all of it by the rules, and
 * laid as fixed copper before anything is routed: the vias to the planes, put down after it, find
 * their places round it. (Routed as nets of their own, as a port's leads are, the two found the channel taken by those
 * and went outside: the mainboard's ETH_TRD0 at J1603, under the far row to a via each beyond it and back.)
 */
final class Risers {
  private Risers() {}

  /**
   * One net's way from the pair to its pin.
   *
   * @param below from the via's centre to where the pair starts, on the pair's layer
   * @param above from the via's centre to the pin's, on the pin's layer, {@code aboveWidth} wide
   */
  record Riser(Pad pad, double[] via, int padLayer, List<double[]> below, List<double[]> above, double aboveWidth) {}

  /** P's and N's, the pair's layer there, the diameter and drill of the vias. */
  record Two(Riser p, Riser n, int layer, double viaD, double viaDrill, double cost) {}

  /** mm: the grid the vias are tried on. */
  static final double STEP = 0.1;

  /** mm: how far to either side of the pair's middle a via is tried. */
  static final double SIDE = 1.2;

  /** mm: what a via keeps from its own net's pin (no via in the pad's edge, where the solder would go). */
  static final double OFF_PAD = 0.05;

  /** mm: the price of taking the straight way between two pins of one plane net that face each other ({@link #lanes}). */
  static final double LANE = 1.0;

  /** Copper on some layers and what must stay how far from it. */
  private record Thing(Geometry shape, Set<Integer> layers, double need, double drill, double[] centre) {
    boolean on(int layer) {
      return layers == null || layers.contains(layer);
    }
  }

  /**
   * A riser, and its trace above up to the front of its pin ({@code open}); {@code length} with the price of the {@link
   * #lanes} it takes, a bit each in {@code taken}.
   */
  private record Try(Riser r, List<double[]> open, double length, long taken) {}

  /**
   * The best two for a pair that starts at {@code spot} facing {@code f} on {@code layer}, P's side of it
   * {@code half} to the left of {@code f} times {@code s}; null where the channel has no room for them.
   *
   * @param rect the copper the pair starts with, which the vias keep clear of
   */
  static Two find(
      Board board, List<Pad> pads, List<Obstacle> obstacles, Pair pair, Pad p, Pad n, double[] spot, double[] f, double s, double half, double width, double clearance, int layer, Geometry rect) {
    Rules rules = board.rules;
    double viaD = Math.max(rules.viaDiameter(pair.p()), rules.viaDiameter(pair.n()));
    double drill = Math.max(rules.viaDrill(pair.p()), rules.viaDrill(pair.n()));
    double asks = Math.max(rules.viaClearance(pair.p()), rules.viaClearance(pair.n()));
    double viaClear = asks > 0.0 ? Math.max(clearance, asks + rules.margin) : clearance;
    Geometry inside = board.outline == null ? null : board.outline.buffer(-rules.edgeClearanceOrDefault());
    List<Thing> things = new ArrayList<>();
    for (Pad q : pads) {
      if (q != p && q != n) {
        things.add(new Thing(q.shape, q.layers, Math.max(rules.apart(q.netId, q.clearance), clearance), q.isVia ? rules.viaDrill(q) : 0.0, q.centre()));
      }
    }
    for (Obstacle o : obstacles) {
      boolean copper = o.wired || o.copper || o.netId >= 0;
      things.add(new Thing(o.shape, o.layers, copper ? Math.max(rules.apart(o.netId, o.clearance), clearance) : rules.margin, o.viaDrill, o.viaDrill > 0.0 ? Geo.centroid(o.shape) : null));
    }
    List<Thing> lanes = lanes(board, pads, p, n, f);
    List<List<Try>> both = new ArrayList<>();
    for (Pad own : List.of(p, n)) {
      Pad other = own == p ? n : p;
      double side = own == p ? s * half : -s * half;
      both.add(tries(board, things, lanes, own, other, spot, f, side, width, clearance, viaClear, viaD, drill, layer, rect, inside));
    }
    Two best = null;
    double bestCost = Double.POSITIVE_INFINITY;
    double centres = Math.max(viaD + viaClear, drill + rules.holeToHole);
    for (Try a : both.get(0)) {
      if (both.get(1).isEmpty() || a.length() + both.get(1).get(0).length() - LANE >= bestCost) {
        break;
      }
      for (Try b : both.get(1)) {
        if (a.length() + b.length() - LANE * Long.bitCount(a.taken() & b.taken()) >= bestCost - 1e-9) {
          if (a.length() + b.length() - LANE >= bestCost - 1e-9) {
            break; // (the cheapest first; a way both take is paid once)
          }
          continue;
        }
        if (Long.bitCount(a.taken() | b.taken()) > 1) {
          continue; // (one such way at most: the pin beside it then goes to its plane on its outer side)
        }
        // (what the two differ in length has to be made up with a meander)
        double la = a.length() - LANE * Long.bitCount(a.taken());
        double lb = b.length() - LANE * Long.bitCount(b.taken());
        double cost = la + lb + Math.abs(la - lb) + LANE * Long.bitCount(a.taken() | b.taken());
        if (cost >= bestCost - 1e-9 || PairNets.dist(a.r().via(), b.r().via()) < centres - 1e-9) {
          continue;
        }
        double under = viaD / 2.0 + width / 2.0 + viaClear - 1e-9;
        double over = viaD / 2.0 + a.r().aboveWidth() / 2.0 + viaClear - 1e-9;
        double overB = viaD / 2.0 + b.r().aboveWidth() / 2.0 + viaClear - 1e-9;
        if (apart(a.r().below(), b.r().below()) < width + clearance - 1e-6
            || apart(a.r().below(), List.of(b.r().via())) < under
            || apart(b.r().below(), List.of(a.r().via())) < under
            || apart(a.open(), List.of(b.r().via())) < over
            || apart(b.open(), List.of(a.r().via())) < overB
            || apart(a.open(), b.open()) < (a.r().aboveWidth() + b.r().aboveWidth()) / 2.0 + clearance - 1e-6) {
          continue;
        }
        bestCost = cost;
        best = new Two(a.r(), b.r(), layer, viaD, drill, cost);
      }
    }
    return best;
  }

  /** One net's ways, up to three for each place of its via, the shortest first. */
  private static List<Try> tries(
      Board board, List<Thing> things, List<Thing> lanes, Pad own, Pad other, double[] spot, double[] f, double side, double width, double clearance, double viaClear, double viaD, double drill, int layer, Geometry rect, Geometry inside) {
    List<Try> out = new ArrayList<>();
    Rules rules = board.rules;
    double[] l = {-f[1], f[0]};
    double[] c = own.centre();
    int padLayer = -1;
    for (int k = 0; k < board.layers.size() && padLayer < 0; k++) {
      padLayer = own.on(k) && board.traces(k, own.netId) ? k : -1;
    }
    double aboveWidth = Math.min(width, PairNets.least(own) - 2.0 * rules.margin - 1e-4);
    if (padLayer < 0 || aboveWidth < PairNets.LEAST_LEAD) {
      return out;
    }
    double front = Double.NEGATIVE_INFINITY; // how far the pin reaches into the channel, from its centre
    for (Coordinate q : own.shape.getCoordinates()) {
      front = Math.max(front, (q.x - c[0]) * f[0] + (q.y - c[1]) * f[1]);
    }
    double[] start = {spot[0] + l[0] * side, spot[1] + l[1] * side};
    double back = (c[0] - spot[0]) * f[0] + (c[1] - spot[1]) * f[1] + front; // (the pin's front, from the pair's start: behind it)
    Geometry ownPad = Geo.buffer(own.shape, 1e-4);
    List<Thing> foreign = new ArrayList<>(things);
    foreign.add(new Thing(other.shape, other.layers, clearance, 0.0, null));
    for (int i = 0; back + viaD / 2.0 + OFF_PAD + i * STEP <= 0.0; i++) {
      double u = back + viaD / 2.0 + OFF_PAD + i * STEP;
      int most = (int) Math.round(SIDE / STEP);
      for (int j = -most; j <= most; j++) {
        double t = j * STEP;
        double[] v = {spot[0] + f[0] * u + l[0] * t, spot[1] + f[1] * u + l[1] * t};
        Geometry disc = Pad.circle(-1, v[0], v[1], viaD / 2.0, -1, "", null, true).shape;
        if (disc.distance(rect) < viaClear + 1e-3 || disc.distance(own.shape) < OFF_PAD - 1e-6 || (inside != null && !inside.covers(disc))
            || !viaFree(board, foreign, v, disc, viaClear - clearance, viaD, drill, rules)) {
          continue;
        }
        List<double[]> below = null;
        double lb = Double.POSITIVE_INFINITY;
        for (double turn : new double[] {0.0, 0.3, 0.6}) { // (straight to the pair's start, or straight on behind it first)
          if (turn > 0.0 && -turn <= u + 1e-9) {
            break;
          }
          List<double[]> w = turn == 0.0 ? List.of(v, start) : List.of(v, new double[] {start[0] - f[0] * turn, start[1] - f[1] * turn}, start);
          double len = length(w);
          if (len < lb && free(foreign, Geo.buffer(Geo.line(w), width / 2.0), layer, inside)) {
            below = w;
            lb = len;
          }
        }
        if (below == null) {
          continue;
        }
        long under = taken(lanes, disc, viaClear - clearance);
        if (Long.bitCount(under) > 1) {
          continue;
        }
        // onto the pin's line at its front, or some way before it: the shortest, the one that comes to it at 45 degrees
        // (or the nearest to that) and the one straight across to it. The shortest alone may cut in front of
        // the other net's pin
        double room = u - back;
        double skew = room - Math.abs((v[0] - c[0]) * l[0] + (v[1] - c[1]) * l[1]);
        Try shortest = null;
        Try even = null;
        Try last = null;
        double off = Double.POSITIVE_INFINITY;
        for (int b = 0; b * 0.2 <= room + 1e-9; b++) {
          double before = b * 0.2;
          double[] at = {c[0] + f[0] * (front + before), c[1] + f[1] * (front + before)};
          List<double[]> w = b == 0 ? List.of(v, at, c) : List.of(v, at, new double[] {c[0] + f[0] * front, c[1] + f[1] * front}, c);
          Geometry g = Geo.buffer(Geo.line(w), aboveWidth / 2.0).difference(ownPad);
          long all = under | taken(lanes, g, 0.0);
          if (Long.bitCount(all) > 1 || !free(foreign, g, padLayer, inside)) {
            continue;
          }
          Riser r = new Riser(own, v, padLayer, new ArrayList<>(below), new ArrayList<>(b == 0 ? w : List.of(v, at, c)), aboveWidth);
          Try t1 = new Try(r, w.subList(0, w.size() - 1), lb + length(w) + LANE * Long.bitCount(all), all);
          if (shortest == null || t1.length() < shortest.length() - 1e-9) {
            shortest = t1;
          }
          if (Math.abs(before - skew) < off - 1e-9) {
            off = Math.abs(before - skew);
            even = t1;
          }
          last = t1;
        }
        if (shortest != null) {
          out.add(shortest);
          if (even != shortest) {
            out.add(even);
          }
          if (last != shortest && last != even) {
            out.add(last);
          }
        }
      }
    }
    out.sort(java.util.Comparator.comparingDouble(Try::length)); // (stable: of equals the first found)
    return out;
  }

  private static boolean viaFree(Board board, List<Thing> things, double[] v, Geometry disc, double more, double viaD, double drill, Rules rules) {
    for (Thing q : things) {
      double need = q.need() + more;
      if (q.shape().getEnvelopeInternal().distance(disc.getEnvelopeInternal()) <= need && disc.distance(q.shape()) < need - 1e-9) {
        return false;
      }
      if (q.drill() > 0.0 && q.centre() != null && PairNets.dist(v, q.centre()) < (drill + q.drill()) / 2.0 + rules.holeToHole - 1e-9) {
        return false;
      }
    }
    for (Geometry k : board.noViaAreas()) {
      if (k.distance(Geo.point(v[0], v[1])) < viaD / 2.0 + rules.margin) {
        return false;
      }
    }
    return true;
  }

  /** Which of the lanes (a bit each) copper on their pins' layer comes too near. */
  private static long taken(List<Thing> lanes, Geometry copper, double more) {
    long out = 0;
    for (int i = 0; i < lanes.size(); i++) {
      if (copper.distance(lanes.get(i).shape()) < lanes.get(i).need() + more - 1e-9) {
        out |= 1L << i;
      }
    }
    return out;
  }

  private static boolean free(List<Thing> things, Geometry copper, int layer, Geometry inside) {
    if (inside != null && !inside.covers(copper)) {
      return false;
    }
    for (Thing q : things) {
      if (q.on(layer) && q.shape().getEnvelopeInternal().distance(copper.getEnvelopeInternal()) <= q.need() && copper.distance(q.shape()) < q.need() - 1e-9) {
        return false;
      }
    }
    return true;
  }

  /**
   * The straight ways across the channel, near the two pins {@code p} and {@code n}, between two pins of one plane net
   * that stand opposite each other. The pair runs under the place where the near one's own via would stand, so the two
   * may have to share one (mainboard J1603-7 and -8, GND): of these ways one at most is taken, at a price.
   */
  private static List<Thing> lanes(Board board, List<Pad> pads, Pad p, Pad n, double[] f) {
    List<Thing> out = new ArrayList<>();
    double[] l = {-f[1], f[0]};
    for (to.etc.rr.board.Component part : board.components) {
      if (!part.pads.contains(p.padId)) {
        continue;
      }
      Set<Integer> ids = Set.copyOf(part.pads);
      List<Pad> its = new ArrayList<>();
      for (Pad q : pads) {
        if (ids.contains(q.padId) && !q.isVia && q.boneOf < 0 && q.layers != null && board.planeNets.contains(q.netId)) {
          its.add(q);
        }
      }
      for (int i = 0; i < its.size(); i++) {
        for (int k = i + 1; k < its.size(); k++) {
          Pad a = its.get(i);
          Pad b = its.get(k);
          double[] ca = a.centre();
          double[] cb = b.centre();
          double w = Math.min(Math.min(PairNets.least(a), PairNets.least(b)), board.rules.drawn(a.netId));
          if (a.netId == b.netId && a.layers.equals(b.layers) && Math.abs((cb[0] - ca[0]) * l[0] + (cb[1] - ca[1]) * l[1]) < w / 2.0
              && a.shape.distance(b.shape) > w && out.size() < 63
              && Math.min(across(p, a, l), across(n, a, l)) < 2.0 * SIDE) {
            out.add(new Thing(Geo.buffer(Geo.line(List.of(ca, cb)), w / 2.0), a.layers, board.rules.apart(a.netId, 0.0), 0.0, null));
          }
        }
      }
    }
    return out;
  }

  /** How far apart along the rows two pads stand. */
  private static double across(Pad a, Pad b, double[] l) {
    return Math.abs((b.centre()[0] - a.centre()[0]) * l[0] + (b.centre()[1] - a.centre()[1]) * l[1]);
  }

  /** The distance between two lines (of one point: that point); 0 where they cross. */
  static double apart(List<double[]> a, List<double[]> b) {
    double best = Double.POSITIVE_INFINITY;
    int na = Math.max(1, a.size() - 1);
    int nb = Math.max(1, b.size() - 1);
    for (int i = 0; i < na; i++) {
      double[] p = a.get(i);
      double[] q = a.get(Math.min(i + 1, a.size() - 1));
      for (int k = 0; k < nb; k++) {
        double[] u = b.get(k);
        double[] v = b.get(Math.min(k + 1, b.size() - 1));
        if (side(p, q, u) * side(p, q, v) < 0.0 && side(u, v, p) * side(u, v, q) < 0.0) {
          return 0.0;
        }
        best = Math.min(best, Math.min(Math.min(to(p, u, v), to(q, u, v)), Math.min(to(u, p, q), to(v, p, q))));
      }
    }
    return best;
  }

  private static double side(double[] a, double[] b, double[] c) {
    return (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
  }

  /** The distance from {@code c} to the segment {@code a} to {@code b}. */
  private static double to(double[] c, double[] a, double[] b) {
    double dx = b[0] - a[0];
    double dy = b[1] - a[1];
    double d = dx * dx + dy * dy;
    double t = d == 0.0 ? 0.0 : Math.max(0.0, Math.min(1.0, ((c[0] - a[0]) * dx + (c[1] - a[1]) * dy) / d));
    return Math.hypot(c[0] - a[0] - t * dx, c[1] - a[1] - t * dy);
  }

  static double length(List<double[]> line) {
    double sum = 0.0;
    for (int i = 0; i + 1 < line.size(); i++) {
      sum += PairNets.dist(line.get(i), line.get(i + 1));
    }
    return sum;
  }
}
