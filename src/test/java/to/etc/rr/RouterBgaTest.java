package to.etc.rr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static to.etc.rr.RouterTest.asRouted;
import static to.etc.rr.RouterTest.assertClean;
import static to.etc.rr.RouterTest.dist;
import static to.etc.rr.RouterTest.pads;
import static to.etc.rr.RouterTest.route;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.plan.Connection;
import to.etc.rr.plan.Options;
import to.etc.rr.realize.Relax;

/**
 * Boards with a ball-grid array, whole: dog-bones, ways out and escapes.
 * A class of its own, as each class is run by one JVM: the slow ones so run side by side.
 */
class RouterBgaTest {
  /**
   * T117 ({@code we.openAgain}): a drawing that breaks no rule and has a connection open gets the rounds of negotiation
   * a repair would have given it. The repair's rounds take up what is open as well as what broke a rule; a drawing
   * without a fault never came to them, so the connection stayed open in that pass. Here one pass over the 6 x 6 array,
   * routed without dog-bone vias, draws cleanly with one connection open, and the rounds lay it.
   */
  @Test
  void aCleanDrawingWithAConnectionOpenGetsTheRepairsRounds() {
    Board board = to.etc.rr.plan.DogboneTest.bga(6, Set.of());
    Options plain = new Options();
    plain.dogbone = false;
    int before = Router.AGAIN_KEPT.get();
    RoutingResult result = route(board, plain);
    assertTrue(Router.AGAIN_KEPT.get() > before, "no pass whose clean drawing had a connection open was given the rounds that lay it");
  }

  /**
   * A 6 x 6 BGA at depth 3: the four balls of its third ring get dog-bone vias before routing, and
   * their connections are routed from those; the stubs and vias are in the result, and everything
   * keeps its clearances.
   */
  @Test
  void theDeepBallsOfABgaAreRoutedFromTheirDogbones() {
    Board board = to.etc.rr.plan.DogboneTest.bga(6, Set.of());
    Options depth3 = new Options();
    depth3.dogboneDepth = 3;
    depth3.breakoutBack = false; // (the vias themselves are the ends here)
    RoutingResult result = route(board, depth3);
    assertTrue(result.unrouted.isEmpty(), () -> "open: " + result.unrouted);
    assertEquals(4, result.stats.dogbones);
    assertEquals("dog-bone vias under U1 4 of 4", result.stats.dogboned);
    assertTrue(
        result.stats.remarks.stream().anyMatch(r -> r.topic().equals("dogboned") && r.parts().equals(List.of("U1"))),
        result.stats.remarks::toString);
    Map<Integer, Pad> pads = pads(result.board);
    Set<Integer> deep = Set.of(14, 15, 20, 21);
    int stubs = 0;
    for (Pad p : result.board.pads) {
      // (no pad of the result names one that is not on it: a way out that no trace uses is left
      // off, and its ball then has none)
      assertTrue(p.boned < 0 || pads.containsKey(p.boned), () -> p.name + " names pad " + p.boned + ", which is not on the result");
      if (deep.contains(p.padId)) {
        Pad via = pads.get(p.boned);
        assertTrue(result.vias.contains(via));
        boolean ends = false;
        for (Connection c : result.connections.values()) {
          if (c.layer != null && (c.src == via.padId || c.dst == via.padId)) {
            ends = true;
          }
        }
        assertTrue(ends, "a trace ends at the via of " + p.name);
        for (var e : result.polylines.entrySet()) {
          List<double[]> line = e.getValue();
          if (!result.connections.containsKey(e.getKey())
              && dist(line.get(0), p.centre()) < 1e-9
              && dist(line.get(line.size() - 1), via.centre()) < 1e-9) {
            assertEquals(0, result.wireLayer.get(e.getKey()));
            stubs++;
          }
        }
      } else if (p.padId < 36) {
        // (the outer row has nothing; the second ring its way out, which is no via; a ball whose
        // way out no trace uses has none on the result)
        assertTrue(p.boned < 0 || pads.get(p.boned).stubEnd);
      }
    }
    assertEquals(4, stubs);
    assertClean(board, result);
    // without them the board routes as it did
    Options plain = new Options();
    plain.dogbone = false;
    RoutingResult without = route(board, plain);
    assertEquals(0, without.stats.dogbones);
    assertEquals("", without.stats.dogboned);
  }

  /**
   * A deep ball (depth 3) whose other end is fenced in on every layer: its connection stays open,
   * and its dog-bone stays on the board for routing by hand, the open connection ending at the via.
   */
  @Test
  void theDogboneOfAnOpenConnectionIsKept() {
    Board board = to.etc.rr.plan.DogboneTest.bga(6, Set.of());
    double[] o = pads(board).get(36 + 14).centre(); // ball 14's other end
    double x = o[0];
    double y = o[1];
    double[][][] boxes = {
      {{x - 2, y - 2}, {x + 2, y - 2}, {x + 2, y - 1.5}, {x - 2, y - 1.5}},
      {{x - 2, y + 1.5}, {x + 2, y + 1.5}, {x + 2, y + 2}, {x - 2, y + 2}},
      {{x - 2, y - 2}, {x - 1.5, y - 2}, {x - 1.5, y + 2}, {x - 2, y + 2}},
      {{x + 1.5, y - 2}, {x + 2, y - 2}, {x + 2, y + 2}, {x + 1.5, y + 2}}
    };
    for (double[][] box : boxes) {
      board.addKeepout(List.of(box), null);
    }
    Options depth3 = new Options();
    depth3.dogboneDepth = 3;
    depth3.breakoutBack = false; // (the vias themselves are the ends here)
    RoutingResult result = route(board, depth3);
    assertEquals(1, result.unrouted.size(), () -> "open: " + result.unrouted);
    assertEquals(4, result.stats.dogbones);
    Map<Integer, Pad> pads = pads(result.board);
    Connection open = result.connections.get(result.unrouted.get(0));
    Pad via = pads.get(pads.get(14).boned);
    assertTrue(open.src == via.padId || open.dst == via.padId);
    assertTrue(pads.containsKey(open.src) && pads.containsKey(open.dst));
    assertTrue(result.vias.contains(via));
  }

  /**
   * The same board: the ball whose connection stays open gets a trace from its dog-bone's via to a
   * via outside the array, where routing by hand starts. The connection is still counted as open,
   * the drawing is clean, and with the escape off there is no such trace.
   */
  @Test
  void theBallOfAnOpenConnectionGetsATraceOutOfTheArray() {
    Board board = to.etc.rr.plan.DogboneTest.bga(6, Set.of());
    double[] o = pads(board).get(36 + 14).centre(); // ball 14's other end
    double x = o[0];
    double y = o[1];
    double[][][] boxes = {
      {{x - 2, y - 2}, {x + 2, y - 2}, {x + 2, y - 1.5}, {x - 2, y - 1.5}},
      {{x - 2, y + 1.5}, {x + 2, y + 1.5}, {x + 2, y + 2}, {x - 2, y + 2}},
      {{x - 2, y - 2}, {x - 1.5, y - 2}, {x - 1.5, y + 2}, {x - 2, y + 2}},
      {{x + 1.5, y - 2}, {x + 2, y - 2}, {x + 2, y + 2}, {x + 1.5, y + 2}}
    };
    for (double[][] box : boxes) {
      board.addKeepout(List.of(box), null);
    }
    Options depth3 = asRouted(new Options());
    depth3.dogboneDepth = 3;
    depth3.breakoutBack = false; // (the vias themselves are the ends here)
    RoutingResult result = route(board, depth3);
    assertEquals(1, result.unrouted.size(), () -> "open: " + result.unrouted);
    assertEquals(result.stats.connections - result.stats.unreachable - 1, result.stats.routed);
    assertEquals(1, result.escapes.size());
    assertEquals(List.of(), result.stuck);
    to.etc.rr.plan.Escape.Made made = result.escapes.get(0);
    assertEquals(14, made.ball());
    assertEquals(result.unrouted.get(0), made.conn());
    Map<Integer, Pad> pads = pads(result.board);
    Pad bone = pads.get(pads.get(14).boned);
    assertEquals(bone.padId, made.pad());
    // outside the array: a pitch at least beyond its outer row (the balls span 17.5 to 22.5)
    double dx = Math.max(Math.abs(made.at()[0] - 20.0) - 2.5, 0.0);
    double dy = Math.max(Math.abs(made.at()[1] - 20.0) - 2.5, 0.0);
    assertTrue(Math.hypot(dx, dy) >= 1.0 - 1e-6, "the via stands " + Math.hypot(dx, dy) + " outside");
    Pad via = pads.get(made.via());
    assertTrue(via != null && via.isVia && result.vias.contains(via));
    assertTrue(dist(via.centre(), made.at()) < 1e-9);
    // one trace of the connection's net, from the dog-bone's via to the new one
    Connection piece = null;
    for (Connection c : result.connections.values()) {
      if (c.layer != null && c.dst == via.padId) {
        assertTrue(piece == null);
        piece = c;
      }
    }
    assertTrue(piece != null && piece.src == bone.padId);
    assertEquals(result.connections.get(made.conn()).netId, piece.netId);
    List<double[]> line = result.polylines.get(piece.wireId);
    assertTrue(line != null && Relax.polylineLength(line) > 1.0);
    assertClean(board, result);
    Options off = new Options();
    off.dogboneDepth = 3;
    off.breakoutBack = false;
    off.escape = false;
    RoutingResult without = route(board, off);
    assertEquals(List.of(), without.escapes);
    assertEquals(1, without.unrouted.size());
    assertEquals(result.vias.size() - 1, without.vias.size());
  }

  /**
   * The balls of the outer two rings of an array are routed from the end of the way out laid for
   * them before routing: the stub is drawn as a trace of the ball's net from the ball to past the
   * outer row, the connection's trace starts where it ends (or, for a ball of the outer row, on
   * the ball itself), and the board is routed in full and clean. Switched off, nothing of it is
   * there.
   */
  @Test
  void aBallOfTheSecondRingIsRoutedFromItsWayOut() {
    Board board = to.etc.rr.plan.DogboneTest.bga(6, Set.of());
    Options both = new Options();
    both.breakoutBack = true; // (off by default)
    both.tidy = false; // (the ways out as laid: tidied, one nothing uses is left out and a hook at its end pulled straight)
    RoutingResult result = route(board, both);
    assertEquals(
        "ways out laid before routing at U1 32 of 32; ways out from the dog-bone vias laid before routing at U1 4 of 4",
        result.stats.brokenOut);
    assertEquals(List.of(), result.unrouted);
    assertClean(board, result);
    Map<Integer, Pad> pads = pads(result.board);
    Set<Integer> outer = new HashSet<>(); // the balls of the outer row (ball i * 6 + j)
    for (int k = 0; k < 36; k++) {
      if (k / 6 == 0 || k / 6 == 5 || k % 6 == 0 || k % 6 == 5) {
        outer.add(k);
      }
    }
    int ends = 0;
    for (Pad end : pads.values()) {
      if (!end.stubEnd) {
        continue;
      }
      ends++;
      Pad ball = pads.get(end.boneOf);
      assertEquals(end.padId, ball.boned);
      // a trace of the net ends on the stub's end, and none on the ball
      boolean from = false;
      for (Connection c : result.connections.values()) {
        if (c.layer != null) {
          from |= c.src == end.padId || c.dst == end.padId;
          // (a trace may end on a ball of the outer row itself: it is joined to its way out)
          from |= outer.contains(ball.padId) && (c.src == ball.padId || c.dst == ball.padId);
          // (nor is a dog-bone's via with a way out on the far layer barred: a route of its net
          // may run through it to change layer)
          assertTrue(ball.isVia || outer.contains(ball.padId) || (c.src != ball.padId && c.dst != ball.padId));
        }
      }
      assertTrue(from, () -> "no trace from the way out of " + ball.name);
      // the stub is drawn: a line of the ball's net from the ball's centre to the end's, or as
      // far as where a trace of the net joins it on its way (what is left past that is not drawn)
      boolean drawn = false;
      for (var e : result.polylines.entrySet()) {
        List<double[]> line = e.getValue();
        if (result.wireNet.get(e.getKey()) != ball.netId || dist(line.get(0), ball.centre()) > 1e-9) {
          continue;
        }
        double[] last = line.get(line.size() - 1);
        boolean joined = false;
        for (var o : result.polylines.entrySet()) {
          List<double[]> other = o.getValue();
          joined |=
              o.getKey() != e.getKey()
                  && result.wireNet.get(o.getKey()) == ball.netId
                  && result.wireLayer.get(o.getKey()).equals(result.wireLayer.get(e.getKey()))
                  && Math.min(dist(other.get(0), last), dist(other.get(other.size() - 1), last)) < 0.1;
        }
        drawn |=
            dist(last, end.centre()) < 1e-9
                || (joined && dist(last, end.centre()) < dist(ball.centre(), end.centre()));
      }
      assertTrue(drawn, () -> "the way out of " + ball.name + " is not drawn");
      assertFalse(result.vias.contains(end));
    }
    assertEquals(36, ends);
    // the four balls in the middle leave through their dog-bone's via, and from it on the back:
    // a stub there to a pitch past the outer row (the balls span 17.5 to 22.5)
    int back = 0;
    for (Pad end : pads.values()) {
      if (end.stubEnd && end.layers.equals(Set.of(1))) {
        back++;
        Pad via = pads.get(end.boneOf);
        assertTrue(via.isVia && via.boneOf >= 0 && via.boned == end.padId);
        double[] c = end.centre();
        assertTrue(
            Math.abs(c[0] - 16.5) < 1e-9 || Math.abs(c[0] - 23.5) < 1e-9 || Math.abs(c[1] - 16.5) < 1e-9 || Math.abs(c[1] - 23.5) < 1e-9,
            "ends at " + c[0] + ", " + c[1]);
        assertTrue(result.vias.contains(via));
      }
    }
    assertEquals(4, back);
    Options off = new Options();
    off.breakout = false;
    off.tidy = false; // (tidied, a dog-bone's via used on one layer is left out, and what is left of it is the end of a stub)
    RoutingResult without = route(board, off);
    assertEquals("", without.stats.brokenOut);
    assertEquals(List.of(), without.unrouted);
    assertEquals(0, pads(without.board).values().stream().filter(q -> q.stubEnd).count());
  }
}
