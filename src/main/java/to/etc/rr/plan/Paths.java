package to.etc.rr.plan;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;
import to.etc.rr.topo.Kernel;
import to.etc.rr.topo.PlanarMap;
import to.etc.rr.topo.Search;
import to.etc.rr.topo.Search.Reach;
import to.etc.rr.topo.Search.Route;
import to.etc.rr.topo.Site;
import to.etc.rr.topo.Sites;
import to.etc.rr.topo.ViaRoom;

/**
 * Routes that may change layer.
 *
 * <p>A route is a chain of searches, one per layer it runs on, joined by vias. The first search
 * starts at the connection's pad; each later one starts from every point the search before could
 * reach, at its cost so far plus the cost of a via. A via is priced like anything else, so whether
 * a connection takes one, and where, falls out of the same cost that decides everything else about
 * it.
 *
 * <p>Where the search before reached copper its net already has on both layers, a through-hole pad
 * or a via, the next one starts from that as well, at no cost: the layer change is there already.
 *
 * <p>The route itself is a {@link Plan}; where a via may be is {@link Legal}.
 */
public final class Paths {
  private Paths() {}

  /** mm: cell of the coarse map of where a via may be. */
  public static final double GRID = Legal.GRID;

  /**
   * How a route is to be found (the options of {@code find} and {@code place}, with their
   * defaults). {@code mode}, {@code hardCap} and {@code congestion} go to every search.
   */
  public static final class How {
    /** New vias at most (null: as many as the parameters allow). */
    public Integer maxVias;

    /** Points where a via has been found not to fit. */
    public List<double[]> struck = List.of();

    /** Per layer: a per-gate cost. */
    public Map<Integer, Map<Integer, Double>> penalty;

    /** Per layer, the outcome of the search from the connection's own pad, if made already. */
    public Map<Integer, Search.Found> first;

    /** What a via costs, if not what the parameters say. */
    public Double viaCost;

    /** Only a route cheaper than this is of interest. */
    public double bound = Double.POSITIVE_INFINITY;

    /**
     * It may run through pads and vias of its net (else it touches nothing but its own two pads).
     */
    public boolean through = true;

    public String mode = "normal";
    public boolean hardCap;
    public boolean congestion = true;

    /** With {@link #hardCap}: the searches take no way that crosses a gate twice within a piece ({@code Search.GATE_ONCE}). */
    public boolean gateOnce = Search.GATE_ONCE;

    /** With {@link #gateOnce}: also in the finds that may overfill a gate ({@code Search.GATE_ONCE_ALL}). */
    public boolean gateOnceAll = Search.GATE_ONCE_ALL;

    /** The most plans {@link Paths#place} tries (0: {@code CostParams.viaTries}); {@link Paths#ONE_PLAN}. */
    public int tries;

    public How copy() {
      How h = new How();
      h.maxVias = maxVias;
      h.struck = struck;
      h.penalty = penalty;
      h.first = first;
      h.viaCost = viaCost;
      h.bound = bound;
      h.through = through;
      h.mode = mode;
      h.hardCap = hardCap;
      h.gateOnce = gateOnce;
      h.gateOnceAll = gateOnceAll;
      h.tries = tries;
      h.congestion = congestion;
      return h;
    }

    public How maxVias(int n) {
      maxVias = n;
      return this;
    }

    public How struck(List<double[]> s) {
      struck = s;
      return this;
    }

    public How first(Map<Integer, Search.Found> f) {
      first = f;
      return this;
    }

    public How viaCost(double c) {
      viaCost = c;
      return this;
    }

    public How bound(double b) {
      bound = b;
      return this;
    }

    public How through(boolean t) {
      through = t;
      return this;
    }

    public How mode(String m) {
      mode = m;
      return this;
    }

    public How hardCap(boolean h) {
      hardCap = h;
      return this;
    }

    public How congestion(boolean c) {
      congestion = c;
      return this;
    }
  }

  public static How how() {
    return new How();
  }

  // ---- locating points ----

  /**
   * With {@code -Dwe.check.locate=true}: after every update the cells are compared with what a
   * fresh sorting of all triangles gives (slow; for tests and for hunting a stale cell).
   */
  public static boolean checkLocate = Boolean.getBoolean("we.check.locate");

  /**
   * What {@link #locate} keeps on the map: the triangles sorted into cells, each cell a row of its
   * triangles, the lowest number first (so that the first one a point is in is the answer, and a
   * cell is read from one place in memory: walking chains of nodes scattered by the updates took 6 %
   * of a mainboard variant, measured 2026-12-27). A triangle is in the cells it reaches into, not in all its corners span (a long thin one
   * across the board would be in every cell of the rectangle around it, and every point looked up
   * there walks past it). Kept up to date triangle by triangle: a via site made, moved or taken out changes a
   * handful of triangles, and sorting all of them again for that took a sixth of a run.
   */
  private static final class LocateGrid {
    double x0;
    double y0;
    double cell;
    int nx;
    int ny;
    /** Per cell its triangles, the lowest number first (null: it never had one), and how many. */
    int[][] cellTri;

    int[] cellN;

    /**
     * A node is one cell of one triangle. Per node its cell, and the next node of its triangle (or,
     * of an unused node, the next unused one: {@code free} is the first).
     */
    int[] cellOf = new int[0];

    int[] triNext = new int[0];
    int free = -1;
    int used = 0;

    /** Per triangle the first of its nodes (-1: it is in no cell). */
    int[] triHead = new int[0];

    /** Per edge the triangles it had when last seen. */
    int[] edgeT = new int[0];

    /** {@code pmap.changes} when the cells were last brought up to date (-1: never). */
    long seen = -1;

    int[] dirty = new int[64];

    /** The cells the corners of triangle t span: i0, i1, j0, j1 (i0 > i1 or j0 > j1: none). */
    void range(PlanarMap pmap, int t, int[] out) {
      int a = pmap.triV[3 * t];
      int b = pmap.triV[3 * t + 1];
      int c = pmap.triV[3 * t + 2];
      double[] vx = pmap.vx;
      double[] vy = pmap.vy;
      out[0] = Math.max((int) Math.floor((Math.min(vx[a], Math.min(vx[b], vx[c])) - x0) / cell), 0);
      out[1] = Math.min((int) Math.floor((Math.max(vx[a], Math.max(vx[b], vx[c])) - x0) / cell), nx - 1);
      out[2] = Math.max((int) Math.floor((Math.min(vy[a], Math.min(vy[b], vy[c])) - y0) / cell), 0);
      out[3] = Math.min((int) Math.floor((Math.max(vy[a], Math.max(vy[b], vy[c])) - y0) / cell), ny - 1);
    }

    /**
     * Whether no point of cell (i, j) can pass {@link #locate}'s test for triangle t: the whole
     * cell, taken a little larger than it is, lies on the outer side of one of the sides. The test
     * is {@code locate}'s own expression, at the corner of the cell where it is largest; the
     * margin of the cell is far more than the rounding of that expression, so a triangle is never
     * left out of a cell in which {@code locate} would have found it.
     */
    boolean misses(PlanarMap pmap, int t, int i, int j) {
      int[] triV = pmap.triV;
      double[] vx = pmap.vx;
      double[] vy = pmap.vy;
      double margin = 1e-6 * cell;
      double lowX = x0 + i * cell - margin;
      double highX = x0 + (i + 1) * cell + margin;
      double lowY = y0 + j * cell - margin;
      double highY = y0 + (j + 1) * cell + margin;
      for (int k = 0; k < 3; k++) {
        int a = triV[3 * t + (k + 1) % 3];
        int c = triV[3 * t + (k + 2) % 3];
        double dx = vx[c] - vx[a];
        double dy = vy[c] - vy[a];
        double x = dy >= 0 ? lowX : highX;
        double y = dx >= 0 ? highY : lowY;
        if (dx * (y - vy[a]) - dy * (x - vx[a]) < -1e-12) {
          return true;
        }
      }
      return false;
    }

    void take(int t) {
      if (t >= triHead.length) {
        return;
      }
      for (int mine = triHead[t]; mine >= 0; ) {
        int c = cellOf[mine];
        int[] row = cellTri[c];
        int n = cellN[c];
        int k = 0;
        while (row[k] != t) {
          k++;
        }
        System.arraycopy(row, k + 1, row, k, n - k - 1);
        cellN[c] = n - 1;
        int after = triNext[mine];
        triNext[mine] = free;
        free = mine;
        mine = after;
      }
      triHead[t] = -1;
    }

    void put(PlanarMap pmap, int t, int[] r) {
      if (t >= triHead.length) {
        int had = triHead.length;
        triHead = Arrays.copyOf(triHead, Math.max(t + 1, 2 * had));
        Arrays.fill(triHead, had, triHead.length, -1);
      }
      range(pmap, t, r);
      for (int i = r[0]; i <= r[1]; i++) {
        for (int j = r[2]; j <= r[3]; j++) {
          if (misses(pmap, t, i, j)) {
            continue;
          }
          int node = free;
          if (node >= 0) {
            free = triNext[node];
          } else {
            if (used >= cellOf.length) {
              int n = Math.max(1024, 2 * cellOf.length);
              cellOf = Arrays.copyOf(cellOf, n);
              triNext = Arrays.copyOf(triNext, n);
            }
            node = used++;
          }
          int c = i * ny + j;
          int[] row = cellTri[c];
          int n = cellN[c];
          if (row == null) {
            row = cellTri[c] = new int[4];
          } else if (n == row.length) {
            row = cellTri[c] = Arrays.copyOf(row, 2 * n);
          }
          int k = n;
          while (k > 0 && row[k - 1] > t) {
            row[k] = row[k - 1];
            k--;
          }
          row[k] = t;
          cellN[c] = n + 1;
          cellOf[node] = c;
          triNext[node] = triHead[t];
          triHead[t] = node;
        }
      }
    }

    private final int[] r = new int[4];

    /** Whether cell c's row has triangle t, and is in order (for the check). */
    private boolean inRow(int c, int t) {
      boolean has = false;
      for (int k = 0; k < cellN[c]; k++) {
        has |= cellTri[c][k] == t;
        if (k > 0 && cellTri[c][k - 1] >= cellTri[c][k]) {
          return false;
        }
      }
      return has;
    }

    /** The cells as the map is now. */
    void update(PlanarMap pmap) {
      int edges = pmap.edgeV.length / 2;
      if (seen < 0) {
        for (int t = 0; t < pmap.numTriangles; t++) {
          put(pmap, t, r);
        }
        edgeT = Arrays.copyOf(pmap.edgeT, 2 * edges);
      } else {
        // The triangles whose shape has changed are those of the edges changed since: the ones an
        // edge had, and the ones it has now.
        if (edgeT.length < 2 * edges) {
          int had = edgeT.length;
          edgeT = Arrays.copyOf(edgeT, 2 * edges);
          Arrays.fill(edgeT, had, edgeT.length, -1);
        }
        long[] changed = pmap.edgeChanged;
        int n = 0;
        boolean listed = !pmap.movedMany;
        int count = listed ? pmap.movedEdges.size() : edges;
        for (int q = 0; q < count; q++) {
          int e = listed ? pmap.movedEdges.get(q) : q;
          if (changed[e] > seen) {
            if (n + 4 > dirty.length) {
              dirty = Arrays.copyOf(dirty, 2 * dirty.length);
            }
            dirty[n++] = edgeT[2 * e];
            dirty[n++] = edgeT[2 * e + 1];
            dirty[n++] = edgeT[2 * e] = pmap.edgeT[2 * e];
            dirty[n++] = edgeT[2 * e + 1] = pmap.edgeT[2 * e + 1];
          }
        }
        for (int k = 0; k < n; k++) {
          if (dirty[k] >= 0) {
            take(dirty[k]);
          }
        }
        for (int k = 0; k < n; k++) {
          int t = dirty[k];
          if (t >= 0 && t < pmap.numTriangles && (t >= triHead.length || triHead[t] < 0)) {
            put(pmap, t, r);
          }
        }
      }
      seen = pmap.changes;
      pmap.movedEdges.clear();
      pmap.movedMany = false;
      if (checkLocate) {
        // Every triangle is in the cells a fresh sorting gives it: the same cells in the same order
        // (a triangle's nodes are chained last first), and each cell's row has it, lowest first.
        for (int t = 0; t < pmap.numTriangles; t++) {
          range(pmap, t, r);
          int node = t < triHead.length ? triHead[t] : -1;
          for (int i = r[1]; i >= r[0]; i--) {
            for (int j = r[3]; j >= r[2]; j--) {
              if (misses(pmap, t, i, j)) {
                continue;
              }
              if (node < 0 || cellOf[node] != i * ny + j || !inRow(i * ny + j, t)) {
                throw new IllegalStateException(
                    "the cells of triangle " + t + " are out of date: cell " + i + ", " + j + " of "
                        + Arrays.toString(r) + " is not kept");
              }
              node = triNext[node];
            }
          }
          if (node >= 0) {
            throw new IllegalStateException(
                "the cells of triangle " + t + " are out of date: it is kept in cell " + cellOf[node] / ny + ", "
                    + cellOf[node] % ny + ", outside " + Arrays.toString(r));
          }
        }
      }
    }
  }

  /** Triangle of the map containing each point (-1 = none): of several, the one with the lowest number. */
  public static int[] locate(PlanarMap pmap, double[] px, double[] py) {
    int[] out = new int[px.length];
    LocateGrid grid = grid(pmap);
    int[] triV = pmap.triV;
    double[] vx = pmap.vx;
    double[] vy = pmap.vy;
    for (int n = 0; n < px.length; n++) {
      double x = px[n];
      double y = py[n];
      out[n] = -1;
      double fi = Math.floor((x - grid.x0) / grid.cell);
      double fj = Math.floor((y - grid.y0) / grid.cell);
      if (fi < 0 || fj < 0 || fi >= grid.nx || fj >= grid.ny) {
        continue;
      }
      int at = (int) fi * grid.ny + (int) fj;
      int[] row = grid.cellTri[at];
      for (int q = 0, m = grid.cellN[at]; q < m; q++) { // (lowest number first: the first it is in)
        int t = row[q];
        boolean inside = true;
        for (int k = 0; k < 3; k++) {
          int a = triV[3 * t + (k + 1) % 3];
          int c = triV[3 * t + (k + 2) % 3];
          if ((vx[c] - vx[a]) * (y - vy[a]) - (vy[c] - vy[a]) * (x - vx[a]) < -1e-12) {
            inside = false;
            break;
          }
        }
        if (inside) {
          out[n] = t;
          break;
        }
      }
    }
    return out;
  }

  /**
   * What {@link #locate} must give, the slow way and without the cells' chains: of all triangles
   * whose corners span the point's cell, the lowest that passes the test. For the tests.
   */
  static int[] locatePlain(PlanarMap pmap, double[] px, double[] py) {
    int[] out = new int[px.length];
    LocateGrid grid = grid(pmap);
    int[] r = new int[4];
    for (int n = 0; n < px.length; n++) {
      out[n] = -1;
      double fi = Math.floor((px[n] - grid.x0) / grid.cell);
      double fj = Math.floor((py[n] - grid.y0) / grid.cell);
      if (fi < 0 || fj < 0 || fi >= grid.nx || fj >= grid.ny) {
        continue;
      }
      for (int t = 0; t < pmap.numTriangles && out[n] < 0; t++) {
        grid.range(pmap, t, r);
        if (fi < r[0] || fi > r[1] || fj < r[2] || fj > r[3]) {
          continue;
        }
        boolean inside = true;
        for (int k = 0; k < 3 && inside; k++) {
          int a = pmap.triV[3 * t + (k + 1) % 3];
          int c = pmap.triV[3 * t + (k + 2) % 3];
          inside =
              !((pmap.vx[c] - pmap.vx[a]) * (py[n] - pmap.vy[a]) - (pmap.vy[c] - pmap.vy[a]) * (px[n] - pmap.vx[a])
                  < -1e-12);
        }
        if (inside) {
          out[n] = t;
        }
      }
    }
    return out;
  }

  /** The grid of {@link #locate}, up to date with the map. */
  private static LocateGrid grid(PlanarMap pmap) {
    LocateGrid grid = (LocateGrid) pmap.attached.get("_locate_grid");
    if (grid == null) {
      // The triangles sorted into cells, about two cells to a triangle. The board's extent, not
      // the tables': unused slots are parked far away.
      double[] b = Geo.bounds(pmap.freeSpace.free());
      grid = new LocateGrid();
      grid.x0 = b[0];
      grid.y0 = b[1];
      grid.cell =
          Math.max(Math.max(b[2] - b[0], b[3] - b[1]), 1e-6)
              / Math.max(16.0, Math.sqrt(2.0 * pmap.numTriangles));
      grid.nx = (int) ((b[2] - b[0]) / grid.cell) + 1;
      grid.ny = (int) ((b[3] - b[1]) / grid.cell) + 1;
      grid.cellTri = new int[grid.nx * grid.ny][];
      grid.cellN = new int[grid.nx * grid.ny];
      pmap.attached.put("_locate_grid", grid);
      pmap.moved = true;
    }
    if (pmap.moved || grid.seen != pmap.changes) {
      grid.update(pmap);
      pmap.moved = false;
    }
    return grid;
  }

  /** The triangle of the map containing one point (-1 = none). */
  public static int locate(PlanarMap pmap, double x, double y) {
    return locate(pmap, new double[] {x}, new double[] {y})[0];
  }

  // ---- via points ----

  /** Points where a route may change layer: each with its cost so far and where it came from. */
  record Points(double[] x, double[] y, double[] cost, int[] layer, int[] tri) {
    int size() {
      return x.length;
    }
  }

  /** The vias among a list of pads, each with its centre: what {@link #viaPads} keeps. */
  record ViaPads(List<Pad> of, int size, Pad[] pad, double[][] centre) {}

  /** For the tests: every {@link #viaPads} compares what is kept with what the pads give now. */
  static boolean checkViaPads = false;

  /**
   * The board's vias with their centres, worked out once for the board's list of pads: a search
   * asks for them every time it may change layer, and a pad works its centre out from its shape.
   * The centres are shared: read them only.
   */
  static ViaPads viaPads(Context ctx) {
    List<Pad> pads = ctx.board.pads;
    ViaPads kept = ctx.viaPads;
    if (kept == null || kept.of() != pads || kept.size() != pads.size()) {
      kept = viaPadsOf(pads);
      ctx.viaPads = kept;
    } else if (checkViaPads) {
      ViaPads now = viaPadsOf(pads);
      boolean same = now.pad().length == kept.pad().length;
      for (int i = 0; same && i < now.pad().length; i++) {
        same = now.pad()[i] == kept.pad()[i] && Arrays.equals(now.centre()[i], kept.centre()[i]);
      }
      if (!same) {
        throw new IllegalStateException("the kept vias of the board are not the ones its pads give now");
      }
    }
    return kept;
  }

  private static ViaPads viaPadsOf(List<Pad> pads) {
    List<Pad> vias = new ArrayList<>();
    for (Pad p : pads) {
      if (p.isVia) {
        vias.add(p);
      }
    }
    double[][] centre = new double[vias.size()][];
    for (int i = 0; i < centre.length; i++) {
      centre[i] = vias.get(i).centre();
    }
    return new ViaPads(pads, pads.size(), vias.toArray(new Pad[0]), centre);
  }

  /**
   * The points a new via must keep its distance from: the vias there are, and {@code struck}. In
   * order of x.
   */
  static double[][] taken(Context ctx, List<double[]> struck) {
    return taken(ctx, struck, -1);
  }

  /**
   * The same for a via of {@code net} (-1: of any): with {@code Rules.OWN_CLEARANCE_VIAS} the third
   * row says by how much less than the largest clearance of any class it keeps from each, and by how
   * much the radius of each is less than the largest via's.
   */
  static double[][] taken(Context ctx, List<double[]> struck, int net) {
    return taken(ctx, struck, net, ctx.ownVias() && net >= 0 && !X_VIA_APART);
  }

  /** The same; {@code own}: by what the two nets ask and the vias' own sizes (a test sets it). */
  static double[][] taken(Context ctx, List<double[]> struck, int net, boolean own) {
    List<double[]> pts = new ArrayList<>();
    ViaPads vias = viaPads(ctx);
    if (X_VIA_APART) {
      // {x, y, by how much its radius is less than the largest via's}: a via of a net whose via is
      // the default's stands nearer to another than the wide via of a pair may.
      Rules rules = ctx.board.rules;
      double largest = rules.largestVia();
      for (Site s : ctx.layers.get(0).pmap.sites.values()) {
        if (s.active()) {
          pts.add(new double[] {s.centre[0], s.centre[1], Math.max(0.0, (largest - rules.viaDiameter(s.net)) / 2.0)});
        }
      }
      for (int i = 0; i < vias.pad().length; i++) {
        Pad p = vias.pad()[i];
        double[] c = vias.centre()[i];
        // (a via whose size is not known as a circle: taken for the largest, as before)
        pts.add(new double[] {c[0], c[1], p.radius == null ? 0.0 : Math.max(0.0, largest / 2.0 - p.radius)});
      }
      for (double[] s : struck) {
        pts.add(new double[] {s[0], s[1], 0.0});
      }
    } else if (own) {
      Rules rules = ctx.board.rules;
      double widest = rules.widestAny();
      double largest = rules.largestVia();
      for (Site s : ctx.layers.get(0).pmap.sites.values()) {
        if (s.active()) {
          pts.add(new double[] {s.centre[0], s.centre[1], Math.max(0.0, widest - rules.viaPair(net, s.net)) + Math.max(0.0, (largest - rules.viaDiameter(s.net)) / 2.0)});
        }
      }
      for (int i = 0; i < vias.pad().length; i++) {
        double[] c = vias.centre()[i];
        Pad p = vias.pad()[i];
        double smaller = p.radius == null ? 0.0 : Math.max(0.0, largest / 2.0 - p.radius); // (its size not known as a circle: taken for the largest)
        pts.add(new double[] {c[0], c[1], Math.max(0.0, widest - rules.viaPair(net, p.netId)) + smaller});
      }
      for (double[] s : struck) {
        pts.add(new double[] {s[0], s[1], 0.0});
      }
    } else {
      for (Site s : ctx.layers.get(0).pmap.sites.values()) {
        if (s.active()) {
          pts.add(s.centre);
        }
      }
      pts.addAll(Arrays.asList(vias.centre()));
      pts.addAll(struck);
    }
    List<double[]> sorted = new ArrayList<>(pts);
    sorted.sort((a, b) -> Double.compare(a[0], b[0])); // (stable)
    double[] tx = new double[sorted.size()];
    double[] ty = new double[sorted.size()];
    double[] less = X_VIA_APART || own ? new double[sorted.size()] : null;
    for (int i = 0; i < tx.length; i++) {
      tx[i] = sorted.get(i)[0];
      ty[i] = sorted.get(i)[1];
      if (less != null) {
        less[i] = sorted.get(i)[2];
      }
    }
    return less == null ? new double[][] {tx, ty} : new double[][] {tx, ty, less};
  }

  /**
   * Being judged (review of 2026-12-06, X2; {@code -Dwe.x.viaApart=true}): a new via keeps from each
   * via there is by that via's own size, not by the largest via of any net. Without it one wide
   * via (a joined pair's, a class's) pushes every net's vias as far apart as if all were wide. It
   * changes nothing where every via has one size.
   */
  static final boolean X_VIA_APART = Boolean.getBoolean("we.x.viaApart");

  /**
   * Being judged ({@code -Dwe.x.viaKeeps=true}; 2026-12-27): a point is offered for a via only if
   * the wires that cut a corner of its triangle fit between the via and that corner when the
   * corner is itself a via, whose own keep-off the gate between the two loses as well. Without it
   * the search counts only the new via's keep-off, and the plan is refused when it is placed ("no
   * room beside the via") and searched again without any of its vias: on the mainboard 3958 of the
   * 6721 refusals of a variant were of that kind, on km11g-big and stm32h7-hdmi-sodimm about six in
   * ten of those had another via at the corner.
   *
   * <p>Not in the pairs laid alone first ({@code CostParams.alone}): that stage stays as it is. One
   * pair of the mainboard is laid there only at the stage's last resort, and with this switch in
   * that stage the resort failed on two seeds of three (the pair routed as two loose nets, out of
   * skew); a default would have to say what the pairs' stage does.
   */
  static final boolean X_VIA_KEEPS = Boolean.getBoolean("we.x.viaKeeps");

  /**
   * T94, on since 2026-12-29 ({@code -Dwe.viaRoom=false} turns it off): a point is offered for a via if the gates from it to the
   * corners of its triangle will hold the wires that cut them, reckoned as the commit reckons them ({@link ViaRoom}).
   * Without it the search has an estimate: it counts every wire as one, also those that take no room there, and leaves out
   * another via's keep-off, the copper that is nearer than the corner, and the local rules. In the place of {@link
   * #X_VIA_KEEPS}, which mends the keep-off alone; like it not in the pairs laid alone first.
   */
  static final boolean VIA_ROOM = !"false".equals(System.getProperty("we.viaRoom"));

  /** What says whether a via of {@code net} has room on a layer ({@link #VIA_ROOM}); null: the kernel's own estimate. */
  private static ViaRoom gates(Context ctx, Layer layer, int net) {
    return VIA_ROOM && !ctx.params.alone
        ? new ViaRoom(layer.pmap, layer.state, net, Sites.keepOff(ctx.board.rules, net), Sites.MIN_ROOM * Sites.SITE_RADIUS)
        : null;
  }


  /**
   * Where a route that the search {@code seen} brought this far on layer {@code la} may change
   * layer: the points it reached where a via is legal and fits, each at its cost so far plus a via.
   * Points that cannot lead to a route cheaper than {@code bound} are left out. Returns null if
   * there are none. {@code onward}: the part of the straight line from a point to the goal that the
   * way on costs at least.
   */
  static Points viaPoints(
      Context ctx,
      int net,
      int la,
      Reach seen,
      double[] goal,
      double bound,
      double[][] taken,
      double viaCost,
      double onward) {
    Rules rules = ctx.board.rules;
    Legal legal = ctx.legal(net);
    PlanarMap pmap = ctx.layers.get(la).pmap;
    Kernel.ViaPoints v =
        Kernel.viaPoints(
            seen.tris,
            seen.cost,
            seen.tris.length,
            viaCost,
            bound,
            goal[0],
            goal[1],
            onward,
            pmap.triV,
            pmap.vx,
            pmap.vy,
            ctx.layers.get(la).state.corner,
            pmap.pitch,
            Sites.keepOff(rules, net),
            Sites.MIN_ROOM * Sites.SITE_RADIUS,
            legal.offered,
            legal.nx,
            legal.ny,
            legal.x0,
            legal.y0,
            GRID,
            taken[0],
            taken[1],
            taken.length > 2 ? taken[2] : null,
            // (from the vias there, of any size: this one's radius and the largest's)
            (rules.viaDiameter(net) + rules.largestVia()) / 2.0 + rules.widestAny() + 0.02,
            X_VIA_KEEPS && !ctx.params.alone ? Sites.vertexKeep(pmap) : null,
            gates(ctx, ctx.layers.get(la), net));
    if (legal.cut != null) { // (Legal.EXACT_POINTS: the kernel knows the cells; the points of a cell an outline cuts are asked one by one)
      int m = v.x().length;
      int kept = 0;
      boolean[] ok = new boolean[m];
      for (int i = 0; i < m; i++) {
        ok[i] = legal.stands(v.x()[i], v.y()[i]);
        if (ok[i]) {
          kept++;
        }
      }
      if (kept < m) {
        double[] x = new double[kept];
        double[] y = new double[kept];
        double[] c = new double[kept];
        int[] tr = new int[kept];
        for (int i = 0, j = 0; i < m; i++) {
          if (ok[i]) {
            x[j] = v.x()[i];
            y[j] = v.y()[i];
            c[j] = v.cost()[i];
            tr[j] = v.tri()[i];
            j++;
          }
        }
        v = new Kernel.ViaPoints(x, y, c, tr);
      }
    }
    if (v.x().length == 0) {
      return null;
    }
    int[] layer = new int[v.x().length];
    Arrays.fill(layer, la);
    return new Points(v.x(), v.y(), v.cost(), layer, v.tri());
  }

  /**
   * T8 ({@code -Dwe.pairs.viaAhead=COS}, -0.5 since 2026-12-12; NaN: off): a pair routed as one wide net may not
   * turn back at a via ({@code Context.turnsBack}), and a plan that does is refused when it is
   * placed and planned again without that point: in Glasgow's corner at U8 12 229 of 14 626 refused
   * plans were refused for it, 58 % of the run's time. With the switch the search does not offer
   * such a net a via point at which the straight way in from its own pad and the straight way on
   * to the goal turn sharper than COS (their cosine: 0 a quarter turn, -1 nothing left out). The
   * straight lines stand for the routes, which are not known yet, so the test at placing stays.
   */
  static final double VIA_AHEAD = Double.parseDouble(System.getProperty("we.pairs.viaAhead", "-0.5"));

  /** {@code pts} without the points {@link #VIA_AHEAD} leaves out for this connection; null if none. */
  static Points ahead(Context ctx, Connection conn, double[] goal, Points pts) {
    if (pts == null || Double.isNaN(VIA_AHEAD) || !ctx.board.prized.contains(conn.netId)) {
      return pts;
    }
    double[] from = ctx.padCentre(conn.src);
    int n = pts.size();
    boolean[] keep = new boolean[n];
    int kept = 0;
    for (int i = 0; i < n; i++) {
      double ax = pts.x()[i] - from[0];
      double ay = pts.y()[i] - from[1];
      double bx = goal[0] - pts.x()[i];
      double by = goal[1] - pts.y()[i];
      double la = Math.hypot(ax, ay);
      double lb = Math.hypot(bx, by);
      keep[i] = la < 1e-9 || lb < 1e-9 || (ax * bx + ay * by) >= VIA_AHEAD * la * lb;
      if (keep[i]) {
        kept++;
      }
    }
    if (kept == n) {
      return pts;
    }
    if (kept == 0) {
      return null;
    }
    double[] x = new double[kept];
    double[] y = new double[kept];
    double[] cost = new double[kept];
    int[] layer = new int[kept];
    int[] tri = new int[kept];
    for (int i = 0, j = 0; i < n; i++) {
      if (keep[i]) {
        x[j] = pts.x()[i];
        y[j] = pts.y()[i];
        cost[j] = pts.cost()[i];
        layer[j] = pts.layer()[i];
        tri[j] = pts.tri()[i];
        j++;
      }
    }
    return new Points(x, y, cost, layer, tri);
  }

  /** Where a search may start from via points: triangles on its layer, costs, points, sources. */
  record SeedSet(int[] tris, double[] cost, double[] x, double[] y, int[] layer, int[] tri) {}

  /**
   * Where the next search, on layer {@code onto}, may start: the via points of the other layers
   * ({@code sources}, per layer) that have room on this one too and can still lead to a route
   * cheaper than {@code bound}. Returns null if there are none.
   */
  static SeedSet seeds(
      Context ctx,
      int net,
      Map<Integer, Points> sources,
      Layer onto,
      double[] goal,
      double bound,
      double onward) {
    List<Points> parts = new ArrayList<>();
    for (var e : sources.entrySet()) {
      if (e.getKey() != onto.index && e.getValue() != null) {
        parts.add(e.getValue());
      }
    }
    if (parts.isEmpty()) {
      return null;
    }
    int n = 0;
    for (Points p : parts) {
      n += p.size();
    }
    double[] px = new double[n];
    double[] py = new double[n];
    double[] cost = new double[n];
    int[] sl = new int[n];
    int[] st = new int[n];
    int i = 0;
    for (Points p : parts) {
      for (int k = 0; k < p.size(); k++, i++) {
        px[i] = p.x()[k];
        py[i] = p.y()[k];
        cost[i] = p.cost()[k];
        sl[i] = p.layer()[k];
        st[i] = p.tri()[k];
      }
    }
    PlanarMap pmap = onto.pmap;
    // The cheap question first: only the points that can still lead to a cheaper route are looked
    // up in this layer's map (measured 2026-12-06: the looking up of all of them was up to a tenth
    // of a run, and most are too dear).
    int[] cand = new int[n];
    int nc = 0;
    for (int k = 0; k < n; k++) {
      if (cost[k] + onward * Geo.hypot(px[k] - goal[0], py[k] - goal[1]) < bound) {
        cand[nc++] = k;
      }
    }
    double[] cx = new double[nc];
    double[] cy = new double[nc];
    for (int j = 0; j < nc; j++) {
      cx[j] = px[cand[j]];
      cy[j] = py[cand[j]];
    }
    int[] tris = locate(pmap, cx, cy);
    int m = 0;
    for (int j = 0; j < nc; j++) {
      if (tris[j] >= 0) {
        m++;
      }
    }
    int[] at = new int[m];
    int[] t1 = new int[m];
    double[] x1 = new double[m];
    double[] y1 = new double[m];
    for (int j = 0, k = 0; j < nc; j++) {
      if (tris[j] >= 0) {
        at[k] = cand[j];
        t1[k] = tris[j];
        x1[k] = cx[j];
        y1[k] = cy[j];
        k++;
      }
    }
    ViaRoom gates = gates(ctx, onto, net);
    boolean[] room =
        gates != null ? gates.hold(t1, x1, y1) : Kernel.rooms(
            pmap.triV,
            pmap.vx,
            pmap.vy,
            onto.state.corner,
            pmap.pitch,
            Sites.keepOff(ctx.board.rules, net),
            Sites.MIN_ROOM * Sites.SITE_RADIUS,
            t1,
            x1,
            y1,
            X_VIA_KEEPS && !ctx.params.alone ? Sites.vertexKeep(pmap) : null);
    int kept = 0;
    for (boolean r : room) {
      if (r) {
        kept++;
      }
    }
    if (kept == 0) {
      return null;
    }
    int[] tt = new int[kept];
    double[] cc = new double[kept];
    double[] xx = new double[kept];
    double[] yy = new double[kept];
    int[] ll = new int[kept];
    int[] tr = new int[kept];
    for (int k = 0, j = 0; k < m; k++) {
      if (room[k]) {
        int q = at[k];
        tt[j] = t1[k];
        cc[j] = cost[q];
        xx[j] = px[q];
        yy[j] = py[q];
        ll[j] = sl[q];
        tr[j] = st[q];
        j++;
      }
    }
    return new SeedSet(tt, cc, xx, yy, ll, tr);
  }

  // ---- placing and finding ----

  /** {@link #place(Context, Connection, Plan, How)} as the plan was made by default. */
  public static boolean place(Context ctx, Connection conn, Plan path) {
    return place(ctx, conn, path, new How());
  }

  /**
   * Commits {@code path}. If it does not fit as planned, plans again ({@code how}: as the first
   * plan was made), {@code CostParams.viaTries} plans at most: without the point where a via did
   * not fit, or, if it has no via, without going through pads of its net.
   */
  public static boolean place(Context ctx, Connection conn, Plan path, How how) {
    how = how.copy();
    List<double[]> struck = new ArrayList<>(how.struck); // (empty, but for a connection the negotiation's rule hands the earlier rounds' to)
    ctx.lastStruck = struck;
    final int tries = how.tries > 0 ? how.tries : ctx.params.viaTries;
    String kind = PLACE_LOG ? (ctx.board.rules.netVia.containsKey(conn.netId) ? "own via" : "plain") : null;
    for (int i = 0; i < tries; i++) {
      if (path == null) {
        if (PLACE_LOG) {
          placed(kind + ": given up, no plan at try " + (i + 1));
        }
        return false;
      }
      List<Context.Refusal> asked = ctx.refusals;
      List<Context.Refusal> said = null;
      if (PLACE_LOG) { // (noting a refusal changes nothing else)
        said = new ArrayList<>();
        ctx.refusals = said;
      }
      boolean in;
      try {
        in = ctx.commit(conn, path);
      } finally {
        if (PLACE_LOG) {
          ctx.refusals = asked;
          if (asked != null) {
            asked.addAll(said);
          }
        }
      }
      if (in) {
        if (PLACE_LOG) {
          placed(kind + ": placed at try " + (i + 1));
        }
        return true;
      }
      if (PLACE_LOG) {
        placed(kind + ": refused, " + path.vias().size() + " vias: " + (said.isEmpty() ? "no reason noted (a pair as one net: the plan turns back at a via)" : said.get(said.size() - 1).why()));
      }
      struck.addAll(path.vias());
      if (path.vias().isEmpty()) {
        if (!how.through) {
          if (PLACE_LOG) {
            placed(kind + ": given up, a plan without a via refused at try " + (i + 1));
          }
          return false; // (the same plan would come again: nothing is struck, nothing has changed)
        }
        how.through = false;
      }
      // Nothing has changed (a refused plan leaves no trace), so the searches from the pad stand.
      How again = how.copy();
      again.struck = new ArrayList<>(struck);
      again.first = path.first;
      path = find(ctx, conn, again);
    }
    if (PLACE_LOG) {
      placed(kind + ": given up after " + tries + " plans");
    }
    return false;
  }

  /**
   * Tool ({@code -Dwe.placeLog=true}): counts what becomes of every plan {@link #place} is given
   * (placed at which try, refused and why, given up), over all variants, apart for the nets with a
   * via of their own (a joined pair's wide net), and prints the counts when the program ends. It
   * changes no routing.
   */
  static final boolean PLACE_LOG = Boolean.getBoolean("we.placeLog");

  private static final java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.atomic.LongAdder> PLACED =
      new java.util.concurrent.ConcurrentHashMap<>();

  static {
    if (PLACE_LOG) {
      Runtime.getRuntime()
          .addShutdownHook(
              new Thread(
                  () -> {
                    System.out.println("placeLog: what became of the plans given to place, all variants:");
                    for (var e : new java.util.TreeMap<>(PLACED).entrySet()) {
                      System.out.println("  " + e.getValue().sum() + "  " + e.getKey());
                    }
                    System.out.flush();
                  }));
    }
  }

  private static void placed(String what) {
    PLACED.computeIfAbsent(what, k -> new java.util.concurrent.atomic.LongAdder()).increment();
  }

  /** {@link #find(Context, Connection, How)} with the defaults. */
  public static Plan find(Context ctx, Connection conn) {
    return find(ctx, conn, new How());
  }

  /** What one layer's search of a hop saw, the via points it started from, and pads' layers. */
  private record Reached(Reach seen, SeedSet from, Map<Integer, Integer> padLayer) {}

  private record Best(double cost, int hop, int layer, Route route) {}

  /** What a pad of the net was reached at, and on which layer. */
  private record PadAt(double cost, int layer) {}

  private static Search.Options search(Context ctx, Connection conn, double[] goal, How how) {
    return Search.options()
        .params(ctx.params)
        .weight(conn.weight)
        .net(conn.netId)
        .reach(true)
        .target(goal)
        .through(how.through)
        .mode(how.mode)
        .hardCap(how.hardCap)
        .gateOnce(how.gateOnce)
        .gateOnceAll(onceAll(ctx, how))
        .congestion(how.congestion);
  }

  /**
   * Cheapest route for the connection, with at most {@code maxVias} new vias (default: as many as
   * the parameters allow). It may run through pads and vias of its net and change layer at them
   * (unless {@code through} is false: then it touches nothing but its own two pads). {@code mode},
   * {@code hardCap} and {@code congestion} go to every search; {@code penalty} is per layer. {@code
   * struck}: points where a via has been found not to fit. {@code first}: per layer, the outcome of
   * the search from the connection's own pad, where the caller has made it already. {@code
   * viaCost}: what a via costs, if not what the parameters say. {@code bound}: only a route cheaper
   * than this is of interest (the searches stop short of anything else).
   */
  public static Plan find(Context ctx, Connection conn, How how) {
    var params = ctx.params;
    double viaCost = how.viaCost == null ? params.viaCost : how.viaCost;
    int maxVias = how.maxVias == null ? (ctx.vias() ? params.maxVias : 0) : how.maxVias;
    // of layer: at a new via, or at copper the net has on both
    int changes = ctx.layers.size() > 1 ? params.maxVias : 0;
    double[] goal = ctx.padCentre(conn.dst);
    Map<Integer, Map<Integer, Double>> penalty = how.penalty == null ? Map.of() : how.penalty;
    // What the way on from a via costs at least, of the straight line: all of it if the net has
    // no copper but this connection's; else next to nothing, since it may lead along that copper.
    double onward = ctx.pairs.contains(conn.netId) ? 1.0 : Kernel.RIDE;
    Best best = null;
    Map<Integer, Search.Found> fromPad = new LinkedHashMap<>();
    // per layer: what the search saw, the via points it started from, the layer each pad it
    // started from was reached on
    Map<Integer, Reached> reached = new LinkedHashMap<>();
    for (Layer layer : ctx.layers) {
      if (!ctx.board.traces(layer.index, conn.netId) || !layer.pmap.padEdges.containsKey(conn.src)) {
        continue;
      }
      Search.Found f;
      if (how.first != null
          && !how.first.isEmpty()
          && how.first.containsKey(layer.index)
          && how.through) {
        f = how.first.get(layer.index);
      } else {
        f =
            Search.search(
                layer.pmap,
                layer.state,
                conn.src,
                conn.dst,
                search(ctx, conn, goal, how).penalty(penalty.get(layer.index)).bound(how.bound));
      }
      fromPad.put(layer.index, f);
      reached.put(layer.index, new Reached(changes > 0 ? led(ctx, f.reach(), how) : null, null, Map.of()));
      Route r = f.route();
      if (r != null && (best == null || r.cost < best.cost())) {
        best = new Best(r.cost, 0, layer.index, r);
      }
    }
    List<Map<Integer, Reached>> hops = new ArrayList<>();
    hops.add(reached);
    double[][] taken = maxVias > 0 ? taken(ctx, how.struck, conn.netId) : null;
    // (layer, pad of the net) -> the least cost at which a search has been at it there
    Map<Long, Double> had = new HashMap<>();
    for (int hop = 1; hop <= changes; hop++) {
      double limit = best != null ? best.cost() : how.bound;
      Map<Integer, Points> sources = new LinkedHashMap<>();
      if (hop <= maxVias) {
        for (var e : reached.entrySet()) {
          if (e.getValue().seen() != null) {
            sources.put(
                e.getKey(),
                ahead(
                    ctx,
                    conn,
                    goal,
                    viaPoints(
                        ctx,
                        conn.netId,
                        e.getKey(),
                        e.getValue().seen(),
                        goal,
                        limit,
                        taken,
                        viaCost,
                        onward)));
          }
        }
      }
      // copper of the net that was reached: pad -> (cost, on which layer)
      Map<Integer, PadAt> pads = new LinkedHashMap<>();
      for (var e : reached.entrySet()) {
        Reach seen = e.getValue().seen();
        if (seen == null) {
          continue;
        }
        int la = e.getKey();
        for (var pe : seen.pads.entrySet()) {
          int pad = pe.getKey();
          double cost = pe.getValue().cost();
          long key = key(la, pad);
          had.put(key, Math.min(cost, had.getOrDefault(key, Double.POSITIVE_INFINITY)));
          PadAt was = pads.get(pad);
          if (cost < limit && cost < (was == null ? Double.POSITIVE_INFINITY : was.cost())) {
            pads.put(pad, new PadAt(cost, la));
          }
        }
      }
      reached = new LinkedHashMap<>();
      hops.add(reached);
      for (Layer layer : ctx.layers) {
        if (!ctx.board.traces(layer.index, conn.netId)) {
          continue; // a power plane, or closed to the net: a via passes through it, no trace goes on from there
        }
        if (hop == changes && !layer.pmap.padEdges.containsKey(conn.dst)) {
          // the last change of layer: on a layer the pad is not on no route can end, and what a
          // search reaches there is used by no later one (it would run over the whole layer)
          continue;
        }
        SeedSet seeds = seeds(ctx, conn.netId, sources, layer, goal, limit, onward);
        // A pad the net has on this layer too is where the route may go on here, unless a search
        // has been at it here for less.
        Map<Integer, PadAt> starts = new LinkedHashMap<>();
        for (var pe : pads.entrySet()) {
          int pad = pe.getKey();
          PadAt at = pe.getValue();
          if (at.layer() != layer.index
              && layer.pmap.padEdges.containsKey(pad)
              && at.cost() < had.getOrDefault(key(layer.index, pad), Double.POSITIVE_INFINITY)) {
            starts.put(pad, at);
          }
        }
        for (var pe : starts.entrySet()) {
          had.put(key(layer.index, pe.getKey()), pe.getValue().cost());
        }
        if (seeds == null && starts.isEmpty()) {
          continue;
        }
        Map<Integer, Double> startCost = new LinkedHashMap<>();
        Map<Integer, Integer> padLayer = new LinkedHashMap<>();
        for (var pe : starts.entrySet()) {
          startCost.put(pe.getKey(), pe.getValue().cost());
          padLayer.put(pe.getKey(), pe.getValue().layer());
        }
        Search.Options o =
            search(ctx, conn, goal, how)
                .reach(hop < changes) // (what the last one reaches is not used)
                .starts(startCost)
                .seeds(
                    seeds == null
                        ? null
                        : new Search.Seeds(seeds.tris(), seeds.cost(), seeds.x(), seeds.y()))
                .bound(limit)
                .penalty(penalty.get(layer.index));
        Search.Found f = Search.search(layer.pmap, layer.state, null, conn.dst, o);
        reached.put(layer.index, new Reached(hop < changes ? led(ctx, f.reach(), how) : null, seeds, padLayer));
        Route r = f.route();
        if (r != null && (best == null || r.cost < best.cost())) {
          best = new Best(r.cost, hop, layer.index, r);
        }
      }
      if (reached.isEmpty()) {
        break;
      }
    }
    return best == null ? null : chain(ctx, best, hops, how.through ? fromPad : null);
  }

  /**
   * T101, the default since 2026-12-31 ({@code -Dwe.neg.onePlan=false} without): in the negotiation a connection gets
   * one plan a round. When that
   * plan is refused (a via of it does not fit), the connection stays open for the round, and in the next round it takes
   * its next plan, not the same one again: the via points struck are kept for it until it is laid, no plan is left or
   * {@code CostParams.viaTries} plans were refused (then it begins anew). So the plans {@link #place} tries in one round
   * elsewhere are spread over as many rounds. A second and third plan laid in the same round have two to three times
   * the vias of a first and are taken out again by the next round nine times in ten, and with {@code
   * Search.GATE_ONCE_ALL}, which finds them every time, the negotiation ends with twice the gates over-full. Not in the
   * pairs laid alone first ({@code CostParams.alone}): few connections with room round them, whose first plan is often
   * refused (the large test board laid 7 of its 9 pairs with it there). Not in the negotiation of a repair either,
   * which has few connections to lay and five rounds for them.
   */
  public static final boolean ONE_PLAN = !"false".equals(System.getProperty("we.neg.onePlan"));

  /**
   * What a search reached, as the search of the next layer may start from it: with {@link How#gateOnce}, in a find
   * that keeps to capacity, without a seed's own triangles ({@link Search.Reach#led}).
   */
  private static Search.Reach led(Context ctx, Search.Reach seen, How how) {
    return seen != null && how.gateOnce && (how.hardCap || onceAll(ctx, how)) ? seen.led() : seen;
  }

  /**
   * Whether a find that may overfill a gate keeps to one crossing of a gate too ({@code Search.GATE_ONCE_ALL}; {@code
   * how} null: as the switch says). In every negotiation, a repair's too, though that one runs without {@link
   * #ONE_PLAN}: a search does not go by a way that cannot be put in anywhere.
   */
  static boolean onceAll(Context ctx, How how) {
    return how == null ? Search.GATE_ONCE_ALL : how.gateOnceAll;
  }

  /** The plan that ends with {@code best}, read back change of layer by change of layer; null if a way crosses a gate twice. */
  private static Plan chain(Context ctx, Best best, List<Map<Integer, Reached>> hops, Map<Integer, Search.Found> fromPad) {
    double cost = best.cost();
    int li = best.layer();
    Route r = best.route();
    List<Plan> chain = new ArrayList<>(); // from the goal back to the connection's pad
    List<Plan.Joint> joints = new ArrayList<>();
    for (int level = best.hop(); level >= 0; level--) {
      r.layer = li;
      chain.add(Plan.onOneLayer(r));
      if (level == 0) {
        break;
      }
      if (r.seed >= 0) { // it starts at a new via
        SeedSet from = hops.get(level).get(li).from();
        joints.add(Plan.Joint.via(from.x()[r.seed], from.y()[r.seed]));
        int tri = from.tri()[r.seed];
        li = from.layer()[r.seed];
        r = hops.get(level - 1).get(li).seen().routeTo(tri);
      } else { // it starts at copper of its net that the search before came to on another layer
        Route head = chain.get(chain.size() - 1).routes.get(0);
        int pad = ctx.layers.get(li).pmap.edgeOwner[head.steps.get(0).edge()];
        joints.add(Plan.Joint.at(pad));
        li = hops.get(level).get(li).padLayer().get(pad);
        r = hops.get(level - 1).get(li).seen().routeToPad(pad);
      }
      if (r == null) {
        return null; // that way crosses a gate twice: it cannot be inserted
      }
    }
    List<Route> routes = new ArrayList<>();
    List<Plan.Joint> between = new ArrayList<>();
    Collections.reverse(chain);
    Collections.reverse(joints);
    for (int i = 0; i < chain.size(); i++) {
      Plan part = chain.get(i);
      routes.addAll(part.routes);
      between.addAll(part.joints);
      if (i < joints.size()) {
        between.add(joints.get(i));
      }
    }
    return new Plan(routes, between, cost, fromPad);
  }

  private static long key(int layer, int pad) {
    return ((long) layer << 32) ^ (pad & 0xffffffffL);
  }
}
