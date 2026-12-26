package to.etc.rr.plan;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;

/** {@link Paths#viaPads}: the board's vias are kept with their centres, and follow the board's list of pads. */
class ViaPadsTest {
  /** A board of 20 x 10 with a net of two pads on the front and three vias of another net. */
  private static Board board() {
    Board board = Board.rectangle(20, 10, new Rules(0.09, 0.1), List.of("F.Cu", "B.Cu"));
    board.netNames.put(0, "A");
    board.netNames.put(1, "B");
    board.pads.add(Pad.rect(0, 3, 5, 0.4, 0.4, 0, 0.0, "J1-1", Set.of(0)));
    board.pads.add(Pad.circle(2, 14, 7, 0.3, 1, "V2", null, true));
    board.pads.add(Pad.rect(1, 17, 5, 0.4, 0.4, 0, 0.0, "J2-1", Set.of(0)));
    board.pads.add(Pad.circle(3, 6, 2, 0.3, 1, "V1", null, true));
    board.pads.add(Pad.circle(4, 10, 8, 0.3, 1, "V3", null, true));
    return board;
  }

  /** The vias' centres as the pads give them, in order of x: what {@code taken} gives with no via routed. */
  private static double[][] plain(Board board) {
    List<double[]> at = new ArrayList<>();
    for (Pad p : board.pads) {
      if (p.isVia) {
        at.add(p.centre());
      }
    }
    at.sort((a, b) -> Double.compare(a[0], b[0]));
    double[][] out = new double[2][at.size()];
    for (int i = 0; i < at.size(); i++) {
      out[0][i] = at.get(i)[0];
      out[1][i] = at.get(i)[1];
    }
    return out;
  }

  @Test
  void theKeptViasFollowTheBoardsPads() {
    boolean was = Paths.checkViaPads;
    Paths.checkViaPads = true; // every use below compares what is kept with what the pads give
    try {
      Context ctx = ContextTest.context(board(), new Options());
      Board board = ctx.board;
      double[][] taken = Paths.taken(ctx, List.of());
      assertEquals(3, taken[0].length, "the three vias, no pad");
      assertArrayEquals(plain(board)[0], taken[0], 0.0);
      assertArrayEquals(plain(board)[1], taken[1], 0.0);
      Paths.ViaPads first = Paths.viaPads(ctx);
      assertSame(first, Paths.viaPads(ctx), "kept while the board's pads are the same");
      assertSame(first, ctx.copy().viaPads, "a copy of the context has them too");

      // A struck place is among them, in its place by x.
      double[][] struck = Paths.taken(ctx, List.of(new double[] {8, 1}));
      assertArrayEquals(new double[] {6, 8, 10, 14}, struck[0], 1e-9);

      // A via more on the board: the list has grown, so they are worked out anew.
      board.pads.add(Pad.circle(5, 12, 3, 0.3, 1, "V4", null, true));
      taken = Paths.taken(ctx, List.of());
      assertEquals(4, taken[0].length);
      assertArrayEquals(plain(board)[0], taken[0], 0.0);
      assertArrayEquals(plain(board)[1], taken[1], 0.0);
      Paths.ViaPads second = Paths.viaPads(ctx);
      assertNotSame(first, second);

      // Another list of the same length in its place: anew as well.
      List<Pad> other = new ArrayList<>(board.pads);
      other.set(other.size() - 1, Pad.circle(5, 12.5, 3, 0.3, 1, "V4", null, true));
      board.pads = other;
      taken = Paths.taken(ctx, List.of());
      assertArrayEquals(plain(board)[0], taken[0], 0.0);
      assertNotSame(second, Paths.viaPads(ctx));

      // What the keeping cannot see is a via changed in place; the comparison does.
      board.pads.get(board.pads.size() - 1).anchor = new double[] {13, 3};
      assertThrows(IllegalStateException.class, () -> Paths.taken(ctx, List.of()));
    } finally {
      Paths.checkViaPads = was;
    }
  }
}
