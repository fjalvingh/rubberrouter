package to.etc.rr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pour;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;
import to.etc.rr.plan.Planes;

/** T38 ({@link SpokeTraces}): a pad short of spokes gets a trace into its fill. */
class SpokeTracesTest {
  static final int PLANE = 5;
  static final int OTHER = 6;

  /**
   * One layer; a pour of PLANE joining its pads by spokes (gap 0.5, spokes 0.5 wide). Pad A, 1 x 1
   * at (5, 10), stands at the pour's lower left corner, so its spokes to the left and down end
   * outside it; a trace of OTHER above it ({@code blocked}) takes the one up. (No other pad of
   * PLANE: a trace to it from A would be a spoke.)
   */
  static Board board() {
    Board b = Board.rectangle(30, 20, new Rules(0.2, 0.2), List.of("F.Cu"));
    b.netNames = Map.of(PLANE, "PLANE", OTHER, "OTHER");
    b.pads.add(Pad.rect(0, 5, 10, 1, 1, PLANE, 0, "A", Set.of(0)));
    b.pads.add(Pad.rect(2, 2, 11.3, 0.6, 0.6, OTHER, 0, "O1", Set.of(0)));
    b.pads.add(Pad.rect(3, 8, 11.3, 0.6, 0.6, OTHER, 0, "O2", Set.of(0)));
    b.pours = new ArrayList<>(List.of(new Pour(PLANE, 0, Geo.box(4.0, 9.0, 29, 19), new Pour.Fill(0.0, 0.2, 0.5, 0.5, Pour.Join.SPOKES))));
    b.planeNets = new LinkedHashSet<>(Set.of(PLANE));
    return b;
  }

  /** OTHER's trace above A, from O1 to O2. */
  static Map<Integer, List<double[]>> blocked() {
    Map<Integer, List<double[]>> lines = new LinkedHashMap<>();
    lines.put(100, List.of(new double[] {2, 11.3}, new double[] {8, 11.3}));
    return lines;
  }

  @Test
  void aPadWithOneSpokeIsFoundAndGivenATrace() {
    Board b = board();
    Map<Integer, List<double[]>> lines = blocked();
    Map<Integer, Integer> net = new LinkedHashMap<>(Map.of(100, OTHER));
    Map<Integer, Integer> layer = new LinkedHashMap<>(Map.of(100, 0));
    List<Planes.Starved> starved = Planes.starved(b, b, lines, net, layer, Map.of());
    assertEquals(1, starved.size(), () -> "starved: " + starved);
    Planes.Starved a = starved.get(0);
    assertEquals("A", a.pad().name);
    assertEquals(1, a.spokes()); // (the one to the right)

    List<SpokeTraces.Laid> laid = SpokeTraces.lay(b, starved, lines, net, layer);
    assertEquals(1, laid.size());
    List<double[]> t = laid.get(0).line();
    assertEquals(5.0, t.get(0)[0], 1e-9); // (from the pad's middle)
    assertEquals(10.0, t.get(0)[1], 1e-9);
    double[] end = t.get(1);
    assertTrue(a.fill().covers(Geo.point(end[0], end[1])), "ends in the fill");
    assertFalse(b.pads.get(0).shape.covers(Geo.point(end[0], end[1])), "ends outside the pad");
    double apart = Geo.line(t).distance(Geo.line(lines.get(100)));
    assertTrue(apart >= 0.4 - 1e-6, "keeps the clearance from the trace above: " + apart); // (two halves of 0.2 and 0.2)
    // not along the spoke it has: it crosses the gap
    assertTrue(Math.abs(end[1] - 10.0) > 0.25, "not along the spoke: " + end[1]);

    // with it, the pad has its two
    lines.put(101, t);
    net.put(101, PLANE);
    layer.put(101, 0);
    assertTrue(Planes.starved(b, b, lines, net, layer, Map.of()).isEmpty());
  }

  /** Where the trace would have to pass another net's copper too closely, none is laid. */
  @Test
  void noTraceWhereThereIsNoRoom() {
    Board b = board();
    // OTHER below and right of A as well, closing every way into the fill but the spoke's
    b.pads.add(Pad.rect(4, 5.5, 9.25, 2.6, 0.3, OTHER, 0, "O3", Set.of(0)));
    b.pads.add(Pad.rect(5, 6.3, 10.75, 0.3, 0.8, OTHER, 0, "O4", Set.of(0)));
    Map<Integer, List<double[]>> lines = blocked();
    Map<Integer, Integer> net = new LinkedHashMap<>(Map.of(100, OTHER));
    Map<Integer, Integer> layer = new LinkedHashMap<>(Map.of(100, 0));
    List<Planes.Starved> starved = Planes.starved(b, b, lines, net, layer, Map.of());
    assertEquals(1, starved.size(), () -> "starved: " + starved);
    assertTrue(SpokeTraces.lay(b, starved, lines, net, layer).isEmpty());
  }

  /**
   * The pass on a routed board adds the trace as a wire of the pad's net, and nothing else changes.
   * (With the switch on, the routing has done it already and a second time adds nothing.)
   */
  @Test
  void thePassAddsTheTraceToTheResult() {
    Board b = board();
    RoutingResult r = Router.routeBoard(b);
    assertTrue(r.unrouted.isEmpty(), () -> "open: " + r.why);
    RoutingResult s = SpokeTraces.apply(b, r);
    RoutingResult before = r;
    if (SpokeTraces.ON) {
      assertEquals(r.polylines, s.polylines); // (nothing left to do)
      before = null;
    }
    int plane = 0;
    for (int w : s.polylines.keySet()) {
      if (s.wireNet.get(w) == PLANE) {
        plane++;
        List<double[]> t = s.polylines.get(w);
        assertEquals(5.0, t.get(0)[0], 1e-9);
        assertEquals(10.0, t.get(0)[1], 1e-9);
        assertEquals(0, (int) s.wireLayer.get(w));
      } else if (before != null) {
        assertEquals(before.polylines.get(w), s.polylines.get(w));
      }
    }
    assertEquals(1, plane);
    assertEquals(r.vias.size(), s.vias.size());
  }
}
