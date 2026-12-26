package to.etc.rr.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import to.etc.rr.Router;
import to.etc.rr.board.Board;
import to.etc.rr.board.Locals;
import to.etc.rr.board.Pair;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;
import to.etc.rr.io.Dsn;

/** A pair narrowed inside a rule area ({@code -Dwe.pairs.neck}: {@link PairNets#sideOf}, {@link PairNets#runs}). */
class PairNeckTest {
  // the mainboard's figures: 0.205 mm traces at a pitch of 0.409 outside, 0.1 at 0.201 in NECK_*
  private static final double HALF = 0.2045;
  private static final double WIDTH = 0.205;
  private static final double NHALF = 0.1005;
  private static final double NWIDTH = 0.1;

  /** A pair whose neck's area is x 4 to 20 and its core x 5 to 20 (a band 1 mm deep: more than the move of 0.104). */
  private static PairNets.Fat fat() {
    PairNets.Neck k = new PairNets.Neck("NECK", Geo.box(4, -5, 20, 5), Geo.box(5, -4, 19, 4), null, NHALF, NWIDTH, 0.101);
    return new PairNets.Fat(new Pair("X", 1, 2), 9, null, null, HALF, WIDTH, 0.5, 0.4, 0.2, 0.201, Set.of(), 2, List.of(k));
  }

  private static double yAt(List<double[]> line, double x) {
    for (int i = 0; i + 1 < line.size(); i++) {
      double[] a = line.get(i);
      double[] b = line.get(i + 1);
      if (a[0] <= x && x <= b[0] && b[0] > a[0]) {
        return a[1] + (b[1] - a[1]) * (x - a[0]) / (b[0] - a[0]);
      }
    }
    throw new AssertionError("no point at x " + x);
  }

  @Test
  void aSideMovesInAt45DegreesBeforeTheCoreAndKeepsItsPitchInside() {
    List<double[]> left = PairNets.sideOf(fat(), List.of(new double[] {0, 0}, new double[] {10, 0}), 1.0, 0);
    double move = HALF - NHALF;
    assertEquals(HALF, yAt(left, 2.0), 1e-9, "outside: the pair's pitch");
    assertEquals(HALF, yAt(left, 5.0 - move), 1e-9, "the move starts as far before the core as it moves in");
    assertEquals(HALF - move / 2.0, yAt(left, 5.0 - move / 2.0), 1e-9, "45 degrees");
    assertEquals(NHALF, yAt(left, 5.0), 1e-9, "at the core's edge: the neck's pitch");
    assertEquals(NHALF, yAt(left, 9.0), 1e-9, "inside");
    List<double[]> right = PairNets.sideOf(fat(), List.of(new double[] {0, 0}, new double[] {10, 0}), -1.0, 0);
    assertEquals(-NHALF, yAt(right, 9.0), 1e-9);
  }

  @Test
  void aSideLeavingTheCoreMovesOutAfterIt() {
    List<double[]> left = PairNets.sideOf(fat(), List.of(new double[] {10, 0}, new double[] {0, 0}), 1.0, 0); // (going west: the left is -y)
    java.util.Collections.reverse(left);
    double move = HALF - NHALF;
    assertEquals(-NHALF, yAt(left, 6.0), 1e-9);
    assertEquals(-HALF, yAt(left, 5.0 - move), 1e-9);
  }

  @Test
  void aSideIsDrawnNarrowInsideTheAreaAndAtItsWidthOutside() {
    List<PairNets.Run> runs = PairNets.runs(fat(), List.of(new double[] {0, HALF}, new double[] {10, NHALF}), 0);
    assertEquals(2, runs.size());
    assertEquals(WIDTH, runs.get(0).width(), 1e-12);
    assertEquals(0.201, runs.get(0).gap(), 1e-12);
    assertEquals(NWIDTH, runs.get(1).width(), 1e-12);
    assertEquals(0.101, runs.get(1).gap(), 1e-12);
    assertEquals(4.0, runs.get(0).pts().get(runs.get(0).pts().size() - 1)[0], 1e-9, "cut at the area's edge");
    assertEquals(4.0, runs.get(1).pts().get(0)[0], 1e-9);
  }

  /** With the wide trace's line known, a side is narrow from where it starts to move in, not from the area's edge: before that the pair has its full pitch. */
  @Test
  void aSideIsNarrowFromWhereItMovesIn() {
    List<double[]> centre = List.of(new double[] {0, 0}, new double[] {10, 0});
    double move = HALF - NHALF;
    for (double sign : new double[] {1.0, -1.0}) {
      List<PairNets.Run> runs = PairNets.runs(fat(), PairNets.sideOf(fat(), centre, sign, 0), centre, 0);
      assertEquals(2, runs.size());
      assertEquals(WIDTH, runs.get(0).width(), 1e-12);
      assertEquals(NWIDTH, runs.get(1).width(), 1e-12);
      assertEquals(5.0 - move, runs.get(1).pts().get(0)[0], 1e-9, "narrow from where the side leaves the pair's pitch");
      assertEquals(sign * HALF, runs.get(1).pts().get(0)[1], 1e-9);
    }
  }

  /**
   * The mainboard's ETH_TRD1 at J1601: the pair runs along the band between the area's edge (y = 5) and its core (y = 4),
   * at its full pitch, one side inside the area and one just outside. Both sides keep the pair's width; by the area
   * alone the inner one was drawn narrow, 0.4 mm from the other.
   */
  @Test
  void aPairAlongTheBandKeepsItsWidthOnBothSides() {
    List<double[]> centre = List.of(new double[] {6, 4.9}, new double[] {18, 4.9});
    List<double[]> outer = PairNets.sideOf(fat(), centre, 1.0, 0);
    List<double[]> inner = PairNets.sideOf(fat(), centre, -1.0, 0);
    assertEquals(4.9 + HALF, outer.get(0)[1], 1e-9, "outside the area");
    assertEquals(4.9 - HALF, inner.get(0)[1], 1e-9, "inside it, at the pair's pitch");
    for (List<double[]> side : List.of(outer, inner)) {
      List<PairNets.Run> runs = PairNets.runs(fat(), side, centre, 0);
      assertEquals(1, runs.size());
      assertEquals(WIDTH, runs.get(0).width(), 1e-12);
      assertEquals(0.201, runs.get(0).gap(), 1e-12);
    }
    assertEquals(NWIDTH, PairNets.runs(fat(), inner, 0).get(0).width(), 1e-12, "without the line: by the area, as before");
  }

  /**
   * The mainboard's ETH_TRD1 at J1601: the wide trace's line starts in the band (4.5, the core from 4), and before its
   * start the side comes in from a pad a millimetre off to its place 0.1 mm from the middle. That part is farther from
   * the line's start than the pair's side is from its line, and is no part of the pair at its full pitch: narrow, by the area.
   */
  @Test
  void aSideBeforeTheLinesStartGoesByTheArea() {
    List<double[]> centre = List.of(new double[] {12, 4.5}, new double[] {12, 8});
    List<double[]> side = List.of(new double[] {11, 2.5}, new double[] {11, 3.5}, new double[] {11.9, 4.3}, new double[] {11.9, 4.5});
    List<PairNets.Run> runs = PairNets.runs(fat(), side, centre, 0);
    assertEquals(1, runs.size());
    assertEquals(NWIDTH, runs.get(0).width(), 1e-12);
  }

  /**
   * The same end with the line turning at once along the band: the side's way from its pad then lies abeam of the
   * line, not before its start, and far from it. Only a side as far from the line as the pair's pitch asks is part
   * of the pair there.
   */
  @Test
  void aSideOnItsWayFromItsPadAbeamOfTheLineGoesByTheArea() {
    List<double[]> centre = List.of(new double[] {8, 4.5}, new double[] {16, 4.5});
    List<double[]> side = List.of(new double[] {9, 2.5}, new double[] {9, 3.5}, new double[] {8.1, 4.0}, new double[] {8.1, 4.5 - HALF});
    for (PairNets.Run r : PairNets.runs(fat(), side, centre, 0)) {
      assertEquals(NWIDTH, r.width(), 1e-12);
    }
  }

  /** A lead to a pad inside the core stays narrow though it is farther from the middle than the pair's side: there the wide trace was routed narrow. */
  @Test
  void aLeadInTheCoreStaysNarrow() {
    List<double[]> centre = List.of(new double[] {0, 0}, new double[] {10, 0});
    List<double[]> lead = List.of(new double[] {8, NHALF}, new double[] {10, NHALF}, new double[] {10.5, 0.6});
    List<PairNets.Run> runs = PairNets.runs(fat(), lead, centre, 0);
    assertEquals(1, runs.size());
    assertEquals(NWIDTH, runs.get(0).width(), 1e-12);
  }

  @Test
  void withoutNecksTheSideIsTheOffsetAndOneRun() {
    PairNets.Fat f = new PairNets.Fat(new Pair("X", 1, 2), 9, null, null, HALF, WIDTH, 0.5, 0.4, 0.2, 0.201, Set.of(), 2);
    List<double[]> c = List.of(new double[] {0, 0}, new double[] {10, 0}, new double[] {10, 10});
    List<double[]> a = PairNets.sideOf(f, c, 1.0, 0);
    List<double[]> b = PairNets.offset(c, HALF);
    assertEquals(b.size(), a.size());
    for (int i = 0; i < a.size(); i++) {
      assertEquals(b.get(i)[0], a.get(i)[0], 0.0);
      assertEquals(b.get(i)[1], a.get(i)[1], 0.0);
    }
    List<PairNets.Run> runs = PairNets.runs(f, a, 0);
    assertEquals(1, runs.size());
    assertTrue(runs.get(0).pts() == a, "the line itself");
  }

  @Test
  void aWideNetNarrowsOnlyInTheAreasGivenForIt() {
    Rules r = new Rules(0.2, 0.2);
    r.netWidth.put(9, 0.614);
    r.fixedWidth.add(9);
    Locals l = new Locals();
    l.area("core", Geo.box(0, 0, 1, 1), null);
    l.fixedNecks.put(9, Map.of(0, 0.301));
    assertEquals(0.301, l.width(r, 9, 0, 1L), 1e-12);
    assertEquals(0.614, l.width(r, 9, 0, 0L), 1e-12);
    assertEquals(0.2, l.width(r, 3, 0, 1L), 1e-12, "another net keeps its width there");
  }

  /**
   * T68 ({@code we.pairs.leadsWide}): a lead at the pair's own width has the width and nothing else of its own. In the
   * mainboard's NECK_U1 it is 0.205 mm wide where the pair's nets are 0.1, and keeps the area's 0.1 mm from other
   * copper as they do; outside, in U1's courtyard and beyond it, it is what they are. (As first built it was in no class
   * for the rules: 0.165 mm in U1's courtyard, where the pairs' rule asks 0.2, and 0.15 mm from everything.)
   */
  @Test
  void aLeadAtThePairsWidthKeepsTheRestOfItsRules() throws Exception {
    Board board = Dsn.readDsn("boards-large/omnibone-mainboard.dsn").board;
    board = Router.neck(board).board();
    Rules rules = board.rules.copy();
    rules.locals.netNames = new java.util.LinkedHashMap<>(rules.locals.netNames);
    int pair = -1;
    int plain = -1;
    for (var e : board.netNames.entrySet()) {
      pair = "PCIE_REFCLK_N".equals(e.getValue()) ? e.getKey() : pair;
      plain = "/+15".equals(e.getValue()) ? e.getKey() : plain;
    }
    int narrow = 100001;
    int wide = 100002;
    PairNets.copyRules(rules, pair, narrow, true);
    PairNets.copyRules(rules, pair, wide, false);
    long in = rules.maskAt(144, -140, 0);
    assertEquals(0.1, rules.widthIn(narrow, 0, in), 1e-9);
    assertEquals(0.205, rules.widthIn(wide, 0, in), 1e-9);
    assertEquals(0.1, rules.pair(Rules.track(wide, 0, in), Rules.track(plain, 0, in)), 1e-9);
    assertTrue(!rules.locals.signature(rules, wide).equals(rules.locals.signature(rules, narrow)), "told apart by the planner's memo");
    int others = 0;
    for (double x = 124; x <= 175; x += 0.5) {
      for (double y = -187; y <= -120; y += 0.5) {
        long m = rules.maskAt(x, y, 0);
        double w = rules.widthIn(narrow, 0, m);
        assertEquals(rules.pair(Rules.track(narrow, 0, m), Rules.track(plain, 0, m)), rules.pair(Rules.track(wide, 0, m), Rules.track(plain, 0, m)), 1e-9);
        if (w > 0.1 + 1e-9) {
          assertEquals(w, rules.widthIn(wide, 0, m), 1e-9, "at " + x + ", " + y);
          others++;
        } else {
          assertEquals(0.205, rules.widthIn(wide, 0, m), 1e-9, "at " + x + ", " + y);
        }
      }
    }
    assertTrue(others > 1000, "places outside the necks: " + others);
  }
}
