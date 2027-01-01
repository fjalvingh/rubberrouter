package to.etc.rr.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import to.etc.rr.io.Design;
import to.etc.rr.io.Dsn;

/** Small traps of the command line (review 3, P10 and F7). */
class CliTrapsTest {
  @Test
  void aDotInADirectorysNameIsNoExtension() {
    assertEquals("../dir/board", Cli.rsplitDot("../dir/board"));
    assertEquals("../dir/board", Cli.rsplitDot("../dir/board.dsn"));
    assertEquals("a.b/board.v2", Cli.rsplitDot("a.b/board.v2.dsn"));
    assertEquals("board", Cli.rsplitDot("board"));
  }

  /** The line of the plane pads left without a via speaks of one pad as of one. */
  @Test
  void onePlanePadLeftIsSaidAsOne() {
    to.etc.rr.board.Board b =
        to.etc.rr.board.Board.rectangle(10, 10, new to.etc.rr.board.Rules(0.2, 0.2), List.of("F.Cu", "B.Cu"));
    b.pads.add(to.etc.rr.board.Pad.rect(0, 3, 5, 1, 1, 0, 0, "D4-2", null));
    b.pads.add(to.etc.rr.board.Pad.rect(1, 7, 5, 1, 1, 0, 0, "C1-1", null));
    assertEquals(
        "1 pad of a plane net is not reached by its plane and has no room beside it for a via: D4-2 (join it in KiCad)",
        Cli.planeLeftNote(List.of(0), b));
    assertEquals(
        "2 pads of a plane net are not reached by its plane and have no room beside them for a via: C1-1, D4-2 (join them in KiCad)",
        Cli.planeLeftNote(List.of(0, 1), b));
  }

  @Test
  void valuesThatCannotBeMeantAreRefused() {
    assertThrows(RuntimeException.class, () -> Cli.parse(List.of("b.dsn", "--margin", "-0.1")));
    assertThrows(RuntimeException.class, () -> Cli.parse(List.of("b.dsn", "--via", "0.3", "0.6")));
    assertThrows(RuntimeException.class, () -> Cli.parse(List.of("b.dsn", "--via", "0.3", "0")));
    assertEquals(0.3, Cli.parse(List.of("b.dsn", "--via", "0.6", "0.3")).via[1]);
    assertEquals(0.0, Cli.parse(List.of("b.dsn", "--margin", "0")).margin);
  }

  /** A DSN at 10 steps a mil rounds by up to 1.27 um, more than the margin of 1 um; KiCad's 0.1 um does not. */
  @Test
  void aGridCoarserThanTheMarginIsWarnedOf() throws Exception {
    Design d = Dsn.readDsn("src/test/resources/kicad/rules.dsn");
    assertNull(d.gridNote(0.001));
    d.unit = "mil";
    d.resolution = 10;
    assertTrue(d.gridNote(0.001).contains("0.00127 mm"), d.gridNote(0.001));
    assertNull(d.gridNote(0.002));
  }
}
