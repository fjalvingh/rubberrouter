package to.etc.rr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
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
import to.etc.rr.realize.LastCheck;

/** T49: the rules and the planes checked after the last two passes, and what is done when one of them broke something. */
class LastCheckTest {
  private static final int A = 1;
  private static final int B = 2;
  private static final int PLANE = 3;

  /** 30 x 20 mm, two layers, trace and clearance 0.2: A and B each from left to right, PLANE's two pads in a pour on F.Cu. */
  private static Board board() {
    Board b = Board.rectangle(30, 20, new Rules(0.2, 0.2), List.of("F.Cu", "B.Cu"));
    b.rules.margin = 0.0;
    b.netNames = Map.of(A, "A", B, "B", PLANE, "PLANE");
    b.pads.add(Pad.rect(0, 2, 3, 1, 1, A, 0, "A1", null));
    b.pads.add(Pad.rect(1, 28, 3, 1, 1, A, 0, "A2", null));
    b.pads.add(Pad.rect(2, 2, 6, 1, 1, B, 0, "B1", null));
    b.pads.add(Pad.rect(3, 28, 6, 1, 1, B, 0, "B2", null));
    b.pads.add(Pad.rect(4, 8, 15, 1, 1, PLANE, 0, "P1", Set.of(0)));
    b.pads.add(Pad.rect(5, 22, 15, 1, 1, PLANE, 0, "P2", Set.of(0)));
    b.pours = new ArrayList<>(List.of(new Pour(PLANE, 0, Geo.box(1, 9, 29, 19))));
    b.planeNets = new LinkedHashSet<>(Set.of(PLANE));
    return b;
  }

  private static RoutingResult drawn(Board b, List<double[]> a, List<double[]> bb, int layerOfB, Pad... vias) {
    Map<Integer, List<double[]>> lines = new LinkedHashMap<>();
    lines.put(10, a);
    lines.put(11, bb);
    return new RoutingResult(
        b, new ArrayList<>(), new LinkedHashMap<>(), lines, new LinkedHashMap<>(Map.of(10, A, 11, B)),
        new LinkedHashMap<>(Map.of(10, 0, 11, layerOfB)), List.of(), List.of(), List.of(vias), Map.of(), new RoutingResult.Stats());
  }

  private static List<double[]> line(double... c) {
    List<double[]> out = new ArrayList<>();
    for (int i = 0; i < c.length; i += 2) {
      out.add(new double[] {c[i], c[i + 1]});
    }
    return out;
  }

  private static final List<double[]> STRAIGHT_A = line(2, 3, 28, 3);
  private static final List<double[]> STRAIGHT_B = line(2, 6, 28, 6);

  private static RoutingResult clean(Board b) {
    return drawn(b, STRAIGHT_A, STRAIGHT_B, 0);
  }

  private static List<String> kinds(Board b, RoutingResult r) {
    return LastCheck.faults(b, r).stream().map(LastCheck.Fault::kind).distinct().toList();
  }

  /** T72: a routing judged before is not judged again, but one changed since is, however it was changed. */
  @Test
  void whatChangedSinceIsJudgedAnew() {
    LastCheck.oneRun(() -> {
      judgedAnew();
      return null;
    });
    judgedAnew();
  }

  private static void judgedAnew() {
    Board b = board();
    RoutingResult r = drawn(b, line(2, 3, 28, 3), line(2, 6, 14, 6, 28, 6), 0);
    assertEquals(List.of(), LastCheck.faults(b, r));
    assertEquals(List.of(), LastCheck.faults(b, r));
    r.polylines.get(11).get(1)[1] = 3.35; // (in its place)
    assertEquals(List.of("trace-trace"), kinds(b, r));
    LastCheck.faults(b, r).clear(); // (what is given out is the caller's own)
    assertEquals(List.of("trace-trace"), kinds(b, r));
    r.wireWidth = Map.of(11, 0.1);
    assertEquals(List.of(), LastCheck.faults(b, r));
    Map<Integer, Integer> joined = LastCheck.open(b, clean(b));
    // the plane's fill cut in two between its pads by a trace on its layer
    RoutingResult cut = drawn(b, STRAIGHT_A, line(2, 6, 15, 6, 15, 19.5), 0);
    assertEquals(Set.of(PLANE), LastCheck.parted(joined, LastCheck.open(b, cut)));
    assertEquals(joined, LastCheck.open(b, clean(b)));
  }

  /** T119: what KiCad objects to (0.52 um short, seen on the mainboard) is no fault forgiven here, nor one of 0.5 um, the writing's 0.1 um counted. */
  @Test
  void nothingKicadObjectsToIsForgiven() {
    Board b = board();
    for (double by : new double[] {0.00057, 0.0005}) {
      assertEquals(List.of("trace-trace"), kinds(b, drawn(b, STRAIGHT_A, line(2, 6, 5, 3.4 - by, 20, 3.4 - by, 28, 6), 0)));
    }
    assertEquals(List.of(), kinds(b, drawn(b, STRAIGHT_A, line(2, 6, 5, 3.4 - 0.0003, 20, 3.4 - 0.0003, 28, 6), 0)));
    to.etc.rr.io.Check.Measured m = new to.etc.rr.io.Check.Measured(0.2, 0.3);
    m.trackToTrack = 0.1995;
    assertTrue(m.ok());
    m.trackToTrack = 0.19948;
    assertFalse(m.ok());
  }

  @Test
  void whatIsBrokenIsFound() {
    Board b = board();
    assertEquals(List.of(), LastCheck.faults(b, clean(b)));
    // 0.35 between the middles: 0.15 of copper to copper where 0.2 is asked; on the other layer nothing
    List<double[]> near = line(2, 6, 5, 3.35, 20, 3.35, 28, 6);
    LastCheck.Fault f = LastCheck.faults(b, drawn(b, STRAIGHT_A, near, 0)).get(0);
    assertEquals("trace-trace", f.kind());
    assertEquals(0.15, f.gap(), 1e-6);
    assertEquals(0.2, f.need(), 1e-9);
    assertEquals(Set.of(10, 11), Set.of(f.wireA(), f.wireB()));
    assertEquals(List.of(), LastCheck.faults(b, drawn(b, STRAIGHT_A, near, 1)));
    assertEquals(List.of("trace-copper"), kinds(b, drawn(b, STRAIGHT_A, line(2, 6, 7, 15, 28, 6), 0)));
    assertEquals(List.of("trace-edge"), kinds(b, drawn(b, STRAIGHT_A, line(2, 6, 2, 19.85, 28, 19.85, 28, 6), 1)));
    // a trace held to less is measured at what it is written with
    RoutingResult thin = drawn(b, STRAIGHT_A, near, 0);
    thin.wireWidth = Map.of(11, 0.1);
    assertEquals(List.of(), LastCheck.faults(b, thin));
    // vias: beside a trace, and two holes of one net
    Pad v = Pad.circle(50, 15, 3.5, 0.3, B, "", null, true);
    assertEquals(Set.of("trace-copper", "via-copper"), Set.copyOf(kinds(b, drawn(b, STRAIGHT_A, line(2, 6, 28, 6), 0, v, Pad.circle(51, 28.9, 6.7, 0.3, A, "", null, true)))));
    assertEquals(List.of("holes"), kinds(b, drawn(b, STRAIGHT_A, STRAIGHT_B, 0, Pad.circle(50, 15, 6, 0.3, B, "", null, true), Pad.circle(51, 15.4, 6, 0.3, B, "", null, true))));
  }

  /** An area that keeps copper out holds what lies in it, not what lies beside; one for traces only lets a via in. */
  @Test
  void anAreaThatKeepsCopperOut() {
    Board b = board();
    b.obstacles.add(new Obstacle(Geo.box(10, 6.15, 12, 8), -1, null));
    assertEquals(List.of(), LastCheck.faults(b, clean(b)));
    Pad v = Pad.circle(50, 11, 7, 0.3, B, "", null, true);
    assertEquals(List.of("via-copper"), kinds(b, drawn(b, STRAIGHT_A, STRAIGHT_B, 0, v)));
    b.obstacles.get(0).tracesOnly = true;
    assertEquals(List.of(), LastCheck.faults(b, drawn(b, STRAIGHT_A, STRAIGHT_B, 0, v)));
    assertEquals(List.of("trace-copper"), kinds(b, drawn(b, STRAIGHT_A, line(2, 6, 11, 7, 28, 6), 0)));
  }

  /** What was broken before is not the pass's, unless it is worse now. */
  @Test
  void onlyWhatIsNewCounts() {
    Board b = board();
    List<LastCheck.Fault> had = LastCheck.faults(b, drawn(b, STRAIGHT_A, line(2, 6, 5, 3.35, 20, 3.35, 28, 6), 0));
    assertEquals(List.of(), LastCheck.fresh(had, had));
    assertFalse(LastCheck.fresh(had, LastCheck.faults(b, drawn(b, STRAIGHT_A, line(2, 6, 5, 3.3, 20, 3.3, 28, 6), 0))).isEmpty());
    assertFalse(LastCheck.fresh(List.of(), had).isEmpty());
  }

  /** The pass breaks a rule at B: it is made again with those nets left alone. */
  @Test
  void thePassIsMadeAgainWithoutTheNetsItBroke() {
    Board b = board();
    RoutingResult r = clean(b);
    List<Set<Integer>> asked = new ArrayList<>();
    RoutingResult t = PeepholePass.guarded(b, r, (leave, hops) -> {
      asked.add(new HashSet<>(leave));
      return leave.contains(B) ? drawn(b, STRAIGHT_A, STRAIGHT_B, 1) : drawn(b, STRAIGHT_A, line(2, 6, 5, 3.35, 20, 3.35, 28, 6), 0);
    });
    assertEquals(List.of(Set.of(), Set.of(A, B)), asked);
    assertEquals(1, t.wireLayer.get(11));
  }

  /** The pass lays B across the pour: made again without changes of layer; and given up where nothing helps, the counts as they were. */
  @Test
  void aPlaneIsNotParted() {
    Board b = board();
    List<double[]> across = line(2, 6, 15, 8, 15, 19.5, 16, 19.5, 16, 8, 28, 6);
    RoutingResult r = drawn(b, STRAIGHT_A, across, 1);
    assertEquals(Map.of(PLANE, 0), LastCheck.open(b, r));
    assertEquals(Map.of(PLANE, 1), LastCheck.open(b, drawn(b, STRAIGHT_A, across, 0)));
    RoutingResult t = PeepholePass.guarded(b, r, (leave, hops) -> drawn(b, STRAIGHT_A, across, hops ? 0 : 1));
    assertEquals(1, t.wireLayer.get(11));

    r.stats.vias = 7;
    r.stats.copper = 70.0;
    List<Boolean> asked = new ArrayList<>();
    RoutingResult same = PeepholePass.guarded(b, r, (leave, hops) -> {
      asked.add(hops);
      r.stats.vias = 1;
      r.stats.copper -= 5.0;
      return drawn(b, STRAIGHT_A, across, 0);
    });
    assertSame(r, same);
    assertEquals(List.of(true, false, false, false), asked);
    assertEquals(7, r.stats.vias);
    assertEquals(70.0, r.stats.copper, 1e-9);
  }

  /** Of the traces into the fill, those that break a rule or part another net's plane are taken out; the others stay. */
  @Test
  void aTraceIntoTheFillThatDoesHarmIsTakenOut() {
    Board b = board();
    RoutingResult r = clean(b);
    Pad p = b.pads.get(4);
    Pad a = b.pads.get(0);
    SpokeTraces.Laid good = new SpokeTraces.Laid(p, 0, line(8, 15, 9, 16));
    SpokeTraces.Laid breaks = new SpokeTraces.Laid(p, 0, line(8, 15, 8, 6.1));
    SpokeTraces.Laid parts = new SpokeTraces.Laid(a, 0, line(15, 8.5, 15, 19.5));
    List<SpokeTraces.Laid> laid = new ArrayList<>(List.of(breaks, good, parts));
    RoutingResult t = SpokeTraces.guarded(b, r, laid, 100);
    assertEquals(List.of(good), laid);
    assertEquals(3, t.polylines.size());
    assertTrue(t.polylines.containsKey(100));
    assertEquals(PLANE, t.wireNet.get(100));
  }
}
