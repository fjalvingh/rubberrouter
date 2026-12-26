package to.etc.rr.topo;

import java.util.Arrays;
import java.util.List;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.index.strtree.STRtree;

/**
 * T8, step 4 ({@code -Dwe.pairs.others=W}): a price on the gates of one layer's map for the room the
 * rest of the board will want there. While the pairs are laid alone first, the other nets are not
 * routed; each of their connections is a straight line between two pads (the shortest tree over a
 * net's pads), and a gate costs {@code each} for every such line that crosses it on this layer,
 * when both ends of the line are on this layer (there a pair across the line costs that connection
 * a via or a way round). The search adds it to a gate as it adds a penalty ({@link
 * Kernel.Query#penalty}).
 *
 * <p>The price of an edge is worked out when a search first wants it and again once the edge has
 * changed ({@link PlanarMap#edgeChanged}: a via site put in or taken out). A map's copy for another
 * worker has a store of its own ({@link #copy}); the lines are shared, never changed.
 */
public final class Others {
  /** The lines as {x0, y0, x1, y1}, by their boxes. */
  private final STRtree tree;

  /** What a gate costs for each line across it. */
  public final double each;

  /**
   * The nets that do not pay ({@code -Dwe.pairs.leadsFree}): the nets made for the leads from each pair's port to the
   * pads of its side.
   */
  public java.util.Set<Integer> free = java.util.Set.of();

  private double[] cost = new double[0];

  /** Per edge: the map's {@code edgeChanged} when its cost was worked out, or -1: not yet. */
  private long[] at = new long[0];

  /** {@code lines}: {x0, y0, x1, y1} each, all with both ends on this layer. */
  public Others(List<double[]> lines, double each) {
    this(build(lines), each);
  }

  private Others(STRtree tree, double each) {
    this.tree = tree;
    this.each = each;
  }

  private static STRtree build(List<double[]> lines) {
    STRtree t = new STRtree();
    for (double[] l : lines) {
      t.insert(new Envelope(l[0], l[2], l[1], l[3]), l);
    }
    t.build();
    return t;
  }

  /** The same lines and price, with a store of its own (for a copy of the map). */
  public Others copy() {
    Others o = new Others(tree, each);
    o.free = free;
    return o;
  }

  /**
   * The price of each edge of {@code m} as it stands (an array at least {@code m.numEdges} long; 0
   * for an edge that is not a gate). Not to be changed by the caller.
   */
  public synchronized double[] costs(PlanarMap m) {
    int n = m.numEdges;
    if (cost.length < n) {
      int was = cost.length;
      cost = Arrays.copyOf(cost, Math.max(n, was + was / 4 + 256));
      at = Arrays.copyOf(at, cost.length);
      Arrays.fill(at, was, at.length, -1L);
    }
    for (int e = 0; e < n; e++) {
      if (at[e] != m.edgeChanged[e]) {
        cost[e] = m.edgeKind[e] == PlanarMap.GATE ? each * crossing(m, e) : 0.0;
        at[e] = m.edgeChanged[e];
      }
    }
    return cost;
  }

  /** How many lines cross edge {@code e}. */
  private int crossing(PlanarMap m, int e) {
    int a = m.edgeV[2 * e];
    int b = m.edgeV[2 * e + 1];
    double ax = m.vx[a];
    double ay = m.vy[a];
    double bx = m.vx[b];
    double by = m.vy[b];
    int[] n = {0};
    tree.query(
        new Envelope(ax, bx, ay, by),
        item -> {
          double[] l = (double[]) item;
          if (crosses(ax, ay, bx, by, l[0], l[1], l[2], l[3])) {
            n[0]++;
          }
        });
    return n[0];
  }

  /** Whether segments pq and rs cross (touching at an end counts). */
  static boolean crosses(double px, double py, double qx, double qy, double rx, double ry, double sx, double sy) {
    double d1 = side(rx, ry, sx, sy, px, py);
    double d2 = side(rx, ry, sx, sy, qx, qy);
    double d3 = side(px, py, qx, qy, rx, ry);
    double d4 = side(px, py, qx, qy, sx, sy);
    return d1 * d2 <= 0.0 && d3 * d4 <= 0.0 && !(d1 == 0.0 && d2 == 0.0);
  }

  private static double side(double ax, double ay, double bx, double by, double px, double py) {
    return (bx - ax) * (py - ay) - (by - ay) * (px - ax);
  }
}
