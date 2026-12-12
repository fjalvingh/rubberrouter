package to.etc.rr.plan;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.locationtech.jts.geom.Geometry;
import to.etc.rr.board.Board;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.geom.Geo;

/**
 * T8, step 4: what the pairs laid first leave the rest of the board. The rest is seen as straight
 * lines: for every net with two pads or more that is neither a pair's nor a plane's, the lines of
 * the shortest tree over its pads' centres. A line that crosses a pair's copper on a layer both its
 * ends are on needs a via or a way round there. Counted after stage 1 ({@link #count}), these lines
 * rank the placements of the pairs as the open counts of whole runs do (the mainboard, the night of
 * 2026-12-10/11: the designer's nine pairs 50 lines crossing, 38 on a layer of both ends, 19.0
 * connections open over five seeds; the router's 67 and 54, 29.8 open), in seconds.
 */
public final class OtherLines {
  private OtherLines() {}

  /** A line between two pads of a net; {@code layers}: a bit for each layer both its ends are on. */
  public record Line(double ax, double ay, double bx, double by, long layers, int net) {
    public boolean on(int layer) {
      return (layers & (1L << layer)) != 0;
    }
  }

  /** The lines of every net with two pads or more but those in {@code leaveOut} and the plane nets. */
  public static List<Line> of(Board board, Set<Integer> leaveOut) {
    Map<Integer, List<Pad>> byNet = new TreeMap<>();
    for (Pad q : board.pads) {
      if (q.netId >= 0 && !q.isVia && q.boneOf < 0 && !leaveOut.contains(q.netId) && !board.planeNets.contains(q.netId)) {
        byNet.computeIfAbsent(q.netId, k -> new ArrayList<>()).add(q);
      }
    }
    int layers = board.layers.size();
    List<Line> out = new ArrayList<>();
    for (var e : byNet.entrySet()) {
      List<Pad> ps = e.getValue();
      int n = ps.size();
      if (n < 2) {
        continue;
      }
      // Prim over the centres (ties to the earlier pad: the order is the board's)
      boolean[] in = new boolean[n];
      double[] best = new double[n];
      int[] from = new int[n];
      java.util.Arrays.fill(best, Double.POSITIVE_INFINITY);
      best[0] = 0.0;
      for (int k = 0; k < n; k++) {
        int u = -1;
        for (int i = 0; i < n; i++) {
          if (!in[i] && (u < 0 || best[i] < best[u])) {
            u = i;
          }
        }
        in[u] = true;
        if (k > 0) {
          Pad a = ps.get(from[u]);
          Pad b = ps.get(u);
          long mask = 0L;
          for (int l = 0; l < layers && l < 64; l++) {
            if (a.on(l) && b.on(l)) {
              mask |= 1L << l;
            }
          }
          double[] ca = a.centre();
          double[] cb = b.centre();
          out.add(new Line(ca[0], ca[1], cb[0], cb[1], mask, e.getKey()));
        }
        double[] cu = ps.get(u).centre();
        for (int i = 0; i < n; i++) {
          if (!in[i]) {
            double[] ci = ps.get(i).centre();
            double d = Math.hypot(ci[0] - cu[0], ci[1] - cu[1]);
            if (d < best[i]) {
              best[i] = d;
              from[i] = u;
            }
          }
        }
      }
    }
    return out;
  }

  /**
   * What the lines meet of the pairs' copper: {@code crossing} lines cross a pair on some layer,
   * {@code onEnds} on a layer both their ends are on; per pair (by name) the same two counts.
   */
  public record Crossed(int lines, int crossing, int onEnds, Map<String, int[]> perPair) {
    /** "67 of 1220 lines cross a pair, 54 on a layer of both ends". */
    public String said() {
      return crossing + " of " + lines + " lines of the other nets cross a laid pair, " + onEnds + " on a layer of both their ends";
    }
  }

  /**
   * Counts the lines that cross {@code copper} (locked copper of the pairs' nets), the pair of a net
   * by {@code pairOf} (net -> the pair's name).
   */
  public static Crossed count(List<Line> lines, int layers, List<Obstacle> copper, Map<Integer, String> pairOf) {
    Map<String, List<List<Geometry>>> by = new TreeMap<>();
    for (Obstacle o : copper) {
      String p = pairOf.get(o.netId);
      if (p == null) {
        continue;
      }
      List<List<Geometry>> l = by.computeIfAbsent(p, k -> {
        List<List<Geometry>> x = new ArrayList<>();
        for (int i = 0; i < layers; i++) {
          x.add(new ArrayList<>());
        }
        return x;
      });
      for (int i = 0; i < layers; i++) {
        if (o.on(i)) {
          l.get(i).add(o.shape);
        }
      }
    }
    Map<String, Geometry[]> united = new TreeMap<>();
    for (var e : by.entrySet()) {
      Geometry[] g = new Geometry[layers];
      for (int i = 0; i < layers; i++) {
        g[i] = e.getValue().get(i).isEmpty() ? null : Geo.union(e.getValue().get(i));
      }
      united.put(e.getKey(), g);
    }
    int crossing = 0;
    int onEnds = 0;
    Map<String, int[]> perPair = new TreeMap<>();
    for (String p : united.keySet()) {
      perPair.put(p, new int[2]);
    }
    for (Line line : lines) {
      Geometry g = Geo.line(new double[] {line.ax(), line.ay()}, new double[] {line.bx(), line.by()});
      boolean any = false;
      boolean own = false;
      for (var e : united.entrySet()) {
        boolean hit = false;
        boolean hitOwn = false;
        for (int i = 0; i < layers; i++) {
          Geometry c = e.getValue()[i];
          if (c != null && c.intersects(g)) {
            hit = true;
            hitOwn |= line.on(i);
          }
        }
        if (hit) {
          int[] c = perPair.get(e.getKey());
          c[0]++;
          if (hitOwn) {
            c[1]++;
          }
        }
        any |= hit;
        own |= hitOwn;
      }
      crossing += any ? 1 : 0;
      onEnds += own ? 1 : 0;
    }
    return new Crossed(lines.size(), crossing, onEnds, perPair);
  }
}
