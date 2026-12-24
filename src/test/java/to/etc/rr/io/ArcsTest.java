package to.etc.rr.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** T40: the curves of a drawn line found again as arcs ({@link Arcs}). */
class ArcsTest {
  /**
   * A curve as the drawing cuts it: from the point at angle {@code a0} (degrees) on the circle round
   * (cx, cy) at {@code r}, turning by {@code sweep} degrees in {@code n} steps; the corners on the
   * circle that the chords touch from outside, the first and last point on the true arc.
   */
  private static List<double[]> cut(double cx, double cy, double r, double a0, double sweep, int n) {
    double start = Math.toRadians(a0);
    double span = Math.toRadians(sweep);
    double out = r / Math.cos(Math.abs(span) / n / 2.0);
    List<double[]> pts = new ArrayList<>();
    pts.add(new double[] {cx + r * Math.cos(start), cy + r * Math.sin(start)});
    for (int i = 0; i < n; i++) {
      double a = start + span * (i + 0.5) / n;
      pts.add(new double[] {cx + out * Math.cos(a), cy + out * Math.sin(a)});
    }
    pts.add(new double[] {cx + r * Math.cos(start + span), cy + r * Math.sin(start + span)});
    return pts;
  }

  /** The point {@code d} before the first point of {@code curve}, on its tangent there (or after its last). */
  private static double[] beyond(List<double[]> curve, boolean first, double d) {
    double[] a = first ? curve.get(0) : curve.get(curve.size() - 1);
    double[] b = first ? curve.get(1) : curve.get(curve.size() - 2);
    double l = Math.hypot(a[0] - b[0], a[1] - b[1]);
    return new double[] {a[0] + (a[0] - b[0]) / l * d, a[1] + (a[1] - b[1]) / l * d};
  }

  private static void assertPoint(double x, double y, double[] p, String what) {
    assertEquals(x, p[0], 1e-6, what + " x");
    assertEquals(y, p[1], 1e-6, what + " y");
  }

  /** Each piece begins where the one before ends, and the whole begins and ends as the line does. */
  private static void assertJoined(List<double[]> line, List<Arcs.Piece> pieces) {
    double[] at = line.get(0);
    for (Arcs.Piece p : pieces) {
      double[] from = p.arc() ? p.from() : p.path().get(0);
      assertPoint(at[0], at[1], from, "a piece's start");
      at = p.arc() ? p.to() : p.path().get(p.path().size() - 1);
    }
    assertPoint(line.get(line.size() - 1)[0], line.get(line.size() - 1)[1], at, "the end");
  }

  @Test
  void aRoundedCornerIsOneArcBetweenItsStraightPieces() {
    List<double[]> curve = cut(10.0, 5.0, 0.5, -90.0, 90.0, 15); // from (10, 4.5) heading +x round to (10.5, 5) heading +y
    List<double[]> line = new ArrayList<>();
    line.add(beyond(curve, true, 3.0));
    line.addAll(curve);
    line.add(beyond(curve, false, 2.0));
    List<Arcs.Piece> pieces = Arcs.pieces(line);
    assertEquals(3, pieces.size());
    assertFalse(pieces.get(0).arc());
    assertTrue(pieces.get(1).arc());
    assertFalse(pieces.get(2).arc());
    assertPoint(10.0, 4.5, pieces.get(1).from(), "the arc's start");
    assertPoint(10.5, 5.0, pieces.get(1).to(), "the arc's end");
    assertPoint(10.0, 5.0, pieces.get(1).centre(), "the centre");
    assertEquals(2, pieces.get(0).path().size());
    assertPoint(7.0, 4.5, pieces.get(0).path().get(0), "the line's start");
    assertPoint(10.5, 7.0, pieces.get(2).path().get(1), "the line's end");
    assertJoined(line, pieces);
  }

  /** The point before the curve taken out of the line (a straight piece pulled straight): the same arc. */
  @Test
  void theArcStartsHalfAChordBeforeItsFirstCorner() {
    List<double[]> curve = cut(0.0, 0.0, 0.6, 180.0, -60.0, 10); // clockwise
    List<double[]> line = new ArrayList<>();
    line.add(beyond(curve, true, 3.0));
    line.addAll(curve.subList(1, curve.size() - 1)); // (without the two points on the arc)
    line.add(beyond(curve, false, 2.0));
    List<Arcs.Piece> pieces = Arcs.pieces(line);
    assertEquals(3, pieces.size());
    assertTrue(pieces.get(1).arc());
    assertPoint(curve.get(0)[0], curve.get(0)[1], pieces.get(1).from(), "the arc's start");
    assertPoint(curve.get(curve.size() - 1)[0], curve.get(curve.size() - 1)[1], pieces.get(1).to(), "the arc's end");
    assertPoint(0.0, 0.0, pieces.get(1).centre(), "the centre");
    assertJoined(line, pieces);
  }

  @Test
  void aTurnOfMoreThanAQuarterComesInPieces() {
    List<double[]> curve = cut(0.0, 0.0, 0.5, 0.0, 200.0, 34);
    List<double[]> line = new ArrayList<>();
    line.add(beyond(curve, true, 1.0));
    line.addAll(curve);
    line.add(beyond(curve, false, 1.0));
    List<Arcs.Piece> pieces = Arcs.pieces(line);
    assertEquals(5, pieces.size()); // straight, three arcs, straight
    for (int k = 1; k <= 3; k++) {
      Arcs.Piece p = pieces.get(k);
      assertTrue(p.arc());
      assertEquals(0.5, Math.hypot(p.from()[0] - p.centre()[0], p.from()[1] - p.centre()[1]), 1e-6);
      assertEquals(0.5, Math.hypot(p.to()[0] - p.centre()[0], p.to()[1] - p.centre()[1]), 1e-6);
      double chord = Math.hypot(p.to()[0] - p.from()[0], p.to()[1] - p.from()[1]);
      assertEquals(2.0 * 0.5 * Math.sin(Math.toRadians(200.0 / 3.0 / 2.0)), chord, 1e-6, "a third of the turn each");
    }
    assertJoined(line, pieces);
  }

  @Test
  void twoCurvesThatMeetOnOneStraightPieceAreTwoArcs() {
    List<double[]> one = cut(0.0, 0.0, 0.5, -90.0, 45.0, 8); // ends heading up to the right
    double[] end = one.get(one.size() - 1);
    double dx = 0.5 * Math.cos(Math.toRadians(45.0));
    // the second turns back, clockwise, from where the first ends: its centre on the other side
    List<double[]> two = cut(end[0] + dx, end[1] - dx, 0.5, 135.0, -45.0, 8);
    List<double[]> line = new ArrayList<>();
    line.add(beyond(one, true, 1.0));
    line.addAll(one);
    line.addAll(two.subList(1, two.size()));
    line.add(beyond(two, false, 1.0));
    List<Arcs.Piece> pieces = Arcs.pieces(line);
    assertEquals(4, pieces.size(), "straight, arc, arc, straight");
    assertTrue(pieces.get(1).arc() && pieces.get(2).arc());
    assertPoint(end[0], end[1], pieces.get(1).to(), "where the two meet");
    assertJoined(line, pieces);
  }

  @Test
  void aCornerStaysWhereItsStraightPieceIsTooShortForTheArc() {
    List<double[]> curve = cut(0.0, 0.0, 0.5, 0.0, 60.0, 10);
    List<double[]> line = new ArrayList<>();
    // the line comes in at the first corner from the side: the piece that should hold the arc's start is not there
    line.add(new double[] {curve.get(1)[0] + 2.0, curve.get(1)[1] - 0.01});
    line.addAll(curve.subList(1, curve.size()));
    line.add(beyond(curve, false, 1.0));
    List<Arcs.Piece> pieces = Arcs.pieces(line);
    assertJoined(line, pieces);
    long arcs = pieces.stream().filter(Arcs.Piece::arc).count();
    assertEquals(1, arcs);
    Arcs.Piece first = pieces.get(0);
    assertFalse(first.arc());
    assertPoint(curve.get(1)[0], curve.get(1)[1], first.path().get(1), "the first corner stays in the line");
  }

  @Test
  void whatIsNoCurveStaysAsItIs() {
    // sharp corners
    List<double[]> zig = List.of(new double[] {0, 0}, new double[] {5, 0}, new double[] {5, 5}, new double[] {9, 6}, new double[] {12, 6});
    List<Arcs.Piece> pieces = Arcs.pieces(zig);
    assertEquals(1, pieces.size());
    assertEquals(5, pieces.get(0).path().size());
    // a hair's turn: its radius under the least
    List<double[]> hair = cut(0.0, 0.0, 0.01, 0.0, 30.0, 5);
    List<double[]> line = new ArrayList<>();
    line.add(beyond(hair, true, 1.0));
    line.addAll(hair);
    line.add(beyond(hair, false, 1.0));
    assertEquals(1, Arcs.pieces(line).size());
    // a wide curve cut coarsely: its corners 7 um off the true arc
    List<double[]> wide = cut(0.0, 0.0, 5.0, 0.0, 30.0, 5);
    line = new ArrayList<>();
    line.add(beyond(wide, true, 1.0));
    line.addAll(wide);
    line.add(beyond(wide, false, 1.0));
    assertEquals(1, Arcs.pieces(line).size());
    // the same cut finer is an arc
    List<double[]> fine = cut(0.0, 0.0, 5.0, 0.0, 30.0, 15);
    line = new ArrayList<>();
    line.add(beyond(fine, true, 1.0));
    line.addAll(fine);
    line.add(beyond(fine, false, 1.0));
    assertEquals(3, Arcs.pieces(line).size());
  }

  /** KiCad holds a radius at 1073.74 mm: a line all but straight (cm5io, 1147 mm over 4.6 mm) is no arc. */
  @Test
  void aLineAllButStraightIsNoArc() {
    List<double[]> flat = cut(0.0, 0.0, 1147.7, 90.0, -0.23, 2);
    List<Arcs.Piece> pieces = Arcs.pieces(flat);
    assertEquals(1, pieces.size());
    assertFalse(pieces.get(0).arc());
    assertJoined(flat, pieces);
    assertTrue(Arcs.pieces(cut(0.0, 0.0, 20.0, 90.0, -2.0, 2)).stream().anyMatch(Arcs.Piece::arc)); // (a wide curve is one still)
  }

  @Test
  void anArcReadBackIsChordsOnItTheShortWayRound() {
    List<double[]> pts = Arcs.chords(new double[] {1, 0}, new double[] {0, 1}, new double[] {0, 0});
    assertEquals(91, pts.size());
    for (double[] p : pts) {
      assertEquals(1.0, Math.hypot(p[0], p[1]), 1e-9);
      assertTrue(p[0] >= -1e-9 && p[1] >= -1e-9, "the short way");
    }
    List<double[]> back = Arcs.chords(new double[] {0, 1}, new double[] {1, 0}, new double[] {0, 0});
    assertEquals(91, back.size());
    assertTrue(back.get(45)[0] > 0.7 && back.get(45)[1] > 0.7);
  }

  /** T70: a wide curve in coarse steps is no arc to the writer; cut finer it is, and stays between its chords and the true arc. */
  @Test
  void aWideCurveIsCutFiner() {
    List<double[]> curve = cut(0.0, 0.0, 4.0, 20.0, 28.2, 6); // (corners 0.0034 mm off)
    List<double[]> line = new ArrayList<>(curve);
    line.add(0, beyond(curve, true, 5.0));
    line.add(beyond(curve, false, 5.0));
    assertTrue(Arcs.pieces(line).stream().noneMatch(Arcs.Piece::arc));
    List<double[]> fine = Arcs.finer(line, 0.02);
    assertEquals(1, Arcs.pieces(fine).stream().filter(Arcs.Piece::arc).count());
    for (double[] q : fine) {
      double d = Math.hypot(q[0], q[1]);
      assertTrue(d >= 4.0 - 1e-9 && (d < 4.0011 || d > 5.0), "off by " + (d - 4.0));
    }
    assertEquals(null, Arcs.finer(line, 0.002), "more than is allowed");
    assertEquals(null, Arcs.finer(fine, 0.02), "nothing left to cut");
  }
}
