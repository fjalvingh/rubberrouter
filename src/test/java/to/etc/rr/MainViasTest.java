package to.etc.rr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import to.etc.rr.board.Board;
import to.etc.rr.board.Component;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pour;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;
import to.etc.rr.realize.LastCheck;

/** T4 ({@link MainVias}): a main path goes into its plane by as many vias as its width asks. */
class MainViasTest {
  static final int BUS = 0;
  static final int OTHER = 1;

  /** BUS from the part {@code ref}'s pad at (10, 10) by a trace of {@code width} to one via at (20, 10), into its plane on the second layer; J1 is joined to the plane itself. */
  static Board board(String ref, String value, double width) {
    Rules rules = new Rules(0.2, 0.2);
    rules.netWidth.put(BUS, width);
    rules.minWidth = 0.15;
    rules.holeToHole = 0.25;
    Board b = Board.rectangle(40, 20, rules, List.of("F.Cu", "PWR", "B.Cu"));
    b.netNames = Map.of(BUS, "BUS", OTHER, "OTHER");
    b.powerLayers = new LinkedHashSet<>(Set.of(1));
    b.pads.add(Pad.rect(0, 10, 10, 2.0, 2.0, BUS, 0.0, ref + "-1", Set.of(0)));
    b.pads.add(Pad.rect(1, 35, 10, 2.0, 2.0, BUS, 0.0, "J1-1", null));
    b.planeNets = new LinkedHashSet<>(Set.of(BUS));
    b.pours = new ArrayList<>(List.of(new Pour(BUS, 1, Geo.box(1, 1, 39, 19))));
    for (String[] p : new String[][] {{ref, value, "0"}, {"J1", "", "1"}}) {
      Component c = new Component(p[0]);
      c.value = p[1];
      c.pads.add(Integer.parseInt(p[2]));
      b.components.add(c);
    }
    return b;
  }

  static LastTry.Drawn drawn(Board b, double width) {
    Pad via = Pad.circle(100, 20, 10, 0.4, BUS, "via100", null, true);
    return new LastTry.Drawn(
        b, Map.of(0, List.of(new double[] {10, 10}, new double[] {20, 10})), Map.of(0, BUS), Map.of(0, 0), Map.of(), Map.of(0, width), Map.of(), List.of(via), Map.of());
  }

  static int vias(Board b, double width) {
    LastTry.Drawn is = MainVias.added(b, drawn(b, width));
    assertTrue(LastCheck.faults(b, is).isEmpty(), () -> LastCheck.faults(b, is).toString());
    for (Pad v : is.vias()) {
      for (Pad p : b.pads) {
        assertTrue(p.shape.distance(v.shape) >= 0.1 - 1e-6, "a via on or at a pad");
      }
    }
    return is.vias().size();
  }

  /** 2 mm with vias of 0.8: three; to a fuse, a connector or a part not known. */
  @Test
  void asManyAsItsWidthAsks() {
    assertEquals(3, vias(board("F1", "7A fast", 2.0), 2.0));
    assertEquals(3, vias(board("Q1", "AO4407A", 2.0), 2.0));
  }

  /** Asked again, it adds nothing: the vias that are there count. */
  @Test
  void theViasThereCount() {
    Board b = board("F1", "7A fast", 2.0);
    LastTry.Drawn once = MainVias.added(b, drawn(b, 2.0));
    assertEquals(3, once.vias().size());
    assertSame(once, MainVias.added(b, once));
  }

  /** The via the fan-out gave the pad itself, which stands for it, is a way into the plane as any other. */
  @Test
  void aPadsOwnViaCountsToo() {
    Board b = board("F1", "7A fast", 2.0);
    LastTry.Drawn was = drawn(b, 2.0);
    was.vias().get(0).boneOf = 0;
    LastTry.Drawn is = MainVias.added(b, was);
    assertEquals(3, is.vias().size());
    assertTrue(LastCheck.faults(b, is).isEmpty(), () -> LastCheck.faults(b, is).toString());
  }

  @Test
  void aSmallPartKeepsItsOne() {
    Board b = board("R1", "10k", 2.0);
    LastTry.Drawn was = drawn(b, 2.0);
    assertSame(was, MainVias.added(b, was));
    assertEquals(1, vias(board("C1", "100n", 2.0), 2.0));
  }

  /** A trace no wider than its via: two where all of the net's current passes, a coil's; one to anything else. Beside the via there is no copper for the second, along the trace there is. */
  @Test
  void aCoilsWholeCurrentHasTwo() {
    assertEquals(2, vias(board("L1", "1uH", 0.8), 0.8));
    assertEquals(1, vias(board("U1", "LM317", 0.8), 0.8));
  }

  /** Copper of another net on the back under all of the trace but round its via: none fits, and nothing is broken. */
  @Test
  void whereThereIsNoRoomThereIsNone() {
    Board b = board("F1", "7A fast", 2.0);
    for (double[] q : new double[][] {{8, 7, 19.3, 13}, {20.7, 7, 30, 13}, {19.3, 7, 20.7, 9.3}, {19.3, 10.7, 20.7, 13}}) { // (round the via)
      Obstacle o = new Obstacle(Geo.box(q[0], q[1], q[2], q[3]), OTHER, Set.of(2));
      o.copper = true;
      b.obstacles.add(o);
    }
    assertEquals(1, vias(b, 2.0));
  }
}
