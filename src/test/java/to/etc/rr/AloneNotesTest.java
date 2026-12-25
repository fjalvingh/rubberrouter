package to.etc.rr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;
import to.etc.rr.cli.Cli;
import to.etc.rr.plan.Options;

/** {@link Cli#aloneNotes}: the pins an open connection leaves with nothing joined to them are named. */
class AloneNotesTest {
  /**
   * A wall down the middle of a board of one layer. Net A has two pads left of it and one right: the two are joined,
   * the third is left alone. Net B has a pad on each side: both are alone. Net C is whole.
   */
  static Board board() {
    Set<Integer> front = Set.of(0);
    Board board = Board.rectangle(30, 20, new Rules(0.2, 0.2), List.of("F.Cu"));
    board.netNames.put(0, "A");
    board.netNames.put(1, "B");
    board.netNames.put(2, "C");
    double[][] at = {{4, 4, 0}, {10, 4, 0}, {25, 4, 0}, {5, 10, 1}, {25, 10, 1}, {4, 16, 2}, {10, 16, 2}};
    String[] names = {"U1-1", "U1-2", "U2-1", "R1-1", "R1-2", "R2-1", "R2-2"};
    for (int i = 0; i < at.length; i++) {
      Pad p = Pad.rect(i, at[i][0], at[i][1], 1.2, 0.8, (int) at[i][2], 0.0, "", front);
      p.name = names[i];
      board.pads.add(p);
    }
    board.addKeepout(
        RouterTest.pts(new double[] {14.5, 0}, new double[] {15.5, 0}, new double[] {15.5, 20}, new double[] {14.5, 20}), front);
    return board;
  }

  @Test
  void thePinsLeftWithNothingAreNamed() {
    Options o = new Options();
    o.vias = false;
    RoutingResult result = RouterTest.route(board(), o);
    assertEquals(2, result.unrouted.size());
    assertEquals(
        List.of("3 pins of open connections have nothing joined to them (floating; look at these first): A: U2-1; B: R1-1, R1-2"),
        Cli.aloneNotes(result));
    // a board with nothing open says nothing
    Board whole = board();
    whole.pads.removeIf(p -> p.padId == 2 || p.netId == 1);
    RoutingResult all = RouterTest.route(whole, o);
    assertTrue(all.unrouted.isEmpty());
    assertEquals(List.of(), Cli.aloneNotes(all));
  }
}
