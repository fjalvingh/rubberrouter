package to.etc.rr.plan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.locationtech.jts.algorithm.CGAlgorithmsDD;
import org.locationtech.jts.algorithm.locate.IndexedPointInAreaLocator;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.Location;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;
import to.etc.rr.geom.ViaRegion;

/**
 * Where a via's centre may be: inside every layer's free space, shrunk
 * so that the via copper keeps its clearance from fixed copper and the board edge, and outside the
 * areas that forbid vias ({@code Board.viaKeepouts}), and its hole the hole-to-hole distance from
 * the holes of the vias on the board, where that asks more than their copper does. The exact
 * regions, and a coarse grid of them for testing many points at once. Other vias and the traces are
 * checked separately.
 *
 * <p>Made once per board and shared by the copies of a context: the grid is only read, and {@link
 * #exactly} is synchronized (JTS's locators build their index on first use).
 */
public final class Legal {
  /** mm: cell of the coarse map of where a via may be. */
  public static final double GRID = 0.25;

  public final List<Geometry> regions = new ArrayList<>();
  private final List<IndexedPointInAreaLocator> locators = new ArrayList<>();
  public final double x0;
  public final double y0;

  /** {@code grid[i * ny + j]}: the middle of cell (i, j) is inside every region. */
  public final boolean[] grid;

  /**
   * The search's via points only where a via may stand ({@code -Dwe.viaPoints.exact=false} turns it off). The
   * search takes its points by {@link #grid}, placing asks {@link #exactly}: a cell whose middle is
   * legal can hold points that are not, and a plan with such a point is refused when it is placed;
   * a cell whose middle is not legal can hold places for a via that are never offered. Between the
   * balls of a fine array, where a place for a via is smaller than a cell, that is the rule and not
   * the exception (ulx3s: 11.5 % of the points offered were no place; two supply balls deep in its
   * array stayed open when every plan of theirs went to such a point). With the switch a cell that
   * an outline of a region passes through ({@link #cut}) is not judged by its middle: the search is
   * offered its points ({@link #offered}) and each is asked exactly ({@link #stands}).
   */
  public static final boolean EXACT_POINTS = !"false".equals(System.getProperty("we.viaPoints.exact"));

  /**
   * With {@link #EXACT_POINTS} (else null), {@code cut[i * ny + j]}: an outline of a region passes
   * through cell (i, j) or touches it. Every other cell is inside each region or outside it as a
   * whole, so its middle says it of all its points.
   */
  public final boolean[] cut;

  /** What the search takes its points by: {@link #grid}, with {@link #EXACT_POINTS} also the cells that are {@link #cut}. */
  public final boolean[] offered;

  public final int nx;
  public final int ny;

  public Legal(Context ctx) {
    this(ctx, ctx.board.rules.viaDiameter, ctx.board.rules.viaClearance, ctx.board.rules.viaDrill);
  }

  /**
   * A via's hole keeps {@code Rules.holeToHole} from the holes of other nets' vias too ({@code
   * -Dwe.holesApart=false}: the old way, only its copper kept from theirs). Two vias with rings
   * narrower than the rule less the clearance stand with their copper apart and their holes too
   * near: Glasgow with its designers' via of 0.3 / 0.2 mm, rings of 0.05 and a clearance of 0.1
   * give holes 0.2 mm apart where 0.25 is asked. A board whose vias have wider rings is routed as
   * before.
   */
  public static final boolean HOLES_APART = !"false".equals(System.getProperty("we.holesApart"));

  /**
   * How far apart the centres of two vias must be for their holes ({@code drill}, {@code otherDrill}),
   * or 0 where their copper ({@code diameter}, {@code otherDiameter}) at the board's clearance keeps
   * them that far already.
   */
  public static double holesApart(Rules rules, double diameter, double drill, double otherDiameter, double otherDrill) {
    double holes = (drill + otherDrill) / 2.0 + rules.holeToHole;
    return HOLES_APART && holes > (diameter + otherDiameter) / 2.0 + rules.baseClearance() + 1e-9 ? holes : 0.0;
  }

  /** The same, for a net of any class. */
  public Legal(Context ctx, double diameter, double own, double drill) {
    this(ctx, diameter, own, drill, ctx.board.rules.widestClearance());
  }

  /**
   * For a via {@code diameter} across with a {@code drill} hole that asks {@code own} beyond the
   * clearance ({@code Rules.viaClearance(net)}): a class's own via has a region of its own. {@code
   * clearance}: the largest of the nets the region is for.
   */
  public Legal(Context ctx, double diameter, double own, double drill, double clearance) {
    this(ctx, diameter, own, drill, clearance, -1);
  }

  /** The same for the vias of {@code net}, by the local rules where they are (-1: of any net, by the clearance alone). */
  public Legal(Context ctx, double diameter, double own, double drill, double clearance, int net) {
    this(ctx, diameter, own, drill, clearance, net, EXACT_POINTS && !ctx.params.alone);
  }

  /** The same; {@code exact}: {@link #EXACT_POINTS} for this region (a test sets it). */
  public Legal(Context ctx, double diameter, double own, double drill, double clearance, int net, boolean exact) {
    Rules rules = ctx.board.rules;
    // (A via that asks more than the base clearance of fixed copper keeps that much more off it.
    // The region is drawn for a via of the clearance given, beside copper that asks no more than the
    // base: what asks more is that much larger in the map already.)
    double strictest = own > 0 ? own + rules.margin : 0.0;
    double margin =
        diameter / 2.0 / Math.cos(Math.PI / 16.0)
            - rules.baseWidth() / 2.0
            + 0.01
            + Math.max(clearance, strictest)
            - rules.baseClearance()
            + rules.mapShift(); // (T18: the free space of the map is that much larger)
    for (Layer layer : ctx.layers) {
      Geometry region =
          net >= 0 && rules.local()
              ? ViaRegion.of(ctx.board, layer.index, net, diameter / 2.0, diameter / 2.0 / Math.cos(Math.PI / 16.0) + 0.01, own)
              : Geo.buffer(layer.pmap.freeSpace.free(), -margin);
      regions.add(region);
      locators.add(new IndexedPointInAreaLocator(region));
    }
    // (and out of the areas that forbid vias)
    Geometry none = ctx.board.noVias(diameter / 2.0 / Math.cos(Math.PI / 16.0));
    if (none != null) {
      Geometry region = Geo.difference(ctx.board.outline, none);
      regions.add(region);
      locators.add(new IndexedPointInAreaLocator(region));
    }
    // (and its hole from the holes of the board's vias, where the copper does not keep it that far)
    List<Geometry> holes = new ArrayList<>();
    for (Pad p : ctx.board.pads) {
      if (!p.isVia) {
        continue;
      }
      double other = p.radius != null ? 2.0 * p.radius : rules.viaDiameter(p.netId);
      double apart = holesApart(rules, diameter, drill, other, rules.viaDrill(p));
      if (apart > 0.0) {
        double[] c = p.centre();
        holes.add(Geo.point(c[0], c[1]).buffer((apart + 1e-3) / Math.cos(Math.PI / 64.0), 16));
      }
    }
    // (and of its kept vias: locked ones, and those of the pairs laid first)
    for (Obstacle o : ctx.board.obstacles) {
      double apart = o.viaDrill > 0.0 ? holesApart(rules, diameter, drill, o.viaDiameter, o.viaDrill) : 0.0;
      if (apart > 0.0) {
        Coordinate c = o.shape.getEnvelopeInternal().centre();
        holes.add(Geo.point(c.x, c.y).buffer((apart + 1e-3) / Math.cos(Math.PI / 64.0), 16));
      }
    }
    if (!holes.isEmpty()) {
      Geometry region = Geo.difference(ctx.board.outline, Geo.union(holes));
      regions.add(region);
      locators.add(new IndexedPointInAreaLocator(region));
    }
    double[] b = Geo.bounds(ctx.board.outline);
    x0 = b[0];
    y0 = b[1];
    nx = (int) ((b[2] - b[0]) / GRID) + 1;
    ny = (int) ((b[3] - b[1]) / GRID) + 1;
    grid = new boolean[nx * ny];
    java.util.Arrays.fill(grid, true);
    Coordinate c = new Coordinate();
    for (IndexedPointInAreaLocator loc : locators) {
      for (int i = 0; i < nx; i++) {
        c.x = x0 + (i + 0.5) * GRID;
        for (int j = 0; j < ny; j++) {
          if (grid[i * ny + j]) {
            c.y = y0 + (j + 0.5) * GRID;
            grid[i * ny + j] = loc.locate(c) == Location.INTERIOR;
          }
        }
      }
    }
    if (!exact) {
      cut = null;
      offered = grid;
      return;
    }
    cut = new boolean[nx * ny];
    List<Map<Integer, List<double[]>>> through = new ArrayList<>(); // region -> cell -> the pieces of its outline that pass through the cell
    for (Geometry region : regions) {
      Map<Integer, List<double[]>> cells = new HashMap<>();
      through.add(cells);
      Geometry edge = region.getBoundary();
      for (int g = 0; g < edge.getNumGeometries(); g++) {
        Coordinate[] line = edge.getGeometryN(g).getCoordinates();
        for (int k = 0; k + 1 < line.length; k++) {
          mark(line[k], line[k + 1], cells);
        }
      }
    }
    offered = new boolean[nx * ny];
    int cuts = 0;
    for (int k = 0; k < offered.length; k++) {
      offered[k] = grid[k] || cut[k];
      cuts += cut[k] ? 1 : 0;
    }
    // What stands() asks of a cut cell, region by region: where the cell's middle is, and the pieces of the region's
    // outline in the cell. A point of the cell is on the middle's side unless the straight line between the two
    // crosses those pieces an odd number of times; nothing outside the cell can cross it.
    slot = new int[nx * ny];
    java.util.Arrays.fill(slot, -1);
    middle = new byte[cuts][regions.size()];
    pieces = new double[cuts][regions.size()][];
    int next = 0;
    for (int i = 0; i < nx; i++) {
      for (int j = 0; j < ny; j++) {
        int k = i * ny + j;
        if (!cut[k]) {
          continue;
        }
        slot[k] = next;
        c.x = x0 + (i + 0.5) * GRID;
        c.y = y0 + (j + 0.5) * GRID;
        for (int r = 0; r < regions.size(); r++) {
          middle[next][r] = (byte) locators.get(r).locate(c); // (this also gives every locator its index before the region is shared: stands() takes no lock)
          List<double[]> in = through.get(r).get(k);
          if (in != null) {
            double[] flat = new double[4 * in.size()];
            for (int s = 0; s < in.size(); s++) {
              System.arraycopy(in.get(s), 0, flat, 4 * s, 4);
            }
            pieces[next][r] = flat;
          }
        }
        next++;
      }
    }
    for (IndexedPointInAreaLocator loc : locators) {
      loc.locate(new Coordinate(x0, y0));
    }
  }

  /** How often {@link #stands} had to ask a region itself, the cell's own pieces not telling (a measure, for the tests). */
  final java.util.concurrent.atomic.LongAdder asked = new java.util.concurrent.atomic.LongAdder();

  /** With {@link #EXACT_POINTS}: a cut cell's place in {@link #middle} and {@link #pieces}, -1 for a cell that is not cut. */
  private int[] slot;

  /** By cut cell and region: where the cell's middle is in the region ({@link Location}). */
  private byte[][] middle;

  /** By cut cell and region: the pieces of the region's outline that pass through the cell, four numbers each (x, y, x, y); null for none. */
  private double[][][] pieces;

  /** mm: how much wider than itself a piece of an outline is taken, so that no cell it touches is missed by rounding. */
  private static final double SLACK = 1e-9;

  /**
   * Marks every cell the segment a-b passes through or touches as {@link #cut} (and, for a slanting one, some beside
   * it), and puts the segment with each of them in {@code cells}, once.
   */
  private void mark(Coordinate a, Coordinate b, Map<Integer, List<double[]>> cells) {
    double[] whole = {a.x, a.y, b.x, b.y};
    // In pieces no longer than half a cell: the cells of each piece's own box.
    int pieces = Math.max(1, (int) Math.ceil(Math.hypot(b.x - a.x, b.y - a.y) / (GRID / 2.0)));
    for (int s = 0; s < pieces; s++) {
      double ax = a.x + (b.x - a.x) * s / pieces;
      double ay = a.y + (b.y - a.y) * s / pieces;
      double bx = a.x + (b.x - a.x) * (s + 1) / pieces;
      double by = a.y + (b.y - a.y) * (s + 1) / pieces;
      int i0 = cell(Math.min(ax, bx) - SLACK - x0, nx);
      int i1 = cell(Math.max(ax, bx) + SLACK - x0, nx);
      int j0 = cell(Math.min(ay, by) - SLACK - y0, ny);
      int j1 = cell(Math.max(ay, by) + SLACK - y0, ny);
      for (int i = i0; i <= i1; i++) {
        for (int j = j0; j <= j1; j++) {
          cut[i * ny + j] = true;
          List<double[]> in = cells.computeIfAbsent(i * ny + j, k -> new ArrayList<>());
          if (in.isEmpty() || in.get(in.size() - 1) != whole) { // (the pieces of one segment come one after the other)
            in.add(whole);
          }
        }
      }
    }
  }

  /** The cell of a distance from the grid's corner along one axis, as the search counts it ({@code Kernel.viaPoints}). */
  private static int cell(double d, int n) {
    return Math.min(Math.max((int) (d / GRID), 0), n - 1);
  }

  /**
   * Where the region is made with {@link #EXACT_POINTS}, for a point of a cell that is {@link #offered}: whether a via may
   * stand there. A point of a cell no outline passes through is as its cell; one of a cell that is
   * {@link #cut} is told exactly, with the answer {@link #exactly} gives, from the pieces of outline in its cell: the
   * region itself is asked only where those cannot tell (a point on a line through an outline's corner).
   */
  public boolean stands(double x, double y) {
    int k = cell(x - x0, nx) * ny + cell(y - y0, ny);
    if (!cut[k]) {
      return grid[k];
    }
    int i = cell(x - x0, nx);
    int j = cell(y - y0, ny);
    double mx = x0 + (i + 0.5) * GRID;
    double my = y0 + (j + 0.5) * GRID;
    // (a point the grid's edge cells stand in for lies outside its cell: the line to the middle is not within it)
    boolean within = Math.abs(x - mx) <= GRID / 2.0 + SLACK / 2.0 && Math.abs(y - my) <= GRID / 2.0 + SLACK / 2.0;
    int s = slot[k];
    Coordinate c = null;
    for (int r = 0; r < middle[s].length; r++) {
      int side = within ? side(middle[s][r], pieces[s][r], mx, my, x, y) : 0;
      if (side == 0) { // (not to be told this way: asked of the region itself)
        asked.increment();
        if (c == null) {
          c = new Coordinate(x, y);
        }
        side = locators.get(r).locate(c) == Location.INTERIOR ? 1 : -1;
      }
      if (side < 0) {
        return false;
      }
    }
    return true;
  }

  /**
   * Whether (x, y) is inside (1) or not inside (-1) a region whose outline has the pieces {@code in} in the cell with
   * the middle (mx, my), which lies in the region as {@code mid} says; 0 where this cannot tell: the middle is on the
   * outline, or the line from the middle to the point touches a piece or its end, or runs along one.
   */
  private static int side(byte mid, double[] in, double mx, double my, double x, double y) {
    if (mid == Location.BOUNDARY) {
      return 0;
    }
    boolean inside = mid == Location.INTERIOR;
    if (in == null || (x == mx && y == my)) {
      return inside ? 1 : -1;
    }
    for (int q = 0; q < in.length; q += 4) {
      int a = CGAlgorithmsDD.orientationIndex(mx, my, x, y, in[q], in[q + 1]);
      int b = CGAlgorithmsDD.orientationIndex(mx, my, x, y, in[q + 2], in[q + 3]);
      if (a * b > 0) {
        continue; // (the piece is all on one side of the line)
      }
      int m = CGAlgorithmsDD.orientationIndex(in[q], in[q + 1], in[q + 2], in[q + 3], mx, my);
      int p = CGAlgorithmsDD.orientationIndex(in[q], in[q + 1], in[q + 2], in[q + 3], x, y);
      if (m * p > 0) {
        continue; // (the middle and the point are on one side of the piece)
      }
      if (a == 0 || b == 0 || m == 0 || p == 0) {
        return 0;
      }
      inside = !inside;
    }
    return inside ? 1 : -1;
  }

  /** Whether the point is inside every one of the exact regions (not on an outline). */
  public synchronized boolean exactly(double x, double y) {
    Coordinate c = new Coordinate(x, y);
    for (IndexedPointInAreaLocator loc : locators) {
      if (loc.locate(c) != Location.INTERIOR) {
        return false;
      }
    }
    return true;
  }
}
