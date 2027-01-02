package to.etc.rr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.LineString;
import to.etc.rr.board.Board;
import to.etc.rr.board.Locals;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pair;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;
import to.etc.rr.io.Design;
import to.etc.rr.io.Dsn;
import to.etc.rr.plan.Options;
import to.etc.rr.plan.PairNets;
import to.etc.rr.plan.Pairs;

/** Differential pairs routed as pairs ({@link PairNets}). */
class PairRoutingTest {
  @org.junit.jupiter.api.io.TempDir java.nio.file.Path tmp;

  /**
   * The pair D (nets 0 and 1, gap 0.2) from two pads at x = 5 to two at x = 25, front only, pads
   * 0.6 x 0.4 at y = 9.6 and 10.4 (P below); {@code swapped}: at x = 25 N is below. With {@code
   * wall} a keepout across the front at x = 15. A single net beside it (net 2, y = 4).
   */
  static Board pairBoard(boolean swapped, boolean wall) {
    Set<Integer> front = Set.of(0);
    Board board = Board.rectangle(30, 20, new Rules(0.2, 0.2), List.of("F.Cu", "B.Cu"));
    board.netNames.put(0, "D_P");
    board.netNames.put(1, "D_N");
    board.netNames.put(2, "S");
    board.pads.add(Pad.rect(0, 5, 9.6, 0.6, 0.4, 0, 0.0, "J1-1", front));
    board.pads.add(Pad.rect(1, 5, 10.4, 0.6, 0.4, 1, 0.0, "J1-2", front));
    board.pads.add(Pad.rect(2, 25, swapped ? 10.4 : 9.6, 0.6, 0.4, 0, 0.0, "U1-1", front));
    board.pads.add(Pad.rect(3, 25, swapped ? 9.6 : 10.4, 0.6, 0.4, 1, 0.0, "U1-2", front));
    board.pads.add(Pad.rect(4, 5, 4, 0.6, 0.4, 2, 0.0, "J1-3", front));
    board.pads.add(Pad.rect(5, 25, 4, 0.6, 0.4, 2, 0.0, "U1-3", front));
    if (wall) {
      board.addKeepout(
          RouterTest.pts(new double[] {14.5, 0}, new double[] {15.5, 0}, new double[] {15.5, 20}, new double[] {14.5, 20}),
          front);
    }
    board.pairs = new ArrayList<>(List.of(new Pair("D", 0, 1, 0.2, 0.2, Double.NaN, Map.of())));
    return board;
  }

  /**
   * A variant that fails while the pairs are laid is said in the result, though the routing it hands
   * on is the second stage's; so it has the exit status of its own.
   */
  @Test
  void aVariantThatFailsInThePairsStageIsSaid() {
    Options o = new Options();
    o.pairs = true;
    o.portfolio = 2;
    java.util.concurrent.atomic.AtomicBoolean died = new java.util.concurrent.atomic.AtomicBoolean();
    RoutingResult r =
        Router.routeBoard(
            pairBoard(false, false),
            Router.args()
                .options(o)
                .workers(2)
                .events(
                    e -> {
                      if (Integer.valueOf(1).equals(e.get("variant")) && !died.getAndSet(true)) {
                        throw new IllegalStateException("the second dies");
                      }
                    }));
    assertEquals(1, r.stats.dropped.size(), r.stats.dropped.toString());
    assertTrue(
        r.stats.dropped.get(0).startsWith("laying the pairs: variant 2 of 2 failed and is left out: "),
        r.stats.dropped.get(0));
    assertTrue(r.unrouted.isEmpty());
    to.etc.rr.io.Check.Measured clean = new to.etc.rr.io.Check.Measured(0.2, 0.2);
    assertEquals(5, to.etc.rr.cli.Notes.exit(r, clean));
  }

  static RoutingResult route(Board board) {
    Options o = new Options();
    o.pairs = true;
    return RouterTest.route(board, o);
  }

  /**
   * Every two traces of different nets on a layer are apart by the clearance at least, and none
   * comes nearer a pad of another net than that (the pads as given, not as routed).
   */
  static void assertApart(Board given, RoutingResult r) {
    Rules rules = given.rules;
    List<Integer> ids = new ArrayList<>(r.polylines.keySet());
    for (int i = 0; i < ids.size(); i++) {
      int a = ids.get(i);
      LineString la = Geo.line(r.polylines.get(a));
      int na = r.wireNet.get(a);
      for (int j = i + 1; j < ids.size(); j++) {
        int b = ids.get(j);
        if (!r.wireLayer.get(a).equals(r.wireLayer.get(b)) || na == r.wireNet.get(b)) {
          continue;
        }
        double gap = la.distance(Geo.line(r.polylines.get(b))) - rules.width(na) / 2.0 - rules.width(r.wireNet.get(b)) / 2.0;
        assertTrue(gap >= rules.clearance - 1e-6, "wires " + a + " and " + b + " " + gap + " apart");
      }
      for (Pad p : given.pads) {
        if (p.netId != na && p.on(r.wireLayer.get(a))) {
          double gap = la.distance(p.shape) - rules.width(na) / 2.0;
          assertTrue(gap >= rules.clearance - 1e-6, "wire " + a + " " + gap + " from pad " + p.name);
        }
      }
      for (Pad v : r.vias) {
        if (v.netId != na) {
          double gap = la.distance(v.shape) - rules.width(na) / 2.0;
          assertTrue(gap >= rules.clearance - 1e-6, "wire " + a + " " + gap + " from a via of net " + v.netId);
        }
      }
    }
  }

  /** On one layer: the pair is laid as a pair, its two traces at the gap nearly all the way, every clearance kept. */
  @Test
  void aPairIsRoutedAsAPair() {
    Board board = pairBoard(false, false);
    RoutingResult r = route(board);
    assertTrue(r.unrouted.isEmpty(), () -> "open " + r.unrouted);
    assertEquals(3, r.stats.connections); // (the pair's two and S)
    assertEquals(3, r.stats.routed);
    Pairs.Report rep = r.pairs.get(0);
    assertTrue(rep.routed());
    assertEquals("routed as a pair, laid alone first and kept", rep.how());
    assertTrue(r.pairsFailed.isEmpty(), () -> String.join("; ", r.pairsFailed));
    assertFalse(r.stopped);
    assertTrue(rep.share() > 0.9, () -> "coupled " + rep.share());
    assertTrue(rep.differ() < 0.05, () -> "skew " + rep.differ());
    assertApart(board, r);
    // each net's trace runs from its pad to its pad
    for (int net : List.of(0, 1)) {
      List<double[]> ends = new ArrayList<>();
      for (var e : r.polylines.entrySet()) {
        if (r.wireNet.get(e.getKey()) == net) {
          ends.add(e.getValue().get(0));
          ends.add(e.getValue().get(e.getValue().size() - 1));
        }
      }
      for (Pad p : board.pads) {
        if (p.netId == net) {
          assertTrue(ends.stream().anyMatch(q -> RouterTest.dist(q, p.centre()) < 1e-6), "no trace ends on " + p.name);
        }
      }
    }
    assertTrue(r.stats.paired.startsWith("1 differential pair routed as pairs"), r.stats.paired);
  }

  /** Across a wall on the front: the pair changes layer through two vias side by side, and back. */
  @Test
  void aPairChangesLayerThroughAPairOfVias() {
    Board board = pairBoard(false, true);
    RoutingResult r = route(board);
    assertTrue(
        r.unrouted.isEmpty(),
        () -> "open " + r.unrouted + " " + r.connections.get(r.unrouted.get(0)).netId + " " + r.stats.paired + " " + r.pairs + " why " + r.why);
    Pairs.Report rep = r.pairs.get(0);
    assertTrue(rep.routed());
    assertEquals(rep.p().vias(), rep.n().vias());
    assertTrue(rep.p().vias() >= 2);
    assertEquals(List.of(0, 1), rep.p().layers());
    assertTrue(rep.share() > 0.7, () -> "coupled " + rep.share());
    assertApart(board, r);
  }

  /**
   * At x = 25 N is where P would arrive: going straight the two would cross. Each end faces the side
   * that keeps P on the left (no swap of P and N), so with no vias the wide route must turn round
   * its own end, tighter than the pair's pitch, or arrive from the wrong side: its sides cannot be
   * laid. The pair is left open, both nets, and said why.
   */
  @Test
  void aPairWhoseNetsWouldCrossIsLeftOpen() {
    Board board = pairBoard(true, false);
    Options o = new Options();
    o.pairs = true;
    o.pairsAlone = false; // (the routing of the pairs among the rest: the stop is below)
    o.vias = false;
    RoutingResult r = RouterTest.route(board, o);
    Pairs.Report rep = r.pairs.get(0);
    assertFalse(rep.routed());
    assertTrue(rep.how().endsWith(": left open"), rep.how());
    assertEquals(3, r.stats.connections);
    assertEquals(1, r.stats.routed); // (the single net S)
    for (int net : r.wireNet.values()) {
      assertTrue(net == 2);
    }
  }

  /**
   * T108: the same among raced variants. The wide net is routed from end to end, but the pair is left open when it is
   * split: each variant's key counts it as open, so that one that lays it would be kept before it, and none is complete.
   */
  @Test
  void aCrossedPairCountsAsOpenInTheRace() {
    Board board = pairBoard(true, false);
    Options o = new Options();
    o.pairs = true;
    o.pairsAlone = false;
    o.vias = false;
    o.portfolio = 2;
    RoutingResult r = RouterTest.route(board, o);
    assertEquals(2, r.stats.race.size());
    for (var v : r.stats.race) {
      assertEquals(1, v.key().open(), v.key()::toString);
      assertTrue(v.left().isEmpty(), "the wide net is not routed: this board tests nothing"); // (no connection is open: only the crossing is)
    }
    // a pair that can be laid counts as it did
    RoutingResult laid = RouterTest.route(pairBoard(false, false), o);
    for (var v : laid.stats.race) {
      assertTrue(v.key().complete(), v.key()::toString);
    }
  }

  /**
   * The same with P and N allowed to change places at a connector ({@code -Dwe.pairs.swap}): the
   * pair is laid, P's trace on the connector J1's N pin, and the report says to swap them there.
   */
  @Test
  void aPairWhoseNetsWouldCrossIsSwappedAtItsConnectorWhenAllowed() {
    boolean was = PairNets.SWAP;
    PairNets.SWAP = true;
    try {
      Board board = pairBoard(true, false);
      Options o = new Options();
      o.pairs = true;
      o.vias = false;
      RoutingResult r = RouterTest.route(board, o);
      Pairs.Report rep = r.pairs.get(0);
      assertTrue(rep.routed(), rep.how());
      assertTrue(rep.how().contains("P and N swapped at J1"), rep.how());
      // P's trace ends on J1-2 (5, 10.4), N's on J1-1 (5, 9.6)
      boolean pOnN = false;
      boolean nOnP = false;
      for (var e : r.polylines.entrySet()) {
        int net = r.wireNet.get(e.getKey());
        for (double[] q : List.of(e.getValue().get(0), e.getValue().get(e.getValue().size() - 1))) {
          if (Math.hypot(q[0] - 5, q[1] - 10.4) < 0.3) {
            pOnN |= net == 0;
            assertTrue(net != 1, "N's trace on its own pin at the connector");
          }
          if (Math.hypot(q[0] - 5, q[1] - 9.6) < 0.3) {
            nOnP |= net == 1;
            assertTrue(net != 0, "P's trace on its own pin at the connector");
          }
        }
      }
      assertTrue(pOnN && nOnP);
    } finally {
      PairNets.SWAP = was;
    }
  }

  /**
   * The pair's class asks 0.2 mm, the board 0.15 (mainboard: DiffPair-100 and kicad_default). Two
   * blocks across the board leave a gap of 0.95 mm at x = 15: room for the wide trace (0.6) at
   * 0.15 a side, not at 0.2. Whatever is laid keeps the class's 0.2 from them.
   */
  @Test
  void aPairKeepsItsClassClearanceNotTheBoards() {
    Board board = pairBoard(false, false);
    board.rules.clearance = 0.15;
    board.rules.netClearance.put(0, 0.2);
    board.rules.netClearance.put(1, 0.2);
    board.pads.add(Pad.rect(6, 15, 9.525 / 2.0, 1.0, 9.525, -1, 0.0, "B1-1", Set.of(0)));
    board.pads.add(Pad.rect(7, 15, 10.475 + 9.525 / 2.0, 1.0, 9.525, -1, 0.0, "B1-2", Set.of(0)));
    Options o = new Options();
    o.pairs = true;
    o.vias = false;
    RoutingResult r = RouterTest.route(board, o);
    for (var e : r.polylines.entrySet()) {
      int net = r.wireNet.get(e.getKey());
      if (net != 0 && net != 1) {
        continue;
      }
      LineString l = Geo.line(e.getValue());
      for (int k = 6; k <= 7; k++) {
        double gap = l.distance(board.pads.get(k).shape) - board.rules.width(net) / 2.0;
        assertTrue(gap >= 0.2 - 1e-6, "net " + net + " " + gap + " from " + board.pads.get(k).name + "; " + r.pairs.get(0).how());
      }
    }
  }

  /**
   * The same gap between two holes (copper obstacles of no net that ask 0.2 mm themselves, as a
   * connector's locating holes ask the hole clearance) on a board of 0.15, the pair's class 0.15
   * too: whatever is laid keeps the holes' 0.2.
   */
  @Test
  void aPairKeepsAHolesClearance() {
    Board board = pairBoard(false, false);
    board.rules.clearance = 0.15;
    board.rules.netClearance.put(0, 0.2);
    board.rules.netClearance.put(1, 0.2);
    List<org.locationtech.jts.geom.Polygon> holes = List.of(
        Geo.box(14.5, 0, 15.5, 9.525),
        Geo.box(14.5, 10.475, 15.5, 20));
    for (var h : holes) {
      Obstacle ob = new Obstacle(h, -1, null);
      ob.clearance = 0.2;
      ob.copper = true;
      board.obstacles.add(ob);
    }
    Options o = new Options();
    o.pairs = true;
    o.vias = false;
    RoutingResult r = RouterTest.route(board, o);
    for (var e : r.polylines.entrySet()) {
      int net = r.wireNet.get(e.getKey());
      if (net != 0 && net != 1) {
        continue;
      }
      LineString l = Geo.line(e.getValue());
      for (var h : holes) {
        double gap = l.distance(h) - board.rules.width(net) / 2.0;
        assertTrue(gap >= 0.2 - 1e-6, "net " + net + " " + gap + " from a hole; " + r.pairs.get(0).how());
      }
    }
  }

  /**
   * The via's ring is narrower than the hole clearance less the clearance (ring 0.15, hole clearance
   * 0.45, clearance 0.2: the via asks 0.3 of foreign copper): across the wall a side of the pair
   * keeps that from the other side's via, not the pair's own clearance. (Glasgow with its designers'
   * via of 0.3 / 0.2: a side passed the other side's via 6 um too near.)
   */
  @Test
  void aPairsSideKeepsWhatTheOtherSidesViaAsks() {
    Board board = pairBoard(false, true);
    board.rules.holeClearance = 0.45;
    board.rules.viaClearance = 0.45 - (board.rules.viaDiameter - board.rules.viaDrill) / 2.0;
    PairNets.Joined j = PairNets.join(board);
    assertEquals(1, j.fats().size());
    PairNets.Fat f = j.fats().get(0);
    assertEquals(0.3, f.viaClear(), 1e-9);
    assertTrue(2.0 * f.viaHalf() >= f.viaD() + 0.3, () -> "the two vias " + 2.0 * f.viaHalf() + " apart");
    RoutingResult r = route(board);
    Pairs.Report rep = r.pairs.get(0);
    assertTrue(rep.routed(), rep.how());
    assertTrue(rep.p().vias() >= 2);
    for (Pad v : r.vias) {
      if (v.netId != 0 && v.netId != 1) {
        continue;
      }
      for (var e : r.polylines.entrySet()) {
        int net = r.wireNet.get(e.getKey());
        if (net == 1 - v.netId) {
          double gap = Geo.line(e.getValue()).distance(v.shape) - board.rules.width(net) / 2.0;
          assertTrue(gap >= 0.3 - 1e-6, "net " + net + " comes " + gap + " from the other side's via");
        }
      }
    }
  }

  /**
   * A pair whose pads are not side by side is not a pair the router lays as one: its two nets are
   * routed as two loose nets, and the run has failed, saying which pair, where and why (T8).
   */
  @Test
  void aPairThatCannotBeLaidAsOneIsRoutedAsTwoNetsAndTheRunFails() {
    Board board = pairBoard(false, false);
    // N's pad at x = 25 moved far from P's (9 mm: a port is no use there either)
    board.pads.set(3, Pad.rect(3, 25, 19, 0.6, 0.4, 1, 0.0, "U1-2", Set.of(0)));
    RoutingResult r = route(board);
    Pairs.Report rep = r.pairs.get(0);
    assertTrue(rep.routed());
    assertTrue(rep.how().startsWith("routed as two loose nets, the run has failed: U1-1 and U1-2 are "), rep.how());
    assertEquals(3, r.stats.connections);
    assertEquals(3, r.stats.routed);
    assertFalse(r.stopped);
    assertEquals(1, r.pairsFailed.size());
    assertTrue(
        r.pairsFailed.get(0).startsWith("D (P J1-1, U1-1; N J1-2, U1-2): not a pair the router lays as one, routed as two loose nets: U1-1 and U1-2 are "),
        r.pairsFailed.get(0));
    // where its trouble is, for its note: between the two pads its reason names, which come first
    PairTrouble t = r.pairTroubles.get(0);
    assertEquals(List.of("U1-1", "U1-2"), t.pads().subList(0, 2));
    assertEquals(4, t.pads().size());
    assertEquals(25.0, t.x(), 1e-6);
    double[] far = board.pads.get(2).centre();
    assertEquals((far[1] + 19.0) / 2.0, t.y(), 1e-6);
    assertEquals(-1, t.layer());
    assertTrue(t.advice().contains("bring those pads together"), t.advice());
    assertPicture(t);
    // the routing of the pairs among the rest leaves it out and reports it
    Options o = new Options();
    o.pairs = true;
    o.pairsAlone = false;
    RoutingResult among = RouterTest.route(board, o);
    assertTrue(among.pairs.get(0).how().startsWith("not routed: U1-1 and U1-2 are "), among.pairs.get(0).how());
    assertEquals(1, among.stats.routed);
    PairNets.Joined loose = PairNets.join(board, true);
    assertTrue(loose.fats().isEmpty() && loose.left().size() == 1);
    assertTrue(loose.board() == board); // (nothing to change: the two nets routed as any two)
  }

  /**
   * A pair too short to be laid (its far end on the back, 1 mm away: no room for a pair of vias
   * between the two ways out), all its pads within {@code pairs.short} of each other: its two nets
   * are routed as two loose nets, and its report says so with a warning; the run does not fail for it.
   */
  @Test
  void aPairTooShortToBeLaidIsRoutedAsTwoNetsWithAWarning() {
    Board board = pairBoard(false, false);
    Set<Integer> back = Set.of(1);
    board.pads.set(2, Pad.rect(2, 6, 9.6, 0.6, 0.4, 0, 0.0, "U1-1", back));
    board.pads.set(3, Pad.rect(3, 6, 10.4, 0.6, 0.4, 1, 0.0, "U1-2", back));
    RoutingResult r = route(board);
    Pairs.Report rep = r.pairs.get(0);
    assertTrue(rep.how().startsWith("routed as two loose nets, a warning: a pair this short (its pads within "), rep.how());
    assertEquals(3, r.stats.connections);
    assertEquals(3, r.stats.routed);
    // a warning, not a failure (the user, 2026-12-16: "Make short pairs just a warning")
    assertTrue(r.pairsFailed.isEmpty(), () -> r.pairsFailed.toString());
    assertEquals(1, r.pairsShort.size());
    assertTrue(r.pairsShort.get(0).startsWith("D (P "), r.pairsShort.get(0));
    assertFalse(r.stopped);
  }

  /**
   * T8, the pairs laid first: a pair that is tried and cannot be laid (P and N would cross at an
   * end, on one layer) stops the run after the pairs. Nothing is routed then, not even the single
   * net S, and the message names the pair, its ends and why. With the stop off the rest is routed
   * all the same, the pair as two loose nets, and the run has failed.
   */
  @Test
  void aPairThatCannotBeLaidStopsTheRun() {
    Board board = pairBoard(true, false);
    Options o = new Options();
    o.pairs = true;
    o.vias = false;
    RoutingResult r = RouterTest.route(board, o);
    assertTrue(r.stopped);
    assertTrue(r.polylines.isEmpty() && r.vias.isEmpty(), () -> "copper " + r.wireNet.values());
    assertEquals(1, r.pairsFailed.size());
    assertTrue(
        r.pairsFailed.get(0).startsWith("D (P J1-1, U1-1; N J1-2, U1-2): not laid as a pair: P and N would cross at an end: left open"),
        r.pairsFailed.get(0));
    assertEquals(1, r.pairTroubles.size());
    assertPicture(r.pairTroubles.get(0));
    // what is said of it: the pairs counted, not the connections, and that the rest was not tried
    assertEquals("0 of 1 differential pairs laid, nothing else routed", r.stoppedHead());
    assertTrue(r.stoppedWhy().startsWith("Routing stopped after the differential pairs, because the only one could not be laid."), r.stoppedWhy());
    o.pairsStop = false;
    RoutingResult on = RouterTest.route(board, o);
    assertFalse(on.stopped);
    assertEquals(1, on.pairsFailed.size());
    assertTrue(on.pairsFailed.get(0).endsWith("; routed as two loose nets (-Dwe.pairs.stop=false)"), on.pairsFailed.get(0));
    assertTrue(on.wireNet.containsValue(2)); // (S is routed)
  }

  /** The picture can be read as XML and has only what a reader of plain shapes knows: no text, no clipping, no groups of its own. */
  private static void assertPicture(PairTrouble t) {
    assertTrue(t.picture() != null, t::said);
    try {
      var doc = javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder()
          .parse(new java.io.ByteArrayInputStream(t.picture().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
      var all = doc.getDocumentElement().getElementsByTagName("*");
      Set<String> kinds = new java.util.TreeSet<>();
      for (int i = 0; i < all.getLength(); i++) {
        kinds.add(all.item(i).getNodeName());
      }
      assertTrue(Set.of("path", "rect", "circle").containsAll(kinds), kinds::toString);
      assertFalse(t.picture().contains("NaN") || t.picture().contains("Infinity"), "a number that is none");
    } catch (Exception e) {
      throw new AssertionError(e);
    }
  }

  /**
   * T102: a wall across the board with one gap too narrow for the pair: the pair's note has the gap's place and layer, its
   * advice says the gap is too narrow even when empty.
   */
  @Test
  void aPairShutOutByANarrowGapIsShownAtTheGap() {
    Board board = pairBoard(false, false);
    for (double[] y : new double[][] {{0.0, 9.85}, {10.15, 20.0}}) {
      board.addKeepout(
          RouterTest.pts(new double[] {14.5, y[0]}, new double[] {15.5, y[0]}, new double[] {15.5, y[1]}, new double[] {14.5, y[1]}), Set.of(0, 1));
    }
    RoutingResult r = route(board);
    assertTrue(r.stopped);
    PairTrouble t = r.pairTroubles.get(0);
    assertEquals(15.0, t.x(), 1.0, t::said); // (the first gate too narrow is at its mouth)
    assertEquals(10.0, t.y(), 0.6, t::said);
    assertTrue(t.layer() >= 0, t::said);
    assertTrue(t.advice().contains("too narrow for the pair even when empty"), t.advice());
    assertPicture(t);
  }

  /** A board without a KiCad project beside it gives its pairs no width, gap or skew limit: the picture is drawn all the same. */
  @Test
  void aPairWithoutAWidthOfItsOwnHasItsPicture() {
    Board board = pairBoard(true, false);
    var p = board.pairs.get(0);
    board.pairs = new ArrayList<>(List.of(new to.etc.rr.board.Pair(p.name(), p.p(), p.n(), Double.NaN, Double.NaN, Double.NaN, Map.of())));
    Options o = new Options();
    o.pairs = true;
    o.vias = false;
    RoutingResult r = RouterTest.route(board, o);
    assertTrue(r.stopped);
    assertPicture(r.pairTroubles.get(0));
  }

  /** The words under the picture name pads of other nets: those are found, so that the picture can show which they are. */
  @Test
  void thePadsTheWordsNameAreShown() {
    Board board = pairBoard(false, false);
    int id = 1000;
    for (String name : new String[] {"C1-1", "C1-2", "C1-12", "C2-1"}) {
      board.pads.add(new to.etc.rr.board.Pad(++id, 7, board.pads.get(0).shape, name, Set.of(0)));
    }
    var pair = board.pairs.get(0);
    assertEquals(List.of("C1-1"), told(board, pair, "C1-1 lies in the way out of J1-1 and J1-2."));
    assertEquals(List.of("C1-2", "C2-1"), told(board, pair, "It has to pass on F.Cu between C2-1 and C1-2, at the pink arrow."));
    assertEquals(List.of("C1-1", "C1-12"), told(board, pair, "beside C1-1/12."));
    assertEquals(List.of(), told(board, pair, "No way was found that has room for it."));
  }

  private static List<String> told(Board board, to.etc.rr.board.Pair pair, String words) {
    return to.etc.rr.viz.PairPicture.told(board, pair, words, 0.0, 0.0).stream().map(q -> q.name).toList();
  }

  /** A pair that a rule keeps on one layer is told so first, with what would help; one that has a layer to go to is not. */
  @Test
  void aPairKeptOnOneLayerByARuleIsToldSo() {
    Board board = pairBoard(false, true); // (a wall across the front: by B.Cu it would pass)
    for (int net : new int[] {0, 1}) {
      board.rules.netClosed.put(net, new java.util.TreeSet<>(Set.of(1)));
    }
    RoutingResult r = route(board);
    assertTrue(r.stopped);
    String advice = r.pairTroubles.get(0).advice();
    assertTrue(advice.startsWith("A rule of the board keeps this pair on F.Cu, so it cannot get past what is in its way there by a via: allow it another layer"), advice);
    assertEquals("", PairTrouble.oneLayer(pairBoard(false, true), board.pairs.get(0)));
  }

  /** A pad's name is found in a reason only as a word of its own. */
  @Test
  void aPadIsNamedOnlyByItsWholeName() {
    assertTrue(PairTrouble.names("U1-A14 and U1-C14 lie deep", "U1-A14"));
    assertFalse(PairTrouble.names("U1-A14 and U1-C14 lie deep", "U1-A1"));
    assertFalse(PairTrouble.names("LU1-A14 lies deep", "U1-A14"));
  }

  /**
   * T8: a kept trace is held to an area's rule only where it is in the area, as KiCad checks its
   * tracks one by one. On the mainboard a pair necks down to 0.1 mm with 0.1 mm clearance in
   * NECK_U1 and keeps its class's 0.2 mm outside it. A kept trace of a pair from inside the area to
   * 15 mm outside it is locked copper a segment at a time: the segment far outside asks 0.2 of
   * other copper. As one obstacle the whole trace would touch the area and ask only 0.1 along all
   * of it (the night of 2026-12-11: 299 clearance errors at the kept pairs).
   */
  @Test
  void aKeptTraceKeepsItsClassClearanceOutsideANeckArea() throws Exception {
    Design design = Dsn.readDsn("boards-large/omnibone-mainboard.dsn");
    Rules rules = design.board.rules;
    int pair = design.netIds.get("/mpu/ETH_TRD0_N");
    int plain = design.netIds.get("/+15");
    assertEquals(0.1, rules.widthIn(pair, 0, rules.maskAt(144, -140, 0)), 1e-9); // (in NECK_U1)
    assertEquals(0.205, rules.widthIn(pair, 0, rules.maskAt(144, -125, 0)), 1e-9); // (outside it)
    List<double[]> line = new ArrayList<>();
    for (int k = 0; k <= 15; k++) {
      line.add(new double[] {144, -140 + k});
    }
    List<Obstacle> kept = PairsFirst.Copper.trace(new PairsFirst.Run(line, 0.205), pair, 0);
    assertEquals(15, kept.size());
    Locals.Place far = rules.locals.placeOf(kept.get(kept.size() - 1).shape, 0);
    assertEquals(0.2, rules.pair(Rules.track(pair, 0, far.ownIn()), Rules.track(plain, 0, far.ownIn())), 1e-9);
    Locals.Place near = rules.locals.placeOf(kept.get(0).shape, 0);
    assertEquals(0.1, rules.pair(Rules.track(pair, 0, near.ownIn()), Rules.track(plain, 0, near.ownIn())), 1e-9);
    Locals.Place whole = rules.locals.placeOf(Dsn.pathCopper(line, 0.1025, false), 0);
    assertEquals(0.1, rules.pair(Rules.track(pair, 0, whole.ownIn()), Rules.track(plain, 0, whole.ownIn())), 1e-9);
  }

  /**
   * T8: a pair laid first from a port is kept at the width it was laid at. The traces from its port
   * to the other pads of its nets (here a protection diode's) are routed as lead nets, which only
   * stage 1's board knows; kept in stage 2's result they are drawn at their own width, not at the
   * board's default (the mainboard, 2026-12-11: PCIE_MPU_TX_P's lead at U1 drawn 0.2 where it was
   * laid 0.1, 0.05 mm from N's ball). The pair's nets are of a class 0.15 wide, the board's 0.2.
   */
  @Test
  void aPairLaidFirstFromAPortKeepsItsWidth() {
    Board board = pairBoard(false, false);
    board.pads.add(Pad.rect(6, 21, 6.5, 0.6, 0.4, 0, 0.0, "D1-1", Set.of(0)));
    board.pads.add(Pad.rect(7, 21, 13.5, 0.6, 0.4, 1, 0.0, "D2-1", Set.of(0)));
    board.pairs = new ArrayList<>(List.of(new Pair("D", 0, 1, 0.15, 0.2, Double.NaN, Map.of())));
    board.rules.netWidth.put(0, 0.15);
    board.rules.netWidth.put(1, 0.15);
    Options o = new Options();
    o.pairs = true;
    RoutingResult r = RouterTest.route(board, o);
    assertTrue(r.pairs.get(0).how().contains("from a port") && r.pairs.get(0).how().endsWith("laid alone first and kept"), r.pairs.get(0).how());
    assertTrue(r.unrouted.isEmpty(), () -> "open " + r.unrouted + " " + r.why);
    int toDiodes = 0;
    for (int w : r.polylines.keySet()) {
      int net = r.wireNet.get(w);
      List<double[]> l = r.polylines.get(w);
      double[] end = l.get(l.size() - 1);
      boolean diode = (net == 0 || net == 1) && (Math.hypot(end[0] - 21, end[1] - (net == 0 ? 6.5 : 13.5)) < 0.3
          || Math.hypot(l.get(0)[0] - 21, l.get(0)[1] - (net == 0 ? 6.5 : 13.5)) < 0.3);
      if (diode) {
        for (PairsFirst.Run run : PairsFirst.runs(r, r.board.rules, w)) { // (as the session writes it)
          assertEquals(0.15, run.width(), 1e-9, "the trace of " + board.netNames.get(net) + " to its diode");
        }
        toDiodes++;
      }
    }
    assertTrue(toDiodes >= 2, "the traces to the two diodes: " + toDiodes);
    assertApart(board, r);
  }

  /**
   * T8: the pair laid first is kept as it was laid, and the rest goes round it. A net T whose pads
   * lie on either side of the pair, on the front only, cannot cross it there: it goes round the
   * pair's end or takes the back, the pair's traces stay those stage 1 laid, every clearance kept.
   */
  @Test
  void theRestIsRoutedRoundThePairLaidFirst() throws Exception {
    Board board = pairBoard(false, false);
    board.netNames.put(3, "T");
    Set<Integer> front = Set.of(0);
    board.pads.add(Pad.rect(6, 15, 8, 0.6, 0.4, 3, 0.0, "J2-1", front));
    board.pads.add(Pad.rect(7, 15, 12, 0.6, 0.4, 3, 0.0, "J2-2", front));
    Options o = new Options();
    o.pairs = true;
    o.pairsOthers = 0.0; // (laid straight across T's line: the price would send it round, which is another test's)
    o.pairsAlone = false;
    RoutingResult among = RouterTest.route(board, o);
    o.pairsAlone = true;
    RoutingResult r = RouterTest.route(board, o);
    assertTrue(r.unrouted.isEmpty(), () -> "open " + r.unrouted);
    assertTrue(r.pairsFailed.isEmpty(), () -> String.join("; ", r.pairsFailed));
    assertEquals(4, r.stats.connections); // (the pair's two, S and T)
    assertEquals(4, r.stats.routed);
    assertEquals("routed as a pair, laid alone first and kept", r.pairs.get(0).how());
    assertApart(board, r);
    // the pair's traces lie as the pairs alone laid them: straight along y 9.6 and 10.4
    for (var e : r.polylines.entrySet()) {
      int net = r.wireNet.get(e.getKey());
      if (net == 0 || net == 1) {
        for (double[] q : e.getValue()) {
          assertEquals(net == 0 ? 9.6 : 10.4, q[1], 0.35, "the pair's trace off its line at " + q[0]);
        }
      }
    }
    assertTrue(among.unrouted.isEmpty());
  }

  /**
   * T8, step 4 ({@code pairsOthers}): five nets T1 to T5, each with a pad above and below the pair's
   * straight way on the front only. Laid straight, the pair crosses all five of their lines on a
   * layer both their ends are on; with the gates priced for those lines it goes round their ends
   * and crosses none, and the rest is routed all the same.
   */
  @Test
  void aPairLaidFirstGoesRoundTheOtherNetsLinesWhenTheyArePriced() {
    Board board = pairBoard(false, false);
    Set<Integer> front = Set.of(0);
    for (int k = 0; k < 5; k++) {
      board.netNames.put(3 + k, "T" + (k + 1));
      board.pads.add(Pad.rect(6 + 2 * k, 11 + 2 * k, 8, 0.6, 0.4, 3 + k, 0.0, "J" + (k + 2) + "-1", front));
      board.pads.add(Pad.rect(7 + 2 * k, 11 + 2 * k, 12, 0.6, 0.4, 3 + k, 0.0, "J" + (k + 2) + "-2", front));
    }
    Options o = new Options();
    o.pairs = true;
    o.pairsOthers = 0.0;
    RoutingResult plain = RouterTest.route(board, o);
    assertTrue(plain.stats.paired.contains("6 lines of the other nets cross a laid pair, 5 on a layer of both their ends")
        || plain.stats.paired.contains("5 of 6 lines of the other nets cross a laid pair, 5 on a layer"), plain.stats.paired);
    o.pairsOthers = 10.0;
    RoutingResult priced = RouterTest.route(board, o);
    assertTrue(priced.stats.paired.contains("0 on a layer of both their ends"), priced.stats.paired);
    assertTrue(priced.pairsFailed.isEmpty(), () -> String.join("; ", priced.pairsFailed));
    assertTrue(priced.unrouted.isEmpty(), () -> "open " + priced.unrouted);
    assertApart(board, priced);
  }

  /**
   * T68 ({@code pairsShorten}): a pair that came out going round (here a wall that then is gone) is
   * laid again by itself, straight, and kept; its report and the counts are those of a whole laying.
   * One laid straight already is let alone, and one that would cross more of the other nets' lines
   * than on its way round is not kept.
   */
  @Test
  void aPairThatCameOutLongIsLaidAgainByItself() {
    Set<Integer> front = Set.of(0);
    Set<Integer> pairNets = Set.of(0, 1);
    Options o = new Options();
    o.pairs = true;
    Board open = pairBoard(false, false);
    open.pads.removeIf(p -> p.netId == 2);
    Board walled = pairBoard(false, false);
    walled.pads.removeIf(p -> p.netId == 2);
    walled.addKeepout(
        RouterTest.pts(new double[] {13, 3}, new double[] {17, 3}, new double[] {17, 20}, new double[] {13, 20}),
        Set.of(0, 1));
    Router.Args args = Router.args().options(o);
    args.othersEach = 10.0;
    args.others = List.of();
    RoutingResult round = Router.routeOnce(walled, args);
    double was = round.pairs.get(0).p().length();
    assertTrue(was > 1.1 * 20.0, "round the wall: " + was);

    double limit = 20.0 * PairsFirst.LONG;
    PairsFirst.Necked n = PairsFirst.longOnesLaidAgain(open, open, args, round, List.of(), pairNets);
    assertTrue(was > limit, was + " is long enough to be laid again");
    assertTrue(n.said().endsWith(" s)") && n.said().contains(": kept"), n.said());
    assertEquals(20.0, n.result().pairs.get(0).p().length(), 0.6);
    assertEquals(PairNets.Outcome.LAID, n.result().pairLaid.get("D").outcome());
    assertEquals(round.stats.routed, n.result().stats.routed);
    assertApart(open, n.result());

    PairsFirst.Necked straight = PairsFirst.longOnesLaidAgain(open, open, args, n.result(), List.of(), pairNets);
    assertEquals("", straight.said());

    List<to.etc.rr.plan.OtherLines.Line> across = List.of(new to.etc.rr.plan.OtherLines.Line(15, 8, 15, 12, 1L, 9));
    args.others = across;
    PairsFirst.Necked more = PairsFirst.longOnesLaidAgain(open, open, args, round, across, pairNets);
    assertTrue(more.said().contains("0 lines crossed to 1: not kept"), more.said());
    org.junit.jupiter.api.Assertions.assertSame(round, more.result());
  }

  /**
   * T68: where another laid pair stands in the short way of a long one, the two are laid again
   * together. D and E both went under a wall that is not there now: D by itself could only stay
   * under E.
   */
  @Test
  void aLongPairIsLaidAgainWithThePairInItsWay() {
    Options o = new Options();
    o.pairs = true;
    o.vias = false;
    Board open = twoPairs();
    Board walled = twoPairs();
    walled.addKeepout(
        RouterTest.pts(new double[] {13, 3.5}, new double[] {17, 3.5}, new double[] {17, 20}, new double[] {13, 20}),
        Set.of(0, 1));
    Router.Args args = Router.args().options(o);
    args.othersEach = 10.0;
    args.others = List.of();
    RoutingResult round = Router.routeOnce(walled, args);
    assertEquals(2, round.pairs.size());
    for (Pairs.Report p : round.pairs) {
      assertEquals(PairNets.Outcome.LAID, round.pairLaid.get(p.pair().name()).outcome());
    }
    double was = round.pairs.get(0).p().length();
    assertTrue(was > 20.0 * PairsFirst.LONG, "round the wall: " + was);

    PairsFirst.Necked n = PairsFirst.longOnesLaidAgain(open, open, args, round, List.of(), Set.of(0, 1, 2, 3));
    assertTrue(n.said().contains("; long ones laid again: D ") && n.said().contains(" with E "), n.said());
    assertTrue(n.said().contains(": kept"), n.said());
    assertEquals(20.0, n.result().pairs.get(0).p().length(), 0.6);
    assertEquals(28.0, n.result().pairs.get(1).p().length(), 0.6);
    assertApart(open, n.result());
  }

  /** D of {@link #pairBoard}, and above it E (nets 2 and 3) from x = 1 to x = 29 at y = 11.6, so not long by itself; front only. */
  private static Board twoPairs() {
    Set<Integer> front = Set.of(0);
    Board board = pairBoard(false, false);
    board.pads.removeIf(p -> p.netId == 2);
    board.netNames.put(2, "E_P");
    board.netNames.put(3, "E_N");
    board.pads.add(Pad.rect(4, 1, 11.2, 0.6, 0.4, 2, 0.0, "J2-1", front));
    board.pads.add(Pad.rect(5, 1, 12.0, 0.6, 0.4, 3, 0.0, "J2-2", front));
    board.pads.add(Pad.rect(6, 29, 11.2, 0.6, 0.4, 2, 0.0, "U2-1", front));
    board.pads.add(Pad.rect(7, 29, 12.0, 0.6, 0.4, 3, 0.0, "U2-2", front));
    board.pairs.add(new Pair("E", 2, 3, 0.2, 0.2, Double.NaN, Map.of()));
    for (double x : new double[] {3, 26}) { // (behind the ends of D: E cannot go round them)
      board.addKeepout(
          RouterTest.pts(new double[] {x, 0}, new double[] {x + 1, 0}, new double[] {x + 1, 10.7}, new double[] {x, 10.7}),
          Set.of(0, 1));
    }
    return board;
  }

  /**
   * T8, step 4: the neck only where a pair needs it. Three pairs A, B and C (a class DP, 0.2 mm
   * traces 0.2 apart) leave J1, a row of pins 0.5 mm apart (G P N G P N G P N G), and must pass a
   * channel 2.0 mm wide between J1's walls before they part for J2, J3 and J4. A rule lets the pairs
   * be 0.1 mm traces 0.1 apart, 0.1 from other copper, in two areas: NECK_J round J1, and NECK_MID, a
   * band across the board with no pins in it. Three pairs at full width need 2.2 mm in the channel,
   * with one narrowed 1.9. Without the neck where needed a pair is not laid and the run stops; with
   * it the pair is laid again narrow at J1, while across NECK_MID every pair keeps its full width.
   */
  @Test
  void aPairNecksDownOnlyAtTheEndWhereThePairsCrowd() throws Exception {
    Design design = crowdBoard();
    Board board = design.board;
    assertEquals(3, board.pairs.size());
    assertEquals(Set.of("NECK_J", "NECK_MID"), board.pairs.get(0).areaGap().keySet());
    Options o = new Options();
    o.pairs = true;
    o.vias = false;
    o.pairsNeckNeeded = false;
    RoutingResult wide = RouterTest.route(board, o);
    assertTrue(wide.stopped, () -> wide.stats.paired);
    o.pairsNeckNeeded = true;
    RoutingResult r = RouterTest.route(board, o);
    assertFalse(r.stopped, () -> r.stats.paired + " | " + String.join("; ", r.pairsFailed));
    assertTrue(r.unrouted.isEmpty(), () -> "open " + r.unrouted);
    assertEquals(List.of(), r.violations, "the drawing breaks no rule");
    Map<String, Double> narrow = new java.util.TreeMap<>();
    for (int w : r.polylines.keySet()) {
      String name = design.board.netNames.getOrDefault(r.wireNet.get(w), "");
      if (!name.matches("[ABC]_[PN]")) {
        continue;
      }
      for (PairsFirst.Run run : PairsFirst.runs(r, board.rules, w)) {
        for (int k = 0; k + 1 < run.points().size(); k++) {
          double[] a = run.points().get(k);
          double[] b = run.points().get(k + 1);
          double my = (a[1] + b[1]) / 2.0;
          double len = Math.hypot(b[0] - a[0], b[1] - a[1]);
          if (my > -15.5 && my < -12.5) {
            assertEquals(0.2, run.width(), 1e-6, "a side of " + name + " across NECK_MID at y " + my);
          }
          if (my < -18.0 && run.width() < 0.15) {
            narrow.merge(name.substring(0, 1), len, Double::sum);
          }
        }
      }
    }
    // (C, then A in C's way: B between them is left at its full width)
    String said = r.stats.paired;
    assertTrue(said.contains("necked down where needed: ") && !said.contains("(not laid)"), said);
    assertTrue(narrow.size() < 3, () -> "narrow at J1: " + narrow);
    for (String pair : List.of("A", "B", "C")) {
      // (a neck the pair turns out to fit without is taken off again: the channel is 2.26 wide, for 2.2)
      boolean necked = said.contains(pair + " at J1 (laid)") && !said.matches(".*[:;] " + pair + " without its neck at J1 [^;]*: kept.*");
      assertEquals(necked, narrow.getOrDefault(pair, 0.0) > 2.0, () -> pair + " narrow at J1 " + narrow + " | " + said);
    }
  }

  /** By pair (A, B, C), the length of its traces drawn narrower than 0.15 mm near J1 of {@link #crowdBoard}. */
  private static Map<String, Double> narrowAtJ1(Board board, RoutingResult r) {
    Map<String, Double> narrow = new java.util.TreeMap<>();
    for (int w : r.polylines.keySet()) {
      String name = board.netNames.getOrDefault(r.wireNet.get(w), "");
      if (!name.matches("[ABC]_[PN]")) {
        continue;
      }
      for (PairsFirst.Run run : PairsFirst.runs(r, board.rules, w)) {
        for (int k = 0; k + 1 < run.points().size(); k++) {
          double[] a = run.points().get(k);
          double[] b = run.points().get(k + 1);
          if ((a[1] + b[1]) / 2.0 < -18.0 && run.width() < 0.15) {
            narrow.merge(name.substring(0, 1), Math.hypot(b[0] - a[0], b[1] - a[1]), Double::sum);
          }
        }
      }
    }
    return narrow;
  }

  /**
   * T68, the cleanup: at J1 of {@link #crowdBoard} two pairs are given a neck, the one that was not laid
   * and the one in its way. Each necked pair is then laid once more by itself without its neck, the
   * others standing. At full width the three pairs did not fit the channel of 2.2 mm while each kept its
   * class's 0.2 mm from the others; they fit once each is laid among the others' copper at the 0.1 mm the
   * area lets them keep from it. Both necks are taken off, every pair stays laid, no rule is broken. (The channel
   * is 0.8 mm long: at most widths from 2.06 to 2.3 mm it goes so.)
   */
  @Test
  void bothNecksAreTakenOffWhereThePairsFitWithoutThem() throws Exception {
    Board board = crowdBoard(1250, 4200, 400, "").board;
    Options o = new Options();
    o.pairs = true;
    o.vias = false;
    o.pairsCleanup = true;
    RoutingResult r = RouterTest.route(board, o);
    String said = r.stats.paired;
    assertFalse(r.stopped, () -> said + " | " + String.join("; ", r.pairsFailed));
    assertTrue(r.unrouted.isEmpty(), () -> "open " + r.unrouted + " | " + said);
    assertTrue(r.violations.isEmpty(), () -> r.violations + " | " + said);
    assertTrue(narrowAtJ1(board, r).isEmpty(), () -> "narrow at J1: " + narrowAtJ1(board, r) + " | " + said);
    assertEquals(2, said.split(": kept", -1).length - 1, said);
  }

  /**
   * T68: a pair laid again leaves its place to no via of a plane. Such a via is placed before the pair is routed, and
   * keeps the net's clearance from what {@code planeViaKeep} holds: all along each trace of the pair, half a trace's width past
   * it on its own layer, and at its vias; nothing of a pair that is not laid again, and what was held before stays.
   */
  @Test
  void thePlaceOfAPairLaidAgainIsKeptFromThePlanesVias() throws Exception {
    Board board = crowdBoard(1250, 4200, 400, "").board;
    Options o = new Options();
    o.pairs = true;
    o.vias = false;
    RoutingResult r = RouterTest.route(board, o);
    to.etc.rr.board.Pair p = board.pairs.get(0);
    double[] had = {0, 1.0, 2.0, 0.3, 7};
    List<double[]> keep = PairsFirst.placeKept(board, r, Set.of(p.p(), p.n()), List.of(had));
    assertTrue(keep.get(0) == had, "what was held before stays");
    int points = 0;
    for (var e : r.polylines.entrySet()) {
      int net = r.wireNet.get(e.getKey());
      boolean its = net == p.p() || net == p.n();
      double w = board.rules.width(net);
      List<double[]> line = e.getValue();
      for (int i = 0; i + 1 < line.size(); i++) {
        for (double t = 0.0; t <= 1.0; t += 0.05) {
          double x = line.get(i)[0] + t * (line.get(i + 1)[0] - line.get(i)[0]);
          double y = line.get(i)[1] + t * (line.get(i + 1)[1] - line.get(i)[1]);
          boolean held = keep.stream().skip(1).anyMatch(k -> k[4] == net && k[0] == r.wireLayer.get(e.getKey()) && Math.hypot(k[1] - x, k[2] - y) <= k[3] - w / 2.0 + 1e-9);
          assertEquals(its, held, "net " + net + " at " + x + "," + y);
          points++;
        }
      }
    }
    assertTrue(points > 100, "points " + points);
  }

  /**
   * T68, the cleanup's last step: the channel of {@link #crowdBoard} is 2.0 mm wide and only 0.3 mm long, 2.1 mm from
   * J1's pads, and J1 has two pins more at its sides 5 mm on, so that a neck at J1 reaches 6.2 mm. Three pairs at full
   * width do not fit the channel: one neck has to stay, and it is made shorter, to the pair's own pads' end.
   */
  @Test
  void aNeckThatIsNeededIsLeftOnlyNearThePads() throws Exception {
    Board board = crowdBoard(1150, 2650, 150, "(pin PIN 18 -2900 4600) (pin PIN 19 2900 4600) ").board;
    Options o = new Options();
    o.pairs = true;
    o.vias = false;
    o.pairsCleanup = true;
    RoutingResult r = RouterTest.route(board, o);
    String said = r.stats.paired;
    assertFalse(r.stopped, () -> said + " | " + String.join("; ", r.pairsFailed));
    assertTrue(r.unrouted.isEmpty(), () -> "open " + r.unrouted + " | " + said);
    assertTrue(r.violations.isEmpty(), () -> r.violations + " | " + said);
    assertTrue(!narrowAtJ1(board, r).isEmpty(), said);
    assertTrue(said.matches(".* with its neck within [0-9.]+ mm of its pads [^;]*: kept.*"), said);
  }

  /**
   * T8: the turn only where a pair needs it ({@code pairsTurnNeeded}). One layer; J1 a column of
   * pins 1.6 x 0.3 at 0.5 mm with a wall behind it, U1 a block of balls 0.32 across at 0.8 mm, three
   * columns, both pairs on its outer column (0.1 mm traces 0.1 apart). Pair X is twisted between its
   * ends: at J1 N is below P, at U1 P below N; pair Y is not. Its sides can change only by a lead
   * turned round the other's ball, behind it, between the block's columns. Without the turn X is not
   * laid and the run stops; with the turn where needed X is laid, turned, and Y, which needs none, is
   * laid as before.
   */
  @Test
  void aTwistedPairIsLaidWithALeadTurnedOnlyWhereItNeedsIt() {
    Board board = Board.rectangle(24, 20, new Rules(0.1, 0.1), List.of("F.Cu"));
    Set<Integer> front = Set.of(0);
    String[] names = {"X_P", "X_N", "Y_P", "Y_N"};
    for (int k = 0; k < names.length; k++) {
      board.netNames.put(k, names[k]);
    }
    int id = 0;
    // J1 at x = 5, from y = 8.5: G, X_N, X_P, G, Y_P, Y_N, G (G: a pin of no net)
    int[] j1 = {-1, 1, 0, -1, 2, 3, -1};
    for (int i = 0; i < j1.length; i++) {
      board.pads.add(Pad.rect(id++, 5, 8.5 + 0.5 * i, 1.6, 0.3, j1[i], 0.0, "J1-" + (i + 1), front));
    }
    board.addKeepout(RouterTest.pts(new double[] {3.7, 0}, new double[] {4.0, 0}, new double[] {4.0, 20}, new double[] {3.7, 20}), front);
    // U1 at x = 15, 15.8, 16.6, from y = 8.0: the outer column G, X_P, X_N, G, Y_P, Y_N, G; the others G
    int[] u1 = {-1, 0, 1, -1, 2, 3, -1};
    for (int c = 0; c < 3; c++) {
      for (int i = 0; i < u1.length; i++) {
        board.pads.add(Pad.circle(id++, 15 + 0.8 * c, 8.0 + 0.8 * i, 0.16, c == 0 ? u1[i] : -1, "U1-" + (char) ('A' + i) + (c + 1), front, false));
      }
    }
    board.pairs = new ArrayList<>(List.of(new Pair("X", 0, 1, 0.1, 0.1, Double.NaN, Map.of()), new Pair("Y", 2, 3, 0.1, 0.1, Double.NaN, Map.of())));
    Options o = new Options();
    o.pairs = true;
    o.vias = false;
    o.pairsTurnNeeded = false;
    RoutingResult plain = RouterTest.route(board, o);
    assertTrue(plain.stopped, () -> plain.stats.paired);
    assertTrue(String.join("; ", plain.pairsFailed).startsWith("X "), () -> String.join("; ", plain.pairsFailed));
    o.pairsTurnNeeded = true;
    RoutingResult r = RouterTest.route(board, o);
    assertFalse(r.stopped, () -> r.stats.paired + " | " + String.join("; ", r.pairsFailed));
    assertTrue(r.pairsFailed.isEmpty(), () -> String.join("; ", r.pairsFailed));
    assertTrue(r.unrouted.isEmpty(), () -> "open " + r.unrouted);
    assertTrue(r.stats.paired.contains("turned where needed: X (laid) (the pairs laid again 1 time"), r.stats.paired);
    assertApart(board, r);
  }

  /**
   * T68: a pair laid again must not shut in a pin of any part, not only a ball (the mainboard's J1603-2, a ground pin
   * between the two leads of ETH_TRD1, 2026-12-30). Here A_P's copper goes round J4, whose pins are C's.
   */
  @Test
  void aPinShutInByAPairLaidAgainIsSeen() throws Exception {
    Board board = crowdBoard(1250, 4200, 400, "").board;
    Options o = new Options();
    o.pairs = true;
    o.vias = false;
    Router.Args args = new Router.Args();
    RoutingResult was = RouterTest.route(board, o);
    RoutingResult now = RouterTest.route(board, o);
    to.etc.rr.board.Pair a = board.pairs.stream().filter(p -> p.name().startsWith("A")).findFirst().orElseThrow();
    to.etc.rr.board.Pair b = board.pairs.stream().filter(p -> p.name().startsWith("B")).findFirst().orElseThrow();
    Set<Integer> pairNets = Set.of(a.p(), a.n(), b.p(), b.n());
    assertEquals(to.etc.rr.plan.PairNets.Outcome.LAID, now.pairLaid.get(a.name()).outcome());
    assertEquals(List.of(), PairsFirst.pinsShut(board, was, now, o, pairNets, args), "nothing changed");
    int wire = now.wireNet.entrySet().stream().filter(e -> e.getValue() == a.p()).findFirst().orElseThrow().getKey();
    double[] at = board.pads.stream().filter(p -> p.name.equals("J4-1")).findFirst().orElseThrow().centre();
    double x = at[0] + 0.25;
    double y = at[1];
    List<double[]> line = new ArrayList<>(now.polylines.get(wire));
    for (double[] c : new double[][] {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}, {-1, -1}}) {
      line.add(new double[] {x + c[0], y + c[1]});
    }
    now.polylines.put(wire, line);
    assertEquals(List.of("J4-1", "J4-2"), PairsFirst.pinsShut(board, was, now, o, pairNets, args));
    assertEquals(List.of(), PairsFirst.pinsShut(board, now, now, o, pairNets, args), "shut in before as well");
  }

  /**
   * T68: a pad of a plane net that no trace gets away from is not shut in while a via to its plane has its place in there
   * (the mainboard's J1603-1): copper of another net round it, 2.0 mm and then 0.6 mm from its middle.
   */
  @Test
  void aPadShutInThatKeepsThePlaceOfItsViaIsNotCounted() {
    for (double r : new double[] {2.0, 0.6}) {
      Board board = Board.rectangle(30, 20, new Rules(0.25, 0.2), List.of("F.Cu", "B.Cu"));
      board.pads.add(Pad.rect(0, 10, 10, 0.4, 0.4, 0, 0, "", Set.of(0)));
      board.planeNets = new java.util.LinkedHashSet<>(Set.of(0));
      board.pours = new ArrayList<>(List.of(new to.etc.rr.board.Pour(0, 1, Geo.box(1, 1, 29, 19))));
      for (double[] b : new double[][] {{-1, -1, 1, -0.9}, {-1, 0.9, 1, 1}, {-1, -0.9, -0.9, 0.9}, {0.9, -0.9, 1, 0.9}}) {
        board.obstacles.add(
            new Obstacle((org.locationtech.jts.geom.Polygon) Geo.box(10 + r * b[0], 10 + r * b[1], 10 + r * b[2], 10 + r * b[3]), 1, Set.of(0)));
      }
      assertEquals(r > 1.0 ? Set.of() : Set.of(0), PairsFirst.shutPads(board, Set.of(), new Router.Args()), "at " + r);
      board.pours = new ArrayList<>();
      assertEquals(Set.of(0), PairsFirst.shutPads(board, Set.of(), new Router.Args()), "no plane to go to, at " + r);
    }
  }

  /** The board of {@link #aPairNecksDownOnlyAtTheEndWhereThePairsCrowd}, from a DSN with its KiCad board and rules. */
  private Design crowdBoard() throws Exception {
    return crowdBoard(1280, 3900, 1400, "");
  }

  /**
   * The same; {@code wall}: where the channel's two walls stand, um from its middle (their inner edges 150 nearer), {@code
   * at} and {@code half}: their middle and half their length, um from J1's row; {@code more}: further pins of J1.
   */
  private Design crowdBoard(int wall, int at, int half, String more) throws Exception {
    java.nio.file.Path dir = java.nio.file.Files.createDirectories(tmp.resolve("crowd" + wall));
    StringBuilder pins = new StringBuilder();
    String[] row = {"G", "A_P", "A_N", "G", "B_P", "B_N", "G", "C_P", "C_N", "G"};
    for (int i = 0; i < row.length; i++) {
      pins.append("(pin PIN ").append(i + 1).append(' ').append(-2250 + 500 * i).append(" 0) ");
    }
    // the walls: behind the row, at its sides, and the channel's (inner edges 0.15 nearer than its walls' middles)
    pins.append("(pin WB 11 0 -800) (pin WS 12 -2900 850) (pin WS 13 2900 850) ");
    pins.append("(pin WT 14 -2025 2650) (pin WT 15 2025 2650) (pin WC 16 -" + wall + " " + at + ") (pin WC 17 " + wall + " " + at + ") " + more);
    String dsn =
        """
        (pcb crowd
          (parser (host_cad weaveengine))
          (resolution um 10)
          (unit um)
          (structure
            (layer F.Cu (type signal))
            (boundary (path pcb 0 0 0 30000 0 30000 -30000 0 -30000 0 0))
            (rule (width 200) (clearance 200))
          )
          (placement
            (component ROW (place J1 15000 -25000 front 0))
            (component TWO (place J2 7000 -3000 front 0) (place J3 15000 -3000 front 0) (place J4 23000 -3000 front 0))
          )
          (library
            (image ROW %s)
            (image TWO (pin PIN 1 -250 0) (pin PIN 2 250 0))
            (padstack PIN (shape (polygon F.Cu 0 -125 -400 125 -400 125 400 -125 400 -125 -400)) (attach off))
            (padstack WB (shape (polygon F.Cu 0 -3050 -150 3050 -150 3050 150 -3050 150 -3050 -150)) (attach off))
            (padstack WS (shape (polygon F.Cu 0 -150 -1800 150 -1800 150 1800 -150 1800 -150 -1800)) (attach off))
            (padstack WT (shape (polygon F.Cu 0 -875 -150 875 -150 875 150 -875 150 -875 -150)) (attach off))
            (padstack WC (shape (polygon F.Cu 0 -150 -HALF 150 -HALF 150 HALF -150 HALF -150 -HALF)) (attach off))
          )
          (network
            (net A_P (pins J1-2 J2-1))
            (net A_N (pins J1-3 J2-2))
            (net B_P (pins J1-5 J3-1))
            (net B_N (pins J1-6 J3-2))
            (net C_P (pins J1-8 J4-1))
            (net C_N (pins J1-9 J4-2))
            (class DP A_P A_N B_P B_N C_P C_N (rule (width 200) (clearance 200)))
          )
          (wiring)
        )
        """
            .formatted(pins)
            .replace("HALF", String.valueOf(half));
    java.nio.file.Files.writeString(dir.resolve("crowd.dsn"), dsn);
    java.nio.file.Files.writeString(
        dir.resolve("crowd.kicad_pcb"),
        """
        (kicad_pcb (version 20240108) (generator "test")
          (layers (0 "F.Cu" signal))
          (zone (net 0) (net_name "") (layers "F.Cu") (name "NECK_J")
            (keepout (tracks allowed) (vias allowed) (pads allowed) (copperpour allowed) (footprints allowed))
            (polygon (pts (xy 11.5 18) (xy 18.5 18) (xy 18.5 26.5) (xy 11.5 26.5))))
          (zone (net 0) (net_name "") (layers "F.Cu") (name "NECK_MID")
            (keepout (tracks allowed) (vias allowed) (pads allowed) (copperpour allowed) (footprints allowed))
            (polygon (pts (xy 0 12) (xy 30 12) (xy 30 16) (xy 0 16))))
        )
        """);
    java.nio.file.Files.writeString(
        dir.resolve("crowd.kicad_dru"),
        """
        (version 1)
        (rule "neck"
          (condition "A.hasNetclass('DP') && (A.intersectsArea('NECK_J') || A.intersectsArea('NECK_MID'))")
          (constraint track_width (min 0.1mm) (opt 0.1mm))
          (constraint diff_pair_gap (min 0.1mm) (opt 0.1mm))
          (constraint clearance (min 0.1mm)))
        """);
    return Dsn.readDsn(dir.resolve("crowd.dsn").toString());
  }

  /**
   * At x = 5 the pair's two pins have a third between them, of net G (a connector's ground pin,
   * pitch 0.5 mm): no straight way out of the two. The end is fanned in: each net leaves its pin by
   * a short lead of its own to a place where the pair meets at its pitch. The pair is laid, the
   * ground pin keeps its clearance and is routed too.
   */
  @Test
  void aPairWithAPinBetweenItsPadsIsFannedIn() {
    Set<Integer> front = Set.of(0);
    Board board = Board.rectangle(30, 20, new Rules(0.2, 0.2), List.of("F.Cu", "B.Cu"));
    board.netNames.put(0, "D_P");
    board.netNames.put(1, "D_N");
    board.netNames.put(2, "G");
    board.pads.add(Pad.rect(0, 5, 9.5, 1.9, 0.3, 0, 0.0, "J1-1", front));
    board.pads.add(Pad.rect(1, 5, 10.0, 1.9, 0.3, 2, 0.0, "J1-2", front));
    board.pads.add(Pad.rect(2, 5, 10.5, 1.9, 0.3, 1, 0.0, "J1-3", front));
    board.pads.add(Pad.rect(3, 25, 9.6, 0.6, 0.4, 0, 0.0, "U1-1", front));
    board.pads.add(Pad.rect(4, 25, 10.4, 0.6, 0.4, 1, 0.0, "U1-2", front));
    board.pads.add(Pad.rect(5, 2, 16, 0.6, 0.4, 2, 0.0, "J2-1", front));
    board.pairs = new ArrayList<>(List.of(new Pair("D", 0, 1, 0.2, 0.2, Double.NaN, Map.of())));
    PairNets.Joined j = PairNets.join(board);
    assertEquals(1, j.fats().size());
    assertTrue(j.fats().get(0).a().fanned() != j.fats().get(0).b().fanned(), "one end fanned");
    RoutingResult r = route(board);
    Pairs.Report rep = r.pairs.get(0);
    assertTrue(rep.routed(), rep.how());
    assertTrue(rep.differ() < 0.05, () -> "skew " + rep.differ());
    assertTrue(r.unrouted.isEmpty(), () -> "open " + r.unrouted);
    assertApart(board, r);
  }

  /**
   * T117 ({@code we.ends.onMiddle}): the two ports of a pair's end, rounds of the trace's width at the pair's gap, are
   * marked as ports, and the lead that ends on one gets no end area there: they are no pins their neighbour pinches
   * (the gap here is the clearance; without this each lead got an end of 0.195 mm for its 0.2).
   */
  @Test
  void thePortsOfAPairsEndGetNoEndArea() {
    Board board = pairBoard(false, false);
    board.pads.add(Pad.rect(6, 21, 6.5, 0.6, 0.4, 0, 0.0, "D1-1", Set.of(0)));
    board.pads.add(Pad.rect(7, 21, 13.5, 0.6, 0.4, 1, 0.0, "D2-1", Set.of(0)));
    board.rules.minWidth = 0.1; // (a trace may be narrower than the pair's: else no end is narrower than it)
    PairNets.Joined j = PairNets.join(board);
    List<Pad> ports = new ArrayList<>();
    for (Pad p : j.board().pads) {
      if (p.port) {
        ports.add(p);
      }
    }
    assertTrue(ports.size() >= 2, "ports marked: " + ports.size());
    Router.Necked n = Router.ends(j.board());
    to.etc.rr.board.Locals l = n.board().rules.locals;
    if (l != null) {
      for (var e : l.ends.entrySet()) {
        for (Pad p : ports) {
          assertFalse(
              e.getValue().nets().contains(p.netId) && l.areas.get(e.getKey()).shape.intersects(p.shape),
              "an end of " + e.getValue().width() + " mm for the lead at the port " + p.name + ": " + n.said());
        }
      }
    }
  }

  /**
   * Each net of the pair has a third pad, a protection diode's (x = 21, 3 mm off the pair's line, P's
   * below and N's above): the end at x = 25 has more pads of its nets than the two side by side. The
   * pair starts at a port there: the pair is laid, each diode joined to its net, every connection
   * routed and every clearance kept.
   */
  @Test
  void aPairWithMorePadsStartsAtAPort() {
    Board board = pairBoard(false, false);
    board.pads.add(Pad.rect(6, 21, 6.5, 0.6, 0.4, 0, 0.0, "D1-1", Set.of(0)));
    board.pads.add(Pad.rect(7, 21, 13.5, 0.6, 0.4, 1, 0.0, "D2-1", Set.of(0)));
    PairNets.Joined j = PairNets.join(board);
    assertEquals(1, j.fats().size(), j.said());
    assertTrue(j.fats().get(0).a().port() || j.fats().get(0).b().port(), "a port");
    RoutingResult r = route(board);
    Pairs.Report rep = r.pairs.get(0);
    assertTrue(rep.routed(), () -> rep.how() + " buried " + r.stats.buriedPads + " why " + r.why);
    assertTrue(rep.how().contains("from a port"), rep.how());
    assertEquals(5, r.stats.connections); // (two each of the pair's nets, and S)
    assertTrue(r.unrouted.isEmpty(), () -> "open " + r.unrouted + " " + r.why);
    assertEquals(5, r.stats.routed);
    assertApart(board, r);
    // every pad of the pair's nets has a trace of its net ending on it
    for (Pad p : board.pads) {
      if (p.netId > 1) {
        continue;
      }
      boolean on = false;
      for (var e : r.polylines.entrySet()) {
        if (r.wireNet.get(e.getKey()) == p.netId) {
          List<double[]> l = e.getValue();
          on |= p.shape.distance(Geo.point(l.get(0)[0], l.get(0)[1])) < 1e-6
              || p.shape.distance(Geo.point(l.get(l.size() - 1)[0], l.get(l.size() - 1)[1])) < 1e-6;
        }
      }
      assertTrue(on, "no trace ends on " + p.name);
    }
  }

  /**
   * T68 ({@code we.pairs.branches=false}): the board of {@link #aPairWithMorePadsStartsAtAPort}. The pair laid first is kept
   * with one way from its port to a pad a net; the other pad of each net at that end is joined with the rest of the board.
   * Every connection is counted once and routed, and every clearance kept. With the switch on nothing is left to the rest.
   */
  @Test
  void theBranchesOfAPairsEndAreRoutedWithTheRest() {
    Board board = pairBoard(false, false);
    board.pads.add(Pad.rect(6, 21, 6.5, 0.6, 0.4, 0, 0.0, "D1-1", Set.of(0)));
    board.pads.add(Pad.rect(7, 21, 13.5, 0.6, 0.4, 1, 0.0, "D2-1", Set.of(0)));
    Options o = new Options();
    o.pairs = true;
    o.pairsAlone = true;
    String was = PairsFirst.BRANCHES;
    try {
      for (String as : List.of("true", "shut")) { // (no pad is shut in here)
        PairsFirst.BRANCHES = as;
        RoutingResult kept = RouterTest.route(board, o);
        assertFalse(kept.stats.paired.contains("branches"), kept.stats.paired);
      }
      PairsFirst.BRANCHES = "false";
      RoutingResult r = RouterTest.route(board, o);
      assertTrue(r.stats.paired.matches(".*; [1-9][0-9]* traces of branches left to the rest.*"), r.stats.paired);
      assertTrue(r.pairsFailed.isEmpty(), () -> String.join("; ", r.pairsFailed));
      assertTrue(r.unrouted.isEmpty(), () -> "open " + r.unrouted + " " + r.why);
      assertEquals(5, r.stats.connections); // (two each of the pair's nets, and S)
      assertEquals(5, r.stats.routed);
      assertApart(board, r);
      // the report's lengths are those of all that is drawn, the branches with it
      Pairs.Report rep = r.pairs.get(0);
      assertTrue(rep.routed(), rep.how());
      assertTrue(rep.how().endsWith("2 branches routed with the rest"), rep.how());
      for (Pairs.Half h : List.of(rep.p(), rep.n())) {
        double drawn = 0.0;
        for (var e : r.polylines.entrySet()) {
          if (r.wireNet.get(e.getKey()) == h.net()) {
            drawn += Geo.line(e.getValue()).getLength();
          }
        }
        assertEquals(drawn, h.length(), 1.0, "net " + h.net()); // (KiCad's measure: straight inside a pad)
      }
    } finally {
      PairsFirst.BRANCHES = was;
    }
  }

  /**
   * T68 ({@code we.pairs.branches=shut}, the default): a pad in a pocket whose one way out is closed by the branch to D1-1. The
   * branch is left to the rest, and the pad gets its trace; with {@code true} the branch stays and the pad is open.
   */
  @Test
  void aBranchThatShutsAPadInIsLeftToTheRest() {
    Board board = pairBoard(false, false);
    board.netNames.put(3, "X");
    board.pads.add(Pad.rect(6, 21, 6.5, 0.6, 0.4, 0, 0.0, "D1-1", Set.of(0)));
    board.pads.add(Pad.rect(7, 21, 13.5, 0.6, 0.4, 1, 0.0, "D2-1", Set.of(0)));
    board.pads.add(Pad.rect(8, 24, 7.3, 0.6, 0.4, 3, 0.0, "X1-1", Set.of(0)));
    board.pads.add(Pad.rect(9, 12, 6, 0.6, 0.4, 3, 0.0, "X2-1", Set.of(0)));
    // (the pocket: a wall under it from D1-1 and one right of it up to U1-1, and no room for a via)
    board.addKeepout(RouterTest.pts(new double[] {21, 5.9}, new double[] {26, 5.9}, new double[] {26, 6.2}, new double[] {21, 6.2}), Set.of(0));
    board.addKeepout(RouterTest.pts(new double[] {25.6, 6.2}, new double[] {26, 6.2}, new double[] {26, 10}, new double[] {25.6, 10}), Set.of(0));
    board.addKeepout(RouterTest.pts(new double[] {21.5, 6}, new double[] {26, 6}, new double[] {26, 9.2}, new double[] {21.5, 9.2}), Set.of(1));
    Options o = new Options();
    o.pairs = true;
    o.pairsAlone = true;
    assertEquals("shut", PairsFirst.BRANCHES, "the default");
    String was = PairsFirst.BRANCHES;
    try {
      RoutingResult r = RouterTest.route(board, o);
      PairsFirst.BRANCHES = "true";
      RoutingResult k = RouterTest.route(board, o);
      assertTrue(r.stats.paired.matches(".*; [1-9][0-9]* traces? of branches left to the rest.*"), r.stats.paired);
      assertTrue(r.unrouted.isEmpty(), () -> "open " + r.unrouted + " " + r.why);
      assertApart(board, r);
      assertFalse(k.stats.paired.contains("branches"), k.stats.paired);
      assertFalse(k.unrouted.isEmpty(), "the branch shuts X1-1 in");
    } finally {
      PairsFirst.BRANCHES = was;
    }
  }

  /**
   * T68 ({@code we.pairs.leadsWide}): the pair of {@link #aPairWithMorePadsStartsAtAPort} with a rule area over its port
   * end that lets its nets be 0.1 mm wide. Nothing is in the way there: the pair is given no neck, and its leads are as
   * wide as it is. Without the switch they are 0.1 mm wide all the same. With a wall across the leads whose two slits
   * let 0.1 mm through and not 0.2, the pair is not laid at first, gets its neck at that end, and is laid with it.
   */
  @Test
  void aLeadIsNarrowOnlyWhereThePairHasANeck() {
    boolean was = PairNets.LEADS_WIDE;
    try {
      for (boolean slits : new boolean[] {false, true}) {
        for (boolean wide : new boolean[] {false, true}) {
          PairNets.LEADS_WIDE = wide;
          Board board = leadsBoard(slits);
          Options o = new Options();
          o.pairs = true;
          RoutingResult r = RouterTest.route(board, o);
          String at = (slits ? "slits" : "open") + (wide ? ", wide leads: " : ", as the area says: ") + r.stats.paired;
          assertFalse(r.stopped, () -> at + " | " + String.join("; ", r.pairsFailed));
          assertTrue(r.unrouted.isEmpty(), () -> at + " open " + r.unrouted + " " + r.why);
          assertTrue(r.violations.isEmpty(), () -> at + " " + r.violations);
          assertTrue(r.pairs.get(0).how().contains("from a port"), at);
          double thin = 0.0;
          for (int w : r.polylines.keySet()) {
            if (r.wireNet.get(w) > 1) {
              continue;
            }
            for (PairsFirst.Run run : PairsFirst.runs(r, r.board.rules, w)) {
              if (run.width() < 0.15) {
                for (int k = 0; k + 1 < run.points().size(); k++) {
                  thin += Math.hypot(run.points().get(k + 1)[0] - run.points().get(k)[0], run.points().get(k + 1)[1] - run.points().get(k)[1]);
                }
              }
            }
          }
          double had = thin;
          assertEquals(wide && slits, r.stats.paired.contains("necked down where needed: D at "), at);
          if (wide && !slits) {
            assertEquals(0.0, had, 1e-9, at);
          } else {
            assertTrue(had > 1.0, () -> at + " thin " + had);
          }
        }
      }
    } finally {
      PairNets.LEADS_WIDE = was;
    }
  }

  /**
   * T68: the necks are given once more when a pair is lost after they were given ({@code PairsFirst.neckedOnceMore}): from
   * a laying in which the pair's leads found no way through the slits of {@link #leadsBoard}, a neck given earlier
   * elsewhere stays, the pair gets one at the end where its leads stayed open, and is laid. With every pair laid nothing is done.
   */
  @Test
  void aPairLostAfterTheNecksGetsOneMore() {
    boolean was = PairNets.LEADS_WIDE;
    try {
      PairNets.LEADS_WIDE = true;
      Board board = leadsBoard(true);
      Board alone = board.shallowCopy();
      Router.Args args = new Router.Args();
      args.options = new Options();
      args.options.pairs = true;
      RoutingResult lost = Router.routeOnce(alone, args);
      assertEquals(PairNets.Outcome.FAILED, lost.pairLaid.get("D").outcome());
      PairsFirst.Grant before = new PairsFirst.Grant("D", "J9", Geo.box(1, 1, 2, 2), null);
      PairsFirst.Necked n = PairsFirst.neckedOnceMore(board, alone, args, lost, List.of(before));
      assertEquals(PairNets.Outcome.LAID, n.result().pairLaid.get("D").outcome(), n.said());
      assertEquals(2, n.grants().size(), n.said());
      assertEquals(before, n.grants().get(0));
      assertTrue(n.said().contains("necked once more") && n.said().endsWith("0 laid to 1: kept"), n.said());
      PairsFirst.Necked again = PairsFirst.neckedOnceMore(board, alone, args, n.result(), n.grants());
      assertTrue(again.result() == n.result() && again.said().isEmpty() && again.grants().equals(n.grants()));
    } finally {
      PairNets.LEADS_WIDE = was;
    }
  }

  /** {@link #pairBoard} with a diode on each net and the area NECK over x 17 to 28; {@code slits}: a wall before each diode. */
  private static Board leadsBoard(boolean slits) {
    Board board = pairBoard(false, false);
    Set<Integer> front = Set.of(0);
    board.pads.add(Pad.rect(6, 21, 5.5, 0.6, 0.4, 0, 0.0, "D1-1", front));
    board.pads.add(Pad.rect(7, 21, 14.5, 0.6, 0.4, 1, 0.0, "D2-1", front));
    board.pairs = new ArrayList<>(List.of(new Pair("D", 0, 1, 0.2, 0.2, Double.NaN, Map.of("NECK", 0.1))));
    Locals l = new Locals();
    int bit = l.area("NECK", Geo.box(17, 3, 28, 17), null);
    l.netNames.putAll(board.netNames);
    l.netNames.put(0, "D_P");
    l.netNames.put(1, "D_N");
    l.name("D_*");
    l.rules.add(
        new Locals.Rule(
            "neck",
            (self, a, b) -> {
              if (!self.nameOf(a.net()).startsWith("D_")) {
                return 0; // (false)
              }
              return (a.in() & (1L << bit)) != 0 ? 1 : (a.maybe() & (1L << bit)) != 0 ? 2 : 0; // (true, unknown, false)
            },
            null, 0.1, 0.1, 0.1, Double.NaN));
    l.prepare(1.0);
    board.rules.locals = l;
    if (slits) {
      // (a cage round each diode, all layers, with a slit of 0.35 mm on the pair's side)
      for (double[] c : new double[][] {{21, 5.5, 1}, {21, 14.5, -1}}) {
        double y0 = c[1] - 1.0;
        double y1 = c[1] + 1.0;
        double open = c[2] > 0 ? y1 : y0;
        double shut = c[2] > 0 ? y0 : y1;
        for (double[] w : new double[][] {
            {19.8, y0 - 0.2, 20.0, y1 + 0.2}, {22.0, y0 - 0.2, 22.2, y1 + 0.2}, {19.8, shut - 0.1, 22.2, shut + 0.1},
            {19.8, open - 0.1, 20.825, open + 0.1}, {21.175, open - 0.1, 22.2, open + 0.1}}) {
          board.addKeepout(RouterTest.pts(new double[] {w[0], w[1]}, new double[] {w[2], w[1]}, new double[] {w[2], w[3]}, new double[] {w[0], w[3]}), Set.of(0, 1));
        }
      }
    }
    return board;
  }

  /**
   * The balls of a pair left out of the first stage, or too short for it, are looked at as any other
   * net's when the laid pairs shut balls in; those of a pair laid, or not laid yet, are not.
   */
  @Test
  void theNetsOfAPairLeftOutCountAsAnyOtherNet() {
    List<Pair> pairs = new ArrayList<>();
    for (int k = 0; k < 4; k++) {
      pairs.add(new Pair("D" + k, 2 * k, 2 * k + 1, 0.2, 0.2, 0.1, Map.of()));
    }
    Map<String, PairNets.Laid> laid =
        Map.of(
            "D0", new PairNets.Laid(PairNets.Outcome.LAID, 10),
            "D1", new PairNets.Laid(PairNets.Outcome.NOT_A_PAIR, -1),
            "D2", new PairNets.Laid(PairNets.Outcome.SHORT, -1),
            "D3", new PairNets.Laid(PairNets.Outcome.FAILED, 11));
    Set<Integer> all = Set.of(0, 1, 2, 3, 4, 5, 6, 7);
    assertEquals(Set.of(0, 1, 6, 7), PairsFirst.laidAsPairs(pairs, laid, all));
    assertEquals(all, PairsFirst.laidAsPairs(pairs, Map.of(), all));
  }

  /**
   * T37: a neck a laid pair got for another pair's sake is taken back when a pair fails; a pair's
   * own necks stay, and so do those of a pair that is not laid itself. Nothing while every pair is laid.
   */
  @Test
  void aNeckGivenForAnotherPairsSakeIsTakenBackWhenAPairFails() {
    var j1 = Geo.box(0, 0, 2, 2);
    var j3 = Geo.box(10, 0, 12, 2);
    PairsFirst.Grant own1 = new PairsFirst.Grant("D1", "J1", j1, null);
    PairsFirst.Grant own2 = new PairsFirst.Grant("D2", "J1", j1, null);
    PairsFirst.Grant own2b = new PairsFirst.Grant("D2", "J3", j3, null);
    PairsFirst.Grant sake3 = new PairsFirst.Grant("D3", "J1", j1, "D1");
    PairsFirst.Grant sake2 = new PairsFirst.Grant("D2", "J3", j3, "D1");
    List<PairsFirst.Grant> grants = List.of(own1, own2, sake3, own2b, sake2);

    assertEquals(List.of(), PairsFirst.takenBack(grants, Set.of()), "every pair laid: nothing is taken back");
    assertEquals(List.of(sake3), PairsFirst.takenBack(grants, Set.of("D2")), "D3 is laid, D2 is not");
    assertEquals(List.of(sake3, sake2), PairsFirst.takenBack(grants, Set.of("D4")));
    assertEquals(List.of(), PairsFirst.takenBack(List.of(own1, own2), Set.of("D2")), "a pair's own necks stay");

    Map<String, org.locationtech.jts.geom.Geometry> necks = PairsFirst.necks(List.of(own1, own2, own2b, sake2));
    assertEquals(Set.of("D1", "D2"), necks.keySet(), "D3 necks nowhere any more");
    assertEquals(8.0, necks.get("D2").getArea(), 1e-9, "both of D2's ends");
    assertEquals(4.0, necks.get("D1").getArea(), 1e-9);
  }

  /**
   * A connector of two rows of ten pins at 0.4 mm, 3.08 mm apart (the mainboard's J1603), at x = 13.42 and 16.5 on the
   * front; the pair's two pins in the far row (pins 6 and 7 of it), its other end on the back at x = 4. A
   * ground pin of each row stands on either side of the pair's, with a plane for them.
   */
  static Board twoRows() {
    Rules rules = new Rules(0.2, 0.2);
    rules.viaDiameter = 0.45;
    rules.viaDrill = 0.25;
    Board board = Board.rectangle(26, 20, rules, List.of("F.Cu", "GND", "B.Cu"));
    board.netNames.put(0, "D_P");
    board.netNames.put(1, "D_N");
    board.netNames.put(2, "GND");
    board.planeNets.add(2);
    board.powerLayers.add(1);
    board.pours.add(new to.etc.rr.board.Pour(2, 1, Geo.box(0.5, 0.5, 25.5, 19.5)));
    to.etc.rr.board.Component j = new to.etc.rr.board.Component("J1");
    int id = 0;
    for (int row = 0; row < 2; row++) {
      for (int k = 0; k < 10; k++) {
        int net = k == 4 || k == 7 ? 2 : row == 1 && k == 5 ? 0 : row == 1 && k == 6 ? 1 : -1;
        board.pads.add(Pad.rect(id, row == 0 ? 13.42 : 16.5, 8 + 0.4 * k, 0.7, 0.2, net, 0.0, "J1-" + (id + 1), Set.of(0)));
        j.pads.add(id++);
      }
    }
    board.components = new ArrayList<>(List.of(j));
    board.pads.add(Pad.rect(id++, 4, 10.0, 0.6, 0.2, 0, 0.0, "R1-1", Set.of(2)));
    board.pads.add(Pad.rect(id++, 4, 10.4, 0.6, 0.2, 1, 0.0, "R1-2", Set.of(2)));
    board.pairs = new ArrayList<>(List.of(new Pair("D", 0, 1, 0.2, 0.2, 0.1, Map.of())));
    return board;
  }

  /**
   * T92 ({@code we.pairs.channelVias}): the pair runs under the near row and comes up between the rows, by a via each
   * beside its pins, and all is laid by the rules; the ground pins keep their way to the plane.
   */
  @Test
  void aFarRowsPairComesUpBetweenTheRows() {
    boolean was = PairNets.CHANNEL_VIAS;
    try {
      PairNets.CHANNEL_VIAS = true;
      Board board = twoRows();
      RoutingResult r = route(board);
      assertTrue(r.violations.isEmpty(), () -> r.violations.toString());
      assertTrue(r.unrouted.isEmpty(), () -> r.unrouted + " " + r.pairs + " " + r.stats.paired);
      Pairs.Report p = r.pairs.get(0);
      assertTrue(p.routed() && p.how().contains("by vias beside its pads"), p.how());
      assertTrue(p.differ() <= 0.1 + 1e-9, p + "");
      List<Pad> its = new ArrayList<>(r.vias.stream().filter(v -> v.netId < 2).toList());
      assertEquals(2, its.size());
      for (Pad v : its) {
        assertTrue(v.centre()[0] > 13.77 && v.centre()[0] < 16.15, "between the rows: " + v.centre()[0]);
      }
      assertApart(board, r);
      // each net one piece of copper from pin to pad
      for (int net = 0; net < 2; net++) {
        Pad at = its.get(its.get(0).netId == net ? 0 : 1);
        assertEquals(net, at.netId);
        Set<Integer> on = new java.util.TreeSet<>();
        for (var e : r.polylines.entrySet()) {
          if (r.wireNet.get(e.getKey()) == net && Geo.line(e.getValue()).distance(Geo.point(at.centre()[0], at.centre()[1])) < 1e-6) {
            on.add(r.wireLayer.get(e.getKey()));
          }
        }
        assertEquals(Set.of(0, 2), on);
      }
    } finally {
      PairNets.CHANNEL_VIAS = was;
    }
  }

  /**
   * T109: the check of the pads shut in looks at the board with the planes' vias on it, which go in before anything else
   * is routed: pad S stands in a channel whose mouth the via of the plane pad before it closes (the mainboard's J1604-104).
   * A pad alone in its net needs no way out, so it is not named.
   */
  @Test
  void aPadThePlanesViasShutInIsNamedButNotOneAloneInItsNet() {
    boolean was = PairsFirst.LEAVE_WIDE;
    PairsFirst.LEAVE_WIDE = true;
    try {
      for (boolean via : new boolean[] {false, true}) {
        for (boolean other : new boolean[] {true, false}) {
          Board board = Board.rectangle(30, 20, new Rules(0.25, 0.2), List.of("F.Cu", "B.Cu"));
          board.pads.add(Pad.rect(0, 5, 10, 1.0, 1.4, 0, 0, "P", Set.of(0)));
          board.pads.add(Pad.rect(1, 8, 10, 0.4, 0.4, 1, 0, "S", Set.of(0)));
          if (other) {
            board.pads.add(Pad.rect(2, 25, 5, 0.4, 0.4, 1, 0, "S2", Set.of(0)));
          }
          for (double[] b : new double[][] {{6.45, 9.0, 9.0, 9.3}, {6.45, 10.7, 9.0, 11.0}, {8.8, 9.0, 9.0, 11.0}}) {
            board.obstacles.add(new to.etc.rr.board.Obstacle(Geo.box(b[0], b[1], b[2], b[3]), 9, Set.of(0)));
          }
          if (via) {
            board.planeNets = new java.util.LinkedHashSet<>(Set.of(0));
            board.pours = new ArrayList<>(List.of(new to.etc.rr.board.Pour(0, 1, Geo.box(1, 1, 29, 19))));
          }
          assertEquals(via && other ? Set.of(1) : Set.of(), PairsFirst.shutPads(board, Set.of(0), Router.args().workers(1)), "via " + via + ", other " + other);
        }
      }
    } finally {
      PairsFirst.LEAVE_WIDE = was;
    }
  }

  /**
   * T125: the pairs are laid again for a pad they shut in on a board where another pair is routed as two loose nets too
   * (phaseloom's /RF and /Q, beside /I that walled U4 in), but not where a pair is missing.
   */
  @Test
  void aPairRoutedAsTwoLooseNetsIsNotAMissingOne() {
    PairNets.Laid laid = new PairNets.Laid(PairNets.Outcome.LAID, 1);
    PairNets.Laid none = new PairNets.Laid(PairNets.Outcome.NOT_A_PAIR, -1);
    PairNets.Laid brief = new PairNets.Laid(PairNets.Outcome.SHORT, -1);
    PairNets.Laid failed = new PairNets.Laid(PairNets.Outcome.FAILED, 2);
    assertTrue(PairsFirst.roomToGive(List.of(laid, laid)));
    assertTrue(PairsFirst.roomToGive(List.of(laid, none, brief)));
    assertFalse(PairsFirst.roomToGive(List.of(laid, none, failed)));
  }

  /**
   * T125: a laying of the pairs that frees a pad is not taken where a pair pays for it with a long way round (ssla's USB pair,
   * 17 mm to 56) or with its tuning; a pair that was over its limit before may stay so.
   */
  @Test
  void aPairIsNotSpoiltToFreeAPad() {
    assertTrue(PairsFirst.worse(17.1, false, 55.8, true));
    assertTrue(PairsFirst.worse(17.1, true, 55.8, true));
    assertTrue(PairsFirst.worse(17.1, false, 24.3, true));
    assertFalse(PairsFirst.worse(17.1, false, 24.3, false));
    assertFalse(PairsFirst.worse(34.6, true, 21.6, true));
  }

  /**
   * T109: where a pair is lost to the place kept round a pad, the pad's connection is laid with the pairs instead: to the
   * nearest pad of its net that is not shut in itself; none for a pad of a plane net.
   */
  @Test
  void aShutPadsConnectionGoesToTheNearestPadThatIsNotShutIn() {
    Board board = Board.rectangle(30, 20, new Rules(0.25, 0.2), List.of("F.Cu", "B.Cu"));
    for (int k = 0; k < 3; k++) {
      board.pads.add(Pad.rect(k, 5 + 5 * k, 10, 0.4, 0.4, 7, 0, "", Set.of(0)));
    }
    to.etc.rr.plan.WaysLeft.Way first = to.etc.rr.plan.WaysLeft.round(board, board.pads.get(0)).get(0);
    to.etc.rr.plan.WaysLeft.Way second = to.etc.rr.plan.WaysLeft.round(board, board.pads.get(1)).get(0);
    org.junit.jupiter.api.Assertions.assertArrayEquals(new int[] {0, 1}, PairsFirst.connection(board, 0, List.of(first)));
    org.junit.jupiter.api.Assertions.assertArrayEquals(new int[] {0, 2}, PairsFirst.connection(board, 0, List.of(first, second)));
    board.planeNets = new java.util.LinkedHashSet<>(Set.of(7));
    org.junit.jupiter.api.Assertions.assertNull(PairsFirst.connection(board, 0, List.of(first)));
  }
}
