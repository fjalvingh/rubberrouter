package to.etc.rr.realize;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;

/**
 * T116 (the mutation run found 13 % of the reached mutants of {@link Exact} killed): the last micrometres mended. Traces 0.2
 * wide and 0.2 apart, so centre lines 0.4 apart, 0.3 from a pad's edge and from the board's.
 */
class ExactTest {
  private static final double PUSHED = 0.004 + Exact.EXTRA; // what a trace short by 4 um is pushed

  /** 30 by 20 mm, one layer; a pad of net 9 at (10, 10), 1 mm square. */
  private static Board board() {
    Board b = Board.rectangle(30, 20, new Rules(0.2, 0.2), List.of("F.Cu"));
    b.netNames = Map.of(1, "ONE", 2, "TWO", 3, "THREE", 9, "PAD");
    b.pads.add(Pad.rect(0, 10, 10, 1.0, 1.0, 9, 0, "", Set.of(0)));
    return b;
  }

  private static List<double[]> line(double... xy) {
    List<double[]> pts = new ArrayList<>();
    for (int i = 0; i < xy.length; i += 2) {
      pts.add(new double[] {xy[i], xy[i + 1]});
    }
    return pts;
  }

  /** A trace along y from x 5 to 15 with corners at 9 and 11, which can be pushed. */
  private static List<double[]> bendable(double y) {
    return line(5, y, 9, y, 11, y, 15, y);
  }

  /** As {@link #bendable}, the ends at {@code ends}: out of each other's way, as ends never move. */
  private static List<double[]> bent(double y, double ends) {
    return line(5, ends, 9, y, 11, y, 15, ends);
  }

  /** A trace that ends at (10, to) and cannot give way there: ends never move. */
  private static List<double[]> stub(double from, double to) {
    return line(10, from, 10, to);
  }

  /** The traces in order, wire i of net i (from 1). */
  @SafeVarargs
  private static Map<Integer, List<double[]>> wires(List<double[]>... lines) {
    Map<Integer, List<double[]>> out = new LinkedHashMap<>();
    for (List<double[]> l : lines) {
      out.put(out.size() + 1, l);
    }
    return out;
  }

  private static Exact.Result mend(Map<Integer, List<double[]>> lines, double most) {
    Map<Integer, Integer> nets = new LinkedHashMap<>();
    lines.keySet().forEach(w -> nets.put(w, w));
    return Exact.mend(board(), lines, nets, 0, most);
  }

  private static Exact.Result mend(Map<Integer, List<double[]>> lines) {
    return mend(lines, Exact.MOST);
  }

  /** The two inner corners are at y, the ends where they were. */
  private static void assertAt(Exact.Result r, int wire, double ends, double y) {
    List<double[]> l = r.polylines().get(wire);
    assertArrayEquals(new double[] {5, ends}, l.get(0), 1e-12);
    assertEquals(y, l.get(1)[1], 1e-7, "wire " + wire);
    assertEquals(y, l.get(2)[1], 1e-7, "wire " + wire);
    assertArrayEquals(new double[] {15, ends}, l.get(l.size() - 1), 1e-12);
  }

  private static void assertResult(Exact.Result r, int kept, int left) {
    assertEquals(kept, r.kept(), "kept");
    assertEquals(left, r.left(), "left");
  }

  @Test
  void aTraceALittleNearAPadIsPushedOffByWhatIsMissing() {
    Map<Integer, List<double[]>> given = wires(bendable(10.796));
    Exact.Result r = mend(given);
    assertResult(r, 1, 0);
    assertAt(r, 1, 10.796, 10.796 + PUSHED);
    assertEquals(10.796, given.get(1).get(1)[1], 0.0, "the input is not changed");
  }

  @Test
  void aTraceShorterThanTheMostIsLeft() {
    Exact.Result r = mend(wires(bendable(10.77)));
    assertResult(r, 0, 1);
    assertAt(r, 1, 10.77, 10.77);
    assertResult(mend(wires(bendable(10.77)), 0.05), 1, 0);
  }

  @Test
  void aStraightTraceIsGivenACorner() {
    Exact.Result r = mend(wires(line(5, 10.796, 15, 10.796)));
    assertEquals(0, r.left());
    assertTrue(r.kept() > 0);
    assertTrue(r.polylines().get(1).size() > 2);
  }

  @Test
  void aTraceALittleNearTheEdgeIsPushedIn() {
    Exact.Result r = mend(wires(bent(0.296, 0.8)));
    assertEquals(0, r.left()); // (in one push or two)
    assertAt(r, 1, 0.8, 0.296 + PUSHED);
  }

  @Test
  void twoTracesTooNearEachGiveWayByHalf() {
    Exact.Result r = mend(wires(bent(5, 4.5), bent(5.396, 6)));
    assertEquals(0, r.left()); // (in one push or two)
    assertAt(r, 1, 4.5, 5 - PUSHED / 2);
    assertAt(r, 2, 6, 5.396 + PUSHED / 2);
  }

  @Test
  void besideOneThatCannotGiveWayTheOtherGoesTheWholeWay() {
    Exact.Result r = mend(wires(stub(3, 4.604), bendable(5)));
    assertResult(r, 1, 0);
    assertAt(r, 2, 5, 5 + PUSHED);
    r = mend(wires(bendable(5), stub(7, 5.396)));
    assertResult(r, 1, 0);
    assertAt(r, 1, 5, 5 - PUSHED);
  }

  @Test
  void aTracePushedOffAPadPushesOnTheOneBeyondIt() {
    Exact.Result r = mend(wires(bendable(10.796), bent(11.196, 11.6)));
    assertResult(r, 1, 0);
    assertAt(r, 1, 10.796, 10.796 + PUSHED);
    // 11.196 is 0.4 from where the first was: what the first moved, and EXTRA again
    assertAt(r, 2, 11.6, 11.196 + PUSHED + Exact.EXTRA);
  }

  @Test
  void aTraceSqueezedByOneThatCannotGiveWayPushesOnTheThird() {
    Exact.Result r = mend(wires(stub(3, 5), bendable(5.396), bent(5.796, 6.4)));
    assertResult(r, 1, 0);
    assertAt(r, 2, 5.396, 5.396 + PUSHED);
    assertAt(r, 3, 6.4, 5.796 + PUSHED + Exact.EXTRA);
  }

  @Test
  void aChainThatEndsAtATraceThatCannotGiveWayChangesNothing() {
    Exact.Result r = mend(wires(bendable(10.796), stub(13, 11.196)));
    assertResult(r, 0, 1);
    assertAt(r, 1, 10.796, 10.796);
    assertTrue(r.refused() > 0);
  }

  @Test
  void aCrossingIsNotPushed() {
    Exact.Result r = mend(wires(bendable(5), line(10, 3, 10, 7)));
    assertResult(r, 0, 1);
    assertAt(r, 1, 5, 5);
  }

  @Test
  void aPushMovesTheCornerAtTheTroubleOrTheTwoOfItsSegment() {
    List<double[]> l = line(0, 0, 5, 0, 10, 0);
    assertTrue(Exact.push(l, Geo.point(5, -1), 0.1));
    assertCorners(l, 0, 0, 5, 0.1, 10, 0);
    l = line(0, 0, 3, 0, 7, 0, 10, 0);
    assertTrue(Exact.push(l, Geo.point(5, -1), 0.1));
    assertCorners(l, 0, 0, 3, 0.1, 7, 0.1, 10, 0);
    l = line(0, 0, 0, 5, 0, 10);
    assertTrue(Exact.push(l, Geo.point(-1, 5), 0.1));
    assertCorners(l, 0, 0, 0.1, 5, 0, 10);
  }

  @Test
  void aPushOnASegmentFromAnEndLeversItsOtherCorner() {
    List<double[]> l = line(0, 0, 4, 0, 10, 0);
    assertTrue(Exact.push(l, Geo.point(1, -1), 0.1)); // a quarter along: four times as far
    assertCorners(l, 0, 0, 4, 0.4, 10, 0);
    l = line(0, 0, 4, 0, 10, 0);
    assertTrue(Exact.push(l, Geo.point(8.5, -1), 0.1)); // a quarter from the far end
    assertCorners(l, 0, 0, 4, 0.4, 10, 0);
    l = line(0, 0, 4, 0, 10, 0);
    assertTrue(Exact.push(l, Geo.point(0.04, -1), 0.1)); // the lever no longer than 20
    assertCorners(l, 0, 0, 4, 2.0, 10, 0);
  }

  @Test
  void aPushWithNothingToMoveSaysSo() {
    assertFalse(Exact.push(line(0, 0, 10, 0), Geo.point(5, -1), 0.1));
    assertFalse(Exact.push(line(0, 0, 5, 0, 10, 0), Geo.point(5, 0), 0.1), "no side to push to");
  }

  @Test
  void aGentlePushPutsACornerWhereTheTroubleIsByAnEnd() {
    Map<Integer, List<double[]>> lines = wires(line(0, 0, 10, 0));
    assertTrue(Exact.smooth(lines, 1, Geo.point(4, -1), 0.1));
    assertCorners(lines.get(1), 0, 0, 4, 0.1, 10, 0);
    assertFalse(Exact.smooth(wires(line(0, 0, 10, 0)), 1, Geo.point(0, -1), 0.1), "at an end");
  }

  @Test
  void aGentlePushMovesTheCornersRoundTheTroubleLessTheFurtherTheyAre() {
    Map<Integer, List<double[]>> lines = wires(line(0, 0, 2, 0, 4, 0, 4.25, 0, 6, 0, 8, 0));
    assertTrue(Exact.smooth(lines, 1, Geo.point(3, -1), 0.1));
    assertCorners(lines.get(1), 0, 0, 2, 0.1, 4, 0.1, 4.25, 0.05, 6, 0, 8, 0);
  }

  private static void assertCorners(List<double[]> l, double... xy) {
    assertEquals(xy.length / 2, l.size());
    for (int i = 0; i < l.size(); i++) {
      assertArrayEquals(new double[] {xy[2 * i], xy[2 * i + 1]}, l.get(i), 1e-9, "corner " + i);
    }
  }

  private static Drc.Violation short_(double by) {
    return new Drc.Violation("spacing", new int[] {1, 2}, 0.4 - by, 0.4, new double[] {0, 0}, 0);
  }

  @Test
  void worseIsADeeperViolationOrMoreOfThemMissingNoLess() {
    List<Drc.Violation> one = List.of(short_(0.004));
    assertFalse(Exact.worse(one, one));
    assertTrue(Exact.worse(List.of(short_(0.005)), one));
    assertTrue(Exact.worse(List.of(short_(0.002), short_(0.002)), one));
    assertFalse(Exact.worse(List.of(short_(0.001), short_(0.001)), one));
    assertFalse(Exact.worse(List.of(), one));
  }

  @Test
  void betterIsLessMissingOrAsMuchInFewer() {
    List<Drc.Violation> one = List.of(short_(0.004));
    List<Drc.Violation> two = List.of(short_(0.002), short_(0.002));
    assertTrue(Exact.better(List.of(short_(0.003)), one));
    assertFalse(Exact.better(one, List.of(short_(0.003))));
    assertTrue(Exact.better(one, two));
    assertFalse(Exact.better(two, one));
    assertFalse(Exact.better(one, one));
  }
}
