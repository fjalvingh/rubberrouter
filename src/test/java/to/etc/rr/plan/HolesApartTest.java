package to.etc.rr.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import to.etc.rr.board.Board;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;
import to.etc.rr.topo.Site;

/** A via's hole keeps the hole-to-hole distance from the holes of other nets' vias ({@link Legal#holesApart}). */
class HolesApartTest {
  /** A board of 20 x 10 with a clearance of 0.1, a net of two pads on the front and a via of another net at (10, 5). */
  private static Board board(double diameter, double drill) {
    Board board = Board.rectangle(20, 10, new Rules(0.09, 0.1), List.of("F.Cu", "B.Cu"));
    board.rules.viaDiameter = diameter;
    board.rules.viaDrill = drill;
    board.rules.holeToHole = 0.25;
    board.netNames.put(0, "A");
    board.netNames.put(1, "B");
    board.pads.add(Pad.rect(0, 3, 5, 0.4, 0.4, 0, 0.0, "J1-1", Set.of(0)));
    board.pads.add(Pad.rect(1, 17, 5, 0.4, 0.4, 0, 0.0, "J2-1", Set.of(0)));
    board.pads.add(Pad.circle(2, 10, 5, diameter / 2.0, 1, "V1", null, true));
    return board;
  }

  /** Rings of 0.05 and a clearance of 0.1 leave two holes 0.2 apart: the holes ask the centres 0.45 apart. Wider rings: the copper keeps them. */
  @Test
  void theHolesAskMoreOnlyWhereTheRingsAreNarrow() {
    Rules rules = new Rules(0.09, 0.1);
    rules.holeToHole = 0.25;
    assertEquals(0.45, Legal.holesApart(rules, 0.3, 0.2, 0.3, 0.2), 1e-12);
    assertEquals(0.0, Legal.holesApart(rules, 0.45, 0.3, 0.45, 0.3), 0.0); // (0.55 by the holes, 0.55 by the copper)
    assertEquals(0.0, Legal.holesApart(rules, 0.6, 0.3, 0.6, 0.3), 0.0);
  }

  /**
   * A via of 0.3 / 0.2 beside one of another net: at 0.43 mm between the centres the copper is 0.13
   * apart, which the clearance allows, and the holes 0.23, which the hole-to-hole rule does not.
   */
  @Test
  void aViaWithANarrowRingMayNotStandWhereItsHoleIsTooNearAnothers() {
    Context ctx = ContextTest.context(board(0.3, 0.2), new Options());
    Legal legal = ctx.legal(0);
    assertFalse(legal.exactly(10.43, 5), "0.43 mm from the via");
    assertFalse(legal.exactly(10, 5.44), "0.44 mm from the via");
    assertTrue(legal.exactly(10.47, 5), "0.47 mm from the via");
    assertTrue(legal.exactly(10, 5.47), "0.47 mm from the via");
  }

  /**
   * A routed via moved keeps its hole from another routed via's as a new one does ({@link
   * Context#HOLES_MOVED}): two nets, each from a pad on the front to one on the back at the same
   * place, so each takes a via of 0.3 / 0.2 beside its pads. One via moved towards the other a step
   * of 0.01 mm at a time stops where the holes would come nearer than 0.25 (the centres 0.45 apart),
   * not where only the copper would (0.42 with the widest clearance and the move's margin).
   */
  @Test
  void aViaMovedKeepsItsHoleFromAnothersHole() {
    Board board = Board.rectangle(12, 8, new Rules(0.09, 0.1), List.of("F.Cu", "B.Cu"));
    board.rules.viaDiameter = 0.3;
    board.rules.viaDrill = 0.2;
    board.rules.holeToHole = 0.25;
    board.netNames.put(0, "A");
    board.netNames.put(1, "B");
    board.pads.add(Pad.rect(0, 4, 4, 0.4, 0.4, 0, 0.0, "J1-1", Set.of(0)));
    board.pads.add(Pad.rect(1, 4, 4, 0.4, 0.4, 0, 0.0, "J2-1", Set.of(1)));
    board.pads.add(Pad.rect(2, 7, 4, 0.4, 0.4, 1, 0.0, "J1-2", Set.of(0)));
    board.pads.add(Pad.rect(3, 7, 4, 0.4, 0.4, 1, 0.0, "J2-2", Set.of(1)));
    Context ctx = ContextTest.routed(board);
    Site a = null;
    Site b = null;
    for (Site s : ctx.layers.get(0).pmap.sites.values()) {
      if (s.active() && s.net == 0 && a == null) {
        a = s;
      } else if (s.active() && s.net == 1 && b == null) {
        b = s;
      }
    }
    assertTrue(a != null && b != null, "each net has a via");
    double[] from = b.centre.clone();
    double[] to = a.centre.clone();
    double d = Math.hypot(to[0] - from[0], to[1] - from[1]);
    double[] u = {(to[0] - from[0]) / d, (to[1] - from[1]) / d};
    double last = d;
    for (int k = 1; last > 0.3; k++) {
      double t = d - 0.01 * k;
      if (!ctx.moveVia(a.pad, new double[] {from[0] + t * u[0], from[1] + t * u[1]})) {
        break;
      }
      last = t;
    }
    assertTrue(d > 0.6, "the vias start apart: " + d);
    assertTrue(last >= 0.45 - 1e-9 && last < 0.47, "the last place the via moved to: " + last + " mm from the other");
  }

  /** With the ring of 0.075 the copper keeps the holes apart: the place is ruled by the copper, as before. */
  @Test
  void aViaWithAWiderRingIsKeptByItsCopper() {
    Context ctx = ContextTest.context(board(0.45, 0.3), new Options());
    Legal legal = ctx.legal(0);
    assertEquals(2, legal.regions.size(), "the two layers' free space, no region of holes");
    assertFalse(legal.exactly(10.5, 5));
    assertTrue(legal.exactly(10.62, 5));
  }

  /** A via of 0.3 / 0.2 of net 1 at (10, 5) that the board keeps (a locked one, or one of a pair laid first). */
  private static Obstacle kept() {
    Obstacle o = new Obstacle(Pad.circlePolygon(10, 5, 0.15), 1, null);
    o.wired = true;
    o.viaDiameter = 0.3;
    o.viaDrill = 0.2;
    return o;
  }

  /** The hole of a kept via counts for a routed via as that of the router's own does. */
  @Test
  void aRoutedViaKeepsItsHoleFromAKeptViasHole() {
    Board board = board(0.3, 0.2);
    board.pads.removeIf(p -> p.isVia);
    board.obstacles.add(kept());
    Legal legal = ContextTest.context(board, new Options()).legal(0);
    assertFalse(legal.exactly(10.44, 5), "0.44 mm from the kept via");
    assertFalse(legal.exactly(10, 5.44), "0.44 mm from the kept via");
    assertTrue(legal.exactly(10.47, 5), "0.47 mm from the kept via");
    assertTrue(legal.exactly(10, 5.47), "0.47 mm from the kept via");
  }

  /**
   * And for the vias the router puts down by itself (to a plane, a dog-bone's), of another net and of
   * its own: Glasgow had a plane via with its hole 0.230 mm from that of a pair laid first.
   */
  @Test
  void aPlaneViaKeepsItsHoleFromAKeptViasHole() {
    Board board = board(0.3, 0.2);
    board.pads.removeIf(p -> p.isVia);
    board.obstacles.add(kept());
    Room room = new Room(board);
    room.measure();
    for (int net : new int[] {0, 1}) {
      double keep = room.keepOf(net);
      assertFalse(room.clear(Pad.circlePolygon(10.43, 5, 0.15), net, 0, keep, true), "0.43 mm from the kept via, net " + net);
      assertTrue(room.clear(Pad.circlePolygon(10.46, 5, 0.15), net, 0, keep, true), "0.46 mm from the kept via, net " + net);
    }
  }

  /**
   * A ball's via is the board's smallest, whatever its net's class asks, and keeps from a trace what its own hole asks:
   * judged by its class's wider ring where local rules hold, a stub stood 0.241 mm from the hole where 0.25 is asked.
   */
  @Test
  void aBallsViaIsJudgedByItsOwnRing() {
    for (boolean local : new boolean[] {false, true}) {
      Board board = Board.rectangle(20, 10, new Rules(0.15, 0.13), List.of("F.Cu", "B.Cu"));
      Rules rules = board.rules;
      rules.viaDiameter = 0.45;
      rules.viaDrill = 0.25;
      rules.holeClearance = 0.25;
      rules.viaClearance = 0.15;
      rules.netVia.put(0, new double[] {0.6, 0.3}); // (its ring of 0.15 mm asks 0.1, less than the clearance)
      if (local) {
        rules.locals = new to.etc.rr.board.Locals();
        rules.locals.necks.put(5, 0.1);
      }
      assertEquals(local, rules.local());
      Room room = new Room(board);
      room.measure();
      room.addTrack(Room.stroke(List.of(new double[] {5, 5}, new double[] {15, 5}), 0.2), 1, 0);
      double beside = 5 + 0.2 + 0.225;
      assertFalse(room.clearVia(Pad.circlePolygon(10, beside + 0.14, 0.225), 0, 0, rules.viaClearance), "0.14 mm, local rules " + local);
      assertFalse(room.refusersOnPad(new double[] {10, beside + 0.14}, 0.225, 0).isEmpty(), "0.14 mm, on a pad, local rules " + local);
      assertTrue(room.clearVia(Pad.circlePolygon(10, beside + 0.16, 0.225), 0, 0, rules.viaClearance), "0.16 mm, local rules " + local);
      assertTrue(room.refusersOnPad(new double[] {10, beside + 0.16}, 0.225, 0).isEmpty(), "0.16 mm, on a pad, local rules " + local);
      assertTrue(room.clear(Pad.circlePolygon(10, beside + 0.14 + 0.075, 0.3), 0, 0, room.keepOf(0), true), "its class's via, 0.14 mm, local rules " + local);
    }
  }

  /**
   * A via that Slide takes back takes back with it one that moved to where its hole is too near the
   * first one's old place, though their copper is not: a via goes back without a test.
   */
  @Test
  void aViaTakenBackTakesBackTheViaWhoseHoleIsTooNearItsPlace() {
    Board board = Board.rectangle(12, 8, new Rules(0.09, 0.1), List.of("F.Cu", "B.Cu"));
    board.rules.viaDiameter = 0.3;
    board.rules.viaDrill = 0.2;
    board.rules.holeToHole = 0.25;
    board.netNames.put(0, "A");
    board.netNames.put(1, "B");
    board.pads.add(Pad.rect(0, 4, 4, 0.4, 0.4, 0, 0.0, "J1-1", Set.of(0)));
    board.pads.add(Pad.rect(1, 4, 4, 0.4, 0.4, 0, 0.0, "J2-1", Set.of(1)));
    board.pads.add(Pad.rect(2, 7, 4, 0.4, 0.4, 1, 0.0, "J1-2", Set.of(0)));
    board.pads.add(Pad.rect(3, 7, 4, 0.4, 0.4, 1, 0.0, "J2-2", Set.of(1)));
    Context ctx = ContextTest.routed(board);
    int[] via = {-1, -1};
    for (Site s : ctx.layers.get(0).pmap.sites.values()) {
      if (s.active() && via[s.net] < 0) {
        via[s.net] = s.pad;
      }
    }
    assertTrue(via[0] >= 0 && via[1] >= 0, "each net has a via");
    double[] at = ctx.padCentre(via[1]);
    Map<Integer, double[]> was = new LinkedHashMap<>();
    was.put(via[1], at.clone());
    was.put(via[0], new double[] {at[0] + 0.44, at[1]}); // (the copper asks 0.42 of a move, the holes 0.45)
    assertEquals(Set.of(via[0], via[1]), Slide.goingBack(ctx, List.of(via[0]), was));
    was.put(via[0], new double[] {at[0] + 0.46, at[1]});
    assertEquals(Set.of(via[0]), Slide.goingBack(ctx, List.of(via[0]), was));
  }
}
