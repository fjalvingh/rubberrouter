package to.etc.rr.topo;

import java.util.Map;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import to.etc.rr.board.Locals;
import to.etc.rr.geom.Geo;

/**
 * Whether a new via has room at a point of a triangle, reckoned as the gates it makes there will be: the gate from the via
 * to a corner of the triangle carries the wires that cut that corner ({@link TopoState#tallyCut}), and holds what its width
 * leaves ({@link Sites#capacityOf}): the way to the corner, or to the copper the corner is of where that is nearer, less the
 * keep-off of the new via and of a via at the corner, in wires as the local rules there count them. For one search on one
 * layer: it reads the map and the wires as they are and keeps nothing past them.
 */
public final class ViaRoom {
  /** The segments of an obstacle's outline looked at together. */
  private static final int CHUNK = 8;

  private final PlanarMap pmap;
  private final TopoState state;
  private final int net;
  private final double least;

  /** What the new via takes of a gate's width measured from its middle. */
  private final double mine;

  private final double[] vKeep;

  /** Per vertex the net of the copper it is of. */
  private final int[] nets;

  /** The triangle {@link #load} is of. */
  private int of = -1;

  private final double[] load = new double[3];

  /** The place {@link #needs} was last asked of, with the corner's base; the room of its first wire and of each. */
  private Locals.Place asked;

  private double askedBase;
  private double first;
  private double each;

  /** {@code keep}: the via's keep-off; {@code least}: how far the point is from the triangle's edges at least. */
  public ViaRoom(PlanarMap pmap, TopoState state, int net, double keep, double least) {
    this.pmap = pmap;
    this.state = state;
    this.net = net;
    this.least = least;
    // (the gate begins at a vertex of the via's hole, which may be the hole's radius nearer the corner than the middle)
    this.mine = keep - Sites.atRule(pmap) + Sites.SITE_RADIUS;
    this.vKeep = Sites.vertexKeep(pmap);
    this.nets = pmap.vertexNets();
  }

  /** {@link #holds} of each point in its triangle. */
  public boolean[] hold(int[] tris, double[] px, double[] py) {
    boolean[] out = new boolean[tris.length];
    for (int i = 0; i < tris.length; i++) {
      out[i] = holds(tris[i], px[i], py[i]);
    }
    return out;
  }

  /** Whether a via at x y, in triangle t, has every gate to the triangle's corners within its capacity. */
  public boolean holds(int t, double x, double y) {
    double[] vx = pmap.vx;
    double[] vy = pmap.vy;
    int[] triV = pmap.triV;
    for (int k = 0; k < 3; k++) {
      int a = triV[3 * t + k];
      int b = triV[3 * t + (k + 1) % 3];
      double ex = vx[b] - vx[a];
      double ey = vy[b] - vy[a];
      if ((ex * (y - vy[a]) - ey * (x - vx[a])) / Math.max(Math.sqrt(ex * ex + ey * ey), 1e-12) < least) {
        return false;
      }
    }
    if (of != t) {
      for (int k = 0; k < 3; k++) {
        int cnt = state.corner[3 * t + k];
        load[k] = cnt == 0 && !(net >= 0 && nets[triV[3 * t + k]] == net) ? 0.0 : state.tallyCut(pmap.triE[3 * t + (k + 2) % 3], triV[3 * t + k], cnt, net);
      }
      of = t;
    }
    Locals.Place here = pmap.view == null ? null : pmap.view.at(x, y, pmap.layer);
    for (int k = 0; k < 3; k++) {
      if (load[k] < 0.0) {
        continue; // (its net's own wires, between two pieces of its net's copper)
      }
      int a = triV[3 * t + k];
      double need = needs(a, x, y, here, load[k]) + mine + vKeep[a];
      double dx = vx[a] - x;
      double dy = vy[a] - y;
      if (dx * dx + dy * dy < need * need && need > 0.0) {
        return false;
      }
      if (!clear(a, x, y, need - Sites.SITE_RADIUS)) {
        return false;
      }
    }
    return true;
  }

  /** The width, less the keep-offs at its ends, that a gate from corner a to a via at x y has to have for this load. */
  private double needs(int a, double x, double y, Locals.Place here, double load) {
    boolean site = vKeep[a] > 0.0; // (awake or asleep: a vertex of no site has nothing)
    double off = pmap.open != 0.0 && !site && pmap.vObs[a] >= 0 ? pmap.open - PlanarMap.SNAP : 0.0; // (PlanarMap.atRule: the via awake)
    if (pmap.view == null) {
      return (load - 1.0) * pmap.pitch + off;
    }
    Locals.View view = pmap.view;
    Locals.Place place = view.gate(pmap.vx[a], pmap.vy[a], site ? view.at(pmap.vx[a], pmap.vy[a], pmap.layer) : pmap.placeOf(a), x, y, here, pmap.layer);
    double base = pmap.vBase == null ? Double.NaN : pmap.vBase[a];
    // (what the place gives is asked of the view once for the same place and base after one another, as they mostly are)
    if (asked == null || !asked.equals(place) || Double.compare(base, askedBase) != 0) {
      double via = pmap.vBase == null ? Double.NaN : pmap.siteBase;
      first = -view.widthFor(0.0, place, pmap.pitch, base, via);
      each = view.scale(place) * pmap.pitch;
      asked = place;
      askedBase = base;
    }
    return load * each - first + off;
  }

  /** Whether the copper corner a is of is nowhere nearer to x y than {@code far}. */
  private boolean clear(int a, double x, double y, double far) {
    if (far <= 0.0 || pmap.vObs[a] < 0) {
      return true;
    }
    if (vKeep[a] > 0.0) {
      Site site = pmap.siteOfVertex.get(a); // (no more than the hole's radius about its middle)
      return Geo.hypot(site.centre[0] - x, site.centre[1] - y) - Sites.SITE_RADIUS >= far;
    }
    int[] at = pmap.ringAt;
    int pos = at != null && a < at.length ? at[a] : NOWHERE;
    if (pos != NOWHERE) {
      double[] ring = pmap.ring(pmap.vObs[a]);
      if (pos == 0) {
        pos = position(ring, pmap.vx[a], pmap.vy[a]);
        at[a] = pos;
      }
      if (pos != NOWHERE) {
        return walk(ring, pos - 1, x, y) >= far * far;
      }
    }
    return pmap.outline(pmap.vObs[a]).clear(x, y, far);
  }

  /**
   * An outline, and for a long one (the board's edge with all that has grown into it has thousands of sides) a grid of how
   * near it comes to each cell at the least, worked out when a cell is first asked for: what is further off than that needs
   * no look at the sides. The answers are those of the sides alone.
   */
  static final class Outline {
    private static final int LONG = 400;
    private static final int CELLS = 4_000_000;

    final double[] chunks;
    private final float[] least; // (0: not worked out; else a hair more than the bound, negative where there is none)
    private double x0;
    private double y0;
    private double cell;
    private int nx;
    private int ny;

    Outline(double[] chunks) {
      this.chunks = chunks;
      if (chunks.length < LONG) {
        least = null;
        return;
      }
      double x1 = Double.NEGATIVE_INFINITY;
      double y1 = Double.NEGATIVE_INFINITY;
      x0 = y0 = Double.POSITIVE_INFINITY;
      for (int at = 0; at < chunks.length; at -= (int) chunks[at + 4]) { // (the groups, which hold the rest)
        x0 = Math.min(x0, chunks[at]);
        y0 = Math.min(y0, chunks[at + 1]);
        x1 = Math.max(x1, chunks[at + 2]);
        y1 = Math.max(y1, chunks[at + 3]);
      }
      cell = Math.max(0.1, Math.sqrt((x1 - x0) * (y1 - y0) / CELLS));
      nx = (int) ((x1 - x0) / cell) + 1;
      ny = (int) ((y1 - y0) / cell) + 1;
      least = new float[nx * ny];
    }

    /** Whether it is nowhere nearer to x y than {@code far}. */
    boolean clear(double x, double y, double far) {
      if (least != null && x >= x0 && y >= y0) {
        int i = (int) ((x - x0) / cell);
        int j = (int) ((y - y0) / cell);
        if (i < nx && j < ny) {
          float bound = least[i * ny + j];
          if (bound == 0.0f) {
            // (the middle's distance less half the cell's diagonal, and a hair for the rounding to float)
            double d = Math.sqrt(near2(chunks, x0 + (i + 0.5) * cell, y0 + (j + 0.5) * cell)) - 0.7072 * cell - 1e-4;
            bound = d > 0.0 ? (float) d : -1.0f;
            least[i * ny + j] = bound;
          }
          if (bound - 1e-5 >= far) {
            return true;
          }
        }
      }
      return ViaRoom.clear(chunks, x, y, far * far);
    }
  }

  /** How near an outline comes to x y, squared. */
  private static double near2(double[] ring, double x, double y) {
    double d2 = Double.POSITIVE_INFINITY;
    for (int at = 0; at < ring.length; ) {
      int n = (int) ring[at + 4];
      double bx = Math.max(Math.max(ring[at] - x, x - ring[at + 2]), 0.0);
      double by = Math.max(Math.max(ring[at + 1] - y, y - ring[at + 3]), 0.0);
      boolean nearer = bx * bx + by * by < d2;
      if (n < 0) {
        at += nearer ? 5 : -n;
        continue;
      }
      for (int i = 0; nearer && i < n; i++) {
        int s = at + 5 + 4 * i;
        d2 = Math.min(d2, segment2(ring[s], ring[s + 1], ring[s + 2], ring[s + 3], x, y));
      }
      at += 5 + 4 * n;
    }
    return d2;
  }

  /** For {@code PlanarMap.ringAt}: the vertex is of no convex outline (0: not looked at yet; else its place + 1). */
  static final int NOWHERE = -1;

  /** Where the point stands in a convex outline, + 1. */
  private static int position(double[] ring, double x, double y) {
    for (int i = 0; i < ring.length; i += 2) {
      if (Math.abs(ring[i] - x) < 1e-9 && Math.abs(ring[i + 1] - y) < 1e-9) {
        return i / 2 + 1;
      }
    }
    return NOWHERE;
  }

  /**
   * How near, squared, a convex outline (counter-clockwise, x and y by turns) comes to a point outside it, from a corner
   * that is seen from the point: along the sides that face the point the distance falls to the nearest place and rises
   * after it, so the way that falls is followed to where it no longer does.
   */
  static double walk(double[] ring, int from, double x, double y) {
    int n = ring.length / 2;
    double dx = ring[2 * from] - x;
    double dy = ring[2 * from + 1] - y;
    double best = dx * dx + dy * dy;
    for (int way = 1; way >= -1; way -= 2) {
      int i = from;
      for (int step = 0; step < n; step++) {
        int j = (i + way + n) % n;
        double ax = ring[2 * i];
        double ay = ring[2 * i + 1];
        double ex = ring[2 * j] - ax;
        double ey = ring[2 * j + 1] - ay;
        if (way * (ex * (y - ay) - ey * (x - ax)) > 0.0) {
          break; // (this side looks away from the point)
        }
        double f = ((x - ax) * ex + (y - ay) * ey) / (ex * ex + ey * ey);
        if (!(f > 0.0)) {
          break;
        }
        f = Math.min(f, 1.0);
        dx = ax + f * ex - x;
        dy = ay + f * ey - y;
        best = Math.min(best, dx * dx + dy * dy);
        if (f < 1.0) {
          break;
        }
        i = j;
      }
    }
    return best;
  }

  /** The outline as {@link #walk} reads it, or an empty one if it is not one convex ring. */
  static double[] convex(Map<Integer, Geometry> geoms, int obstacle) {
    Geometry g = geoms.get(obstacle);
    if (g == null || g.getNumGeometries() != 1) {
      return new double[0];
    }
    Coordinate[] c = g.getCoordinates();
    int n = c.length - 1;
    if (n < 3 || !c[0].equals2D(c[n])) {
      return new double[0];
    }
    double area = 0.0;
    for (int i = 0; i < n; i++) {
      area += (c[i].x - c[0].x) * (c[i + 1].y - c[0].y) - (c[i + 1].x - c[0].x) * (c[i].y - c[0].y);
    }
    double turned = 0.0;
    for (int i = 0; i < n; i++) {
      Coordinate p = c[i];
      Coordinate q = c[i + 1];
      Coordinate r = c[(i + 2) % n];
      double ux = q.x - p.x;
      double uy = q.y - p.y;
      double vx = r.x - q.x;
      double vy = r.y - q.y;
      double cross = (ux * vy - uy * vx) * Math.signum(area);
      if (cross < 0.0 || ux * ux + uy * uy == 0.0) {
        return new double[0];
      }
      turned += Math.atan2(cross, ux * vx + uy * vy);
    }
    if (Math.abs(turned - 2 * Math.PI) > 1e-6) {
      return new double[0];
    }
    double[] out = new double[2 * n];
    for (int i = 0; i < n; i++) {
      Coordinate p = c[area > 0 ? i : n - 1 - i];
      out[2 * i] = p.x;
      out[2 * i + 1] = p.y;
    }
    return out;
  }

  /** Whether an outline ({@link #chunks}) is nowhere nearer to x y than the root of {@code d2}. */
  static boolean clear(double[] ring, double x, double y, double d2) {
    for (int at = 0; at < ring.length; ) {
      // a chunk: its box, how many segments (below zero: none, a group, whose chunks end that many places on), the segments
      int n = (int) ring[at + 4];
      double bx = Math.max(Math.max(ring[at] - x, x - ring[at + 2]), 0.0);
      double by = Math.max(Math.max(ring[at + 1] - y, y - ring[at + 3]), 0.0);
      if (n < 0) {
        at += bx * bx + by * by < d2 ? 5 : -n;
        continue;
      }
      if (bx * bx + by * by < d2) {
        for (int i = 0; i < n; i++) {
          int s = at + 5 + 4 * i;
          if (segment2(ring[s], ring[s + 1], ring[s + 2], ring[s + 3], x, y) < d2) {
            return false;
          }
        }
      }
      at += 5 + 4 * n;
    }
    return true;
  }

  static double segment2(double ax, double ay, double bx, double by, double x, double y) {
    double dx = bx - ax;
    double dy = by - ay;
    double l2 = dx * dx + dy * dy;
    double f = l2 > 0.0 ? Math.min(1.0, Math.max(0.0, ((x - ax) * dx + (y - ay) * dy) / l2)) : 0.0;
    double ex = ax + f * dx - x;
    double ey = ay + f * dy - y;
    return ex * ex + ey * ey;
  }

  /** An outline as {@link #clear} reads it: chunks of segments, each with its box in front, and a box before every eight of them. */
  static double[] chunks(Map<Integer, Geometry> geoms, int obstacle) {
    double[] flat = flat(geoms, obstacle);
    double[] out = new double[2 * flat.length + 5];
    int to = 0;
    for (int at = 0; at < flat.length; ) {
      int head = to;
      to += 5;
      out[head] = out[head + 1] = Double.POSITIVE_INFINITY;
      out[head + 2] = out[head + 3] = Double.NEGATIVE_INFINITY;
      for (int i = 0; i < CHUNK && at < flat.length; i++) {
        int size = 5 + 4 * (int) flat[at + 4];
        System.arraycopy(flat, at, out, to, size);
        out[head] = Math.min(out[head], flat[at]);
        out[head + 1] = Math.min(out[head + 1], flat[at + 1]);
        out[head + 2] = Math.max(out[head + 2], flat[at + 2]);
        out[head + 3] = Math.max(out[head + 3], flat[at + 3]);
        at += size;
        to += size;
      }
      out[head + 4] = head - to;
    }
    return java.util.Arrays.copyOf(out, to);
  }

  private static double[] flat(Map<Integer, Geometry> geoms, int obstacle) {
    Geometry g = geoms.get(obstacle);
    if (g == null) {
      return new double[0];
    }
    int segments = 0;
    int boxes = 0;
    for (int i = 0; i < g.getNumGeometries(); i++) {
      int n = Math.max(1, g.getGeometryN(i).getNumPoints() - 1);
      segments += n;
      boxes += (n + CHUNK - 1) / CHUNK;
    }
    double[] out = new double[5 * boxes + 4 * segments];
    int at = 0;
    for (int i = 0; i < g.getNumGeometries(); i++) {
      Coordinate[] c = g.getGeometryN(i).getCoordinates();
      int n = Math.max(1, c.length - 1);
      for (int from = 0; from < n; from += CHUNK) {
        int m = Math.min(CHUNK, n - from);
        out[at] = out[at + 1] = Double.POSITIVE_INFINITY;
        out[at + 2] = out[at + 3] = Double.NEGATIVE_INFINITY;
        out[at + 4] = m;
        for (int j = 0; j < m; j++) {
          Coordinate p = c[from + j];
          Coordinate q = c[Math.min(from + j + 1, c.length - 1)];
          int s = at + 5 + 4 * j;
          out[s] = p.x;
          out[s + 1] = p.y;
          out[s + 2] = q.x;
          out[s + 3] = q.y;
          out[at] = Math.min(out[at], Math.min(p.x, q.x));
          out[at + 1] = Math.min(out[at + 1], Math.min(p.y, q.y));
          out[at + 2] = Math.max(out[at + 2], Math.max(p.x, q.x));
          out[at + 3] = Math.max(out[at + 3], Math.max(p.y, q.y));
        }
        at += 5 + 4 * m;
      }
    }
    return out;
  }
}
