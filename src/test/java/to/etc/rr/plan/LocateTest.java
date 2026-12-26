package to.etc.rr.plan;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import to.etc.rr.TestBoards;
import to.etc.rr.geom.Geo;
import to.etc.rr.topo.PlanarMap;
import to.etc.rr.topo.Sites;
import to.etc.rr.topo.Site;
import to.etc.rr.topo.TopoState;
import to.etc.rr.util.Rng;

/** {@link Paths#locate}: the cells give the triangle a search through all triangles gives. */
class LocateTest {
  /**
   * The points asked for: random ones, every corner, the middle of every side and of every
   * triangle, and points on the lines between the cells (the grid's own lines are not known here,
   * so a fine lattice over the board stands in for them).
   */
  static double[][] points(PlanarMap pmap, Rng rng, int random) {
    double[] b = Geo.bounds(pmap.freeSpace.free());
    List<double[]> at = new ArrayList<>();
    for (int i = 0; i < random; i++) {
      at.add(new double[] {b[0] + rng.random() * (b[2] - b[0]), b[1] + rng.random() * (b[3] - b[1])});
    }
    for (int t = 0; t < pmap.numTriangles; t++) {
      double cx = 0;
      double cy = 0;
      for (int k = 0; k < 3; k++) {
        int a = pmap.triV[3 * t + k];
        int c = pmap.triV[3 * t + (k + 1) % 3];
        at.add(new double[] {pmap.vx[a], pmap.vy[a]});
        at.add(new double[] {(pmap.vx[a] + pmap.vx[c]) / 2, (pmap.vy[a] + pmap.vy[c]) / 2});
        cx += pmap.vx[a] / 3;
        cy += pmap.vy[a] / 3;
      }
      at.add(new double[] {cx, cy});
    }
    for (int i = 0; i <= 64; i++) {
      for (int j = 0; j <= 64; j++) {
        at.add(new double[] {b[0] + i * (b[2] - b[0]) / 64, b[1] + j * (b[3] - b[1]) / 64});
      }
    }
    double[][] out = new double[2][at.size()];
    for (int i = 0; i < at.size(); i++) {
      out[0][i] = at.get(i)[0];
      out[1][i] = at.get(i)[1];
    }
    return out;
  }

  static int same(PlanarMap pmap, Rng rng, String when) {
    double[][] p = points(pmap, rng, 500);
    int[] got = Paths.locate(pmap, p[0], p[1]);
    assertArrayEquals(Paths.locatePlain(pmap, p[0], p[1]), got, when);
    int found = 0;
    for (int t : got) {
      found += t >= 0 ? 1 : 0;
    }
    return found;
  }

  @Test
  void theCellsGiveTheTriangleOfASearchThroughAll() {
    boolean was = Paths.checkLocate;
    Paths.checkLocate = true;
    try {
      for (int size : new int[] {6, 14}) {
        PlanarMap pmap = PlanarMap.build(TestBoards.gridBoard(size, 10.0, 3, 1.0), 0);
        TopoState state = new TopoState(pmap);
        Rng rng = new Rng(11 + size);
        int found = same(pmap, rng, "the map as built, " + size);
        assertTrue(found > 1000, "most points lie in a triangle: " + found);
        // Via sites made, moved and taken out: each changes a handful of triangles, and the map grows.
        double[] b = Geo.bounds(pmap.freeSpace.free());
        List<Site> sites = new ArrayList<>();
        int made = 0;
        int moved = 0;
        int gone = 0;
        for (int step = 0; step < 400; step++) {
          double pick = rng.random();
          if (sites.isEmpty() || pick < 0.5) {
            double[] at = {b[0] + rng.random() * (b[2] - b[0]), b[1] + rng.random() * (b[3] - b[1])};
            int t = Paths.locate(pmap, at[0], at[1]);
            if (t < 0) {
              continue;
            }
            Site site;
            try {
              site = Sites.create(pmap, state, t, at, 100000 + step);
            } catch (RuntimeException e) {
              continue; // (no site fits at this point)
            }
            if (site != null) {
              sites.add(site);
              made++;
            }
          } else if (pick < 0.85) {
            Site site = sites.get((int) (rng.random() * sites.size()));
            double reach = Double.POSITIVE_INFINITY;
            for (int e : site.spokes) {
              reach = Math.min(reach, pmap.edgeLen[e]);
            }
            double angle = rng.random() * 2 * Math.PI;
            double[] to = {
              site.centre[0] + 0.3 * reach * Math.cos(angle), site.centre[1] + 0.3 * reach * Math.sin(angle)
            };
            moved += Sites.move(pmap, state, site, to) ? 1 : 0;
          } else {
            int k = (int) (rng.random() * sites.size());
            if (Sites.delete(pmap, state, sites.get(k))) {
              sites.remove(k);
              gone++;
            }
          }
          if (step % 25 == 0) {
            same(pmap, rng, "after step " + step + ", " + size);
          }
        }
        same(pmap, rng, "at the end, " + size);
        assertTrue(made > 50 && moved > 20 && gone > 10, "sites made " + made + ", moved " + moved + ", taken out " + gone);
      }
    } finally {
      Paths.checkLocate = was;
    }
  }
}
