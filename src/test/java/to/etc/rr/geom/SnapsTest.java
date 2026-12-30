package to.etc.rr.geom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.io.WKBWriter;
import org.locationtech.jts.operation.overlay.snap.LineStringSnapper;
import org.locationtech.jts.operation.union.UnaryUnionOp;

/** {@link Snaps} gives what JTS gives, to the bit. */
class SnapsTest {
  private static String bits(Coordinate[] line) {
    StringBuilder b = new StringBuilder();
    for (Coordinate c : line) {
      b.append(Double.doubleToRawLongBits(c.x)).append(',').append(Double.doubleToRawLongBits(c.y)).append(' ');
    }
    return b.toString();
  }

  @Test
  void aLineIsSnappedAsTheLibrarySnapsIt() {
    Random rnd = new Random(11);
    int longer = 0;
    int moved = 0;
    for (int round = 0; round < 6000; round++) {
      double grid = round % 3 == 0 ? 0.25 : 0.0; // (on a grid: corners that are the same, points as far from two)
      double tolerance = new double[] {1e-9, 0.02, 0.3, 1.0}[round % 4];
      Coordinate[] line = new Coordinate[2 + rnd.nextInt(60)];
      for (int i = 0; i < line.length; i++) {
        line[i] = point(rnd, grid);
        if (i > 0 && rnd.nextInt(12) == 0) {
          line[i] = new Coordinate(line[i - 1]);
        }
      }
      if (round % 2 == 0) {
        line[line.length - 1] = new Coordinate(line[0]);
      }
      TreeSet<Coordinate> to = new TreeSet<>();
      int n = rnd.nextInt(round % 5 == 0 ? 3 : 60);
      for (int i = 0; i < n; i++) {
        Coordinate a = line[rnd.nextInt(line.length)];
        double off = tolerance * 1.5 * (rnd.nextDouble() - 0.5);
        to.add(
            switch (rnd.nextInt(4)) {
              case 0 -> new Coordinate(a);
              case 1 -> new Coordinate(a.x + off, a.y + tolerance * (rnd.nextDouble() - 0.5));
              default -> point(rnd, grid);
            });
      }
      Coordinate[] points = to.toArray(new Coordinate[0]);
      Coordinate[] copy = new Coordinate[line.length];
      Arrays.setAll(copy, i -> new Coordinate(line[i]));
      Coordinate[] want = new LineStringSnapper(copy, tolerance).snapTo(points);
      assertEquals(bits(want), bits(Snaps.snapLine(line, points, tolerance)), "round " + round);
      longer += want.length > line.length ? 1 : 0;
      moved += want.length == line.length && !bits(want).equals(bits(line)) ? 1 : 0;
    }
    assertTrue(longer > 500 && moved > 100, longer + " got a corner more, " + moved + " only moved");
  }

  private static Coordinate point(Random rnd, double grid) {
    double x = 10 * rnd.nextDouble() - 3;
    double y = 8 * rnd.nextDouble() - 3;
    return grid > 0 ? new Coordinate(Math.rint(x / grid) * grid, Math.rint(y / grid) * grid) : new Coordinate(x, y);
  }

  @Test
  void theUnionIsTheLibrarysOwn() {
    Random rnd = new Random(5);
    WKBWriter out = new WKBWriter();
    long before = Snaps.snapped.sum();
    for (int round = 0; round < 12; round++) {
      List<Geometry> shapes = new ArrayList<>();
      for (int i = 0; i < 900; i++) { // (traces and pads that touch and lie along each other, turned: what fails on rounding)
        double turn = rnd.nextInt(8) * Math.PI / 8 + 0.1 * round;
        double x = rnd.nextInt(120) * 0.25;
        double y = rnd.nextInt(90) * 0.25;
        double far = 0.5 + rnd.nextInt(12) * 0.25;
        Coordinate a = new Coordinate(x * Math.cos(0.1 * round) - y * Math.sin(0.1 * round), x * Math.sin(0.1 * round) + y * Math.cos(0.1 * round));
        Coordinate b = new Coordinate(a.x + far * Math.cos(turn), a.y + far * Math.sin(turn));
        shapes.add(Geo.point(a.x, a.y).getFactory().createLineString(new Coordinate[] {a, b}).buffer(0.125 * (1 + rnd.nextInt(3)), 8));
      }
      assertEquals(WKBWriter.toHex(out.write(UnaryUnionOp.union(shapes))), WKBWriter.toHex(out.write(Snaps.union(shapes))), "round " + round);
    }
    assertTrue(Snaps.snapped.sum() - before > 5, "snapped " + (Snaps.snapped.sum() - before));
  }
}
