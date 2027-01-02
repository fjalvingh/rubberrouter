package to.etc.rr.realize;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

/** The finished routing tidied a small place at a time ({@link Peephole}). */
class PeepholeTest {
  private static final Set<Integer> FRONT = Set.of(0);
  private static final Set<Integer> BOTH = Set.of(0, 1);

  /** 30 by 20 mm, two layers, traces 0.2 mm wide and 0.2 mm apart; pads A (5, 10) and B (25, 10) of net 1. */
  private static Board board() {
    Board b = Board.rectangle(30, 20, new Rules(0.2, 0.2), List.of("F.Cu", "B.Cu"));
    b.netNames = Map.of(1, "ONE", 2, "TWO", 3, "PLANE");
    b.pads.add(pad(0, 5, 10, 1));
    b.pads.add(pad(1, 25, 10, 1));
    return b;
  }

  private static Pad pad(int id, double x, double y, int net) {
    return Pad.rect(id, x, y, 1.0, 1.0, net, 0, "", FRONT);
  }

  private static Pad via(int id, double x, double y, int net) {
    return Pad.circle(id, x, y, 0.3, net, "", BOTH, true);
  }

  private static Peephole.Trace trace(int net, int layer, double... xy) {
    List<double[]> pts = new ArrayList<>();
    for (int i = 0; i < xy.length; i += 2) {
      pts.add(new double[] {xy[i], xy[i + 1]});
    }
    return new Peephole.Trace(net, layer, pts, Double.POSITIVE_INFINITY, null);
  }

  private static Peephole.Result tidy(Board b, List<Pad> vias, Set<Integer> not, Peephole.Trace... traces) {
    return Peephole.tidy(b, b, List.of(traces), vias, not);
  }

  private static double length(Peephole.Result r, int net) {
    double sum = 0.0;
    for (Peephole.Trace t : r.traces()) {
      sum += t.net() == net ? Relax.polylineLength(t.points()) : 0.0;
    }
    return sum;
  }

  /** No rule broken by what the pass made, on either layer. */
  private static void assertClean(Board b, Peephole.Result r) {
    Board with = b.shallowCopy();
    with.pads = new ArrayList<>(b.pads);
    with.pads.addAll(r.vias());
    for (int layer = 0; layer < b.layers.size(); layer++) {
      Map<Integer, List<double[]>> lines = new LinkedHashMap<>();
      Map<Integer, Integer> nets = new LinkedHashMap<>();
      for (int i = 0; i < r.traces().size(); i++) {
        if (r.traces().get(i).layer() == layer) {
          lines.put(i, r.traces().get(i).points());
          nets.put(i, r.traces().get(i).net());
        }
      }
      List<Drc.Violation> bad = Drc.checkExact(with, lines, nets, layer);
      assertTrue(bad.isEmpty(), () -> "violations: " + bad);
    }
  }

  private static double dist(double[] a, double[] b) {
    return Math.hypot(a[0] - b[0], a[1] - b[1]);
  }

  /** Whether some trace of {@code net} on {@code layer} has an end within 1 um of {@code at}. */
  private static boolean endsAt(Peephole.Result r, int net, int layer, double[] at) {
    for (Peephole.Trace t : r.traces()) {
      double[] a = t.points().get(0);
      double[] z = t.points().get(t.points().size() - 1);
      if (t.net() == net && t.layer() == layer
          && Math.min(Math.hypot(a[0] - at[0], a[1] - at[1]), Math.hypot(z[0] - at[0], z[1] - at[1])) < 1e-3) {
        return true;
      }
    }
    return false;
  }

  @Test
  void aDetourWithNothingInItsWayIsPulledStraight() {
    Board b = board();
    Peephole.Result r = tidy(b, List.of(), Set.of(), trace(1, 0, 5, 10, 10, 15, 20, 15, 25, 10));
    assertEquals(20.0, length(r, 1), 0.01);
    assertClean(b, r);
  }

  @Test
  void aStraightPieceKeepsClearOfWhatIsInItsWay() {
    Board b = board();
    b.pads.add(Pad.rect(2, 15, 10, 2.0, 2.0, 2, 0, "", FRONT));
    double before = 2 * Math.hypot(5, 5) + 10;
    Peephole.Result r = tidy(b, List.of(), Set.of(), trace(1, 0, 5, 10, 10, 15, 20, 15, 25, 10));
    assertTrue(length(r, 1) < before - 1.0, "still " + length(r, 1) + " mm");
    assertTrue(length(r, 1) > 20.05, "through the pad: " + length(r, 1) + " mm");
    assertClean(b, r);
    for (Peephole.Trace t : r.traces()) {
      assertTrue(Geo.line(t.points()).distance(b.pads.get(2).shape) >= 0.3 - 1e-6, "too near the pad");
    }
  }

  @Test
  void twoTracesPulledStraightKeepTheirDistance() {
    Board b = board();
    b.pads.add(pad(2, 5, 11.2, 2));
    b.pads.add(pad(3, 25, 11.2, 2));
    Peephole.Result r =
        tidy(b, List.of(), Set.of(), trace(1, 0, 5, 10, 10, 4, 20, 4, 25, 10), trace(2, 0, 5, 11.2, 10, 16, 20, 16, 25, 11.2));
    assertEquals(20.0, length(r, 1), 0.01);
    assertEquals(20.0, length(r, 2), 0.01);
    assertClean(b, r);
  }

  /**
   * T119: a rule area below y 10 with a smaller clearance (0.1 for 0.2). Trace ONE comes down past TWO, 0.35 mm away, in one segment that
   * reaches into the area, so 0.1 holds for it. Pulled straight from a place on that segment above the area, what is
   * left of the segment does not reach in, and 0.2 holds for it: the straight piece may only begin where the rest still keeps its rule.
   */
  @Test
  void whatIsLeftOfACutSegmentKeepsTheRuleOfWhereItIs() {
    Board b = Board.rectangle(30, 20, new Rules(0.2, 0.2), List.of("F.Cu", "B.Cu"));
    b.netNames = Map.of(1, "ONE", 2, "TWO", 3, "THREE");
    to.etc.rr.board.Locals l = new to.etc.rr.board.Locals();
    long in = 1L << l.area("loose", Geo.box(0, 0, 30, 10), null);
    l.rules.add(new to.etc.rr.board.Locals.Rule("loose",
        (locals, x, y) -> (x.in() & y.in() & in) != 0 ? 1 : (x.maybe() & y.maybe() & in) != 0 ? 2 : 0, // (true, unknown, false)
        null, 0.1, Double.NaN, Double.NaN, Double.NaN));
    l.prepare(1.0);
    b.rules.locals = l;
    b.pads.add(Pad.circle(0, 15.3, 18.5, 0.1, 1, "", FRONT, false));
    b.pads.add(Pad.circle(1, 25, 8, 0.1, 1, "", FRONT, false));
    b.pads.add(Pad.circle(2, 14.9, 11.5, 0.1, 2, "", FRONT, false));
    b.pads.add(Pad.circle(3, 15, 5, 0.1, 2, "", FRONT, false));
    b.pads.add(Pad.rect(4, 16.801, 14.3, 2.4, 7.0, 3, 0, "", FRONT));
    Peephole.Trace one = trace(1, 0, 15.3, 18.5, 15.3, 8, 25, 8);
    Peephole.Trace two = trace(2, 0, 14.9, 11.5, 15, 9.9, 15, 5);
    assertClean(b, new Peephole.Result(List.of(one, two), List.of(), List.of(), List.of(), List.of()));
    Peephole.Result r = tidy(b, List.of(), Set.of(), one, two);
    assertTrue(length(r, 1) < 10.5 + 9.7 - 0.5, "not pulled straight: " + length(r, 1) + " mm");
    Map<Integer, List<double[]>> lines = new LinkedHashMap<>();
    Map<Integer, Integer> nets = new LinkedHashMap<>();
    for (Peephole.Trace t : r.traces()) {
      nets.put(lines.size(), t.net());
      lines.put(lines.size(), t.points());
    }
    for (Drc.Violation v : Drc.checkExact(b, lines, nets, 0)) {
      assertTrue(v.required - v.distance < 1e-5, () -> "broken: " + v);
    }
  }

  @Test
  void anEndThatLeadsNowhereIsLeftOut() {
    Board b = board();
    Peephole.Result r = tidy(b, List.of(), Set.of(), trace(1, 0, 5, 10, 25, 10), trace(1, 0, 15, 10, 15, 14));
    assertEquals(20.0, length(r, 1), 0.01);
  }

  /**
   * Two traces from one place on a trace to one free end, by different ways: together a loop that joins nothing. Pulled straight it
   * has no length (a keyboard of 440 pads, 2027-01-01: "Invalid number of points in LineString (found 1 ...)").
   */
  @Test
  void aLoopBackToWhereItStartedIsLeftOut() {
    Board b = board();
    Peephole.Result r =
        tidy(b, List.of(), Set.of(), trace(1, 0, 5, 10, 25, 10), trace(1, 0, 5, 10, 4.7, 10.5, 5, 10.9), trace(1, 0, 5, 10.9, 5.3, 10.5, 5, 10));
    assertEquals(20.0, length(r, 1), 0.01);
    assertClean(b, r);
  }

  /** What ends nowhere on a net with a connection open is where routing by hand starts: it stays. */
  @Test
  void anEndOfAnOpenNetStays() {
    Board b = board();
    b.pads.add(pad(2, 15, 17, 1));
    Peephole.Result r = tidy(b, List.of(), Set.of(), trace(1, 0, 5, 10, 25, 10), trace(1, 0, 15, 10, 15, 14));
    assertEquals(24.0, length(r, 1), 0.01);
  }

  @Test
  void aViaWithCopperOnOneLayerIsLeftOut() {
    Board b = board();
    Peephole.Result r = tidy(b, List.of(via(10, 15, 10, 1)), Set.of(), trace(1, 0, 5, 10, 15, 10), trace(1, 0, 15, 10, 25, 10));
    assertTrue(r.vias().isEmpty(), "vias: " + r.vias().size());
    assertEquals(20.0, length(r, 1), 0.01);
  }

  @Test
  void aRunBetweenTwoViasIsLaidOnTheLayerOfItsEnds() {
    Board b = board();
    Peephole.Result r =
        tidy(b, List.of(via(10, 10, 10, 1), via(11, 20, 10, 1)), Set.of(),
            trace(1, 0, 5, 10, 10, 10), trace(1, 1, 10, 10, 20, 10), trace(1, 0, 20, 10, 25, 10));
    assertTrue(r.vias().isEmpty(), "vias: " + r.vias().size());
    for (Peephole.Trace t : r.traces()) {
      assertEquals(0, t.layer());
    }
    assertEquals(20.0, length(r, 1), 0.01);
    assertClean(b, r);
  }

  /** A trace of another net across the way on the ends' layer: the run stays below, with its vias. */
  private static Board walled() {
    Board b = board();
    b.pads.add(pad(2, 15, 2, 2));
    b.pads.add(pad(3, 15, 18, 2));
    return b;
  }

  @Test
  void aRunThatDoesNotFitOnTheLayerOfItsEndsKeepsItsVias() {
    Board b = walled();
    Peephole.Result r =
        tidy(b, List.of(via(10, 10, 10, 1), via(11, 20, 10, 1)), Set.of(),
            trace(1, 0, 5, 10, 10, 10), trace(1, 1, 10, 10, 20, 10), trace(1, 0, 20, 10, 25, 10), trace(2, 0, 15, 2, 15, 18));
    assertEquals(2, r.vias().size());
    assertTrue(r.traces().stream().anyMatch(t -> t.net() == 1 && t.layer() == 1));
    assertClean(b, r);
  }

  @Test
  void aViaOnAPadOfItsNetIsMovedOffIt() {
    Board b = walled();
    Pad on = via(10, 5.4, 10, 1); // (half on pad A)
    Peephole.Result r =
        tidy(b, List.of(on, via(11, 20, 10, 1)), Set.of(),
            trace(1, 1, 5.4, 10, 20, 10), trace(1, 0, 20, 10, 25, 10), trace(2, 0, 15, 2, 15, 18));
    assertEquals(2, r.vias().size());
    Pad moved = r.vias().stream().filter(v -> v.padId == 10).findFirst().orElseThrow();
    assertTrue(moved.shape.distance(b.pads.get(0).shape) >= Peephole.OFF - 1e-6, "still " + moved.shape.distance(b.pads.get(0).shape) + " mm from the pad");
    assertTrue(dist(moved.centre(), on.centre()) <= Peephole.OFF_MOST + 0.4 + 1e-6);
    assertTrue(endsAt(r, 1, 1, moved.centre()), "the trace below ends at the via");
    assertTrue(endsAt(r, 1, 0, moved.centre()), "a trace from the pad ends at the via");
    assertTrue(endsAt(r, 1, 0, b.pads.get(0).centre()), "and starts on the pad");
    assertEquals(List.of(), r.onPads());
    assertClean(b, r);
  }

  /** A via that cannot be moved off its pad stays, and is named with the pad and why: such a via must be filled and capped. */
  @Test
  void aViaThatStaysOnItsPadIsNamed() {
    Board b = walled();
    Pad on = via(10, 5.4, 10, 1);
    // (net 1 is one to leave alone: nothing of it moves)
    Peephole.Result r =
        tidy(b, List.of(on, via(11, 20, 10, 1)), Set.of(1),
            trace(1, 1, 5.4, 10, 20, 10), trace(1, 0, 20, 10, 25, 10), trace(2, 0, 15, 2, 15, 18));
    assertEquals(1, r.onPads().size(), () -> "left on pads: " + r.onPads());
    Peephole.OnPad left = r.onPads().get(0);
    assertEquals(10, left.via().padId);
    assertEquals(b.pads.get(0).padId, left.pad().padId);
    assertTrue(left.why().contains("pair"), left.why());
    // a via the pass was not given a reason for is named all the same
    assertEquals(1, Peephole.onPads(b.pads, List.of(on), b.layers.size(), java.util.Map.of()).size());
  }

  /** A via wholly on a pad several times its size (a thermal pad) is where it is meant to be. */
  @Test
  void aViaInALargePadStays() {
    Board b = walled();
    b.pads.set(0, Pad.rect(0, 5, 10, 3.0, 3.0, 1, 0, "", FRONT));
    Pad on = via(10, 5.4, 10, 1);
    Peephole.Result r =
        tidy(b, List.of(on, via(11, 20, 10, 1)), Set.of(),
            trace(1, 1, 5.4, 10, 20, 10), trace(1, 0, 20, 10, 25, 10), trace(2, 0, 15, 2, 15, 18));
    Pad still = r.vias().stream().filter(v -> v.padId == 10).findFirst().orElseThrow();
    assertEquals(0.0, dist(still.centre(), on.centre()), 1e-9);
    assertEquals(List.of(), r.onPads(), "a via in a thermal pad is no warning");
  }

  @Test
  void theNetsToLeaveAloneStayAsTheyAre() {
    Board b = board();
    Peephole.Trace t = trace(1, 0, 5, 10, 10, 15, 20, 15, 25, 10);
    Peephole.Result r = tidy(b, List.of(), Set.of(1), t);
    assertEquals(1, r.traces().size());
    assertEquals(Relax.polylineLength(t.points()), length(r, 1), 1e-9);
  }

  @Test
  void aTraceDrawnAtAWidthOfItsOwnStaysAsItIs() {
    Board b = board();
    List<double[]> pts = List.of(new double[] {5, 10}, new double[] {10, 15}, new double[] {20, 15}, new double[] {25, 10});
    Peephole.Trace t = new Peephole.Trace(1, 0, pts, Double.POSITIVE_INFINITY, new double[] {0.5, 0.5, 0.5});
    Peephole.Result r = Peephole.tidy(b, b, List.of(t), List.of(), Set.of());
    assertEquals(Relax.polylineLength(pts), length(r, 1), 1e-9);
    assertTrue(r.traces().stream().allMatch(x -> x.widths() != null));
  }

  /**
   * A trace led round a pour of another net, between whose two pads the straight way lies: pulled
   * straight it would cut the pour in two, so it is put back where it does.
   */
  @Test
  void aTraceIsNotPulledThroughAPourItWouldCut() {
    Board b = Board.rectangle(30, 20, new Rules(0.2, 0.2), List.of("F.Cu"));
    b.netNames = Map.of(1, "ONE", 3, "PLANE");
    b.pads.add(pad(0, 5, 10, 3));
    b.pads.add(pad(1, 25, 10, 3));
    b.pads.add(pad(2, 15, 1.2, 1));
    b.pads.add(pad(3, 15, 18.8, 1));
    b.pours = new ArrayList<>(List.of(new Pour(3, 0, Geo.box(1, 1, 29, 19))));
    b.planeNets = new LinkedHashSet<>(Set.of(3));
    Peephole.Trace round = trace(1, 0, 15, 1.2, 15, 0.5, 0.5, 0.5, 0.5, 19.5, 15, 19.5, 15, 18.8);
    Peephole.Result r = tidy(b, List.of(), Set.of(), round);
    Map<Integer, List<double[]>> lines = new LinkedHashMap<>();
    Map<Integer, Integer> nets = new LinkedHashMap<>();
    Map<Integer, Integer> layers = new LinkedHashMap<>();
    for (int i = 0; i < r.traces().size(); i++) {
      lines.put(i, r.traces().get(i).points());
      nets.put(i, r.traces().get(i).net());
      layers.put(i, 0);
    }
    List<Planes.Count> got = Planes.count(b, b, lines, nets, layers, Map.of());
    assertEquals(1, got.size());
    assertEquals(0, got.get(0).open(), "the pour's pads are apart: " + r.said());
    assertClean(b, r);
  }

  /**
   * T70: a trace round a via, both straight parts far longer than a straight piece is looked for: they run on
   * into the arc, with no corner left that is not a curve's.
   */
  @Test
  void aLongTraceRunsStraightIntoTheArcRoundAVia() {
    Board b = Board.rectangle(120, 60, new Rules(0.2, 0.2), List.of("F.Cu", "B.Cu"));
    b.netNames = Map.of(1, "ONE", 2, "TWO");
    b.pads.add(pad(0, 5, 10, 1));
    b.pads.add(pad(1, 110, 13, 1));
    b.pads.add(Pad.circle(2, 60, 30, 0.4, 2, "", BOTH, true));
    Peephole.Result r = tidy(b, List.of(), Set.of(), trace(1, 0, 5, 10, 58, 31.3, 62.1, 31.7, 110, 13));
    assertClean(b, r);
    for (Peephole.Trace t : r.traces()) {
      List<double[]> p = t.points();
      for (int i = 1; i + 1 < p.size(); i++) {
        double turn = Math.toDegrees(Math.abs(Math.atan2(p.get(i + 1)[1] - p.get(i)[1], p.get(i + 1)[0] - p.get(i)[0])
            - Math.atan2(p.get(i)[1] - p.get(i - 1)[1], p.get(i)[0] - p.get(i - 1)[0])));
        assertTrue(turn <= 6.5, "a corner of " + turn + " degrees at " + p.get(i)[0] + ", " + p.get(i)[1]);
      }
    }
  }

  private static double[] flat(double[]... parts) {
    return java.util.Arrays.stream(parts).flatMapToDouble(java.util.Arrays::stream).toArray();
  }

  /** The arc round (cx, cy) from one point to the other, in four chords that lie outside it. */
  private static double[] curve(double cx, double cy, double r, double x0, double y0, double x1, double y1) {
    double from = Math.atan2(y0 - cy, x0 - cx);
    double sweep = Math.IEEEremainder(Math.atan2(y1 - cy, x1 - cx) - from, 2.0 * Math.PI);
    double[] out = new double[12];
    out[0] = cx + r * Math.cos(from);
    out[1] = cy + r * Math.sin(from);
    for (int k = 0; k < 4; k++) {
      double at = from + sweep * (k + 0.5) / 4;
      out[2 * k + 2] = cx + r / Math.cos(sweep / 8) * Math.cos(at);
      out[2 * k + 3] = cy + r / Math.cos(sweep / 8) * Math.sin(at);
    }
    out[10] = cx + r * Math.cos(from + sweep);
    out[11] = cy + r * Math.sin(from + sweep);
    return out;
  }

  /**
   * T70: two traces beside each other round a via, each with a small arc and a short piece before the arc round
   * the via (km11g-big's /I08_1 and /I06_1 at the via of /I28_1): each becomes two straight pieces and one arc.
   */
  @Test
  void aTurnRoundAViaIsOneArc() {
    Board b = Board.rectangle(40, 70, new Rules(0.25, 0.201), List.of("F.Cu", "B.Cu"));
    b.netNames = Map.of(1, "ONE", 2, "TWO", 3, "VIA");
    b.rules.margin = 0.001;
    b.pads.add(pad(0, 30, 52, 1));
    b.pads.add(pad(1, 15.750, 7.645, 1));
    b.pads.add(pad(2, 28.508, 61.939, 2));
    b.pads.add(pad(3, 10.670, 7.645, 2));
    b.pads.add(Pad.circle(4, 13.1416, 33.0782, 0.4, 3, "", BOTH, true));
    for (int i = 0; i < 20; i++) { // (no way on the other side of the via)
      b.pads.add(Pad.circle(5 + i, 14.4 + 1.2 * i, 33.0782, 0.4, 3, "", BOTH, true));
    }
    Peephole.Result r = tidy(b, List.of(), Set.of(),
        trace(1, 0, flat(new double[] {30, 52, 14.06, 36}, curve(12.8497, 33.1970, 0.4148, 12.4947, 33.4115, 12.4456, 33.2907),
            curve(13.1416, 33.0782, 0.726, 12.4344, 33.2422, 12.4218, 32.9836), new double[] {15.750, 7.645})),
        trace(2, 0, flat(new double[] {28.508, 61.939}, curve(12.4017, 33.3798, 0.3881, 12.0695, 33.5805, 12.0240, 33.4677),
            curve(13.1416, 33.0782, 1.177, 11.9954, 33.3444, 11.9662, 33.1375), new double[] {10.670, 7.645})));
    assertClean(b, r);
    for (Peephole.Trace t : r.traces()) {
      assertEquals(3, to.etc.rr.io.Arcs.count(t.points()), "net " + t.net());
    }
  }
}
