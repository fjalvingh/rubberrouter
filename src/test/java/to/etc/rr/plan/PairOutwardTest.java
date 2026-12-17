package to.etc.rr.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import to.etc.rr.board.Board;
import to.etc.rr.board.Component;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;

/**
 * The pieces of the pair trials of 2026-12-17: a part's two rows ({@link PadRows#rows}), an end facing
 * into its own part ({@link PairNets#intoPart}), and a port's leads ({@link PairNets#leadCost}).
 */
class PairOutwardTest {
  private static final Set<Integer> BACK = Set.of(1);

  /**
   * A part of two rows of five pins at 0.5 mm, 4.3 mm apart (as U58 on Glasgow), pins 1 to 5 along
   * the lower row from right to left and 6 to 10 along the upper from left to right; with {@code
   * mounts}, two mounting pads at its ends. Pin {@code k} is pad {@code k - 1}.
   */
  private static Board part(boolean mounts) {
    Board board = Board.rectangle(30, 20, new Rules(0.2, 0.2), List.of("F.Cu", "B.Cu"));
    Component u = new Component("U1");
    for (int k = 0; k < 10; k++) {
      double x = k < 5 ? 14.0 - 0.5 * k : 12.0 + 0.5 * (k - 5);
      double y = k < 5 ? 7.85 : 12.15;
      board.netNames.put(k, "N" + k);
      board.pads.add(Pad.circle(k, x, y, 0.15, k, "U1-" + (k + 1), BACK, false));
      u.pads.add(k);
    }
    if (mounts) {
      board.pads.add(Pad.circle(10, 10.5, 10, 0.4, -1, "U1-MP", BACK, false));
      board.pads.add(Pad.circle(11, 15.5, 10, 0.4, -1, "U1-MP@1", BACK, false));
      u.pads.add(10);
      u.pads.add(11);
    }
    board.components = new ArrayList<>(List.of(u));
    return board;
  }

  /** Two rows of five on one layer, the mounting pads beside them left out; each row in its order along it. */
  @Test
  void aPartOfTwoRowsHasThem() {
    Board board = part(true);
    List<PadRows.Row> rows = PadRows.rows(board.pads);
    assertNotNull(rows);
    assertEquals(2, rows.size());
    for (PadRows.Row r : rows) {
      assertEquals(5, r.pads().size());
      assertEquals(1, r.layer());
      for (int i = 0; i + 1 < r.pads().size(); i++) {
        double[] a = r.pads().get(i).centre();
        double[] b = r.pads().get(i + 1).centre();
        assertTrue((b[0] - a[0]) * r.u()[0] + (b[1] - a[1]) * r.u()[1] > 0, "in order along the row");
      }
    }
  }

  /** One row of pins is no two rows. */
  @Test
  void oneRowIsNotTwo() {
    List<Pad> row = new ArrayList<>();
    for (int k = 0; k < 8; k++) {
      row.add(Pad.circle(k, 10 + 0.5 * k, 10, 0.15, k, "J1-" + (k + 1), BACK, false));
    }
    assertNull(PadRows.rows(row));
  }

  /** Pins 9 and 10, at the end of the upper row: facing down they face into the part, facing up out of it. */
  @Test
  void anEndFacesIntoItsPartBetweenItsRows() {
    Board board = part(false);
    Pad p = board.pads.get(9);
    Pad n = board.pads.get(8);
    assertTrue(PairNets.intoPart(board, p, n, new double[] {0, -1}));
    assertFalse(PairNets.intoPart(board, p, n, new double[] {0, 1}));
  }

  /**
   * A port's leads to two pads of P and two of N: with P's port on P's side the leads do not cross;
   * the other way round they do, and cost more than their length.
   */
  @Test
  void leadsThatCrossCostMore() {
    Pad p1 = Pad.circle(0, 0, 1, 0.2, 0, "R1-2", BACK, false);
    Pad p2 = Pad.circle(1, 1, 1, 0.2, 0, "C1-1", BACK, false);
    Pad n1 = Pad.circle(2, 0, 0, 0.2, 1, "R2-2", BACK, false);
    Pad n2 = Pad.circle(3, 1, 0, 0.2, 1, "C1-2", BACK, false);
    @SuppressWarnings({"unchecked", "rawtypes"})
    List<Pad>[] leads = new List[] {List.of(p1, p2), List.of(n1, n2)};
    double straight = PairNets.leadCost(new double[] {2, 0.75}, new double[] {2, 0.25}, leads);
    double crossed = PairNets.leadCost(new double[] {2, 0.25}, new double[] {2, 0.75}, leads);
    assertTrue(straight < crossed);
    assertTrue(crossed >= straight + PairNets.LEAD_CROSS - 1e-9);
  }
}
