package to.etc.rr.geom;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.locationtech.jts.algorithm.RayCrossingCounter;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.Location;
import org.locationtech.jts.geom.util.LinearComponentExtracter;

/**
 * Which points of a regular grid lie inside a region: the answers of JTS's {@code IndexedPointInAreaLocator}, point for
 * point, a row at a time. That one counts for every point anew what the ray to the right of it crosses, over all segments of
 * the outline at that height. Along a row those are the same segments, and one that lies wholly to the right of the point is
 * crossed whatever the point: only the segments the point's own x falls within are asked, by JTS's own counter (T72: the via
 * grid of one region of the mainboard took 4 s).
 */
public final class Rows {
  private Rows() {}

  /**
   * Clears each {@code in[i * ny + j]} whose point (x0 + (i + 0.5) step, y0 + (j + 0.5) step) is not inside {@code region}
   * (outside it, or on its boundary); one that is false already stays so.
   */
  public static void keepInside(Geometry region, double x0, double y0, double step, int nx, int ny, boolean[] in) {
    List<double[]>[] rows = segments(region, y0, step, ny);
    double[][] active = new double[16][];
    for (int j = 0; j < ny; j++) {
      double[][] row = rows[j] == null ? new double[0][] : rows[j].toArray(new double[0][]);
      Arrays.sort(row, (a, b) -> Double.compare(Math.min(a[0], a[2]), Math.min(b[0], b[2])));
      Coordinate c = new Coordinate();
      c.y = y0 + (j + 0.5) * step;
      int right = 0; // (the segments wholly to the right of the point that its ray crosses)
      for (double[] s : row) {
        right += straddles(s, c.y) ? 1 : 0;
      }
      int next = 0;
      int n = 0;
      for (int i = 0; i < nx; i++) {
        c.x = x0 + (i + 0.5) * step;
        while (next < row.length && !(Math.min(row[next][0], row[next][2]) > c.x)) {
          right -= straddles(row[next], c.y) ? 1 : 0;
          if (n == active.length) {
            active = Arrays.copyOf(active, 2 * n);
          }
          active[n++] = row[next++];
        }
        int kept = 0;
        for (int k = 0; k < n; k++) { // (those it has passed lie to its left: not crossed)
          if (!(Math.max(active[k][0], active[k][2]) < c.x)) {
            active[kept++] = active[k];
          }
        }
        n = kept;
        if (!in[i * ny + j]) {
          continue;
        }
        RayCrossingCounter own = new RayCrossingCounter(c);
        for (int k = 0; k < n; k++) {
          double[] s = active[k];
          own.countSegment(new Coordinate(s[0], s[1]), new Coordinate(s[2], s[3]));
        }
        boolean odd = own.getLocation() == Location.INTERIOR;
        in[i * ny + j] = !own.isOnSegment() && odd == ((right & 1) == 0);
      }
    }
  }

  /** Whether the ray at height {@code y} from a point to the left of both ends crosses the segment, as {@link RayCrossingCounter} counts it. */
  private static boolean straddles(double[] s, double y) {
    return (s[1] > y && s[3] <= y) || (s[3] > y && s[1] <= y);
  }

  /** The segments of the region's outline that reach the height of each row's points, in their order along the outline. */
  private static List<double[]>[] segments(Geometry region, double y0, double step, int ny) {
    @SuppressWarnings("unchecked")
    List<double[]>[] rows = new List[ny];
    for (Object o : LinearComponentExtracter.getLines(region)) {
      LineString line = (LineString) o;
      if (!line.isClosed()) {
        continue;
      }
      Coordinate[] p = line.getCoordinates();
      for (int k = 1; k < p.length; k++) {
        double low = Math.min(p[k - 1].y, p[k].y);
        double high = Math.max(p[k - 1].y, p[k].y);
        int from = Math.max(0, (int) Math.floor((low - y0) / step - 0.5) - 1);
        int to = Math.min(ny - 1, (int) Math.ceil((high - y0) / step - 0.5) + 1);
        double[] s = null;
        for (int j = from; j <= to; j++) {
          double y = y0 + (j + 0.5) * step;
          if (low <= y && y <= high) {
            if (s == null) {
              s = new double[] {p[k - 1].x, p[k - 1].y, p[k].x, p[k].y};
            }
            if (rows[j] == null) {
              rows[j] = new ArrayList<>();
            }
            rows[j].add(s);
          }
        }
      }
    }
    return rows;
  }
}
