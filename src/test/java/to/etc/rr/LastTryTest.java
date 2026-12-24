package to.etc.rr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import to.etc.rr.board.Board;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pour;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;
import to.etc.rr.plan.Connection;
import to.etc.rr.plan.Options;
import to.etc.rr.realize.LastCheck;

/** T17: what is open tried once more round the finished copper ({@link LastTry}). */
class LastTryTest {
  private static final int A = 1;
  private static final int B = 2;
  private static final int PLANE = 3;

  /** 30 x 20 mm, two layers, trace and clearance 0.2, vias 0.6: A up and down in the middle, B from left to right. */
  private static Board board() {
    Board b = Board.rectangle(30, 20, new Rules(0.2, 0.2), List.of("F.Cu", "B.Cu"));
    b.rules.margin = 0.0;
    b.netNames = Map.of(A, "A", B, "B", PLANE, "PLANE");
    b.pads.add(Pad.rect(0, 15, 1, 1, 1, A, 0, "A1", Set.of(0)));
    b.pads.add(Pad.rect(1, 15, 19, 1, 1, A, 0, "A2", Set.of(0)));
    b.pads.add(Pad.rect(2, 3, 10, 1, 1, B, 0, "B1", Set.of(0)));
    b.pads.add(Pad.rect(3, 27, 10, 1, 1, B, 0, "B2", Set.of(0)));
    return b;
  }

  /** A laid on F.Cu, B open. */
  private static RoutingResult halfDone(Board b) {
    Map<Integer, Connection> conns = new LinkedHashMap<>();
    Connection a = new Connection(0, A, 0, 1);
    a.layer = 0;
    conns.put(0, a);
    conns.put(1, new Connection(1, B, 2, 3));
    RoutingResult.Stats s = new RoutingResult.Stats();
    s.connections = 2;
    s.routed = 1;
    s.wiresPerLayer.put("F.Cu", 1);
    return new RoutingResult(
        b, new ArrayList<>(), conns, new LinkedHashMap<>(Map.of(0, List.of(new double[] {15, 1}, new double[] {15, 19}))),
        new LinkedHashMap<>(Map.of(0, A)), new LinkedHashMap<>(Map.of(0, 0)), List.of(), new ArrayList<>(List.of(1)), List.of(), Map.of(), s);
  }

  private static RoutingResult tried(Board b, RoutingResult r) {
    return LastTry.apply(b, r, Router.args(), new Options());
  }

  /** B crosses under A by two vias; A stays where it is, and the numbers follow. */
  @Test
  void whatFitsIsLaidAndNothingMoves() {
    Board b = board();
    RoutingResult r = halfDone(b);
    RoutingResult t = tried(b, r);
    assertEquals(List.of(), t.unrouted);
    assertEquals(2, t.stats.routed);
    assertEquals(1.0, t.stats.completion, 1e-9);
    assertEquals(t.vias.size(), t.stats.vias);
    assertTrue(t.vias.size() >= 2, "it crosses A on the other layer");
    assertTrue(t.vias.stream().allMatch(v -> v.netId == B));
    assertTrue(t.connections.get(1).routed());
    List<List<double[]>> a = new ArrayList<>();
    t.polylines.forEach((w, l) -> {
      if (t.wireNet.get(w) == A) {
        a.add(l);
      }
    });
    assertEquals(1, a.size());
    assertSame(r.polylines.get(0), a.get(0));
    assertEquals(List.of(), LastCheck.faults(b, t));
    assertTrue(t.wireNet.containsValue(B));
  }

  /** The same twice: no way depends on the time or on a number of threads. */
  @Test
  void theSameEveryTime() {
    List<String> said = new ArrayList<>();
    for (int workers : new int[] {1, 4}) {
      Board b = board();
      Router.Args a = Router.args();
      a.workers = workers;
      RoutingResult t = LastTry.apply(b, halfDone(b), a, new Options());
      StringBuilder s = new StringBuilder();
      t.polylines.forEach((w, l) -> l.forEach(p -> s.append(w).append(' ').append(p[0]).append(' ').append(p[1]).append('\n')));
      said.add(s.toString());
    }
    assertEquals(said.get(0), said.get(1));
  }

  /** B.Cu shut off by a keepout, A in the way on F.Cu: the result as it was. */
  @Test
  void whatDoesNotFitLeavesTheResultAsItWas() {
    Board b = board();
    b.obstacles.add(new Obstacle(Geo.box(10, 0, 20, 20), -1, Set.of(1)));
    RoutingResult r = halfDone(b);
    assertSame(r, tried(b, r));
    assertEquals(1, r.stats.routed);
  }

  /** The only way for B is across a pour, which it would part: it stays open. Without the pour's second pad there is nothing to part. */
  @Test
  void aPourIsNotParted() {
    for (boolean parts : new boolean[] {true, false}) {
      Board b = Board.rectangle(30, 20, new Rules(0.2, 0.2), List.of("F.Cu"));
      b.rules.margin = 0.0;
      b.netNames = Map.of(A, "A", B, "B", PLANE, "PLANE");
      b.pads.add(Pad.rect(2, 3, 10, 1, 1, B, 0, "B1", Set.of(0)));
      b.pads.add(Pad.rect(3, 27, 10, 1, 1, B, 0, "B2", Set.of(0)));
      b.pads.add(Pad.rect(4, 15, 3, 1, 1, PLANE, 0, "P1", Set.of(0)));
      if (parts) {
        b.pads.add(Pad.rect(5, 15, 17, 1, 1, PLANE, 0, "P2", Set.of(0)));
      }
      b.pours = new ArrayList<>(List.of(new Pour(PLANE, 0, Geo.box(10, 0.5, 20, 19.5))));
      b.planeNets = new LinkedHashSet<>(Set.of(PLANE));
      Map<Integer, Connection> conns = new LinkedHashMap<>(Map.of(1, new Connection(1, B, 2, 3)));
      RoutingResult.Stats s = new RoutingResult.Stats();
      s.connections = 1;
      RoutingResult r =
          new RoutingResult(
              b, new ArrayList<>(), conns, new LinkedHashMap<>(), new LinkedHashMap<>(), new LinkedHashMap<>(), List.of(),
              new ArrayList<>(List.of(1)), List.of(), Map.of(), s);
      RoutingResult t = tried(b, r);
      assertEquals(parts ? List.of(1) : List.of(), t.unrouted);
    }
  }

  /** Two of three pieces joined by the way that is found: one of the two open connections is done, whichever two pads it was between. */
  @Test
  void anOpenConnectionIsDoneWhenItsPadsAreOnOnePiece() {
    Board b = board();
    b.pads.add(Pad.rect(4, 27, 14, 1, 1, B, 0, "B3", Set.of(0)));
    RoutingResult r = halfDone(b);
    LastTry.Added got = LastTry.add(b, r, List.of(new LastTry.Open(B, 2, 4), new LastTry.Open(B, 2, 3)), 5, Router.args());
    assertEquals(Set.of(0, 1), got.closed());
    assertTrue(got.lines().keySet().stream().allMatch(w -> w >= 5));
    assertNull(LastTry.add(b, r, List.of(), 5, Router.args()));
  }
}
