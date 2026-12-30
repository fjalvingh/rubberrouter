package to.etc.rr.realize;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import to.etc.rr.plan.PlanBoards;
import to.etc.rr.topo.PlanarMap;
import to.etc.rr.topo.TopoState;

/** The push from another trace's own line (we.cutLine). */
class CutLineTest {
  /** A trace from one point straight to another, pulled against nothing. */
  private static List<Relax.Touch> straight(double x0, double y0, double x1, double y1) {
    double[] a = {x0, y0};
    double[] b = {x1, y1};
    return List.of(new Relax.Touch(0, x0, y0, 0.0, 0, a, a), new Relax.Touch(1, x1, y1, 0.0, 0, b, b));
  }

  /** The discs given for two level traces of 10 mm, the second lower by {@code apart}, where 0.351 is asked. */
  private static Map<Integer, Map<Relax.CutKey, Relax.Cut>> pushed(double apart) {
    TopoState state = new TopoState(PlanarMap.build(PlanBoards.crossingBoard(2), 0));
    Map<Integer, List<Relax.Touch>> touched = Map.of(1, straight(0, 0, 10, 0), 2, straight(0, -apart, 10, -apart));
    Map<Integer, Map<Relax.CutKey, Relax.Cut>> cuts = new HashMap<>();
    var v = new Drc.Violation("spacing", new int[] {1, 2}, apart, 0.351, new double[] {4.0, -apart / 2}, 0);
    boolean more = Relax.cutLine(state, null, cuts, touched, v);
    assertEquals(more, cuts.values().stream().anyMatch(m -> !m.isEmpty()));
    return cuts;
  }

  /**
   * Two traces 0.34 mm apart where 0.351 is asked, neither pulled against anything (SB14 and SB15 of the
   * mainboard): one of the two, and only one, keeps clear of the nearest point of the other, by all that is asked.
   */
  @Test
  void ofTwoTracesTooNearEachOtherOneIsPushedFromTheOthersLine() {
    var cuts = pushed(0.34);
    assertEquals(1, cuts.size());
    Relax.Cut c = cuts.get(1).values().iterator().next();
    assertEquals(1, cuts.get(1).size());
    assertEquals(4.0, c.x(), 1e-9);
    assertEquals(-0.34, c.y(), 1e-9);
    assertEquals(0.351, c.r(), 1e-9);
    assertFalse(c.left(), "the disc lies on the right of a trace that runs to the right above it");
  }

  /** Traces that lack more than a little are not pushed: such pushes piled up over the rounds (2026-12-30). */
  @Test
  void tracesThatLackMuchAreLeftAlone() {
    assertTrue(pushed(0.25).isEmpty());
  }
}
