package to.etc.rr.geom;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.TreeSet;
import java.util.concurrent.atomic.LongAdder;
import org.locationtech.jts.algorithm.Distance;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.CoordinateSequence;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.TopologyException;
import org.locationtech.jts.geom.util.GeometryTransformer;
import org.locationtech.jts.operation.overlay.OverlayOp;
import org.locationtech.jts.operation.overlay.snap.GeometrySnapper;
import org.locationtech.jts.operation.overlayng.OverlayNG;
import org.locationtech.jts.operation.overlayng.OverlayNGRobust;
import org.locationtech.jts.operation.union.UnaryUnionOp;
import org.locationtech.jts.operation.union.UnionStrategy;
import org.locationtech.jts.precision.CommonBitsRemover;

/**
 * The union of many shapes exactly as {@code UnaryUnionOp.union} gives it, sooner (T72).
 *
 * <p>JTS joins the shapes two by two. Where a join fails on rounding it snaps the outlines of the two to each other and joins
 * again, and that snapping measures every corner of the one against every segment of the other: 41 % of the time of a map of
 * the mainboard. Only what lies within the snapping distance (a billionth of the shapes' size) can matter, so here the corners
 * are looked up by their x and the segments by their height. The steps are JTS's own ({@code SnapIfNeededOverlayOp}, {@code
 * SnapOverlayOp}, {@code LineStringSnapper}, 1.20.0), in the same order, with the same measuring for what is near.
 */
public final class Snaps {
  private Snaps() {}

  /** The joins that had to snap: a measure, for the tests. */
  static final LongAdder snapped = new LongAdder();

  private static final UnionStrategy JOIN =
      new UnionStrategy() {
        @Override
        public Geometry union(Geometry a, Geometry b) {
          try {
            return joined(a, b);
          } catch (TopologyException e) {
            return OverlayNGRobust.overlay(a, b, OverlayNG.UNION);
          }
        }

        @Override
        public boolean isFloatingPrecision() {
          return true;
        }
      };

  /** What {@code UnaryUnionOp.union(shapes)} gives. */
  public static Geometry union(Collection<? extends Geometry> shapes) {
    UnaryUnionOp op = new UnaryUnionOp(shapes);
    op.setUnionFunction(JOIN);
    return op.union();
  }

  /** {@code SnapIfNeededOverlayOp.union}. */
  private static Geometry joined(Geometry a, Geometry b) {
    try {
      return OverlayOp.overlayOp(a, b, OverlayOp.UNION);
    } catch (RuntimeException first) {
      try {
        return snappedJoin(a, b);
      } catch (RuntimeException e) {
        throw first;
      }
    }
  }

  /** {@code SnapOverlayOp.union}. */
  private static Geometry snappedJoin(Geometry a, Geometry b) {
    snapped.increment();
    double tolerance = GeometrySnapper.computeOverlaySnapTolerance(a, b);
    CommonBitsRemover bits = new CommonBitsRemover();
    bits.add(a);
    bits.add(b);
    Geometry p = bits.removeCommonBits(a.copy());
    Geometry q = bits.removeCommonBits(b.copy());
    Geometry ps = snap(p, q, tolerance);
    Geometry qs = snap(q, ps, tolerance);
    Geometry u = OverlayOp.overlayOp(ps, qs, OverlayOp.UNION);
    bits.addCommonBits(u);
    return u;
  }

  /** {@code new GeometrySnapper(g).snapTo(to, tolerance)}. */
  private static Geometry snap(Geometry g, Geometry to, double tolerance) {
    Coordinate[] points = new TreeSet<>(Arrays.asList(to.getCoordinates())).toArray(new Coordinate[0]);
    return new GeometryTransformer() {
      @Override
      protected CoordinateSequence transformCoordinates(CoordinateSequence line, Geometry parent) {
        return factory.getCoordinateSequenceFactory().create(snapLine(line.toCoordinateArray(), points, tolerance));
      }
    }.transform(g);
  }

  /**
   * {@code new LineStringSnapper(line, tolerance).snapTo(points)}, for points in their order (by x, then y), none twice: first
   * each corner of the line moves to the first point near it, then each point near a segment, and on no corner, is put into the
   * nearest one.
   */
  static Coordinate[] snapLine(Coordinate[] line, Coordinate[] points, double tolerance) {
    double wide = 2.0 * tolerance; // (what lies farther along x or y than this is not within the tolerance, however it is rounded)
    boolean closed = line.length > 1 && line[0].equals2D(line[line.length - 1]);
    Coordinate[] c = line.clone();
    int end = closed ? c.length - 1 : c.length;
    for (int i = 0; i < end; i++) {
      Coordinate at = c[i];
      for (int k = from(points, at.x - wide); k < points.length && points[k].x <= at.x + wide; k++) {
        if (at.equals2D(points[k])) {
          break;
        }
        if (at.distance(points[k]) < tolerance) {
          c[i] = new Coordinate(points[k]);
          if (i == 0 && closed) {
            c[c.length - 1] = new Coordinate(points[k]);
          }
          break;
        }
      }
    }
    if (points.length < 2 || c.length < 2) { // (JTS takes a single point for a closed ring of none)
      return c;
    }
    return new Segments(c, wide).with(points, tolerance);
  }

  /** The first of the points, in their order, whose x is not under {@code x}. */
  private static int from(Coordinate[] points, double x) {
    int lo = 0;
    int hi = points.length;
    while (lo < hi) {
      int mid = (lo + hi) >>> 1;
      if (points[mid].x < x) {
        lo = mid + 1;
      } else {
        hi = mid;
      }
    }
    return lo;
  }

  /** The segments of a line by their height, each with the points put into it. */
  private static final class Segments {
    final Coordinate[] c;
    final double wide;
    final List<Coordinate>[] put; // by segment: the points put into it, in their order along it; null for none
    final double[] x0;
    final double[] x1;
    final double[] y0;
    final double[] y1;
    double left = Double.POSITIVE_INFINITY;
    double right = Double.NEGATIVE_INFINITY;
    double low = Double.POSITIVE_INFINITY;
    double high = Double.NEGATIVE_INFINITY;
    final double base;
    final double step;
    final int[][] strip; // by strip of the height: the segments that reach it
    final int[] used;

    @SuppressWarnings("unchecked")
    Segments(Coordinate[] c, double wide) {
      this.c = c;
      this.wide = wide;
      int n = c.length - 1;
      put = new List[n];
      x0 = new double[n];
      x1 = new double[n];
      y0 = new double[n];
      y1 = new double[n];
      for (int s = 0; s < n; s++) {
        x0[s] = Math.min(c[s].x, c[s + 1].x);
        x1[s] = Math.max(c[s].x, c[s + 1].x);
        y0[s] = Math.min(c[s].y, c[s + 1].y);
        y1[s] = Math.max(c[s].y, c[s + 1].y);
        left = Math.min(left, x0[s]);
        right = Math.max(right, x1[s]);
        low = Math.min(low, y0[s]);
        high = Math.max(high, y1[s]);
      }
      int strips = Math.max(1, Math.min(4096, n / 4));
      base = low;
      step = high > low ? (high - low) / strips : 1.0;
      strip = new int[strips][4];
      used = new int[strips];
      for (int s = 0; s < n; s++) {
        add(s, y0[s], y1[s]);
      }
    }

    int strip(double y) {
      return Math.max(0, Math.min(strip.length - 1, (int) ((y - base) / step)));
    }

    void add(int s, double from, double to) {
      for (int k = strip(from - wide); k <= strip(to + wide); k++) {
        if (used[k] == strip[k].length) {
          strip[k] = Arrays.copyOf(strip[k], 2 * used[k]);
        }
        strip[k][used[k]++] = s;
      }
    }

    Coordinate[] with(Coordinate[] points, double tolerance) {
      int more = 0;
      int[] near = new int[16];
      for (int k = from(points, left - wide); k < points.length && points[k].x <= right + wide; k++) {
        Coordinate p = points[k];
        if (p.y < low - wide || p.y > high + wide) {
          continue;
        }
        int in = strip(p.y);
        int n = 0;
        for (int i = 0; i < used[in]; i++) {
          int s = strip[in][i];
          if (p.x >= x0[s] - wide && p.x <= x1[s] + wide && p.y >= y0[s] - wide && p.y <= y1[s] + wide) {
            if (n == near.length) {
              near = Arrays.copyOf(near, 2 * n);
            }
            near[n++] = s;
          }
        }
        Arrays.sort(near, 0, n);
        if (put(p, near, n, tolerance)) {
          more++;
        }
      }
      if (more == 0) {
        return c;
      }
      Coordinate[] out = new Coordinate[c.length + more];
      int n = 0;
      for (int s = 0; s < put.length; s++) {
        out[n++] = c[s];
        if (put[s] != null) {
          for (Coordinate p : put[s]) {
            out[n++] = p;
          }
        }
      }
      out[n] = c[c.length - 1];
      return out;
    }

    /** Puts the point into the nearest of the segments given (in their order along the line), if one is near enough and it is no corner. */
    boolean put(Coordinate p, int[] near, int n, double tolerance) {
      double least = Double.MAX_VALUE;
      int into = -1;
      int place = 0;
      for (int i = 0; i < n; i++) {
        int s = near[i];
        if (i > 0 && s == near[i - 1]) {
          continue;
        }
        int pieces = put[s] == null ? 1 : put[s].size() + 1;
        Coordinate a = c[s];
        for (int j = 0; j < pieces; j++) {
          Coordinate b = j + 1 < pieces ? put[s].get(j) : c[s + 1];
          if (a.equals2D(p) || b.equals2D(p)) {
            return false;
          }
          double d = Distance.pointToSegment(p, a, b);
          if (d < tolerance && d < least) {
            least = d;
            into = s;
            place = j;
          }
          a = b;
        }
      }
      if (into < 0) {
        return false;
      }
      if (put[into] == null) {
        put[into] = new ArrayList<>(2);
      }
      put[into].add(place, new Coordinate(p));
      x0[into] = Math.min(x0[into], p.x);
      x1[into] = Math.max(x1[into], p.x);
      y0[into] = Math.min(y0[into], p.y);
      y1[into] = Math.max(y1[into], p.y);
      left = Math.min(left, p.x);
      right = Math.max(right, p.x);
      low = Math.min(low, p.y);
      high = Math.max(high, p.y);
      add(into, p.y, p.y); // (it may reach a strip more now; one that holds it twice does no harm)
      return true;
    }
  }
}
