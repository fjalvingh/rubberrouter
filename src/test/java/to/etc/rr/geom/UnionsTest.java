package to.etc.rr.geom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.io.WKBWriter;
import org.locationtech.jts.operation.union.UnaryUnionOp;

/** {@link Unions} gives JTS's own union, bit for bit, and joins little anew where little changed. */
class UnionsTest {
  @Test
  void theUnionIsTheLibrarysOwnToTheBit() {
    Random rnd = new Random(3);
    List<Geometry> shapes = new ArrayList<>();
    for (int i = 0; i < 1500; i++) {
      Geometry g = Geo.point(100 * rnd.nextDouble(), 80 * rnd.nextDouble()).buffer(0.2 + 1.5 * rnd.nextDouble(), 8);
      shapes.add(i % 7 == 0 ? g.difference(g.getCentroid().buffer(0.1, 4)) : g);
    }
    WKBWriter out = new WKBWriter();
    long before = Unions.taken.sum();
    for (int round = 0; round < 6; round++) {
      String want = WKBWriter.toHex(out.write(UnaryUnionOp.union(shapes)));
      assertEquals(want, WKBWriter.toHex(out.write(Unions.of(shapes))), "round " + round);
      assertEquals(want, WKBWriter.toHex(out.write(Unions.of(shapes))), "again, round " + round);
      shapes.set(rnd.nextInt(shapes.size()), Geo.point(100 * rnd.nextDouble(), 80 * rnd.nextDouble()).buffer(1.0, 8));
      if (round > 2) {
        shapes.add(rnd.nextInt(shapes.size()), Geo.box(10 * round, 5, 10 * round + 3, 6));
      }
    }
    assertTrue(Unions.taken.sum() - before > 6 * 1400, "taken " + (Unions.taken.sum() - before));
  }
}
