package to.etc.rr.realize;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import to.etc.rr.board.Board;
import to.etc.rr.board.Rules;

/** The mends of the drawing (T97): what of the repair rounds is kept, and how far a trace may be moved. */
class MendTest {
  private static List<double[]> line(double y) {
    return List.of(new double[] {2, y}, new double[] {18, y});
  }

  private static Map<Integer, List<double[]>> round(double... y) {
    Map<Integer, List<double[]>> m = new LinkedHashMap<>();
    for (int w = 0; w < y.length; w++) {
      m.put(w, line(y[w]));
    }
    return m;
  }

  private static final Map<Integer, Integer> NETS = Map.of(0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5);

  private static Board board() {
    return Board.rectangle(20, 20, new Rules(0.2, 0.2), List.of("F.Cu"));
  }

  /**
   * Traces 0.2 wide, 0.2 apart. The first drawing has 0 and 1 too near each other; the second has mended that and
   * brought 2 to 5 too near one another. The first is the better round; with the second's 0 and 1 in it nothing is left.
   */
  @Test
  void aMendIsKeptThoughItsRoundIsWorseElsewhere() {
    Board board = board();
    Map<Integer, List<double[]>> first = round(4.0, 4.3, 10.0, 11.0, 12.0, 13.0);
    Map<Integer, List<double[]>> second = round(4.0, 4.5, 10.0, 10.3, 12.0, 12.3);
    List<Drc.Violation> left = Drc.check(board, first, NETS, 0);
    assertEquals(1, left.size());
    assertEquals(2, Drc.check(board, second, NETS, 0).size());
    Map<Integer, List<double[]>> put = Relax.byPlace(board, first, left, 0, List.of(first, second), NETS, 0);
    assertNotNull(put);
    assertTrue(Drc.check(board, put, NETS, 0).isEmpty());
    assertEquals(4.5, put.get(1).get(0)[1], 0.0);
    assertEquals(11.0, put.get(3).get(0)[1], 0.0); // (the rest as in the better round)
  }

  /** The mended trace has moved to where trace 2 lies in the better round: 2 is taken from the other round with it. */
  @Test
  void theTraceInTheWayOfAMendIsTakenWithIt() {
    Board board = board();
    Map<Integer, List<double[]>> first = round(4.0, 4.3, 4.8, 11.0, 12.0, 13.0);
    Map<Integer, List<double[]>> second = round(4.0, 4.5, 5.0, 11.0, 11.3, 11.6);
    List<Drc.Violation> left = Drc.check(board, first, NETS, 0);
    assertEquals(1, left.size());
    Map<Integer, List<double[]>> put = Relax.byPlace(board, first, left, 0, List.of(first, second), NETS, 0);
    assertNotNull(put);
    assertTrue(Drc.check(board, put, NETS, 0).isEmpty());
    assertEquals(5.0, put.get(2).get(0)[1], 0.0);
    assertEquals(12.0, put.get(4).get(0)[1], 0.0);
  }

  /** No round has the place better: nothing is taken. */
  @Test
  void nothingIsTakenWhereNoRoundIsBetter() {
    Board board = board();
    Map<Integer, List<double[]>> first = round(4.0, 4.3, 10.0);
    Map<Integer, List<double[]>> second = round(4.0, 4.2, 10.0);
    List<Drc.Violation> left = Drc.check(board, first, NETS, 0);
    assertNull(Relax.byPlace(board, first, left, 0, List.of(first, second), NETS, 0));
  }

  /**
   * A trace moved to the right along y = 0 towards the piece from (3, 0) to (5, 2), which ends there: to keep 1 from it,
   * it can come to x = 2. (The line the piece lies on goes on below, where there is no copper: by it, x = 3 - sqrt 2.)
   */
  @Test
  void aMoveIsMeasuredToTheSideItselfNotToItsLine() {
    assertEquals(2.0, Relax.upTo(0, 0, 1, 0, 0, 3, 1, 3, 0, 5, 2), 1e-9);
    // a side that stands across the way: the line and the piece say the same
    assertEquals(2.0, Relax.upTo(0, 0, 1, 0, 0, 3, 1, 3, -4, 3, 4), 1e-9);
    // nearer than that already: it stays where it is
    assertEquals(2.5, Relax.upTo(0, 0, 1, 0, 2.5, 3, 1, 3, 0, 5, 2), 0.0);
  }
}
