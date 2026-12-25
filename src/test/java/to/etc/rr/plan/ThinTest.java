package to.etc.rr.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;

/** Where a wide net's traces are narrower than its class ({@link Thin}). */
class ThinTest {
  /** Net 0 of 2 mm: a wide pad at each end (x = 2 and 18) and a small one (0.5 mm) at (10, 8). */
  private static Board board() {
    Rules rules = new Rules(0.2, 0.2);
    rules.netWidth.put(0, 2.0);
    Board board = Board.rectangle(20, 10, rules, null);
    board.layers = new ArrayList<>(List.of("F.Cu", "B.Cu"));
    board.netNames.put(0, "+5V");
    board.pads.add(Pad.rect(0, 2, 5, 2, 2, 0, 0.0, "J1-1", null));
    board.pads.add(Pad.rect(1, 18, 5, 2, 2, 0, 0.0, "F1-1", null));
    board.pads.add(Pad.rect(2, 10, 8, 0.5, 0.5, 0, 0.0, "R1-1", null));
    return board;
  }

  private static Thin.Piece piece(int wire, double width, double x1, double y1, double x2, double y2) {
    return new Thin.Piece(0, 0, wire, width, new double[] {x1, y1}, new double[] {x2, y2});
  }

  @Test
  void aNarrowStretchInTheOnlyWayIsTold() {
    Board board = board();
    List<Thin.Run> runs =
        Thin.of(board, List.of(piece(1, 2.0, 2, 5, 8, 5), piece(1, 0.8, 8, 5, 12, 5), piece(1, 2.0, 12, 5, 18, 5)), List.of());
    assertEquals(1, runs.size());
    assertEquals(4.0, runs.get(0).length(), 1e-9);
    assertEquals(0.8, runs.get(0).width(), 1e-9);
    assertNull(runs.get(0).one());
    assertTrue(Thin.lines(runs, board).get(0).startsWith("+5V, 2 mm by its class: 0.8 mm wide for 4.0 mm"), Thin.lines(runs, board).get(0));
  }

  @Test
  void besideAWideOneItIsNot() {
    List<Thin.Piece> pieces = List.of(piece(1, 0.8, 2, 5, 18, 5), piece(2, 2.0, 2, 5, 10, 2), piece(2, 2.0, 10, 2, 18, 5));
    assertEquals(List.of(), Thin.of(board(), pieces, List.of()));
  }

  /** Neither is the only way, and there is no wide one: both are told. */
  @Test
  void twoNarrowOnesSideBySideAreBothTold() {
    List<Thin.Piece> pieces = List.of(piece(1, 0.8, 2, 5, 18, 5), piece(2, 0.8, 2, 5, 10, 2), piece(2, 0.8, 10, 2, 18, 5));
    List<Thin.Run> runs = Thin.of(board(), pieces, List.of());
    assertEquals(2, runs.size());
    assertEquals(0, runs.get(0).right());
  }

  /** As narrow as the small pad is: nothing to tell. Narrower than that: told, with the pad. */
  @Test
  void aSmallPadIsMeasuredByItsOwnWidth() {
    List<Thin.Piece> wide = List.of(piece(1, 2.0, 2, 5, 10, 5), piece(1, 2.0, 10, 5, 18, 5));
    List<Thin.Piece> as = new ArrayList<>(wide);
    as.add(piece(2, 0.5, 10, 5, 10, 8));
    assertEquals(List.of(), Thin.of(board(), as, List.of()));
    List<Thin.Piece> less = new ArrayList<>(wide);
    less.add(piece(2, 0.2, 10, 5, 10, 8));
    List<Thin.Run> runs = Thin.of(board(), less, List.of());
    assertEquals(1, runs.size());
    assertEquals("R1-1", runs.get(0).sole().name);
  }

  /** A narrow way that ends in a pour of a single pad leads to that pad: told, as for any other pour. */
  @Test
  void aNarrowWayIntoAPourOfOnePadIsTold() {
    for (boolean loose : new boolean[] {false, true}) {
      Board board = board();
      to.etc.rr.board.Pour pour = new to.etc.rr.board.Pour(0, 0, to.etc.rr.geom.Geo.box(14, 3, 19.5, 7));
      (loose ? board.loosePours : board.pours).add(pour);
      List<Thin.Run> runs = Thin.of(board, List.of(piece(1, 0.5, 2, 5, 15, 5)), List.of());
      assertEquals(1, runs.size(), "loose " + loose);
      assertEquals(0.5, runs.get(0).width(), 1e-9);
    }
  }

  @Test
  void aNetOfTheDefaultWidthIsNotLookedAt() {
    Board board = board();
    board.rules.netWidth.put(0, 0.2);
    assertEquals(List.of(), Thin.of(board, List.of(piece(1, 0.1, 2, 5, 18, 5)), List.of()));
  }
}
