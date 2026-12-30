package to.etc.rr.geom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.algorithm.locate.IndexedPointInAreaLocator;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.Location;

/** {@link Rows} gives the answers of JTS's locator, also for points on corners, on edges and level with them. */
class RowsTest {
  @Test
  void theAnswersAreThoseOfTheLocator() {
    Random rnd = new Random(7);
    int inside = 0;
    int edge = 0;
    for (int round = 0; round < 60; round++) {
      double step = 0.25;
      Geometry g = Geo.box(0.0, 0.0, 10.0, 8.0);
      for (int k = 0; k < 25; k++) {
        double x = rnd.nextInt(80) * step / 2;
        double y = rnd.nextInt(64) * step / 2; // (half of the corners fall on the grid's own points)
        Geometry cut =
            switch (round % 3) {
              case 0 -> Geo.box(x, y, x + (1 + rnd.nextInt(8)) * step / 2, y + (1 + rnd.nextInt(8)) * step / 2);
              case 1 -> Geo.point(x, y).buffer(0.2 + rnd.nextDouble(), 4);
              default -> Geo.box(x, y, x + 1.0, y + 0.5).getCentroid().buffer(0.1 + rnd.nextInt(6) * step / 2, 1);
            };
        g = g.difference(cut);
      }
      if (round == 59) {
        g = g.difference(g); // (nothing left)
      }
      int nx = 44;
      int ny = 36;
      boolean[] in = new boolean[nx * ny];
      for (int k = 0; k < in.length; k++) {
        in[k] = rnd.nextInt(10) > 0;
      }
      boolean[] had = in.clone();
      double x0 = -0.5 + (round % 2) * 0.06;
      Rows.keepInside(g, x0, -0.5, step, nx, ny, in);
      IndexedPointInAreaLocator loc = new IndexedPointInAreaLocator(g);
      for (int i = 0; i < nx; i++) {
        for (int j = 0; j < ny; j++) {
          int at = loc.locate(new Coordinate(x0 + (i + 0.5) * step, -0.5 + (j + 0.5) * step));
          assertEquals(had[i * ny + j] && at == Location.INTERIOR, in[i * ny + j], "round " + round + " at " + i + ", " + j);
          inside += in[i * ny + j] ? 1 : 0;
          edge += at == Location.BOUNDARY ? 1 : 0;
        }
      }
    }
    assertTrue(inside > 1000 && edge > 1000, inside + " inside, " + edge + " on an edge");
  }
}
