package to.etc.rr.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import to.etc.rr.board.Board;
import to.etc.rr.board.Locals;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;

/**
 * T116: the measure of a session, which says a board is clean: copper put a known distance apart is measured at that
 * distance, by both ways of measuring (with and without local rules), and each measure can fail the session.
 */
class CheckTest {
  private static final int A = 1;
  private static final int B = 2;
  private static final double CL = 0.2;
  private static final double EDGE = 0.3;
  private static final double EPS = 1e-6;

  @TempDir
  Path dir;

  /** 30 x 20 mm, two layers, trace and clearance 0.2, vias 0.6 with a 0.3 drill. */
  private static Design design(boolean local) {
    Board b = Board.rectangle(30, 20, new Rules(0.2, CL), List.of("F.Cu", "B.Cu"));
    b.rules.margin = 0.0;
    b.netNames = Map.of(A, "A", B, "B");
    if (local) { // (a neck-down far from everything: the local rules hold, and change nothing)
      Locals l = new Locals();
      l.necks.put(l.area("far", Geo.box(25, 16, 29, 19), null), 0.1);
      l.prepare(0.5);
      b.rules.locals = l;
    }
    Design d = new Design("t", b, "um", 10);
    d.netIds.put("A", A);
    d.netIds.put("B", B);
    return d;
  }

  /** A wire of a session: millimetres. */
  private static String wire(String layer, double width, double... p) {
    StringBuilder s = new StringBuilder("(wire (path " + layer + " " + u(width));
    for (double c : p) {
      s.append(' ').append(u(c));
    }
    return s.append("))").toString();
  }

  private static String via(double x, double y) {
    return "(via \"Via_600:300_um\" " + u(x) + " " + u(y) + ")";
  }

  private static long u(double mm) {
    return Math.round(mm * 10000);
  }

  private static String net(String name, String... items) {
    return "(net " + name + " " + String.join(" ", items) + ")";
  }

  private Check.Measured measure(Design d, String... nets) throws IOException {
    Path ses = dir.resolve("t.ses");
    Files.writeString(
        ses,
        "(session t (routes (resolution um 10) (library_out (padstack \"Via_600:300_um\" (shape (circle F.Cu 6000))"
            + " (shape (circle B.Cu 6000)))) (network_out " + String.join(" ", nets) + ")))");
    return Check.measure(d, ses.toString(), null, EDGE);
  }

  /** The same with and without local rules: the two ways of measuring. */
  private void both(BiConsumer<Boolean, Design> test) {
    for (boolean local : new boolean[] {false, true}) {
      Design d = design(local);
      assertEquals(local, d.board.rules.local());
      test.accept(local, d);
    }
  }

  private Check.Measured of(Design d, String... nets) {
    try {
      return measure(d, nets);
    } catch (IOException e) {
      throw new java.io.UncheckedIOException(e);
    }
  }

  @Test
  void twoTracesAreMeasuredEdgeToEdge() {
    both((local, d) -> {
      Check.Measured m = of(d, net("A", wire("F.Cu", 0.2, 5, 5, 15, 5)), net("B", wire("F.Cu", 0.4, 5, 5.6, 15, 5.6)));
      assertEquals(0.3, m.trackToTrack, EPS);
      assertEquals(0, m.crossings);
      assertEquals(2, m.traces);
      assertTrue(m.ok(), "local " + local);
      assertTrue(m.where.get("trace-trace").startsWith("A and B on F.Cu at ("), m.where.toString());
      assertEquals("", Check.whereSaid(m));
    });
  }

  @Test
  void tracesTooCloseOrCrossingFail() {
    both((local, d) -> {
      Check.Measured m = of(d, net("A", wire("F.Cu", 0.2, 5, 5, 15, 5)), net("B", wire("F.Cu", 0.2, 5, 5.3, 15, 5.3)));
      assertEquals(0.1, m.trackToTrack, EPS);
      assertFalse(m.ok());
      assertTrue(Check.whereSaid(m).startsWith(" [trace-trace: A and B on F.Cu"), Check.whereSaid(m));
      m = of(d, net("A", wire("F.Cu", 0.2, 5, 5, 15, 5)), net("B", wire("F.Cu", 0.2, 10, 2, 10, 8)));
      assertEquals(1, m.crossings);
      assertEquals(-0.2, m.trackToTrack, EPS);
      assertFalse(m.ok());
    });
  }

  @Test
  void tracesOfOneNetOrOfTwoLayersAreNotHeldApart() {
    both((local, d) -> {
      Check.Measured m = of(d, net("A", wire("F.Cu", 0.2, 5, 5, 15, 5), wire("F.Cu", 0.2, 5, 5.1, 15, 5.1)),
          net("B", wire("B.Cu", 0.2, 5, 5, 15, 5)));
      assertTrue(Double.isInfinite(m.trackToTrack), "" + m.trackToTrack);
      assertTrue(m.ok());
    });
  }

  @Test
  void aTraceAgainstAPadOfAnotherNet() {
    both((local, d) -> {
      d.board.pads.add(Pad.rect(0, 10, 10, 1, 1, B, 0, "B1", Set.of(0)));
      Check.Measured m = of(d, net("A", wire("F.Cu", 0.2, 5, 11, 15, 11)));
      assertEquals(0.4, m.trackToPad, EPS);
      assertTrue(m.ok());
      assertTrue(m.where.get("trace-pad").startsWith("A and B on F.Cu"), m.where.toString());
      m = of(d, net("A", wire("F.Cu", 0.2, 5, 10.7, 15, 10.7)));
      assertEquals(0.1, m.trackToPad, EPS);
      assertFalse(m.ok());
      assertTrue(Check.whereSaid(m).startsWith(" [trace-pad: A and B"), Check.whereSaid(m));
      // its own net's pad, and a pad on the other layer only
      assertTrue(Double.isInfinite(of(d, net("B", wire("F.Cu", 0.2, 5, 10.7, 15, 10.7))).trackToPad));
      assertTrue(Double.isInfinite(of(d, net("A", wire("B.Cu", 0.2, 5, 10, 15, 10))).trackToPad));
    });
  }

  @Test
  void aRoundPadIsMeasuredRound() {
    both((local, d) -> {
      d.board.pads.add(Pad.circle(0, 10, 10, 0.5, B));
      // the corner of the trace's line is (0.7, 0.7) from the centre: 0.990 from it, not from a square's corner
      Check.Measured m = of(d, net("A", wire("F.Cu", 0.2, 10.7, 10.7, 12, 12)));
      assertEquals(Math.hypot(0.7, 0.7) - 0.5 - 0.1, m.trackToPad, 1e-3);
    });
  }

  @Test
  void whatAPadAsksBeyondTheRuleCountsAgainstTheGap() {
    both((local, d) -> {
      Pad p = Pad.rect(0, 10, 10, 1, 1, B, 0, "B1", Set.of(0));
      p.clearance = 0.5;
      d.board.pads.add(p);
      Check.Measured m = of(d, net("A", wire("F.Cu", 0.2, 5, 11, 15, 11)));
      assertEquals(0.4 - 0.3, m.trackToPad, EPS);
      assertFalse(m.ok());
      // a clearance of its own in its file stands in place of the classes', also where it is less
      p.clearance = 0.0;
      p.override = 0.05;
      m = of(d, net("A", wire("F.Cu", 0.2, 5, 10.7, 15, 10.7)));
      assertEquals(0.1 + (CL - 0.05), m.trackToPad, EPS);
      assertTrue(m.ok());
    });
  }

  @Test
  void copperOfTheBoardCountsAsAPadDoesAndATieMayBeTouched() {
    both((local, d) -> {
      Obstacle text = new Obstacle(Geo.box(9.5, 9.5, 10.5, 10.5), -1, Set.of(0));
      text.copper = true;
      d.board.obstacles.add(text);
      Check.Measured m = of(d, net("A", wire("F.Cu", 0.2, 5, 10.7, 15, 10.7)));
      assertEquals(0.1, m.trackToPad, EPS);
      assertFalse(m.ok());
      assertTrue(m.where.get("trace-pad").startsWith("A and copper of no net"), m.where.toString());
      text.tied = Set.of(A);
      assertTrue(Double.isInfinite(of(d, net("A", wire("F.Cu", 0.2, 5, 10.7, 15, 10.7))).trackToPad));
      assertEquals(0.1, of(d, net("B", wire("F.Cu", 0.2, 5, 10.7, 15, 10.7))).trackToPad, EPS);
    });
  }

  @Test
  void theEdgeAndWhatIsOffTheBoard() {
    both((local, d) -> {
      Check.Measured m = of(d, net("A", wire("F.Cu", 0.2, 5, 1, 15, 1)));
      assertEquals(0.9, m.trackToEdge, EPS);
      assertEquals(0, m.outside);
      assertTrue(m.ok());
      m = of(d, net("A", wire("F.Cu", 0.2, 5, 0.3, 15, 0.3)));
      assertEquals(0.2, m.trackToEdge, EPS);
      assertFalse(m.ok());
      m = of(d, net("A", wire("F.Cu", 0.2, 35, 5, 40, 5), via(35, 10)));
      assertEquals(2, m.outside);
      assertFalse(m.ok());
      assertTrue(Check.viasSaid(m).contains("2 traces or vias off the board"), Check.viasSaid(m));
      assertTrue(Check.viasSaid(of(d, net("A", via(35, 10)))).contains("1 trace or via off"));
    });
  }

  @Test
  void aKeepoutIsNotEntered() {
    both((local, d) -> {
      d.board.addKeepout(List.of(new double[] {9, 9}, new double[] {11, 9}, new double[] {11, 11}, new double[] {9, 11}), Set.of(0));
      Check.Measured m = of(d, net("A", wire("F.Cu", 0.2, 5, 11.1, 15, 11.1)));
      assertEquals(0.0, m.trackToKeepout, EPS);
      assertTrue(m.ok(), "touching it is enough");
      m = of(d, net("A", wire("F.Cu", 0.2, 5, 11.05, 15, 11.05)));
      assertEquals(-0.05, m.trackToKeepout, EPS);
      assertFalse(m.ok());
      assertTrue(Double.isInfinite(of(d, net("A", wire("B.Cu", 0.2, 5, 10, 15, 10))).trackToKeepout));
      m = of(d, net("A", via(10, 11.2)));
      assertEquals(-0.1, m.viaToKeepout, EPS);
      assertFalse(m.ok());
      assertTrue(Check.viasSaid(m).contains("a via 0.1000 inside a keepout"), Check.viasSaid(m));
      d.board.obstacles.get(0).tracesOnly = true;
      assertTrue(Double.isInfinite(of(d, net("A", via(10, 11.2))).viaToKeepout));
    });
  }

  @Test
  void aViaAgainstPadsViasHolesAndTheEdge() {
    both((local, d) -> {
      d.board.pads.add(Pad.rect(0, 10, 10, 1, 1, B, 0, "B1", Set.of(0)));
      Check.Measured m = of(d, net("A", via(10, 11.2)));
      assertEquals(0.4, m.viaToPad, EPS);
      assertEquals(1, m.vias);
      assertTrue(m.ok(), "local " + local);
      assertTrue(m.where.get("via-pad").startsWith("A and B on "), m.where.toString());
      m = of(d, net("A", via(10, 10.9)));
      assertEquals(0.1, m.viaToPad, EPS);
      assertFalse(m.ok());
      assertTrue(Check.viasSaid(m).contains("a via 0.1000 from a pad"), Check.viasSaid(m));
      assertTrue(Check.whereSaid(m).startsWith(" [via-pad: "), Check.whereSaid(m));
      assertTrue(Double.isInfinite(of(d, net("B", via(10, 10.9))).viaToPad));
      m = of(d, net("A", via(5, 5)), net("B", via(5.7, 5)));
      assertEquals(0.1, m.viaToVia, EPS);
      assertEquals(0.4, m.holeToHole, EPS);
      assertFalse(m.ok());
      m = of(d, net("A", via(20, 5), via(20.5, 5)));
      assertTrue(Double.isInfinite(m.viaToVia));
      assertEquals(0.2, m.holeToHole, EPS);
      assertFalse(m.ok(), "the holes of one net's vias too");
      m = of(d, net("A", via(20, 0.5)));
      assertEquals(0.2, m.viaToEdge, EPS);
      assertFalse(m.ok());
      assertTrue(Check.viasSaid(m).contains("a via 0.2000 from the edge"), Check.viasSaid(m));
    });
  }

  @Test
  void aViaAgainstTheHolesTheBoardHas() {
    both((local, d) -> {
      d.holes.add(new double[] {5, 5, 1.0});
      Check.Measured m = of(d, net("A", via(5.85, 5)));
      assertEquals(0.2, m.holeToHole, EPS);
      assertFalse(m.ok());
      assertTrue(Double.isInfinite(of(d, net("A", via(5, 5))).holeToHole), "a kept via the session has too");
    });
  }

  @Test
  void noViaInAnAreaThatForbidsThem() {
    both((local, d) -> {
      d.board.viaKeepouts.add(Geo.box(9, 9, 11, 11));
      assertEquals(1, of(d, net("A", via(11.2, 10))).viasInKeepout);
      assertFalse(of(d, net("A", via(11.2, 10))).ok());
      assertEquals(0, of(d, net("A", via(11.4, 10))).viasInKeepout);
    });
  }

  @Test
  void aTraceNarrowerThanItsNetAsks() {
    both((local, d) -> {
      Check.Measured m = of(d, net("A", wire("F.Cu", 0.15, 5, 5, 15, 5)), net("B", wire("F.Cu", 0.3, 5, 8, 15, 8)));
      assertEquals(List.of("A"), m.wrongWidth);
      assertEquals(Set.of(0.15), m.widths.get("A"));
      assertFalse(m.ok());
      // down to the board's narrowest, where it has one (the neck of the local rules is elsewhere)
      d.board.rules.minWidth = 0.15;
      m = of(d, net("A", wire("F.Cu", 0.15, 5, 5, 15, 5)));
      assertEquals(List.of(), m.wrongWidth);
      assertEquals(List.of("A"), of(d, net("A", wire("F.Cu", 0.14, 5, 5, 15, 5))).wrongWidth);
    });
  }

  @Test
  void aTraceOnALayerClosedToItsNet() {
    both((local, d) -> {
      d.board.rules.netClosed.put(A, Set.of(1));
      Check.Measured m = of(d, net("A", wire("B.Cu", 0.2, 5, 5, 15, 5)), net("B", wire("B.Cu", 0.2, 5, 8, 15, 8)));
      assertEquals(Set.of("A"), m.closedLayer);
      assertFalse(m.ok());
      assertTrue(Check.viasSaid(m).contains("closes to them: A"), Check.viasSaid(m));
    });
  }

  /** Every measure fails the session when it is short by more than the tolerance, and not before. */
  @Test
  void eachMeasureCanFailIt() {
    List<BiConsumer<Check.Measured, Double>> short_ = List.of(
        (m, by) -> m.trackToPad = CL - by,
        (m, by) -> m.trackToTrack = CL - by,
        (m, by) -> m.trackToEdge = EDGE - by,
        (m, by) -> m.trackToKeepout = -by,
        (m, by) -> m.viaToVia = CL - by,
        (m, by) -> m.holeToHole = 0.25 - by,
        (m, by) -> m.viaToPad = CL - by,
        (m, by) -> m.viaToEdge = EDGE - by,
        (m, by) -> m.viaToKeepout = -by);
    for (int i = 0; i < short_.size(); i++) {
      Check.Measured m = new Check.Measured(CL, EDGE);
      m.requiredHoles = 0.25;
      short_.get(i).accept(m, Check.TOLERANCE - 1e-5);
      assertTrue(m.ok(), "measure " + i);
      short_.get(i).accept(m, Check.TOLERANCE + 1e-5);
      assertFalse(m.ok(), "measure " + i);
    }
  }

  @Test
  void aNameWithALineBreakIsTheDesignsAgain() {
    Design d = design(false);
    d.netIds.put("C\nD", 3);
    Check.Session s = new Check.Session(
        List.of(new Check.Wire(Ses.oneLine("C\nD"), "F.Cu", 0.2, List.of(new double[] {1, 1}, new double[] {2, 1}))),
        List.of(new Check.Via(Ses.oneLine("C\nD"), 3, 3, 0.5, 0.2)));
    Check.Session named = Check.named(s, d);
    assertEquals("C\nD", named.wires().get(0).net());
    assertEquals("C\nD", named.vias().get(0).net());
    assertEquals(0.5, named.vias().get(0).diameter());
    assertEquals(0.2, named.vias().get(0).drill());
  }

  @Test
  void theProjectsMinimums() throws IOException {
    Path pro = dir.resolve("p.kicad_pro");
    Files.writeString(pro, "{\"board\":{\"design_settings\":{\"rules\":{\"min_copper_edge_clearance\":0.4,"
        + "\"min_hole_clearance\":0.25,\"min_clearance\":0.1,\"min_track_width\":\"0.15\"}}}}");
    assertEquals(Map.of("edge_clearance", 0.4, "hole_clearance", 0.25, "min_clearance", 0.1, "min_track_width", 0.15),
        Check.kicadProjectRules(pro.toString()));
    Files.writeString(pro, "{\"board\":{\"design_settings\":{\"rules\":{}}}}");
    assertEquals(new LinkedHashSet<>(List.of(0.0)), new LinkedHashSet<>(Check.kicadProjectRules(pro.toString()).values()));
  }

  private static final double MARGIN = 0.01;

  /** The design with a margin in its clearances, as the router has it, and a class of net A asking 0.5. */
  private static void classes(Design d) {
    d.board.rules.margin = MARGIN;
    d.board.rules.clearance = CL + MARGIN;
    d.board.rules.netClearance.put(A, 0.5 + MARGIN);
  }

  /** Measured as the callers do: against the rule without the margin. */
  private Check.Measured ruled(Design d, String... nets) {
    try {
      measure(d, nets);
      return Check.measure(d, dir.resolve("t.ses").toString(), CL, EDGE);
    } catch (IOException e) {
      throw new java.io.UncheckedIOException(e);
    }
  }

  @Test
  void whatAClassAsksCountsBetweenTracesViasAndPads() {
    for (int classed = A; classed <= B; classed++) { // (either of the two has it)
      int with = classed;
      both((local, d) -> {
        classes(d);
        d.board.rules.netClearance.clear();
        d.board.rules.netClearance.put(with, 0.5 + MARGIN);
        d.board.pads.add(Pad.rect(0, 20, 10, 1, 1, B, 0, "B1", Set.of(0)));
        Check.Measured m = ruled(d, net("A", wire("F.Cu", 0.2, 5, 5, 15, 5)), net("B", wire("F.Cu", 0.2, 5, 5.5, 15, 5.5)));
        assertEquals(0.3 - 0.3, m.trackToTrack, EPS, "local " + local);
        m = ruled(d, net("A", wire("F.Cu", 0.2, 17, 11, 23, 11)));
        assertEquals(0.4 - 0.3, m.trackToPad, EPS);
        m = ruled(d, net("A", via(20, 11.2)));
        assertEquals(0.4 - 0.3, m.viaToPad, EPS);
        m = ruled(d, net("A", via(5, 15)), net("B", via(5.9, 15)));
        assertEquals(0.3 - 0.3, m.viaToVia, EPS);
      });
    }
  }

  /** A via of another size than the default: its size is its padstack's, and its hole's clearance is asked of it. */
  @Test
  void aViaOfItsOwnSize() {
    both((local, d) -> {
      d.board.rules.holeClearance = 0.6;
      d.board.pads.add(Pad.rect(0, 10, 10, 1, 1, B, 0, "B1", Set.of(0)));
      // 0.8 with a 0.4 drill: 0.6 from the hole is 0.4 from the copper, 0.2 more than the rule
      Check.Measured m = big(d, net("A", bigVia(10, 11.4)));
      assertEquals(0.5 - 0.2, m.viaToPad, EPS, "local " + local);
      // the pad's own clearance is the pad's: the hole still asks its own
      d.board.pads.get(0).override = 0.05;
      assertEquals(0.5 - 0.2, big(d, net("A", bigVia(10, 11.4))).viaToPad, EPS);
      assertEquals(0.5, big(d, net("A", bigVia(10, 0.9))).viaToEdge, EPS);
      assertEquals(0.6, big(d, net("A", bigVia(5, 5), bigVia(6, 5))).holeToHole, EPS);
      // a trace keeps what the via asks, from the via's round copper
      d.board.pads.clear();
      assertEquals(0.3 - 0.2, big(d, net("B", bigVia(10, 10)), net("A", wire("F.Cu", 0.2, 5, 10.8, 15, 10.8))).trackToPad, 1e-3);
    });
  }

  private static String bigVia(double x, double y) {
    return "(via \"Via_800:400_um\" " + u(x) + " " + u(y) + ")";
  }

  private Check.Measured big(Design d, String... nets) {
    try {
      Path ses = dir.resolve("big.ses");
      Files.writeString(ses, "(session t (routes (resolution um 10) (library_out (padstack \"Via_800:400_um\""
          + " (shape (circle F.Cu 8000)) (shape (circle B.Cu 8000)))) (network_out " + String.join(" ", nets) + ")))");
      return Check.measure(d, ses.toString(), null, EDGE);
    } catch (IOException e) {
      throw new java.io.UncheckedIOException(e);
    }
  }

  @Test
  void aPadsOwnClearanceRaisedByItsHoleOrMask() {
    both((local, d) -> {
      Pad p = Pad.rect(0, 10, 10, 1, 1, B, 0, "B1", Set.of(0));
      p.override = 0.05;
      p.clearance = 0.4;
      d.board.pads.add(p);
      assertEquals(0.4 - 0.2, of(d, net("A", wire("F.Cu", 0.2, 5, 11, 15, 11))).trackToPad, EPS, "local " + local);
    });
  }

  /** Wide traces and large vias are found however far apart their middles are. */
  @Test
  void wideCopperIsStillSeen() {
    both((local, d) -> {
      Check.Measured m = of(d, net("A", wire("F.Cu", 6, 5, 5, 15, 5)), net("B", wire("F.Cu", 5, 5, 10.6, 15, 10.6)));
      assertEquals(0.1, m.trackToTrack, EPS, "local " + local);
      d.board.pads.add(Pad.rect(0, 25, 10, 1, 1, B, 0, "B1", Set.of(0)));
      assertEquals(0.1, of(d, net("A", wire("F.Cu", 6, 20, 13.6, 29, 13.6))).trackToPad, EPS);
    });
  }

  @Test
  void anArcIsMeasuredAlongItsCurve() throws IOException {
    Design d = design(false);
    d.board.pads.add(Pad.circle(0, 10, 10, 0.5, B));
    // a quarter circle of radius 1.5 round the pad's centre
    Check.Measured m = measure(d, net("A", "(wire (qarc F.Cu 2000 115000 100000 100000 115000 100000 100000))"));
    assertEquals(1.5 - 0.5 - 0.1, m.trackToPad, 1e-3);
    Check.Wire w = Check.readSession(dir.resolve("t.ses").toString()).wires().get(0);
    assertTrue(w.points().size() > 45, "" + w.points().size());
    for (double[] p : w.points()) {
      assertEquals(1.5, Math.hypot(p[0] - 10, p[1] - 10), 1e-6);
    }
    assertEquals(10.0, w.centre()[0], EPS);
  }

  @Test
  void aViaTheBoardKeepsHasAHole() {
    both((local, d) -> {
      Obstacle kept = new Obstacle(Geo.box(4.7, 4.7, 5.3, 5.3), B, null);
      kept.viaDrill = 0.6;
      d.board.obstacles.add(kept);
      assertEquals(0.9 - (0.3 + 0.6) / 2, of(d, net("A", via(5.9, 5))).holeToHole, EPS, "local " + local);
    });
  }

  @Test
  void aViaIsCountedInAForbiddenAreaOnlyBeyondTheTolerance() {
    both((local, d) -> {
      d.board.viaKeepouts.add(Geo.box(9, 9, 11, 11));
      assertEquals(1, of(d, net("A", via(11.299, 10))).viasInKeepout);
      assertEquals(0, of(d, net("A", via(11.2997, 10))).viasInKeepout);
    });
  }

  /** Nothing is said of what stands at its rule, and what is short by the tolerance just passes. */
  @Test
  void atTheRuleNothingIsSaid() {
    Check.Measured m = new Check.Measured(CL, EDGE);
    m.viaToPad = CL;
    m.viaToEdge = EDGE;
    m.viaToKeepout = 0.0;
    m.trackToTrack = CL;
    m.trackToPad = CL;
    m.where.put("trace-trace", "x");
    m.where.put("trace-pad", "y");
    m.where.put("via-pad", "z");
    assertEquals("", Check.viasSaid(m));
    assertEquals("", Check.whereSaid(m));
    m.trackToPad = m.trackToTrack = m.viaToPad = m.viaToVia = CL - Check.TOLERANCE;
    m.trackToEdge = m.viaToEdge = EDGE - Check.TOLERANCE;
    m.trackToKeepout = m.viaToKeepout = -Check.TOLERANCE;
    m.requiredHoles = 0.25;
    m.holeToHole = 0.25 - Check.TOLERANCE;
    assertTrue(m.ok());
  }

  @Test
  void anEdgeCheckTheProjectIgnores() throws IOException {
    Path pro = dir.resolve("p.kicad_pro");
    Files.writeString(pro, "{\"board\":{\"design_settings\":{\"rules\":{\"min_copper_edge_clearance\":0.4},"
        + "\"rule_severities\":{\"copper_edge_clearance\":\"ignore\"}}}}");
    assertEquals(Kicad.IGNORED_EDGE, Check.kicadProjectRules(pro.toString()).get("edge_clearance"));
  }

  /** What holds of a later via is that via's, not what stands before it in the list of copper. */
  @Test
  void theSecondViaIsHeldToItsOwnRules() {
    both((local, d) -> {
      classes(d);
      d.board.pads.add(Pad.rect(0, 20, 10, 1, 1, B, 0, "B1", Set.of(0)));
      d.board.pads.add(Pad.rect(1, 2, 18, 1, 1, B, 0, "B2", Set.of(0))); // (the last pad: far from all vias)
      Check.Measured m = ruled(d, net("B", via(5, 5)), net("A", via(20, 11.2)));
      assertEquals(0.4 - 0.3, m.viaToPad, EPS, "local " + local);
      m = ruled(d, net("B", via(5, 5), via(15.9, 5)), net("A", via(15, 5)));
      assertEquals(0.3 - 0.3, m.viaToVia, EPS);
    });
    both((local, d) -> { // its own hole's clearance
      d.board.pads.add(Pad.rect(0, 20, 10, 1, 1, B, 0, "B1", Set.of(0)));
      d.board.pads.add(Pad.rect(1, 2, 18, 1, 1, B, 0, "B2", Set.of(0)));
      d.board.rules.holeClearance = 0.6;
      assertEquals(0.4 - 0.2, big(d, net("B", via(5, 5)), net("A", bigVia(20, 11.3))).viaToPad, EPS, "local " + local);
    });
  }

  @Test
  void theNearestPadIsTheOneMeasured() {
    both((local, d) -> {
      d.board.pads.add(Pad.rect(0, 10, 10, 1, 1, B, 0, "B1", Set.of(0)));
      d.board.pads.add(Pad.rect(1, 10, 12.4, 1, 1, B, 0, "B2", Set.of(0)));
      Check.Measured m = of(d, net("A", via(10, 11.1)));
      assertEquals(0.3, m.viaToPad, EPS, "local " + local);
    });
  }

  @Test
  void aPadsOwnClearanceHoldsAgainstAVia() {
    both((local, d) -> {
      Pad p = Pad.rect(0, 10, 10, 1, 1, B, 0, "B1", Set.of(0));
      p.override = 0.4;
      d.board.pads.add(p);
      assertEquals(0.4 - 0.2, of(d, net("A", via(10, 11.2))).viaToPad, EPS, "local " + local);
    });
  }

  /** Net number 0 is a net like any other. */
  @Test
  void fixedCopperOfTheFirstNetIsCopper() {
    both((local, d) -> {
      d.board.obstacles.add(new Obstacle(Geo.box(9.5, 9.5, 10.5, 10.5), 0, Set.of(0)));
      assertEquals(0.1, of(d, net("A", wire("F.Cu", 0.2, 5, 10.7, 15, 10.7))).trackToPad, EPS, "local " + local);
    });
  }
}
