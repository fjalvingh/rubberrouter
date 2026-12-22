package to.etc.rr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static to.etc.rr.RouterTest.assertClean;
import static to.etc.rr.RouterTest.dist;
import static to.etc.rr.RouterTest.route;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.geom.Geo;
import to.etc.rr.plan.Options;
import to.etc.rr.realize.Relax;

/**
 * An 8 x 8 ball-grid array routed whole, tidied and not.
 * A class of its own, as each class is run by one JVM: the slow ones so run side by side.
 */
class RouterBgaTidyTest {
  /**
   * The leftovers round a ball array tidied ({@code Options.tidy}): an 8 x 8 BGA whose nets go to the
   * far side, so that traces turn back at the ends of their ways out. Everything stays routed and
   * clean; no way out leads nowhere, every via joins traces on two layers, and no more copper is drawn.
   */
  @Test
  void theLeftoversRoundABallArrayAreTidied() {
    double[] length = new double[2];
    int[] idle = new int[2];
    int[] loose = new int[2];
    for (int k = 0; k < 2; k++) {
      Board board = to.etc.rr.plan.DogboneTest.bga(8, Set.of());
      for (Pad p : board.pads) { // (each net's other pad to the opposite side of the ring)
        if (p.padId >= 64) {
          p.netId = (p.netId + 32) % 64;
        }
      }
      Options options = new Options();
      options.dogboneDepth = 3;
      options.teardrops = false;
      options.tidy = k == 1;
      RoutingResult result = route(board, options);
      assertTrue(result.unrouted.isEmpty(), () -> "open: " + result.unrouted);
      assertClean(board, result);
      for (Pad v : result.vias) {
        Set<Integer> on = new HashSet<>();
        for (var e : result.polylines.entrySet()) {
          List<double[]> line = e.getValue();
          if (result.wireNet.get(e.getKey()) == v.netId
              && Math.min(dist(line.get(0), v.centre()), dist(line.get(line.size() - 1), v.centre())) < 1e-6) {
            on.add(result.wireLayer.get(e.getKey()));
          }
        }
        idle[k] += on.size() < 2 ? 1 : 0;
      }
      for (var e : result.polylines.entrySet()) {
        List<double[]> line = e.getValue();
        length[k] += Relax.polylineLength(line);
        for (double[] end : List.of(line.get(0), line.get(line.size() - 1))) {
          boolean joined = result.vias.stream().anyMatch(v -> dist(v.centre(), end) < 1e-6)
              || board.pads.stream().anyMatch(p -> dist(p.centre(), end) < 1e-6);
          for (var o : result.polylines.entrySet()) {
            joined |= !o.getKey().equals(e.getKey()) && result.wireNet.get(o.getKey()).equals(result.wireNet.get(e.getKey()))
                && Geo.line(o.getValue()).distance(Geo.point(end[0], end[1])) < 1e-6;
          }
          loose[k] += joined ? 0 : 1;
        }
      }
    }
    System.out.printf("tidy: idle vias %s, loose ends %s, length %s%n", java.util.Arrays.toString(idle), java.util.Arrays.toString(loose), java.util.Arrays.toString(length));
    assertEquals(0, idle[1]);
    assertEquals(0, loose[1]);
    assertTrue(length[1] <= length[0] + 1e-6);
  }
}
