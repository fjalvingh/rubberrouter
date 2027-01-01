package to.etc.rr.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import to.etc.rr.board.Board;
import to.etc.rr.board.Component;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;

/** A via inside a pad that no trace can leave on its layer ({@link InPad}). */
class InPadTest {
  /**
   * A part at (15, 10): a pad of net 0 in its middle, {@code side} mm square, on the front, and {@code n} pins a side
   * round it, 0.3 x 0.8 mm at 0.5 mm pitch, each of a net of its own (a trace of 0.25 mm with 0.2 mm each side does
   * not pass between two of them). Net 0 has one more pad, far off on the back. {@code open}: the pin in the middle
   * of the right side is left out, and a trace passes there.
   */
  static Board part(double side, int n, boolean open) {
    Board board = Board.rectangle(30, 20, new Rules(0.25, 0.2), List.of("F.Cu", "B.Cu"));
    Component u = new Component("U1");
    int id = 0;
    board.pads.add(Pad.rect(id, 15, 10, side, side, 0, 0, "U1-EP", Set.of(0)));
    u.pads.add(id++);
    double row = 0.5 * (n - 1) / 2.0 + 0.9; // (the rows' middle lines from the part's middle)
    int net = 1;
    for (int k = 0; k < n; k++) {
      double t = -0.5 * (n - 1) / 2.0 + 0.5 * k;
      double[][] at = {{15 + t, 10 - row, 0.3, 0.8}, {15 + t, 10 + row, 0.3, 0.8}, {15 - row, 10 + t, 0.8, 0.3}, {15 + row, 10 + t, 0.8, 0.3}};
      for (int s = 0; s < 4; s++) {
        if (open && s == 3 && k >= n / 2 - 1 && k <= n / 2 + 1) {
          continue;
        }
        board.pads.add(Pad.rect(id, at[s][0], at[s][1], at[s][2], at[s][3], net++, 0, "U1-" + id, Set.of(0)));
        u.pads.add(id++);
      }
    }
    board.components.add(u);
    board.pads.add(Pad.rect(id, 5, 5, 1.0, 1.0, 0, 0, "C1-1", Set.of(1)));
    return board;
  }

  /** The pad in the middle of a closed ring of pins gets a via inside itself, which stands for it. */
  @Test
  void aPadClosedInByItsPartsPinsGetsAViaInside() {
    Board board = part(3.0, 9, false);
    Pad pad = board.pads.get(0);
    assertTrue(InPad.pocket(board, pad, 0));
    Dogbone.Result r = InPad.place(board);
    assertEquals(1, r.bones().size());
    Dogbone.Bone b = r.bones().get(0);
    Pad ball = r.board().pad(b.ball());
    Pad via = r.board().pad(b.via());
    assertEquals(via.padId, ball.boned);
    assertFalse(ball.terminal());
    assertTrue(via.terminal() && via.isVia);
    assertTrue(pad.shape.contains(via.shape));
    assertTrue(pad.shape.contains(r.board().pad(b.stub()).shape));
    assertEquals(-1, pad.boned, "the input is not changed");
  }

  /** Where a trace can leave between the pins the pad is as it was. */
  @Test
  void aPadWithAWayOutIsLeftAsItIs() {
    Board board = part(3.0, 9, true);
    assertFalse(InPad.pocket(board, board.pads.get(0), 0));
    Dogbone.Result r = InPad.place(board);
    assertTrue(r.bones().isEmpty());
    assertSame(board, r.board());
  }

  /** A pad the whole via does not fit into gets none inside it, closed in or not: it is listed as one that a via on the pad would join. */
  @Test
  void aPadTooSmallForTheViaGetsNoneInsideAndIsListed() {
    Board board = part(0.6, 5, false);
    InPad.Found f = InPad.scan(board, false);
    assertTrue(f.result().bones().isEmpty());
    assertSame(board, f.result().board());
    assertEquals(1, f.small().size());
    assertEquals("U1-EP", f.small().get(0).name);
  }

  /** Where vias on pads are made, the small pad gets one on its middle, with no stub, and the via stands for it. */
  @Test
  void aSmallPadInAPocketGetsAViaOnItsMiddleWhereSuchAreMade() {
    Board board = part(0.6, 5, false);
    InPad.Found f = InPad.scan(board, true);
    assertTrue(f.small().isEmpty());
    assertEquals(1, f.result().bones().size());
    Dogbone.Bone b = f.result().bones().get(0);
    assertEquals(-1, b.stub());
    assertEquals(1, b.line().size());
    Pad via = f.result().board().pad(b.via());
    assertEquals(15.0, via.centre()[0], 1e-9);
    assertEquals(10.0, via.centre()[1], 1e-9);
    assertEquals(via.padId, f.result().board().pad(b.ball()).boned);
    assertTrue(f.result().said().contains("1 via on a pad"), f.result().said());
  }

  /** A small pad with a way out between the pins is neither given a via nor listed. */
  @Test
  void aSmallPadWithAWayOutIsNotListed() {
    InPad.Found f = InPad.scan(part(0.6, 9, true), true);
    assertTrue(f.result().bones().isEmpty());
    assertTrue(InPad.scan(part(0.6, 9, true), false).small().isEmpty());
  }

  /** With no word on vias on pads, a board that has such a pad is not routed: the run ends and names the pad. */
  @Test
  void aBoardThatNeedsAViaOnAPadIsNotRoutedUntilItIsSaid() {
    to.etc.rr.board.BadInput e =
        org.junit.jupiter.api.Assertions.assertThrows(to.etc.rr.board.BadInput.class, () -> InPad.check(part(0.6, 5, false), new Options()));
    assertTrue(e.getMessage().startsWith("1 pad of this board can be joined only by a via on the pad itself"), e.getMessage());
    assertTrue(e.getMessage().contains("U1: 1 (U1-EP)"), e.getMessage());
    assertTrue(e.getMessage().contains("-Dwe.viaInPad=true") && e.getMessage().contains("-Dwe.viaInPad=false"), e.getMessage());
    InPad.check(part(0.6, 9, true), new Options()); // (a way out: nothing to say)
    InPad.check(part(3.0, 9, false), new Options()); // (a large pad: it gets its via inside, which needs no word)
  }

  /** Another pad of the net in the pocket is reached on the pad's own layer, which a via inside the pad would end: none. */
  @Test
  void aPocketWithAnotherPadOfTheNetGetsNone() {
    Board board = part(3.0, 9, false);
    board.pads.add(Pad.rect(900, 15, 10 + 1.85, 0.3, 0.2, 0, 0, "U1-X", Set.of(0)));
    assertFalse(InPad.pocket(board, board.pads.get(0), 0));
    assertTrue(InPad.place(board).bones().isEmpty());
  }
}
