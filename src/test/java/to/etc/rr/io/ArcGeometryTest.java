package to.etc.rr.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.LinearRing;
import org.locationtech.jts.geom.Polygon;
import to.etc.rr.geom.Geo;

/**
 * T116: where a DSN has straight pieces for a curve. A pad must hold all of its true copper ({@link Dsn#heldArcs})
 * and the board must end where its true edge does ({@link Kicad#trueEdge}); either one short is copper too near,
 * which no check of the router's own can see, as all of them measure what was read.
 */
class ArcGeometryTest {
  /** The corners of a rounded rectangle about 0,0: {@code steps} chords a quarter, the points on the arcs. */
  private static List<double[]> roundedRect(double w, double h, double r, int steps) {
    double[][] centres = {{w / 2 - r, h / 2 - r}, {-w / 2 + r, h / 2 - r}, {-w / 2 + r, -h / 2 + r}, {w / 2 - r, -h / 2 + r}};
    List<double[]> out = new ArrayList<>();
    for (int q = 0; q < 4; q++) {
      for (int i = 0; i <= steps; i++) {
        double t = Math.PI / 2 * (q + (double) i / steps);
        out.add(new double[] {centres[q][0] + r * Math.cos(t), centres[q][1] + r * Math.sin(t)});
      }
    }
    return out;
  }

  /** Points on the true outline of that rectangle's corners. */
  private static List<double[]> trueCorners(double w, double h, double r) {
    return roundedRect(w, h, r, 64);
  }

  private static List<double[]> reversed(List<double[]> l) {
    return new ArrayList<>(l).reversed();
  }

  private static List<double[]> turned(List<double[]> l, double degrees) {
    double c = Math.cos(Math.toRadians(degrees));
    double s = Math.sin(Math.toRadians(degrees));
    return l.stream().map(p -> new double[] {p[0] * c - p[1] * s + 5, p[0] * s + p[1] * c - 3}).toList();
  }

  /** An 0603's pad, and others, either way round and turned: all of the copper is held, the straight sides stay. */
  @Test
  void aRoundedPadHoldsItsCopperAndItsSidesStayWhereTheyAre() {
    for (double[] size : new double[][] {{0.9, 0.95, 0.22}, {0.2, 1.2, 0.05}, {2.0, 1.4, 0.4}, {2.0, 1.0, 0.4}}) {
      double w = size[0];
      double h = size[1];
      double r = size[2];
      double sag = r * (1 - Math.cos(Math.PI / 16)); // (four chords a quarter)
      for (boolean back : new boolean[] {false, true}) {
        for (double degrees : new double[] {0, 30}) {
          String at = w + "x" + h + " r " + r + (back ? " clockwise " : " ") + degrees;
          List<double[]> pts = roundedRect(w, h, r, 4);
          Polygon file = Geo.polygon(turned(back ? reversed(pts) : pts, degrees));
          Geometry held = Dsn.heldArcs(file);
          for (double[] p : turned(trueCorners(w, h, r), degrees)) {
            assertTrue(held.distance(Geo.point(p[0], p[1])) < 1e-9, at + ": the copper sticks out at " + p[0] + "," + p[1]);
          }
          assertTrue(held.covers(Geo.buffer(file, -1e-9)), at);
          // nowhere further out than what is needed at a corner
          Geometry copper = Geo.polygon(turned(trueCorners(w, h, r), degrees));
          for (Coordinate c : held.getCoordinates()) {
            assertTrue(copper.distance(Geo.F.createPoint(c)) < sag + 2e-3, at + ": too far out at " + c);
          }
          if (degrees == 0) { // the straight sides are where the file has them
            Envelope e = held.getEnvelopeInternal();
            assertEquals(5 + w / 2, e.getMaxX(), 1e-9, at);
            assertEquals(5 - w / 2, e.getMinX(), 1e-9, at);
            assertEquals(-3 + h / 2, e.getMaxY(), 1e-9, at);
            assertEquals(-3 - h / 2, e.getMinY(), 1e-9, at);
          }
        }
      }
    }
  }

  /**
   * A pad as KiCad 10 writes it (2.5 x 2.0 mm, rounded): its chords start with a shorter one, and the straight sides at
   * left and right are shorter than 1.6 of that. They turn 0.47 of their neighbours' turn, not a half, and stay.
   */
  @Test
  void aShortStraightSideAsKicadWritesItStays() {
    double[] quarter = {
      1250, 59.893, 1239.41, 178.975, 1183.58, 374.117, 1089.6, 554.024, 961.332, 711.332, 804.024, 839.599,
      624.117, 933.575, 428.975, 989.413, 309.892, 999.999
    };
    List<double[]> pts = new ArrayList<>();
    for (int q = 0; q < 4; q++) {
      for (int i = 0; i < quarter.length; i += 2) {
        int at = q % 2 == 0 ? i : quarter.length - 2 - i; // (the other way along in every second quarter)
        pts.add(new double[] {(q == 1 || q == 2 ? -1 : 1) * quarter[at] / 1000, (q > 1 ? -1 : 1) * quarter[at + 1] / 1000});
      }
    }
    Polygon file = Geo.polygon(pts);
    Geometry held = Dsn.heldArcs(file);
    assertTrue(held.covers(Geo.buffer(file, -1e-9)));
    Envelope e = held.getEnvelopeInternal();
    assertEquals(1.25, e.getMaxX(), 2e-6);
    assertEquals(-1.25, e.getMinX(), 2e-6);
    assertEquals(1.0, e.getMaxY(), 2e-6);
    assertEquals(-1.0, e.getMinY(), 2e-6);
  }

  /** Sides of 20 and 70 um beside chords of 190 um: the chords are no straight sides, and their copper is held. */
  @Test
  void theChordBesideAVeryShortSideKeepsItsCopper() {
    double w = 1.0;
    double h = 1.05;
    double r = 0.49;
    for (boolean back : new boolean[] {false, true}) {
      List<double[]> pts = roundedRect(w, h, r, 4);
      Geometry held = Dsn.heldArcs(Geo.polygon(back ? reversed(pts) : pts));
      for (double[] p : trueCorners(w, h, r)) {
        assertTrue(held.distance(Geo.point(p[0], p[1])) < 1e-9, back + ": the copper sticks out at " + p[0] + "," + p[1]);
      }
      Envelope e = held.getEnvelopeInternal();
      assertEquals(w / 2, e.getMaxX(), 1e-9);
      assertEquals(h / 2, e.getMaxY(), 1e-9);
    }
  }

  /**
   * Chords of an arc that are not alike: a shorter one between longer ones turns less than they do at either end, but
   * more than half, and is still a chord: its copper is held.
   */
  @Test
  void aShorterChordInAnArcIsNoStraightSide() {
    double w = 2.0;
    double h = 1.4;
    double r = 0.4;
    for (double part : new double[] {0.65, 0.8}) {
      double step = 90 / (4 + part); // (four chords of a step and one of part of it, fourth in the quarter)
      double[] at = {0, step, 2 * step, 3 * step, step * (3 + part), 90};
      double[][] centres = {{w / 2 - r, h / 2 - r}, {-w / 2 + r, h / 2 - r}, {-w / 2 + r, -h / 2 + r}, {w / 2 - r, -h / 2 + r}};
      List<double[]> pts = new ArrayList<>();
      for (int q = 0; q < 4; q++) {
        for (double a : at) {
          pts.add(on(centres[q][0], centres[q][1], r, 90 * q + a));
        }
      }
      Geometry held = Dsn.heldArcs(Geo.polygon(pts));
      for (double[] p : trueCorners(w, h, r)) {
        assertTrue(held.distance(Geo.point(p[0], p[1])) < 1e-9, part + ": the copper sticks out at " + p[0] + "," + p[1]);
      }
    }
  }

  /** What is no arc is left as it is: corners of its own, and chords too far from their curve to be chords. */
  @Test
  void aShapeWithoutArcsIsLeftAlone() {
    Polygon box = Geo.box(0, 0, 1, 2);
    assertSame(box, Dsn.heldArcs(box));
    List<double[]> octagon = new ArrayList<>();
    for (int i = 0; i < 8; i++) {
      octagon.add(new double[] {Math.cos(Math.PI / 4 * i), Math.sin(Math.PI / 4 * i)});
    }
    Polygon eight = Geo.polygon(octagon);
    assertSame(eight, Dsn.heldArcs(eight));
    Polygon large = Geo.polygon(roundedRect(20, 20, 6, 4)); // (a sag of over 0.1 mm)
    assertSame(large, Dsn.heldArcs(large));
    Polygon triangle = Geo.polygon(List.of(new double[] {0, 0}, new double[] {1, 0}, new double[] {0, 1}));
    assertSame(triangle, Dsn.heldArcs(triangle));
    Geometry point = Geo.point(1, 1);
    assertSame(point, Dsn.heldArcs(point));
  }

  /** A shape that turns both ways (an L with a rounded corner) still holds its copper. */
  @Test
  void aConcaveShapeWithAnArcIsGrown() {
    double r = 0.2;
    List<double[]> pts = new ArrayList<>(List.of(new double[] {0, 0}, new double[] {2, 0}, new double[] {2, 1 - r}));
    for (int i = 0; i <= 4; i++) {
      double t = Math.PI / 8 * i;
      pts.add(new double[] {2 - r + r * Math.cos(t), 1 - r + r * Math.sin(t)});
    }
    pts.addAll(List.of(new double[] {1, 1}, new double[] {1, 2}, new double[] {0, 2}));
    Geometry held = Dsn.heldArcs(Geo.polygon(pts));
    for (int i = 0; i <= 64; i++) {
      double t = Math.PI / 128 * i;
      assertTrue(held.distance(Geo.point(2 - r + r * Math.cos(t), 1 - r + r * Math.sin(t))) < 1e-9, "at " + i);
    }
    assertTrue(held.getArea() > Geo.polygon(pts).getArea());
  }

  private static Kicad.KicadBoard edges(List<double[]> circles, List<double[]> arcs) {
    Kicad.KicadBoard k = new Kicad.KicadBoard();
    k.edgeCircles.addAll(circles);
    k.edgeArcs.addAll(arcs);
    return k;
  }

  private static double[] on(double x, double y, double r, double degrees) {
    return new double[] {x + r * Math.cos(Math.toRadians(degrees)), y + r * Math.sin(Math.toRadians(degrees))};
  }

  /** An arc as the board file has it: start, middle, end. */
  private static double[] arc(double x, double y, double r, double from, double to) {
    double[] s = on(x, y, r, from);
    double[] m = on(x, y, r, (from + to) / 2);
    double[] e = on(x, y, r, to);
    return new double[] {s[0], s[1], m[0], m[1], e[0], e[1]};
  }

  /** How near the board comes to x,y: its edge may touch the circle of r there, not enter it. */
  private static void assertKeptOut(Geometry board, double x, double y, double r) {
    double d = board.distance(Geo.point(x, y));
    assertTrue(d >= r - 1e-7, "the board reaches " + (r - d) + " into the cut at " + x + "," + y);
    assertTrue(d < r + 0.01, "too much taken off: " + (d - r));
  }

  /** A 20 mm square with a round hole of radius 3, the hole's chords as a DSN has them. */
  private static Polygon holed(double cx, double cy, double r, int n) {
    LinearRing shell = Geo.box(0, 0, 20, 20).getExteriorRing();
    List<double[]> pts = new ArrayList<>();
    for (int i = 0; i < n; i++) {
      pts.add(on(cx, cy, r, 360.0 / n * i));
    }
    return Geo.F.createPolygon(shell, new LinearRing[] {Geo.ring(pts)});
  }

  @Test
  void aRoundCutOutIsCutTrue() {
    Polygon read = holed(12, 9, 3, 12);
    Polygon out = Kicad.trueEdge(read, edges(List.of(new double[] {12, 9, 3}), List.of()));
    assertKeptOut(out, 12, 9, 3);
    assertEquals(400 - Math.PI * 9, out.getArea(), 0.2);
    // the same hole written as two arcs, and as a major and a minor one, either way along
    for (double[][] parts : new double[][][] {{{0, 180}, {180, 360}}, {{0, 270}, {270, 360}}, {{0, -90}, {270, 0}}}) {
      List<double[]> arcs = new ArrayList<>();
      for (double[] p : parts) {
        arcs.add(arc(12, 9, 3, p[0], p[1]));
      }
      Polygon o = Kicad.trueEdge(read, edges(List.of(), arcs));
      assertKeptOut(o, 12, 9, 3);
      assertEquals(400 - Math.PI * 9, o.getArea(), 0.2, parts[0][1] + "");
    }
  }

  @Test
  void aRoundNotchInTheEdgeIsCutTrue() {
    // a half circle of radius 4 cut into the lower side, about (10, 0)
    List<double[]> pts = new ArrayList<>(List.of(new double[] {0, 0}));
    for (int i = 0; i <= 8; i++) {
      pts.add(on(10, 0, 4, 180 - 22.5 * i));
    }
    pts.addAll(List.of(new double[] {20, 0}, new double[] {20, 20}, new double[] {0, 20}));
    Polygon read = Geo.polygon(pts);
    for (double[] a : List.of(arc(10, 0, 4, 180, 0), arc(10, 0, 4, 0, 180))) {
      Polygon out = Kicad.trueEdge(read, edges(List.of(), List.of(a)));
      assertKeptOut(out, 10, 0, 4);
      assertEquals(400 - Math.PI * 8, out.getArea(), 0.3);
    }
  }

  /** A rounded corner bends outward and a round board's edge is its own: the chords are inside, and stay. */
  @Test
  void whatBendsOutwardIsLeftAsItIs() {
    Polygon corner = Geo.polygon(roundedRect(20, 20, 5, 4));
    Polygon out = Kicad.trueEdge(corner, edges(List.of(), List.of(arc(5, 5, 5, 0, 90), arc(-5, -5, 5, 180, 270))));
    assertEquals(corner.getArea(), out.getArea(), 1e-9);

    List<double[]> pts = new ArrayList<>();
    for (int i = 0; i < 24; i++) {
      pts.add(on(0, 0, 10, 15.0 * i));
    }
    Polygon round = Geo.polygon(pts);
    assertEquals(round.getArea(), Kicad.trueEdge(round, edges(List.of(new double[] {0, 0, 10}), List.of())).getArea(), 1e-9);
  }

  @Test
  void nothingRoundNothingCut() {
    Polygon read = holed(12, 9, 3, 12);
    assertSame(read, Kicad.trueEdge(read, null));
    assertSame(read, Kicad.trueEdge(read, edges(List.of(), List.of())));
    // an "arc" of three points in line has no circle, and a circle of no size cuts nothing
    Polygon out =
        Kicad.trueEdge(read, edges(List.of(new double[] {3, 3, 0}), List.of(new double[] {0, 0, 10, 0, 20, 0})));
    assertEquals(read.getArea(), out.getArea(), 1e-9);
  }
}
