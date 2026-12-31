package to.etc.rr.topo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import to.etc.rr.Router;
import to.etc.rr.RoutingResult;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;

/** T18: n traces through a lane that is exactly their widths and clearances ({@code Rules.gatesAtRule}). */
class GatesAtRuleTest {
  private static final double MARGIN = 0.001;

  /** Traces of the base width and clearance, 0.1 each: n of them need 0.2 n + 0.1. */
  @Test
  void anyNumberOfTracesPassesALaneThatIsExactlyTheRule() {
    for (int n = 1; n <= 5; n++) {
      double lane = 0.2 * n + 0.1;
      assertEquals(n, routed(n, lane, true, Map.of()), n + " traces at the rule");
      assertEquals(n == 1 ? 1 : n - 1, routed(n, lane, false, Map.of()), n + " traces with the margin between them");
      assertEquals(n - 1, routed(n, lane - 0.0005, true, Map.of()), n + " traces, the lane half a micrometre narrower");
    }
  }

  /** The middle one of three is 0.2 wide and keeps 0.15: 0.1 + 0.1 + 0.15 + 0.2 + 0.15 + 0.1 + 0.1. */
  @Test
  void aWiderTraceWithMoreClearanceCountsAsMuchMore() {
    Map<Integer, double[]> wide = Map.of(1, new double[] {0.2, 0.15});
    assertEquals(3, routed(3, 0.9, true, wide));
    assertEquals(2, routed(3, 0.8995, true, wide));
    assertEquals(2, routed(3, 0.9, false, wide));
  }

  /** How many of n nets get out of a room of copper with one lane {@code lane} mm wide; every trace keeps the rule. */
  private static int routed(int n, double lane, boolean gates, Map<Integer, double[]> classes) {
    Rules rules = new Rules(0.1, 0.1 + MARGIN);
    rules.margin = MARGIN;
    rules.gatesAtRule = gates;
    for (var e : new LinkedHashMap<>(classes).entrySet()) {
      rules.netWidth.put(e.getKey(), e.getValue()[0]);
      rules.netClearance.put(e.getKey(), e.getValue()[1] + MARGIN);
    }
    Board b = Board.rectangle(30, 30, rules, List.of("F.Cu"));
    int id = 0;
    for (double y : new double[] {5, 27}) {
      for (int i = 0; i < n; i++) {
        b.pads.add(Pad.rect(id++, 15 + 0.6 * (i - (n - 1) / 2.0), y, 0.25, 0.8, i));
      }
    }
    double wall = 3.05 - lane / 2.0;
    b.pads.add(Pad.rect(id++, 15, 4, 6.1, 0.3, -1));
    b.pads.add(Pad.rect(id++, 12.1, 5.85, 0.3, 3.6, -1));
    b.pads.add(Pad.rect(id++, 17.9, 5.85, 0.3, 3.6, -1));
    b.pads.add(Pad.rect(id++, 15 - lane / 2.0 - wall / 2.0, 7.65, wall, 0.5, -1));
    b.pads.add(Pad.rect(id++, 15 + lane / 2.0 + wall / 2.0, 7.65, wall, 0.5, -1));
    RoutingResult r = Router.routeBoard(b);
    assertTrue(r.violations.isEmpty(), () -> n + " in " + lane + ": " + r.violations);
    return n - r.unrouted.size();
  }
}
