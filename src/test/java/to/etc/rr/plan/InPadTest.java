package to.etc.rr.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import to.etc.rr.board.Board;
import to.etc.rr.board.Component;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;

/** A via inside a pad that no trace can leave on its layer ({@link InPad}). */
class InPadTest {
  /**
   * A part at (15, 10): a pad of net 0 in its middle, {@code side} mm square, on the front, and {@code n} pins a side
   * round it, 0.3 x 0.8 mm at 0.5 mm pitch, each of a net of its own (a trace of 0.25 mm with 0.2 mm each side does
   * not pass between two of them). Net 0 has one more pad, far off on the back. {@code open}: the pin in the middle
   * of the right side is left out, and a trace passes there.
   */
  static Board part(double side, int n, boolean open) {
    Board board = Board.rectangle(30, 20, new Rules(0.25, 0.2), List.of("F.Cu", "B.Cu"));
    Component u = new Component("U1");
    int id = 0;
    board.pads.add(Pad.rect(id, 15, 10, side, side, 0, 0, "U1-EP", Set.of(0)));
    u.pads.add(id++);
    double row = 0.5 * (n - 1) / 2.0 + 0.9; // (the rows' middle lines from the part's middle)
    int net = 1;
    for (int k = 0; k < n; k++) {
      double t = -0.5 * (n - 1) / 2.0 + 0.5 * k;
      double[][] at = {{15 + t, 10 - row, 0.3, 0.8}, {15 + t, 10 + row, 0.3, 0.8}, {15 - row, 10 + t, 0.8, 0.3}, {15 + row, 10 + t, 0.8, 0.3}};
      for (int s = 0; s < 4; s++) {
        if (open && s == 3 && k >= n / 2 - 1 && k <= n / 2 + 1) {
          continue;
        }
        board.pads.add(Pad.rect(id, at[s][0], at[s][1], at[s][2], at[s][3], net++, 0, "U1-" + id, Set.of(0)));
        u.pads.add(id++);
      }
    }
    board.components.add(u);
    board.pads.add(Pad.rect(id, 5, 5, 1.0, 1.0, 0, 0, "C1-1", Set.of(1)));
    return board;
  }

  /** The pad in the middle of a closed ring of pins gets a via inside itself, which stands for it. */
  @Test
  void aPadClosedInByItsPartsPinsGetsAViaInside() {
    Board board = part(3.0, 9, false);
    Pad pad = board.pads.get(0);
    assertTrue(InPad.pocket(board, pad, 0));
    Dogbone.Result r = InPad.place(board);
    assertEquals(1, r.bones().size());
    Dogbone.Bone b = r.bones().get(0);
    Pad ball = r.board().pad(b.ball());
    Pad via = r.board().pad(b.via());
    assertEquals(via.padId, ball.boned);
    assertFalse(ball.terminal());
    assertTrue(via.terminal() && via.isVia);
    assertTrue(pad.shape.contains(via.shape));
    assertTrue(pad.shape.contains(r.board().pad(b.stub()).shape));
    assertEquals(-1, pad.boned, "the input is not changed");
  }

  /** Where a trace can leave between the pins the pad is as it was. */
  @Test
  void aPadWithAWayOutIsLeftAsItIs() {
    Board board = part(3.0, 9, true);
    assertFalse(InPad.pocket(board, board.pads.get(0), 0));
    Dogbone.Result r = InPad.place(board);
    assertTrue(r.bones().isEmpty());
    assertSame(board, r.board());
  }

  /** A pad the whole via does not fit into gets none inside it, closed in or not: it is listed as one that a via on the pad would join. */
  @Test
  void aPadTooSmallForTheViaGetsNoneInsideAndIsListed() {
    Board board = part(0.6, 5, false);
    InPad.Found f = InPad.scan(board, false);
    assertTrue(f.result().bones().isEmpty());
    assertSame(board, f.result().board());
    assertEquals(1, f.small().size());
    assertEquals("U1-EP", f.small().get(0).name);
  }

  /** Where vias on pads are made, the small pad gets one on its middle, with no stub, and the via stands for it. */
  @Test
  void aSmallPadInAPocketGetsAViaOnItsMiddleWhereSuchAreMade() {
    Board board = part(0.6, 5, false);
    InPad.Found f = InPad.scan(board, true);
    assertTrue(f.small().isEmpty());
    assertEquals(1, f.result().bones().size());
    Dogbone.Bone b = f.result().bones().get(0);
    assertEquals(-1, b.stub());
    assertEquals(1, b.line().size());
    Pad via = f.result().board().pad(b.via());
    assertEquals(15.0, via.centre()[0], 1e-9);
    assertEquals(10.0, via.centre()[1], 1e-9);
    assertEquals(via.padId, f.result().board().pad(b.ball()).boned);
    assertTrue(f.result().said().contains("1 via on a pad"), f.result().said());
  }

  /** A small pad with a way out between the pins is neither given a via nor listed. */
  @Test
  void aSmallPadWithAWayOutIsNotListed() {
    InPad.Found f = InPad.scan(part(0.6, 9, true), true);
    assertTrue(f.result().bones().isEmpty());
    assertTrue(InPad.scan(part(0.6, 9, true), false).small().isEmpty());
  }

  /** With no word on vias on pads, a board that has such a pad is not routed: the run ends and names the pad. */
  @Test
  void aBoardThatNeedsAViaOnAPadIsNotRoutedUntilItIsSaid() {
    to.etc.rr.board.BadInput e =
        org.junit.jupiter.api.Assertions.assertThrows(to.etc.rr.board.BadInput.class, () -> InPad.check(part(0.6, 5, false), new Options()));
    assertTrue(e.getMessage().startsWith("1 pad of this board can be joined only by a via on the pad itself"), e.getMessage());
    assertTrue(e.getMessage().contains("U1: 1 (U1-EP)"), e.getMessage());
    assertTrue(e.getMessage().contains("-Dwe.viaInPad=true") && e.getMessage().contains("-Dwe.viaInPad=false"), e.getMessage());
    InPad.check(part(0.6, 9, true), new Options()); // (a way out: nothing to say)
    InPad.check(part(3.0, 9, false), new Options()); // (a large pad: it gets its via inside, which needs no word)
  }

  /** Another pad of the net in the pocket is reached on the pad's own layer, which a via inside the pad would end: none. */
  @Test
  void aPocketWithAnotherPadOfTheNetGetsNone() {
    Board board = part(3.0, 9, false);
    board.pads.add(Pad.rect(900, 15, 10 + 1.85, 0.3, 0.2, 0, 0, "U1-X", Set.of(0)));
    assertFalse(InPad.pocket(board, board.pads.get(0), 0));
    assertTrue(InPad.place(board).bones().isEmpty());
  }

  /** Rules of a fine ball grid, 0.4 mm pitch: a via of 0.25/0.15 mm whose hole keeps 0.2 mm from copper, so its ring 0.15 mm. */
  static Rules fine() {
    Rules r = new Rules(0.076, 0.076);
    r.viaDiameter = 0.25;
    r.viaDrill = 0.15;
    r.viaClearance = 0.15;
    r.holeToHole = 0.2;
    r.margin = 0.002;
    return r;
  }

  /** The balls of a grid at the very pitch of its rules: a via on each of two neighbours, which the margin would refuse. */
  @Test
  void viasStandOnTwoNeighbouringBallsAtExactlyTheRule() {
    Board board = Board.rectangle(10, 10, fine(), List.of("F.Cu", "B.Cu"));
    board.pads.add(Pad.circle(0, 5.0, 5.0, 0.125, 0, "A1", Set.of(0), false));
    board.pads.add(Pad.circle(1, 5.4, 5.0, 0.125, 1, "A2", Set.of(0), false));
    Room room = new Room(board);
    room.measure();
    assertTrue(room.refusersOnPad(new double[] {5.0, 5.0}, 0.125, 0).isEmpty());
    Pad via = Pad.circle(2, 5.0, 5.0, 0.125, 0, "via2", null, true);
    via.clearance = board.rules.viaClearance(via);
    room.addVia(via);
    assertFalse(room.clear(Pad.circlePolygon(5.4, 5.0, 0.125), 1, 1, board.rules.viaClearance, true), "the margin refuses it");
    assertTrue(room.refusersOnPad(new double[] {5.4, 5.0}, 0.125, 1).isEmpty());
    assertFalse(room.refusersOnPad(new double[] {5.399, 5.0}, 0.125, 1).isEmpty(), "1 um nearer than the rule");
  }

  /** An oval pad at an angle is measured as the oval, neither as the polygon round it nor nearer than it is. */
  @Test
  void anOvalAtAnAngleIsMeasuredAsItIs() {
    Board board = Board.rectangle(10, 10, fine(), List.of("F.Cu", "B.Cu"));
    double a = Math.toRadians(35);
    org.locationtech.jts.geom.Geometry line =
        to.etc.rr.geom.Geo.line(new double[] {5 - 0.15 * Math.cos(a), 5 - 0.15 * Math.sin(a)}, new double[] {5 + 0.15 * Math.cos(a), 5 + 0.15 * Math.sin(a)});
    Pad pad = new Pad(0, 0, to.etc.rr.geom.Geo.polygons(to.etc.rr.geom.Geo.buffer(line, 0.125)).get(0), "TP1-1", Set.of(1));
    board.pads.add(pad);
    double[] oval = Room.oval(pad.shape);
    org.junit.jupiter.api.Assertions.assertNotNull(oval);
    assertEquals(0.125, oval[4], 2e-4);
    assertEquals(0.3, Math.hypot(oval[2] - oval[0], oval[3] - oval[1]), 5e-4);
    Room room = new Room(board);
    room.measure();
    for (int k = 0; k < 24; k++) { // (round its end, and just inside what the rule asks)
      double t = a - Math.PI / 2 + Math.PI * k / 23;
      for (int s = -1; s <= 1; s += 2) {
        double d = 0.125 + 0.15 + 0.125 + s * 0.0015;
        double[] at = {5 + 0.15 * Math.cos(a) + d * Math.cos(t), 5 + 0.15 * Math.sin(a) + d * Math.sin(t)};
        assertEquals(s > 0, room.refusersOnPad(at, 0.125, 1).isEmpty(), "at " + k + ", " + s);
      }
    }
    assertEquals(null, Room.oval(Pad.rect(1, 0, 0, 0.5, 0.25, 0, 0, "R1-1", Set.of(0)).shape));
  }

  /** The places on a pad for a via: its middle first, then ever farther from it, each with the via's centre on the pad. */
  @Test
  void thePlacesOnAPadStartAtItsMiddle() {
    Pad pad = Pad.rect(1, 3, 4, 0.5, 0.25, 0, 0, "C1-1", Set.of(0));
    List<double[]> at = InPad.spots(pad, true);
    assertEquals(3.0, at.get(0)[0], 1e-9);
    assertEquals(4.0, at.get(0)[1], 1e-9);
    double was = 0.0;
    for (double[] q : at) {
      double d = Math.hypot(q[0] - 3.0, q[1] - 4.0);
      assertTrue(d > was - 2e-6);
      was = d;
      assertTrue(pad.shape.covers(to.etc.rr.geom.Geo.point(q[0], q[1])));
    }
    assertEquals(1, InPad.spots(pad, false).size());
  }

  /** {@code we.viaInPad=all}: every small pad gets a via on itself, neighbours too, beside its middle where its middle is taken from the other side. */
  @Test
  void everySmallPadGetsAViaWhereAskedFor() {
    Board board = Board.rectangle(10, 10, fine(), List.of("F.Cu", "B.Cu"));
    board.pads.add(Pad.circle(0, 5.0, 5.0, 0.125, 0, "A1", Set.of(0), false));
    board.pads.add(Pad.circle(1, 5.4, 5.0, 0.125, 1, "A2", Set.of(0), false));
    board.pads.add(Pad.rect(2, 8.0, 5.0, 0.3, 0.6, 2, 0, "C1-1", Set.of(0)));
    board.pads.add(Pad.rect(3, 8.0, 4.6, 0.3, 0.3, 3, 0, "TP1-1", Set.of(1))); // (under C1's lower half)
    for (int net = 0; net < 4; net++) { // (each net goes somewhere)
      board.pads.add(Pad.rect(10 + net, 2.0, 1.0 + 2 * net, 1.0, 1.0, net, 0, "J1-" + net, Set.of(0)));
    }
    assertSame(board, InPad.first(board).board(), "not asked for");
    InPad.First f = InPad.onAll(board);
    assertTrue(f.plane().isEmpty());
    for (int id = 0; id < 3; id++) {
      Pad pad = f.board().pad(id);
      assertTrue(pad.boned >= 0, pad.name);
      double[] at = f.board().pad(pad.boned).centre();
      assertTrue(pad.shape.covers(to.etc.rr.geom.Geo.point(at[0], at[1])), pad.name);
      if (id < 2) {
        assertEquals(5.0 + 0.4 * id, at[0], 1e-9);
      } else {
        assertTrue(at[1] > 5.0, "off the middle, away from the pad under it");
      }
    }
    assertEquals(-1, board.pad(0).boned, "the input is not changed");
    assertTrue(f.said().contains("-Dwe.viaInPad=all"), f.said());
  }
}
