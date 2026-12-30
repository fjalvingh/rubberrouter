package to.etc.rr.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;
import to.etc.rr.topo.Search.Route;

/**
 * T93 ({@code Search.GATE_ONCE}): a find that keeps to capacity takes no way that crosses a gate twice, so it ends with
 * nothing only when there is no way. The board is one of some thousands of small random ones, on which the finder as it
 * was lost a route: six nets of four pads, the connections laid one after another.
 */
class GateOnceTest {
  /** x, y, net, layer (-1: through all). */
  private static final double[][] PADS = {
    {11, 6.5, 0, 1}, {6.5, 8.5, 1, 1}, {4.5, 4, 2, -1}, {12.5, 11.5, 3, 0}, {13.5, 4.5, 4, -1}, {4, 6.5, 5, -1},
    {6.5, 4.5, 0, -1}, {1.5, 12, 1, -1}, {8, 12, 2, 1}, {11.5, 9, 3, -1}, {12.5, 1.5, 4, 0}, {16, 12, 5, -1},
    {16, 7.5, 0, 1}, {14, 7.5, 1, 0}, {7, 2.5, 2, 0}, {10.5, 2.5, 3, 0}, {5.5, 10.5, 4, 0}, {9, 7, 5, 0},
    {15, 8.5, 0, -1}, {1.5, 3.5, 1, -1}, {15.5, 4, 2, 1}, {14.5, 6, 3, 1}, {5.5, 6.5, 4, 0}, {12.5, 6.5, 5, -1}};

  @Test
  void aFindThatKeepsToCapacityLosesNoRouteToAWayThatCannotBeLaid() {
    Board board = Board.rectangle(17, 14, new Rules(0.2, 0.2), List.of("F.Cu", "B.Cu"));
    for (int i = 0; i < PADS.length; i++) {
      double[] p = PADS[i];
      board.pads.add(
          p[3] < 0
              ? Pad.circle(i, p[0], p[1], 0.8, (int) p[2])
              : Pad.rect(i, p[0], p[1], 0.8, 0.8, (int) p[2], 0, "P" + i, Set.of((int) p[3])));
    }
    Options options = new Options();
    options.portfolio = 1;
    Context ctx = ContextTest.context(board, options);
    int gained = 0;
    int lost = 0;
    int both = 0;
    for (Connection conn : new ArrayList<>(ctx.conns.values())) {
      Paths.How plain = Paths.how().hardCap(true);
      plain.gateOnce = false;
      Paths.How once = Paths.how().hardCap(true);
      once.gateOnce = true;
      Plan was = Paths.find(ctx, conn, plain);
      Plan is = Paths.find(ctx, conn, once);
      if (is != null) {
        for (Route r : is.routes) {
          Set<Integer> gates = new HashSet<>();
          for (int g : r.gates()) {
            assertTrue(gates.add(g), "gate " + g + " crossed twice");
          }
        }
      }
      if (was != null && is != null) {
        both++;
      } else if (is != null) {
        gained++;
      } else if (was != null) {
        lost++;
      }
      Paths.place(ctx, conn, Paths.find(ctx, conn, Paths.how().mode("relaxed")), Paths.how().mode("relaxed"));
    }
    assertEquals(0, lost, "finds that gave a route before and none now");
    assertEquals(1, gained, "finds that gave nothing though a route could be laid");
    assertEquals(17, both, "finds with a route either way");
  }
}
