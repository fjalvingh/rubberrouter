package to.etc.rr.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;

/**
 * The search's via points only where a via may stand ({@link Legal#EXACT_POINTS}): the grid's cells
 * that no outline passes through are legal or not as a whole, and a point of any other cell is
 * asked exactly.
 */
class ViaPointsExactTest {
  /** A board of 12 x 12 with an array of 8 x 8 round pads of 0.4 mm at 0.8 mm, a clearance of 0.1 and a via of 0.45 / 0.2. */
  private static Context array() {
    Board board = Board.rectangle(12, 12, new Rules(0.09, 0.1), List.of("F.Cu", "B.Cu"));
    board.rules.viaDiameter = 0.45;
    board.rules.viaDrill = 0.2;
    for (int i = 0; i < 8; i++) {
      for (int j = 0; j < 8; j++) {
        int n = i * 8 + j;
        board.netNames.put(n, "N" + n);
        board.pads.add(Pad.circle(n, 3.13 + 0.8 * i, 3.07 + 0.8 * j, 0.2, n, "U1-" + n, Set.of(0), false));
      }
    }
    return ContextTest.context(board, new Options());
  }

  private static Legal legal(Context ctx, boolean exact) {
    Rules rules = ctx.board.rules;
    return new Legal(ctx, rules.viaDiameter, rules.viaClearance, rules.viaDrill, rules.widestClearance(), -1, exact);
  }

  /** The fault the switch is for: in a cell whose middle is legal there are points where no via may stand, and the other way round. */
  @Test
  void aCellsMiddleDoesNotSpeakForTheCellInAnArray() {
    Legal legal = legal(array(), false);
    assertEquals(null, legal.cut);
    Random r = new Random(7);
    int wrongIn = 0;
    int wrongOut = 0;
    for (int n = 0; n < 200_000; n++) {
      double x = 2.5 + 7.0 * r.nextDouble();
      double y = 2.5 + 7.0 * r.nextDouble();
      boolean cell = legal.grid[(int) ((x - legal.x0) / Legal.GRID) * legal.ny + (int) ((y - legal.y0) / Legal.GRID)];
      if (cell && !legal.exactly(x, y)) {
        wrongIn++;
      }
      if (!cell && legal.exactly(x, y)) {
        wrongOut++;
      }
    }
    assertTrue(wrongIn > 1000, "points of a legal cell where no via may stand: " + wrongIn);
    assertTrue(wrongOut > 1000, "places for a via in a cell that is not legal: " + wrongOut);
  }

  /** With the switch every point is judged as placing judges it: by its cell where no outline passes through it, else exactly. */
  @Test
  void everyPointIsJudgedAsPlacingJudgesIt() {
    Legal legal = legal(array(), true);
    Random r = new Random(7);
    int cut = 0;
    int stands = 0;
    for (int n = 0; n < 200_000; n++) {
      double x = 0.01 + 11.98 * r.nextDouble();
      double y = 0.01 + 11.98 * r.nextDouble();
      int k = (int) ((x - legal.x0) / Legal.GRID) * legal.ny + (int) ((y - legal.y0) / Legal.GRID);
      boolean exactly = legal.exactly(x, y);
      if (!legal.cut[k]) {
        assertEquals(legal.grid[k], exactly, "a cell no outline passes through, at (" + x + ", " + y + ")");
      } else {
        cut++;
      }
      if (legal.offered[k]) {
        assertEquals(exactly, legal.stands(x, y), "at (" + x + ", " + y + ")");
      } else {
        assertFalse(exactly, "a place for a via that is not offered, at (" + x + ", " + y + ")");
      }
      if (exactly) {
        stands++;
      }
    }
    assertTrue(cut > 10_000, "points in cells an outline passes through: " + cut);
    assertTrue(stands > 10_000, "places for a via: " + stands);
  }

  /**
   * A real board, with arcs, slanting pads and four layers: a point of a cut cell is told from the pieces of outline in
   * its cell with the answer the region itself gives, and the region is hardly ever asked.
   */
  @Test
  void aCutCellIsToldFromItsOwnPiecesOnABoard() throws java.io.IOException {
    Board board = to.etc.rr.io.Dsn.readDsn("boards/rp2350-pico2-bb48.dsn").board;
    Context ctx = ContextTest.context(board, new Options());
    Legal legal = legal(ctx, true);
    double w = legal.nx * Legal.GRID;
    double h = legal.ny * Legal.GRID;
    Random r = new Random(11);
    int cut = 0;
    for (int n = 0; n < 400_000; n++) {
      double x = legal.x0 + 0.001 + (w - 0.002) * r.nextDouble();
      double y = legal.y0 + 0.001 + (h - 0.002) * r.nextDouble();
      int k = (int) ((x - legal.x0) / Legal.GRID) * legal.ny + (int) ((y - legal.y0) / Legal.GRID);
      if (!legal.offered[k]) {
        continue;
      }
      cut += legal.cut[k] ? 1 : 0;
      assertEquals(legal.exactly(x, y), legal.stands(x, y), "at (" + x + ", " + y + ")");
    }
    // (and points the grid's coordinates would give: on the cells' own lines and in their middles)
    for (int i = 1; i < legal.nx; i++) {
      for (int j = 1; j < legal.ny; j++) {
        for (double[] at : new double[][] {{i, j}, {i + 0.5, j}, {i, j + 0.5}, {i + 0.5, j + 0.5}}) {
          double x = legal.x0 + at[0] * Legal.GRID;
          double y = legal.y0 + at[1] * Legal.GRID;
          int k = Math.min((int) ((x - legal.x0) / Legal.GRID), legal.nx - 1) * legal.ny + Math.min((int) ((y - legal.y0) / Legal.GRID), legal.ny - 1);
          if (legal.offered[k]) {
            assertEquals(legal.exactly(x, y), legal.stands(x, y), "at the grid's (" + x + ", " + y + ")");
          }
        }
      }
    }
    assertTrue(cut > 20_000, "points in cells an outline passes through: " + cut);
    assertTrue(legal.asked.sum() < cut / 50, "the region itself asked " + legal.asked.sum() + " times for " + cut + " points of cut cells");
  }

  /** The corners of every cell that is not cut are as its middle: a cell is cut wherever an outline so much as touches it. */
  @Test
  void aCellThatIsNotCutIsOneThingToItsCorners() {
    Legal legal = legal(array(), true);
    double in = 1e-7;
    for (int i = 0; i < legal.nx; i++) {
      for (int j = 0; j < legal.ny; j++) {
        if (legal.cut[i * legal.ny + j]) {
          continue;
        }
        boolean middle = legal.grid[i * legal.ny + j];
        for (int c = 0; c < 4; c++) {
          double x = legal.x0 + (i + (c % 2 == 0 ? in : 1 - in)) * Legal.GRID;
          double y = legal.y0 + (j + (c / 2 == 0 ? in : 1 - in)) * Legal.GRID;
          assertEquals(middle, legal.exactly(x, y), "cell (" + i + ", " + j + "), corner " + c);
        }
      }
    }
  }
}
