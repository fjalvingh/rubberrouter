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

  /**
   * T85: where the vias the width asks do not fit, the place is told: how many it has and how many are asked, the pad
   * it is at, and what stands in the way. Here traces of another net on the far side pass the via on every side at
   * their clearance, so that no second via has room beside the first.
   */
  @Test
  void aPlaceLeftShortIsTold() {
    Board b = board("F1", "7A fast", 2.0);
    Pad via = Pad.circle(100, 20, 10, 0.4, BUS, "via100", null, true);
    via.boneOf = 0; // (the fan-out's via of F1-1: the pad is named with the place)
    Map<Integer, List<double[]>> lines = new java.util.LinkedHashMap<>();
    lines.put(0, List.of(new double[] {10, 10}, new double[] {20, 10}));
    lines.put(1, List.of(new double[] {16.5, 5}, new double[] {16.5, 15}));
    lines.put(2, List.of(new double[] {17.6, 5}, new double[] {17.6, 15}));
    lines.put(3, List.of(new double[] {18.8, 5}, new double[] {18.8, 15}));
    lines.put(4, List.of(new double[] {21.2, 5}, new double[] {21.2, 15}));
    lines.put(5, List.of(new double[] {5, 9.25}, new double[] {30, 9.25}));
    lines.put(6, List.of(new double[] {5, 10.75}, new double[] {30, 10.75}));
    Map<Integer, Integer> nets = new java.util.LinkedHashMap<>();
    Map<Integer, Integer> layers = new java.util.LinkedHashMap<>();
    for (int w : lines.keySet()) {
      nets.put(w, w == 0 ? BUS : OTHER);
      layers.put(w, w == 0 ? 0 : 2);
    }
    LastTry.Drawn was = new LastTry.Drawn(b, lines, nets, layers, Map.of(), Map.of(0, 2.0), Map.of(), List.of(via), Map.of());
    assertTrue(LastCheck.faults(b, was).isEmpty(), () -> LastCheck.faults(b, was).toString());
    List<to.etc.rr.plan.Stitch.Place> places = new ArrayList<>();
    String[] said = {null};
    assertSame(was, MainVias.added(b, was, places, said));
    assertEquals(1, places.size());
    to.etc.rr.plan.Stitch.Place p = places.get(0);
    assertEquals(1, p.got());
    assertEquals(3, p.want());
    assertTrue(p.inCopper());
    assertTrue(said[0].contains("0 of 1 as many as their width asks"), said[0]);
    RoutingResult.Remark m = MainVias.remark(b, p);
    assertEquals("viasShort", m.topic());
    assertEquals("warning", m.severity());
    assertEquals("BUS", m.net());
    assertEquals(20.0, m.x(), 1e-9);
    assertEquals(
        "BUS at F1-1 (20.00, 10.00): 1 via where its 2 mm width asks 3; no room beside it (a trace of OTHER on B.Cu)", m.title());
    assertTrue(m.text().endsWith("Add vias by hand, or give the place more room and route again"), m.text());

    // with room, nothing is told: every place has what its width asks
    places.clear();
    LastTry.Drawn is = MainVias.added(b, drawn(b, 2.0), places, said);
    assertEquals(3, is.vias().size());
    assertEquals(1, places.size());
    assertEquals(places.get(0).want(), places.get(0).got());
    assertTrue(said[0].contains("all of these as many as their width asks"), said[0]);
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
