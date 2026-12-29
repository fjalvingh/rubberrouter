package to.etc.rr.board;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Geometry;
import to.etc.rr.geom.Geo;

/** T94: the local rules' places kept by cell ({@code Locals.Grid}) are those worked out for the point. */
class LocalsGridTest {
  @Test
  void aCellsPlaceIsThatOfEveryPointInIt() {
    Random r = new Random(3);
    Locals l = new Locals();
    for (int i = 0; i < 24; i++) {
      double x = 30 * r.nextDouble();
      double y = 20 * r.nextDouble();
      Geometry g = Geo.buffer(Geo.point(x, y), 0.3 + 4 * r.nextDouble());
      if (i % 3 == 0) { // (one with a hole, a ring round a part)
        g = g.difference(Geo.buffer(Geo.point(x + 0.1, y), 0.25));
      }
      l.area("a" + i, g, i % 2 == 0 ? null : Set.of(i % 4));
    }
    l.prepare(0.31);
    for (int layer = 0; layer < 4; layer++) {
      Locals.Grid grid = new Locals.Grid(l, layer);
      Set<Locals.Place> met = new HashSet<>();
      for (int q = 0; q < 60_000; q++) {
        double x = 44 * r.nextDouble() - 7;
        double y = 34 * r.nextDouble() - 7;
        Locals.Place p = grid.at(x, y);
        assertEquals(l.placeAt(x, y, layer), p);
        met.add(p);
      }
      assertTrue(met.size() > 40, "places met: " + met.size());
    }
  }
}
