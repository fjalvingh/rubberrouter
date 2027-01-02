package to.etc.rr.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Polygon;
import to.etc.rr.board.Board;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pour;
import to.etc.rr.geom.Geo;

/**
 * T116 (the mutation run left 63 of the 175 mutants of {@link Planes}'s count not caught, and T114's defect stood in it):
 * what the count joins and what it does not, on boards whose answer is known. The board of {@link PlanesTest#board}: 30 by
 * 20 mm, a pour of PLANE over (1, 1) to (29, 19), pads A at (5, 10) and B at (25, 10), 1 mm square.
 */
class PlanesCountTest {
  private static final int PLANE = PlanesTest.PLANE;
  private static final int OTHER = PlanesTest.OTHER;

  /** Four short traces of OTHER, one square to each spoke of pad A, 0.5 from the pad's edge. */
  private static final double[][][] RING = {
    {{4.0, 9.7}, {4.0, 10.3}}, {{6.0, 9.7}, {6.0, 10.3}}, {{4.7, 9.0}, {5.3, 9.0}}, {{4.7, 11.0}, {5.3, 11.0}}
  };

  /** Two traces of OTHER in one line across the pour, their ends 0.9 apart: 0.3 of fill between them. */
  private static final double[][][] NARROW = {{{15, 0.5}, {15, 9.55}}, {{15, 10.45}, {15, 19.5}}};

  private static Pour.Fill fill(Pour.Join join) {
    return new Pour.Fill(0.0, 0.2, 0.5, 0.5, join);
  }

  private static Pour.Fill least(double zone, double least) {
    return new Pour.Fill(zone, least, 0.0, 0.0, Pour.Join.SOLID);
  }

  private static Planes.Count count(Board b, double[][]... traces) {
    return PlanesTest.count(b, traces);
  }

  /** The count with the traces given as net, points. */
  private static List<Planes.Count> counts(Board b, boolean strict, int[] nets, double[][]... traces) {
    Map<Integer, List<double[]>> lines = new LinkedHashMap<>();
    Map<Integer, Integer> net = new LinkedHashMap<>();
    Map<Integer, Integer> layer = new LinkedHashMap<>();
    for (int i = 0; i < traces.length; i++) {
      lines.put(100 + i, List.of(traces[i]));
      net.put(100 + i, nets[i]);
      layer.put(100 + i, 0);
    }
    return strict
        ? Planes.strict(b, b, lines, net, layer, Map.of(), Set.of(PLANE))
        : Planes.count(b, b, lines, net, layer, Map.of());
  }

  private static Obstacle copper(double x0, double y0, double x1, double y1, int net) {
    Obstacle o = new Obstacle((Polygon) Geo.box(x0, y0, x1, y1), net, Set.of(0));
    o.copper = net < 0;
    return o;
  }

  @Test
  void spokesThroughOnlyCutsAPadThatGoesThroughTheBoard() {
    assertEquals(1, count(PlanesTest.board(fill(Pour.Join.SPOKES_THROUGH)), RING).groups(), "a pad of one layer is joined solid");
    Board b = Board.rectangle(30, 20, new to.etc.rr.board.Rules(0.2, 0.2), List.of("F.Cu", "B.Cu"));
    Board one = PlanesTest.board(fill(Pour.Join.SPOKES_THROUGH));
    b.netNames = one.netNames;
    b.pads.add(Pad.rect(0, 5, 10, 1, 1, PLANE, 0, "A", null));
    b.pads.add(one.pads.get(1));
    b.pours = one.pours;
    b.planeNets = one.planeNets;
    assertEquals(2, count(b, RING).groups());
  }

  @Test
  void aPadsOwnJoinGoesBeforeTheZones() {
    Board b = PlanesTest.board(fill(Pour.Join.SOLID));
    b.pads.get(0).join = Pour.Join.SPOKES;
    assertEquals(2, count(b, RING).groups());
    b = PlanesTest.board(fill(Pour.Join.SPOKES));
    b.pads.get(0).join = Pour.Join.SOLID;
    assertEquals(1, count(b, RING).groups());
    b = PlanesTest.board(fill(Pour.Join.SOLID));
    b.pads.get(0).join = Pour.Join.NONE;
    assertEquals(2, count(b).groups(), "not joined at all");
  }

  @Test
  void copperAcrossASpokeCutsItThoughItsEndIsInTheFill() {
    Board b = PlanesTest.board(fill(Pour.Join.SPOKES));
    assertEquals(1, count(b).groups());
    // a speck of another net in the gap on each spoke: 0.2 of clearance round it is wider than the spoke
    double[][] at = {{4.25, 10}, {5.75, 10}, {5, 9.25}, {5, 10.75}};
    for (double[] p : at) {
      b.obstacles.add(copper(p[0] - 0.05, p[1] - 0.05, p[0] + 0.05, p[1] + 0.05, OTHER));
    }
    assertEquals(2, count(b).groups());
    b.obstacles.remove(0);
    assertEquals(1, count(b).groups(), "one spoke is whole");
  }

  @Test
  void copperOfNoNetCutsTheFillAndAKeepoutDoesNot() {
    Board b = PlanesTest.board(null);
    b.obstacles.add(copper(14, 0, 16, 20, -1));
    assertEquals(2, count(b).groups());
    b = PlanesTest.board(null);
    b.addKeepout(List.of(new double[] {14, 0}, new double[] {16, 0}, new double[] {16, 20}, new double[] {14, 20}), null);
    assertEquals(1, count(b).groups());
  }

  @Test
  void theFillKeepsTheLargerOfTheTwoNetsClearances() {
    Pour.Fill how = least(0.0, 0.25);
    assertEquals(1, count(PlanesTest.board(how), NARROW).groups());
    for (int net : new int[] {PLANE, OTHER}) {
      Board b = PlanesTest.board(how);
      b.rules.netClearance.put(net, 0.5);
      assertEquals(2, count(b, NARROW).groups(), "net " + net);
    }
    // the safety margin is in the classes' clearances and not in what the fill keeps
    Board b = PlanesTest.board(how);
    b.rules.clearance = 0.5;
    b.rules.margin = 0.3;
    assertEquals(1, count(b, NARROW).groups());
    b.rules.margin = 0.0;
    assertEquals(2, count(b, NARROW).groups());
  }

  @Test
  void aNarrowedTraceLeavesMoreFill() {
    Board b = PlanesTest.board(least(0.0, 0.5));
    Map<Integer, List<double[]>> lines = Map.of(1, List.of(NARROW[0]), 2, List.of(NARROW[1]));
    Map<Integer, Integer> net = Map.of(1, OTHER, 2, OTHER);
    Map<Integer, Integer> layer = Map.of(1, 0, 2, 0);
    assertEquals(2, Planes.count(b, b, lines, net, layer, Map.of()).get(0).groups());
    b.rules.netWidth.put(OTHER, 0.2);
    // (the ends are round: 0.9 apart, so narrower ends leave more between them)
    assertEquals(1, Planes.count(b, b, lines, net, layer, Map.of(1, 0.02, 2, 0.02)).get(0).groups());
  }

  @Test
  void onlyTheStrictCountKeepsWhatAForeignPadAsksOfItsOwn() {
    Board b = PlanesTest.board(least(0.0, 0.25));
    Pad wall = Pad.rect(7, 15, 10, 1, 17, OTHER, 0, "W", Set.of(0)); // 0.3 of fill at its two ends
    b.pads.add(wall);
    assertEquals(1, counts(b, false, new int[0]).get(0).groups());
    assertEquals(1, counts(b, true, new int[0]).get(0).groups());
    wall.clearance = 0.5;
    assertEquals(1, counts(b, false, new int[0]).get(0).groups());
    assertEquals(2, counts(b, true, new int[0]).get(0).groups());
  }

  @Test
  void aTraceOfTheNetItselfJoinsAPadTheFillDoesNotReach() {
    Board b = PlanesTest.board(null);
    b.pours = new ArrayList<>(List.of(new Pour(PLANE, 0, Geo.box(1, 1, 10, 19))));
    assertEquals(2, count(b).groups());
    assertEquals(1, counts(b, false, new int[] {PLANE}, new double[][] {{5, 10}, {25, 10}}).get(0).groups());
    assertEquals(2, counts(b, false, new int[] {PLANE}, new double[][] {{5, 10}, {20, 10}}).get(0).groups(), "short of B");
    // two pieces of trace that touch are one copper
    assertEquals(1, counts(b, false, new int[] {PLANE, PLANE}, new double[][] {{5, 10}, {15, 10}}, new double[][] {{15, 10}, {25, 10}}).get(0).groups());
  }

  @Test
  void twoPoursOfTheNetThatOverlapAreOneCopper() {
    for (double from : new double[] {14, 16}) {
      Board b = PlanesTest.board(null);
      b.pours = new ArrayList<>(List.of(new Pour(PLANE, 0, Geo.box(1, 1, 15, 19)), new Pour(PLANE, 0, Geo.box(from, 1, 29, 19))));
      Planes.Count c = count(b);
      assertEquals(from < 15 ? 1 : 2, c.groups(), "from " + from);
      assertEquals(2, (int) c.pieces().get(0));
    }
  }

  @Test
  void theGroupsAreToldSmallestFirstAndInWords() {
    Board b = PlanesTest.board(null);
    b.pads.add(Pad.rect(2, 5, 14, 1, 1, PLANE, 0, "C", Set.of(0)));
    b.pads.add(Pad.rect(3, 15, 5, 1, 1, PLANE, 0, "D", Set.of(0)));
    b.pads.add(Pad.rect(4, 15, 15, 1, 1, PLANE, 0, "E", Set.of(0)));
    // walls at x 10 and x 20: A and C left, D and E between, B right
    Planes.Count c = count(b, new double[][] {{10, 0.5}, {10, 19.5}}, new double[][] {{20, 0.5}, {20, 19.5}});
    assertEquals(5, c.pads());
    assertEquals(3, c.groups());
    assertEquals(2, c.open());
    assertEquals(2, c.largest());
    assertEquals(1, c.alone());
    assertEquals(List.of(List.of(1), List.of(0, 2)), c.cut());
    assertEquals(c.groupOf().get(0), c.groupOf().get(2));
    assertEquals(c.groupOf().get(3), c.groupOf().get(4));
    assertEquals(3, Set.copyOf(c.groupOf().values()).size());
    String said = Planes.said(List.of(c), b).get(0);
    assertEquals(true, said.startsWith("PLANE: 5 pads in 3 groups (2 open; the largest 2, 1 alone); its fill in 3 on F.Cu pieces"), said);
    Board whole = PlanesTest.board(null);
    said = Planes.said(List.of(count(whole)), whole).get(0);
    assertEquals("PLANE: 2 pads, joined; its fill in 1 on F.Cu piece", said);
  }

  private static List<Planes.Starved> starved(Board b, int[] nets, double[][]... traces) {
    Map<Integer, List<double[]>> lines = new LinkedHashMap<>();
    Map<Integer, Integer> net = new LinkedHashMap<>();
    Map<Integer, Integer> layer = new LinkedHashMap<>();
    for (int i = 0; i < traces.length; i++) {
      lines.put(100 + i, List.of(traces[i]));
      net.put(100 + i, nets[i]);
      layer.put(100 + i, 0);
    }
    return Planes.starved(b, b, lines, net, layer, Map.of());
  }

  @Test
  void aPadWithOneSpokeIsStarved() {
    Board b = PlanesTest.board(fill(Pour.Join.SPOKES));
    assertEquals(List.of(), starved(b, new int[0]));
    int[] other = {OTHER, OTHER, OTHER};
    List<Planes.Starved> one = starved(b, other, RING[0], RING[1], RING[2]);
    assertEquals(1, one.size());
    assertEquals(0, one.get(0).pad().padId);
    assertEquals(0, one.get(0).layer());
    assertEquals(1, one.get(0).spokes());
    assertEquals(true, one.get(0).fill().contains(Geo.point(15, 10)));
    assertEquals(List.of(), starved(b, new int[] {OTHER, OTHER}, RING[0], RING[1]), "two spokes are enough");
    assertEquals(List.of(), starved(b, new int[] {OTHER, OTHER, OTHER, OTHER}, RING), "a pad with none is not counted");
    // a trace of the net from the pad into the fill is a spoke more
    assertEquals(List.of(), starved(b, new int[] {OTHER, OTHER, OTHER, PLANE}, RING[0], RING[1], RING[2], new double[][] {{5, 10}, {3, 8}}));
  }

  @Test
  void aRoundPadsSpokesGoAtFortyFiveDegrees() {
    Board b = PlanesTest.board(fill(Pour.Join.SPOKES));
    b.pads.set(0, Pad.circle(0, 5, 10, 0.5, PLANE, "A", Set.of(0), false));
    // traces square to the diagonals, 1 mm from the middle: they cut the spokes of a round pad
    double r = Math.sqrt(0.5);
    double w = 0.2;
    List<double[][]> cut = new ArrayList<>();
    for (int[] s : new int[][] {{1, 1}, {-1, 1}, {-1, -1}}) {
      double x = 5 + s[0] * r;
      double y = 10 + s[1] * r;
      cut.add(new double[][] {{x - s[1] * s[0] * s[0] * w, y + s[0] * w}, {x + s[1] * s[0] * s[0] * w, y - s[0] * w}});
    }
    List<Planes.Starved> one = starved(b, new int[] {OTHER, OTHER, OTHER}, cut.toArray(new double[0][][]));
    assertEquals(1, one.size());
    assertEquals(1, one.get(0).spokes());
    b.pads.get(0).spokeAngle = 0; // (now along the axes, past those traces)
    assertEquals(List.of(), starved(b, new int[] {OTHER, OTHER, OTHER}, cut.toArray(new double[0][][])));
  }
}
