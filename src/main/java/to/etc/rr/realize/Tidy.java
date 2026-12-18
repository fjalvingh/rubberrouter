package to.etc.rr.realize;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiPredicate;

/**
 * Leftovers round the balls of an area array, tidied when the routing is drawn ({@code -Dwe.tidy}).
 *
 * <p>The ways out and the dog-bones of an array are laid before routing and do not move. What the
 * routes then make of them can leave three things no one would draw: a way out or a dog-bone of a
 * ball its trace reached another way, leading nowhere; a dog-bone's via whose trace goes on on the
 * ball's own layer, a hole that joins nothing; and a hook, where a trace comes to the end of a way
 * out from the side or from behind and turns back there. The first two are left off the board
 * ({@code Router}); the third is pulled straight here.
 */
public final class Tidy {
  private Tidy() {}

  /** Whether the leftovers are tidied (on; off with {@code -Dwe.tidy=false}). */
  public static final boolean ON = !"false".equals(System.getProperty("we.tidy"));

  /** Whether the finished routing is tidied as a whole too, the last thing done ({@code PeepholePass}; off with {@code -Dwe.tidy.pass=false}). */
  public static final boolean PASS = !"false".equals(System.getProperty("we.tidy.pass"));

  /** Degrees: a trace turning more than this at the end of a way out is a hook. */
  static final double HOOK = 45.0;

  /** mm: how far past the end of the way out the trace's direction there is taken. */
  static final double AHEAD = 0.3;

  /** mm: how far past the end of the way out the straight piece may reach. */
  static final double LOOK = 3.0;

  /** mm: the step along the trace at which a straight piece may start or end (at its corners too). */
  public static final double STEP = 0.1;

  /** mm: the least a straight piece must save. */
  static final double LEAST = 0.05;

  /**
   * The way out {@code way} (from its ball) and the trace {@code on} (from the way out's end) as one
   * line, the hook where they meet cut by the straight piece that saves the most length of those
   * {@code fits} allows; null where there is no hook or no such piece. {@code fits} is given the
   * piece's two points and the stretch it replaces.
   */
  public static List<double[]> pulled(
      List<double[]> way, List<double[]> on, BiPredicate<List<double[]>, List<double[]>> fits) {
    double joint = Relax.polylineLength(way);
    double beyond = Relax.polylineLength(on);
    if (way.size() < 2 || on.size() < 2 || joint < 1e-6 || beyond < 1e-6 || turn(way, on) < HOOK) {
      return null;
    }
    List<double[]> all = new ArrayList<>(way);
    all.addAll(on.subList(1, on.size()));
    List<double[]> tries = new ArrayList<>(); // {from, to, saved}
    for (double s : stops(way, 0.0, joint)) {
      double[] a = at(all, s);
      for (double t : stops(on, joint, Math.min(beyond, LOOK))) {
        double[] b = at(all, t);
        double saved = t - s - Math.hypot(b[0] - a[0], b[1] - a[1]);
        if (saved >= LEAST) {
          tries.add(new double[] {s, t, saved});
        }
      }
    }
    tries.sort(Comparator.<double[]>comparingDouble(q -> -q[2]).thenComparingDouble(q -> q[0]).thenComparingDouble(q -> q[1]));
    for (double[] q : tries) {
      List<double[]> piece = List.of(at(all, q[0]), at(all, q[1]));
      if (fits.test(piece, between(all, q[0], q[1]))) {
        List<double[]> out = new ArrayList<>(between(all, 0.0, q[0]));
        out.addAll(between(all, q[1], joint + beyond));
        return distinct(out);
      }
    }
    return null;
  }

  /** Degrees the trace turns from the last piece of {@code way} to where {@code on} is {@link #AHEAD} on. */
  static double turn(List<double[]> way, List<double[]> on) {
    double[] end = on.get(0);
    double[] from = null;
    for (int i = way.size() - 2; i >= 0 && from == null; i--) {
      if (Math.hypot(way.get(i)[0] - end[0], way.get(i)[1] - end[1]) > 1e-6) {
        from = way.get(i);
      }
    }
    double[] to = at(on, Math.min(AHEAD, Relax.polylineLength(on)));
    if (from == null || Math.hypot(to[0] - end[0], to[1] - end[1]) < 1e-9) {
      return 180.0; // (back where it came from)
    }
    double ux = end[0] - from[0];
    double uy = end[1] - from[1];
    double vx = to[0] - end[0];
    double vy = to[1] - end[1];
    return Math.abs(Math.toDegrees(Math.atan2(ux * vy - uy * vx, ux * vx + uy * vy)));
  }

  /** Lengths along {@code line}, {@code at} where it starts, as far as {@code most} on: its corners and every {@link #STEP}. */
  private static List<Double> stops(List<double[]> line, double at, double most) {
    java.util.TreeSet<Double> out = new java.util.TreeSet<>();
    double s = 0.0;
    out.add(at);
    for (int i = 0; i + 1 < line.size(); i++) {
      s += Math.hypot(line.get(i + 1)[0] - line.get(i)[0], line.get(i + 1)[1] - line.get(i)[1]);
      if (s <= most) {
        out.add(at + s);
      }
    }
    for (int k = 1; k * STEP < most; k++) {
      out.add(at + k * STEP);
    }
    out.add(at + most);
    return new ArrayList<>(out);
  }

  /** The stretch of {@code line} from {@code a} to {@code b} mm along it. */
  public static List<double[]> between(List<double[]> line, double a, double b) {
    List<double[]> out = new ArrayList<>();
    out.add(at(line, a));
    double s = 0.0;
    for (int i = 0; i + 1 < line.size(); i++) {
      s += Math.hypot(line.get(i + 1)[0] - line.get(i)[0], line.get(i + 1)[1] - line.get(i)[1]);
      if (s > a + 1e-9 && s < b - 1e-9) {
        out.add(line.get(i + 1));
      }
    }
    out.add(at(line, b));
    return out;
  }

  /** The point {@code s} mm along {@code line} (its last point beyond its end). */
  private static double[] at(List<double[]> line, double s) {
    double[] p = Teardrop.pointAt(line, s);
    return p != null ? p : line.get(line.size() - 1);
  }

  /** How far {@code lines}, all from one point, run on together, mm. */
  public static double shared(List<List<double[]>> lines) {
    double most = Relax.polylineLength(lines.get(0));
    for (List<double[]> other : lines.subList(1, lines.size())) {
      double s = 0.0;
      List<double[]> a = lines.get(0);
      for (int i = 1; i < Math.min(a.size(), other.size()); i++) {
        if (Math.hypot(a.get(i)[0] - other.get(i)[0], a.get(i)[1] - other.get(i)[1]) > 1e-6) {
          break;
        }
        s += Math.hypot(a.get(i)[0] - a.get(i - 1)[0], a.get(i)[1] - a.get(i - 1)[1]);
      }
      most = Math.min(most, s);
    }
    return most;
  }

  /** {@code line} without points that repeat the one before. */
  public static List<double[]> distinct(List<double[]> line) {
    List<double[]> out = new ArrayList<>();
    for (double[] p : line) {
      if (out.isEmpty() || Math.hypot(p[0] - out.get(out.size() - 1)[0], p[1] - out.get(out.size() - 1)[1]) > 1e-9) {
        out.add(p);
      }
    }
    return out;
  }
}
