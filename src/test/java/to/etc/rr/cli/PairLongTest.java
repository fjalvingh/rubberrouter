package to.etc.rr.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pair;
import to.etc.rr.board.Rules;
import to.etc.rr.plan.Pairs;

/** {@link Cli#pairLong}: a pair's line warns when the pair was laid a long way round. */
class PairLongTest {
  /** Two pairs: A's pads 20 mm apart, B's 0.5 mm. */
  static Board board() {
    Board board = Board.rectangle(40, 20, new Rules(0.2, 0.2), List.of("F.Cu", "B.Cu"));
    String[] names = {"A_P", "A_N", "B_P", "B_N"};
    double[] far = {20.0, 20.0, 0.5, 0.5};
    for (int i = 0; i < 4; i++) {
      board.netNames.put(i, names[i]);
      board.pads.add(Pad.rect(i, 5, 3 + 4 * i, 0.3, 0.3, i, 0.0, "", Set.of(0)));
      board.pads.add(Pad.rect(10 + i, 5 + far[i], 3 + 4 * i, 0.3, 0.3, i, 0.0, "", Set.of(0)));
    }
    board.pairs = new ArrayList<>(Pair.named(board.netNames));
    return board;
  }

  static Pairs.Report laid(Pair pair, double p, double n, boolean whole) {
    return new Pairs.Report(
        pair, new Pairs.Half(pair.p(), true, p, List.of(0), 0), new Pairs.Half(pair.n(), whole, n, List.of(0), 0), 0.0, 0.0);
  }

  @Test
  void aPairSeveralTimesAsLongAsItsPadsAreApartIsWarnedOf() {
    Board board = board();
    Pair a = board.pairs.get(0);
    Pair b = board.pairs.get(1);
    assertEquals(20.0, Cli.apart(board, a.p()), 1e-9);
    // a little longer than the straight line, and twice: nothing is said
    assertEquals("", Cli.pairLong(laid(a, 22.0, 22.0, true), board));
    assertEquals("", Cli.pairLong(laid(a, 40.0, 40.0, true), board));
    // three and a half times: the line says so, by the longer of the two
    assertEquals(
        "; WARNING, a long way round: 70.0 mm between pads 20.0 mm apart, 3.5 times", Cli.pairLong(laid(a, 62.0, 70.0, true), board));
    assertTrue(Cli.pairNote(laid(a, 62.0, 70.0, true), board).endsWith("20.0 mm apart, 3.5 times"));
    // a short pair out of a part is five times its half millimetre and no detour
    assertEquals("", Cli.pairLong(laid(b, 2.5, 2.5, true), board));
    // an open pair's length says nothing
    assertEquals("", Cli.pairLong(laid(a, 70.0, 70.0, false), board));
  }
}
