package to.etc.rr.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pair;
import to.etc.rr.board.Pour;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;

/** Where a pair runs over the edge of the plane beside its layer ({@link Splits}). */
class SplitsTest {
  /** Two layers, the lower one with the pours of nets 2 (left of x = 10) and 3 (right of {@code right}). */
  private static Board board(double right) {
    Board board = Board.rectangle(20, 10, new Rules(0.2, 0.2), null);
    board.layers = new ArrayList<>(List.of("F.Cu", "PWR"));
    board.netNames.putAll(Map.of(0, "D_P", 1, "D_N", 2, "+3V3", 3, "+5V"));
    board.pairs = new ArrayList<>(List.of(new Pair("D", 0, 1)));
    board.pours.add(new Pour(2, 1, Geo.box(0, 0, 10, 10)));
    board.pours.add(new Pour(3, 1, Geo.box(right, 0, 20, 10)));
    return board;
  }

  private static List<Splits.Crossed> of(Board board, double pTo, double nTo) {
    return Splits.of(
        board,
        Map.of(
            0, List.of(new double[] {2, 5}, new double[] {pTo, 5}),
            1, List.of(new double[] {2, 5.4}, new double[] {nTo, 5.4})),
        Map.of(0, 0, 1, 1),
        Map.of(0, 0, 1, 0));
  }

  @Test
  void aPairOverOnePlaneCrossesNothing() {
    assertEquals(List.of(), of(board(10.2), 9, 9));
  }

  @Test
  void bothOverTheSplitIsOnePlace() {
    Board board = board(10.2);
    List<Splits.Crossed> all = of(board, 18, 18);
    assertEquals(1, all.size());
    assertEquals(1, all.get(0).p().size());
    assertEquals(1, all.get(0).n().size());
    assertEquals(10.0, all.get(0).p().get(0).at()[0], 0.11);
    String said = Splits.said(all.get(0), board);
    assertTrue(said.startsWith("D: over the edge of a plane at 1 place: from +3V3 to +5V on PWR, on F.Cu at (10.0"), said);
  }

  @Test
  void oneOfTheTwoIsNamed() {
    Board board = board(10.2);
    String said = Splits.said(of(board, 18, 9).get(0), board);
    assertTrue(said.endsWith("(P only)"), said);
  }

  /** Off the copper and not back on any; and a layer that is mostly bare is no plane. */
  @Test
  void overNoCopper() {
    Board board = board(16);
    String said = Splits.said(of(board, 14, 14).get(0), board);
    assertTrue(said.contains("off +3V3 on PWR, over no copper"), said);
    board.pours.clear();
    board.pours.add(new Pour(2, 1, Geo.box(0, 0, 9, 10)));
    assertEquals(List.of(), of(board, 14, 14));
  }
}
