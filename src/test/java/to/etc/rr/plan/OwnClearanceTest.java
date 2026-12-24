package to.etc.rr.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;

/**
 * Where a via may stand by its own net's clearance ({@link Rules#OWN_CLEARANCE}), on a board with one
 * net that asks 1 mm: a strict net keeps its distance from all, and all from it, the others not from
 * each other. Vias of 0.45 / 0.2, a clearance of 0.125.
 */
class OwnClearanceTest {
  private static final double R = 0.225;

  /** Net 0 plain, net 1 plain with a pad edge at x = 10, net 2 strict with a pad edge at x = 30. */
  private static Context context() {
    Board board = Board.rectangle(40, 20, new Rules(0.13, 0.125), List.of("F.Cu", "B.Cu"));
    board.rules.viaDiameter = 2 * R;
    board.rules.viaDrill = 0.2;
    board.rules.netClearance.put(2, 1.0);
    board.rules.edgeClearance = 0.125;
    for (int n = 0; n < 3; n++) {
      board.netNames.put(n, "N" + n);
    }
    board.pads.add(Pad.rect(0, 9.5, 10, 1.0, 1.0, 0, 0.0, "J1-1", null)); // (net 1's, x to 10)
    board.pads.get(0).netId = 1;
    board.pads.add(Pad.rect(1, 29.5, 10, 1.0, 1.0, 0, 0.0, "J2-1", null)); // (net 2's, x to 30)
    board.pads.get(1).netId = 2;
    board.pads.add(Pad.rect(2, 20, 3, 0.5, 0.5, 0, 0.0, "J3-1", Set.of(0)));
    return ContextTest.context(board, new Options());
  }

  private static Legal legal(Context ctx, double clearance) {
    return new Legal(ctx, 2 * R, 0.0, 0.2, clearance);
  }

  @Test
  void aPlainNetsViaStandsByItsOwnClearance() {
    Context ctx = context();
    Legal own = legal(ctx, 0.125);
    assertTrue(own.exactly(10 + R + 0.125 + 0.03, 10), "0.155 from plain copper");
    assertFalse(own.exactly(10 + R + 0.115, 10), "0.115 from plain copper");
    // (by the strictest class, as without the switch, it keeps 1 mm from it)
    assertFalse(legal(ctx, 1.0).exactly(10 + R + 0.9, 10));
  }

  /** The strict net's copper keeps 1 mm from every via all the same: the map has it that much larger. */
  @Test
  void aPlainNetsViaKeepsWhatStrictCopperAsks() {
    Legal own = legal(context(), 0.125);
    assertFalse(own.exactly(30 + R + 0.98, 10), "0.98 from strict copper");
    assertTrue(own.exactly(30 + R + 1.03, 10), "1.03 from strict copper");
  }

  @Test
  void aStrictNetsViaKeepsItsClearanceFromPlainCopper() {
    Legal strict = legal(context(), 1.0);
    assertFalse(strict.exactly(10 + R + 0.98, 10), "0.98 from plain copper");
    assertTrue(strict.exactly(10 + R + 1.03, 10), "1.03 from plain copper");
  }

  @Test
  void twoViasKeepWhatTheirNetsAsk() {
    Rules rules = context().board.rules;
    assertEquals(0.125, rules.viaPair(0, 1), 1e-12);
    assertEquals(1.0, rules.viaPair(0, 2), 1e-12);
    assertEquals(1.0, rules.viaPair(2, 1), 1e-12);
    rules.viaClearance = 0.19; // (what the hole clearance asks of a narrow ring)
    assertEquals(0.19, rules.viaPair(0, 1), 1e-12);
  }
}
