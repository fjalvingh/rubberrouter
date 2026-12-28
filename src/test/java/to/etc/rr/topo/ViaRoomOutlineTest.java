package to.etc.rr.topo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import to.etc.rr.geom.Geo;

/** T94: how near a corner's copper comes to a point ({@link ViaRoom}), the quick ways against the plain one. */
class ViaRoomOutlineTest {
  @Test
  void theWalkAndTheChunksFindTheNearestSide() {
    Random r = new Random(5);
    int walked = 0;
    int moved = 0;
    for (int round = 0; round < 400; round++) {
      List<Coordinate> pts = new ArrayList<>();
      int n = 3 + r.nextInt(60);
      double wide = 0.2 + r.nextDouble() * 4;
      for (int i = 0; i < n; i++) {
        double a = 2 * Math.PI * r.nextDouble();
        pts.add(new Coordinate(wide * Math.cos(a), Math.sin(a)));
      }
      Geometry hull = Geo.F.createMultiPointFromCoords(pts.toArray(new Coordinate[0])).convexHull();
      if (hull.getArea() < 1e-3) {
        continue;
      }
      Geometry line = Geo.F.createLinearRing(hull.getCoordinates());
      double[] ring = ViaRoom.convex(Map.of(1, line), 1);
      double[] chunks = ViaRoom.chunks(Map.of(1, line), 1);
      assertEquals(2 * (line.getNumPoints() - 1), ring.length);
      for (int q = 0; q < 50; q++) {
        double x = (r.nextDouble() - 0.5) * 3 * (wide + 1);
        double y = (r.nextDouble() - 0.5) * 4;
        if (hull.distance(Geo.point(x, y)) < 1e-6) {
          continue;
        }
        double d = line.distance(Geo.point(x, y));
        assertTrue(ViaRoom.clear(chunks, x, y, d * d * (1 - 1e-9)) && !ViaRoom.clear(chunks, x, y, d * d * (1 + 1e-9)));
        for (int i = 0; i < ring.length / 2; i++) {
          // (a corner is seen from the point if one of its two sides faces it)
          int j = (i + 1) % (ring.length / 2);
          int h = (i + ring.length / 2 - 1) % (ring.length / 2);
          if (faces(ring, i, j, x, y) || faces(ring, h, i, x, y)) {
            assertEquals(d, Math.sqrt(ViaRoom.walk(ring, i, x, y)), 1e-9);
            walked++;
            moved += Math.hypot(ring[2 * i] - x, ring[2 * i + 1] - y) > d + 1e-9 ? 1 : 0;
          }
        }
      }
    }
    assertTrue(walked > 10_000 && moved > 5_000, walked + " " + moved);
    assertEquals(0, ViaRoom.convex(Map.of(1, Geo.F.createLinearRing(new Coordinate[] {
      new Coordinate(0, 0), new Coordinate(2, 0), new Coordinate(1, 0.5), new Coordinate(2, 2), new Coordinate(0, 0)})), 1).length);
  }

  @Test
  void theGridOfALongOutlineChangesNoAnswer() {
    Random r = new Random(7);
    Coordinate[] c = new Coordinate[401];
    for (int i = 0; i < 400; i++) { // (a star: far from convex)
      double a = 2 * Math.PI * i / 400;
      double far = 3 + 2 * r.nextDouble();
      c[i] = new Coordinate(far * Math.cos(a), far * Math.sin(a));
    }
    c[400] = c[0];
    double[] chunks = ViaRoom.chunks(Map.of(1, Geo.F.createLinearRing(c)), 1);
    ViaRoom.Outline outline = new ViaRoom.Outline(chunks);
    int yes = 0;
    int no = 0;
    for (int q = 0; q < 200_000; q++) {
      double x = 12 * (r.nextDouble() - 0.5);
      double y = 12 * (r.nextDouble() - 0.5);
      double far = 0.01 + r.nextDouble();
      boolean plain = ViaRoom.clear(chunks, x, y, far * far);
      assertEquals(plain, outline.clear(x, y, far));
      if (plain) {
        yes++;
      } else {
        no++;
      }
    }
    assertTrue(yes > 20_000 && no > 20_000, yes + " " + no);
  }

  private static boolean faces(double[] ring, int i, int j, double x, double y) {
    return (ring[2 * j] - ring[2 * i]) * (y - ring[2 * i + 1]) - (ring[2 * j + 1] - ring[2 * i + 1]) * (x - ring[2 * i]) < 0;
  }
}
