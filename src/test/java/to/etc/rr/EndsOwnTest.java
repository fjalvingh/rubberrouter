package to.etc.rr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import to.etc.rr.board.Board;
import to.etc.rr.board.Locals;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;
import to.etc.rr.plan.Diagnosis;
import to.etc.rr.topo.PlanarMap;

/** T66, {@code we.ends.own}: a pad narrows the wide trace that ends on it, and no other pad of its net does. */
class EndsOwnTest {
  /** Net 0 of 2 mm on one layer: a fuse's pad 1.25 mm wide, a resistor's of 0.8 mm 4 mm beside it, and a wide one far off. */
  private static Board board() {
    Rules rules = new Rules(0.2, 0.2);
    rules.netWidth.put(0, 2.0);
    rules.minWidth = 0.15;
    Board board = Board.rectangle(40, 20, rules, null);
    board.netNames.put(0, "BUS");
    board.pads.add(Pad.rect(0, 10, 10, 1.25, 1.75, 0, 0.0, "F1-2", null));
    board.pads.add(Pad.rect(1, 15, 10, 0.8, 0.95, 0, 0.0, "R27-1", null));
    board.pads.add(Pad.rect(2, 32, 10, 3, 3, 0, 0.0, "J1-1", null));
    return board;
  }

  private static Map<String, Double> widths(Board board, Router.Necked n) {
    Map<String, Double> out = new TreeMap<>();
    for (Router.EndNarrowed e : n.ends()) {
      for (int p : e.pads()) {
        out.put(board.pad(p).name, e.to());
      }
    }
    return out;
  }

  @Test
  void eachPadHasItsOwnWidth() {
    Board board = board();
    assertEquals(Map.of("F1-2", 0.8, "R27-1", 0.8), widths(board, Router.ends(board)), "as it was: the narrower one's");
    assertEquals(Map.of("F1-2", 1.25, "R27-1", 0.8), widths(board, Router.endsOwn(board, 1, PlanarMap::build)));
  }

  /** The routed trace is as wide as the fuse's pad where it leaves it. */
  @Test
  void theRoutedTraceIs() {
    Board board = board();
    Board narrowed = Router.endsOwn(board, 1, PlanarMap::build).board();
    assertEquals(1.25, narrowed.rules.widthAt(0, 0, 10, 10), 1e-9);
    assertEquals(0.8, narrowed.rules.widthAt(0, 0, 15, 10), 1e-9);
    assertEquals(2.0, narrowed.rules.widthAt(0, 0, 25, 10), 1e-9);
  }

  /** Between two walls 1.4 mm apart beside the fuse only the narrower width goes through: the net keeps that. */
  @Test
  void aNetThatNeedsTheNarrowWidthKeepsIt() {
    Board board = board();
    for (double y : new double[] {5.05, 14.95}) {
      board.obstacles.add(new to.etc.rr.board.Obstacle(to.etc.rr.geom.Geo.box(11.2, y - 4.25, 11.7, y + 4.25), -1, null));
    }
    assertEquals(Map.of("F1-2", 1.25, "R27-1", 0.8), widths(board, Router.ends(board, n -> true)));
    assertEquals(Map.of("F1-2", 0.8, "R27-1", 0.8), widths(board, Router.endsOwn(board, 1, PlanarMap::build)));
  }

  /** The joins of a plane net: each pad's own width, and the via's size only beside the via. */
  @Test
  void thePlaneJoinsHaveTheirOwnToo() {
    Board board = board();
    board.rules.locals = new Locals();
    board.planeNets = new java.util.LinkedHashSet<>(Set.of(0));
    Pad via = Pad.circle(3, 25, 10, 0.4, 0, "via", null, true);
    via.fanout = true;
    board.pads.add(via);
    List<Diagnosis.Open> left = new ArrayList<>();
    for (int p : new int[] {0, 1}) {
      left.add(new Diagnosis.Open(-1, 0, p, -1, Diagnosis.Cause.NO_PLANE, List.of(), List.of(), 0.0, 0, ""));
    }
    Board as = Router.branches(board, left, Set.of(0, 1), false).board();
    Board own = Router.branches(board, left, Set.of(), true).board();
    assertTrue(own.branchNets.contains(0));
    assertEquals(0.6, as.rules.widthAt(0, 0, 10, 10), 1e-9, "as it was: the class's via");
    assertEquals(1.25, own.rules.widthAt(0, 0, 10, 10), 1e-9);
    assertEquals(0.8, own.rules.widthAt(0, 0, 25.5, 10), 1e-9);
    assertEquals(2.0, own.rules.widthAt(0, 0, 23.0, 10), 1e-9);
    assertFalse(own == board);
  }
}
