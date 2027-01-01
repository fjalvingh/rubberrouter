package to.etc.rr.geom;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.LineString;

/** {@link Spatial#apart} and the queries that use it give what the exact measure gives. */
class SpatialTest {
  private static LineString line(Random r, double size, int points, double step) {
    List<double[]> pts = new ArrayList<>();
    double x = r.nextDouble() * size;
    double y = r.nextDouble() * size;
    pts.add(new double[] {x, y});
    for (int i = 1; i < points; i++) {
      // (now and then a step along an axis, or none at all: the cases with zeros in them)
      int kind = r.nextInt(8);
      x += kind == 0 ? 0.0 : (r.nextDouble() - 0.5) * step;
      y += kind <= 1 ? 0.0 : (r.nextDouble() - 0.5) * step;
      pts.add(new double[] {x, y});
    }
    return Geo.line(pts);
  }

  /** Never "apart" where JTS says within; and for two lines always "apart" where they are clearly farther. */
  @Test
  void apartAgreesWithTheExactDistance() {
    Random r = new Random(20261206L);
    int ruledOut = 0;
    for (int n = 0; n < 20000; n++) {
      LineString a = line(r, 10.0, 2 + r.nextInt(6), 3.0);
      boolean other = r.nextInt(3) == 0;
      Geometry b =
          other
              ? Geo.buffer(Geo.point(r.nextDouble() * 10.0, r.nextDouble() * 10.0), 0.1 + r.nextDouble())
              : line(r, 10.0, 2 + r.nextInt(6), 3.0);
      double d = r.nextInt(10) == 0 ? 0.0 : r.nextDouble() * 2.0;
      boolean apart = Spatial.apart(a, b, d);
      if (apart) {
        ruledOut++;
        assertFalse(a.isWithinDistance(b, d), "ruled out, but within " + d + ": " + a + " " + b);
      } else if (!other) {
        assertTrue(a.distance(b) <= d + 1e-6, "not ruled out at " + a.distance(b) + " > " + d);
      }
    }
    assertTrue(ruledOut > 2000, "the test rules something out: " + ruledOut);
    // exactly at the distance, and touching: never ruled out
    LineString a = Geo.line(List.of(new double[] {0, 0}, new double[] {4, 0}));
    assertFalse(Spatial.apart(a, Geo.line(List.of(new double[] {1, 0.5}, new double[] {3, 0.5})), 0.5));
    assertFalse(Spatial.apart(a, Geo.line(List.of(new double[] {2, -1}, new double[] {2, 1})), 0.0));
    assertFalse(Spatial.apart(a, Geo.line(List.of(new double[] {4, 0}, new double[] {6, 3})), 0.0));
    assertFalse(Spatial.apart(a, Geo.line(List.of(new double[] {1, 0}, new double[] {3, 0})), 0.0));
    assertTrue(Spatial.apart(a, Geo.line(List.of(new double[] {1, 0.5}, new double[] {3, 0.5})), 0.4999));
    assertFalse(Spatial.apart(a, Geo.box(1, -1, 2, 1), 0.0)); // crosses the rectangle
    assertFalse(Spatial.apart(Geo.line(List.of(new double[] {1.2, 0}, new double[] {1.8, 0.1})), Geo.box(1, -1, 2, 1), 0.0)); // inside it
  }

  /**
   * A polygon is measured by its outline, not by its bounding rectangle: a line past the corner of a round pad's
   * rectangle is ruled out, a line inside the polygon or inside a hole of it never is, and what is ruled out JTS
   * calls farther, for round, square and holed shapes.
   */
  @Test
  void apartOfAPolygonGoesByItsOutline() {
    Geometry disc = Geo.buffer(Geo.point(0, 0), 1.0);
    // past the corner of the disc's rectangle: 0.34 from the circle, inside the rectangle grown by 0.1
    LineString corner = Geo.line(List.of(new double[] {0.9, 1.05}, new double[] {1.05, 0.9}));
    assertFalse(corner.isWithinDistance(disc, 0.1));
    assertTrue(Spatial.apart(corner, disc, 0.1));
    assertFalse(Spatial.apart(corner, disc, 0.4));
    // wholly inside, far from the outline: the distance is 0
    assertFalse(Spatial.apart(Geo.line(List.of(new double[] {-0.1, 0}, new double[] {0.1, 0.05})), disc, 0.01));
    // inside a hole, far from the outer ring: nothing is said (the hole's ring decides)
    Geometry ring = Geo.buffer(Geo.point(0, 0), 5.0).difference(Geo.buffer(Geo.point(0, 0), 4.0));
    LineString inHole = Geo.line(List.of(new double[] {-3.9, 0}, new double[] {-3.8, 0.1}));
    assertTrue(inHole.isWithinDistance(ring, 0.3));
    assertFalse(Spatial.apart(inHole, ring, 0.3));
    Random r = new Random(20261226L);
    int ruledOut = 0;
    int byRectangle = 0;
    int within = 0;
    int unknown = 0;
    for (int n = 0; n < 30000; n++) {
      LineString a = line(r, 10.0, 2 + r.nextInt(12), 1.5);
      double cx = r.nextDouble() * 10.0;
      double cy = r.nextDouble() * 10.0;
      double size = 0.1 + r.nextDouble() * 2.0;
      Geometry b =
          switch (r.nextInt(4)) {
            case 0 -> Geo.box(cx - size, cy - size / 3.0, cx + size, cy + size / 3.0);
            case 1 -> Geo.buffer(Geo.point(cx, cy), size + 0.5).difference(Geo.buffer(Geo.point(cx, cy), size));
            case 2 -> Geo.buffer(Geo.line(List.of(new double[] {cx, cy}, new double[] {cx + size, cy + size})), 0.2);
            default -> Geo.buffer(Geo.point(cx, cy), size);
          };
      double d = r.nextInt(10) == 0 ? 0.0 : r.nextDouble() * 0.6;
      int near = Spatial.near(a, b, d);
      assertEquals(near < 0, Spatial.apart(a, b, d));
      if (near > 0) {
        within++;
        assertTrue(a.isWithinDistance(b, d), "called within " + d + ", but farther: " + a + " " + b);
      } else if (near == 0) {
        unknown++;
      }
      if (Spatial.apart(a, b, d)) {
        ruledOut++;
        assertFalse(a.isWithinDistance(b, d), "ruled out, but within " + d + ": " + a + " " + b);
        if (a.isWithinDistance(b.getEnvelope(), d)) {
          byRectangle++;
        }
      } else if (b instanceof org.locationtech.jts.geom.Polygon p && p.getNumInteriorRing() == 0) {
        assertTrue(a.distance(b) <= d + 1e-6, "not ruled out at " + a.distance(b) + " > " + d + ": " + a + " " + b);
      }
    }
    assertTrue(ruledOut > 10000, "the test rules something out: " + ruledOut);
    assertTrue(byRectangle > 500, "and something the rectangle would not: " + byRectangle);
    assertTrue(within > 1000, "the test calls something within: " + within);
    assertTrue(unknown < within, "little is left to JTS: " + unknown + " against " + within);
    // wholly inside a polygon without holes: within; inside one with holes: not known
    assertEquals(1, Spatial.near(Geo.line(List.of(new double[] {-0.1, 0}, new double[] {0.1, 0.05})), disc, 0.01));
    assertEquals(0, Spatial.near(inHole, ring, 0.3));
    assertEquals(0, Spatial.near(Geo.line(List.of(new double[] {-4.5, 0}, new double[] {-4.4, 0.1})), ring, 0.01));
  }

  /** The index gives the same with the lines ruled out as the plain test of every candidate. */
  @Test
  void dwithinIsWhatEveryCandidateMeasuredGives() {
    Random r = new Random(7L);
    List<Geometry> geoms = new ArrayList<>();
    for (int i = 0; i < 300; i++) {
      geoms.add(i % 4 == 0 ? Geo.buffer(Geo.point(r.nextDouble() * 20.0, r.nextDouble() * 20.0), 0.3) : line(r, 20.0, 2 + r.nextInt(8), 2.0));
    }
    Spatial.Tree tree = new Spatial.Tree(geoms);
    for (int i = 0; i < 300; i++) {
      if (!(geoms.get(i) instanceof LineString l)) {
        continue;
      }
      double d = r.nextDouble();
      List<Integer> all = new ArrayList<>();
      List<Integer> after = new ArrayList<>();
      for (int j = 0; j < geoms.size(); j++) {
        if (l.isWithinDistance(geoms.get(j), d)) {
          all.add(j);
          if (j > i) {
            after.add(j);
          }
        }
      }
      assertArrayEquals(all.stream().mapToInt(Integer::intValue).toArray(), tree.dwithin(l, d));
      assertArrayEquals(after.stream().mapToInt(Integer::intValue).toArray(), tree.dwithin(l, d, i + 1));
    }
  }

  /** {@link Spatial#nearer} and {@link Spatial#farther} are the measured distance's own answers, at the distance itself too. */
  @Test
  void nearerAndFartherAsMeasured() {
    Random r = new Random(20261227);
    int near = 0;
    int far = 0;
    for (int n = 0; n < 20000; n++) {
      LineString a = line(r, 6.0, 2 + r.nextInt(3), 2.0);
      Geometry b;
      switch (r.nextInt(4)) {
        case 0 -> b = line(r, 6.0, 2 + r.nextInt(4), 2.0);
        case 1 -> b = Geo.buffer(Geo.point(r.nextInt(12) * 0.5, r.nextInt(12) * 0.5), 0.1 + r.nextInt(4) * 0.25); // a round pad
        case 2 -> b = Geo.buffer(line(r, 6.0, 2, 2.0), 0.25); // a trace's copper
        default -> b = Geo.difference(Geo.buffer(Geo.point(3, 3), 2.5), Geo.buffer(Geo.point(3, 3), 1.5)); // a ring
      }
      double d = a.distance(b);
      double[] ts = {d, Math.nextUp(d), Math.nextDown(d), d * (1 + 1e-12), d * (1 - 1e-12), d + 0.01, d - 0.01, 0.2, 0.5, r.nextDouble() * 3.0, 0.0, -1.0};
      for (double t : ts) {
        LineString la = a;
        Geometry gb = b;
        assertEquals(d < t, Spatial.nearer(a, b, t), () -> "nearer than " + t + ": " + la + " and " + gb + ", apart " + d);
        assertEquals(d > t, Spatial.farther(a, b, t), () -> "farther than " + t + ": " + la + " and " + gb + ", apart " + d);
        near += d < t ? 1 : 0;
        far += d > t ? 1 : 0;
      }
    }
    assertTrue(near > 10000 && far > 10000, "both answers are tried");
  }

  /**
   * Two areas that overlap and also touch along a side share an area and a line: a collection of mixed dimension,
   * which no overlay takes again. {@link Geo#difference} and {@link Geo#intersection} take its areas.
   */
  @Test
  void anOverlayTakesTheAreasOfAMixedCollection() throws Exception {
    org.locationtech.jts.io.WKTReader wkt = new org.locationtech.jts.io.WKTReader();
    Geometry mixed = wkt.read("GEOMETRYCOLLECTION (POLYGON ((0 0, 4 0, 4 4, 0 4, 0 0)), LINESTRING (4 4, 8 4), MULTIPOLYGON (((10 0, 12 0, 12 2, 10 2, 10 0))))");
    Geometry hole = wkt.read("POLYGON ((1 1, 3 1, 3 3, 1 3, 1 1))");
    assertEquals(16.0 + 4.0, Geo.unmixed(mixed).getArea(), 1e-12);
    assertEquals(2, Geo.unmixed(mixed).getDimension());
    assertEquals(16.0 - 4.0 + 4.0, Geo.difference(mixed, hole).getArea(), 1e-9);
    assertEquals(4.0, Geo.intersection(hole, mixed).getArea(), 1e-9);
    assertEquals(12.0, Geo.difference(wkt.read("POLYGON ((0 0, 4 0, 4 4, 0 4, 0 0))"), Geo.unmixed(wkt.read("GEOMETRYCOLLECTION (POLYGON ((1 1, 3 1, 3 3, 1 3, 1 1)), POINT (9 9))"))).getArea(), 1e-9);
    // (what is of one kind comes back as it is)
    assertTrue(Geo.unmixed(hole) == hole);
    Geometry lines = wkt.read("GEOMETRYCOLLECTION (LINESTRING (0 0, 1 1), LINESTRING (2 2, 3 3))");
    assertEquals(1, Geo.unmixed(lines).getDimension());
    assertEquals(2, Geo.unmixed(lines).getNumGeometries());
  }

  /**
   * A face of the map and a piece of copper whose corners are a last digit apart: the classic test of whether they
   * meet gives up on them (a {@code TopologyException}, which ended a whole run: a collection board, 2027-01-01), and
   * {@link Spatial.Tree#meets} answers by the robust one.
   */
  @Test
  void twoShapesAHairApartStillAnswerWhetherTheyMeet() throws Exception {
    org.locationtech.jts.io.WKTReader wkt = new org.locationtech.jts.io.WKTReader();
    Geometry face = wkt.read("POLYGON ((84.00967355623443 -33.09352198927662, 84.30847684495993 -33.49527315504009, 84.01355262206975 -33.193446725194434, 84.00967355623443 -33.09352198927662))");
    Geometry copper = wkt.read("POLYGON ((84.00967355623443 -33.093521989276624, 84.00579449039911 -32.99359725335881, 84.26010958922132 -32.712113715546366, 84.67999999999999 -33.0675, 84.00967355623443 -33.093521989276624))");
    boolean gaveUp = false;
    try {
      face.intersects(copper);
    } catch (org.locationtech.jts.geom.TopologyException e) {
      gaveUp = true;
    }
    assertTrue(gaveUp, "the case is the one the classic test gives up on");
    assertEquals(face.distance(copper) == 0.0, Spatial.Tree.meets(face, copper));
    // (and where the classic test answers, its answer)
    Geometry far = wkt.read("POLYGON ((0 0, 1 0, 1 1, 0 0))");
    assertFalse(Spatial.Tree.meets(face, far));
    assertTrue(Spatial.Tree.meets(far, far));
  }
}
