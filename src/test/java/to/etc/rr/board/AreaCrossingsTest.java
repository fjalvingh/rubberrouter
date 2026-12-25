package to.etc.rr.board;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import to.etc.rr.geom.Geo;

/**
 * Where a trace's segment crosses the edge of an area ({@link Locals#split}): found among the outline's segments near it,
 * the same points as the overlay with the whole outline gives.
 */
class AreaCrossingsTest {
  /** A ring round a chip of 14 pins a side, as the end areas there are: each pin grown, the whole with a hole in it. */
  private static Geometry ring() {
    List<Geometry> parts = new ArrayList<>();
    for (int i = 0; i < 14; i++) {
      double at = -2.6 + 0.4 * i;
      parts.add(Geo.buffer(Geo.box(at - 0.1, 3.0, at + 0.1, 3.9), 0.31));
      parts.add(Geo.buffer(Geo.box(at - 0.1, -3.9, at + 0.1, -3.0), 0.31));
      parts.add(Geo.buffer(Geo.box(3.0, at - 0.1, 3.9, at + 0.1), 0.31));
      parts.add(Geo.buffer(Geo.box(-3.9, at - 0.1, -3.0, at + 0.1), 0.31));
    }
    return Geo.union(parts);
  }

  /** Two areas apart, one of them turned. */
  private static Geometry two() {
    return Geo.union(List.of(Geo.box(-4, -4, -1, -1), Geo.rotate(Geo.box(1, 1, 4, 3), 30, 2.5, 2)));
  }

  /** What the overlay gives, without the segment's own ends (never a place to cut). */
  private static List<Coordinate> byOverlay(Locals.Area a, Coordinate p, Coordinate q) {
    List<Coordinate> out = new ArrayList<>();
    for (Coordinate c : a.meets(p, q)) {
      if (!c.equals2D(p) && !c.equals2D(q)) {
        out.add(c);
      }
    }
    return out;
  }

  @Test
  void theSamePointsAsTheOverlayGives() {
    int crossed = 0;
    int pieces = 0;
    for (Geometry shape : List.of(ring(), two(), Geo.box(-3, -2, 3, 2))) {
      Locals.Area a = new Locals.Area("a", shape, null);
      Random r = new Random(7);
      for (int i = 0; i < 20000; i++) {
        // short segments as a trace's pieces are, and long ones that cross the area several times
        double len = i % 4 == 0 ? 12.0 : 0.6;
        Coordinate p = new Coordinate(-5 + 10 * r.nextDouble(), -5 + 10 * r.nextDouble());
        Coordinate q = new Coordinate(p.x + len * (r.nextDouble() - 0.5), p.y + len * (r.nextDouble() - 0.5));
        List<Coordinate> quick = a.crossings(p, q);
        assertEquals(byOverlay(a, p, q), quick, "segment " + p + " to " + q);
        crossed += quick.isEmpty() ? 0 : 1;
        // its pieces, which end on the outline: a line that was cut is asked again
        List<Coordinate> along = new ArrayList<>(quick);
        along.sort((u, v) -> Double.compare(u.distance(p), v.distance(p)));
        along.add(0, p);
        along.add(q);
        for (int k = 0; k + 1 < along.size() && along.size() > 2; k++) {
          List<Coordinate> piece = a.crossings(along.get(k), along.get(k + 1));
          assertEquals(byOverlay(a, along.get(k), along.get(k + 1)), piece, "piece " + along.get(k) + " to " + along.get(k + 1));
          pieces++;
        }
      }
    }
    assertTrue(crossed > 5000, "the test's segments cross the areas: " + crossed);
    assertTrue(pieces > 10000, "and their pieces are asked: " + pieces);
  }

  /** Along an edge the overlay is asked; a segment that ends on the edge or goes through a corner is not cut at its end. */
  @Test
  void endsAndCorners() {
    Locals.Area a = new Locals.Area("a", Geo.box(-3, -2, 3, 2), null);
    assertNull(a.crossings(new Coordinate(-4, 2), new Coordinate(4, 2)), "along an edge");
    assertEquals(List.of(), a.crossings(new Coordinate(0, 0), new Coordinate(0, 2)), "ends on the edge");
    assertEquals(List.of(new Coordinate(3, 2)), a.crossings(new Coordinate(2, 3), new Coordinate(4, 1)), "through a corner");
    assertEquals(byOverlay(a, new Coordinate(2, 3), new Coordinate(4, 1)), a.crossings(new Coordinate(2, 3), new Coordinate(4, 1)));
    assertEquals(List.of(new Coordinate(-3, 0)), a.crossings(new Coordinate(3, 0), new Coordinate(-4, 0)), "from the edge across the other");
    assertEquals(List.of(), a.crossings(new Coordinate(0, 0), new Coordinate(1, 1)), "inside");
    assertEquals(List.of(), a.crossings(new Coordinate(1, 2), new Coordinate(1, 2)), "a point on the edge");
    assertEquals(byOverlay(a, new Coordinate(1, 2), new Coordinate(1, 2)), a.crossings(new Coordinate(1, 2), new Coordinate(1, 2)));
    assertEquals(List.of(), a.crossings(new Coordinate(5, 0), new Coordinate(6, 1)), "outside");
    assertEquals(List.of(new Coordinate(-3, 0), new Coordinate(3, 0)), a.crossings(new Coordinate(4, 0), new Coordinate(-4, 0)));
  }

  /** A vertex given twice on an edge, as a line cut there by two areas has it, is no place to cut: the line keeps both. */
  @Test
  void aDoubledPointOnAnEdgeIsLeftAlone() {
    Locals l = new Locals();
    l.area("a", Geo.box(-3, -2, 3, 2), null);
    l.prepare(0.2);
    List<double[]> out = l.split(List.of(new double[] {-4, 0}, new double[] {-3, 0}, new double[] {-3, 0}, new double[] {4, 0}), 0);
    assertEquals(5, out.size());
    assertEquals(3.0, out.get(3)[0], 0.0);
  }

  /** The polyline is cut the same whichever way the crossings are found. */
  @Test
  void aLineIsSplitAtTheEdges() {
    Locals l = new Locals();
    l.area("a", Geo.box(-3, -2, 3, 2), null);
    l.prepare(0.2);
    List<double[]> out = l.split(List.of(new double[] {-4, 0}, new double[] {4, 0}, new double[] {4, 2}, new double[] {0, 2}), 0);
    assertEquals(7, out.size(), "two crossings, and where the last stretch comes onto the edge it runs along");
    assertEquals(-3.0, out.get(1)[0], 0.0);
    assertEquals(3.0, out.get(2)[0], 0.0);
    assertEquals(3.0, out.get(5)[0], 0.0);
    assertEquals(2.0, out.get(5)[1], 0.0);
  }
}
