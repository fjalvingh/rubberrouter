package to.etc.rr.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;

/**
 * T116 (the mutation run found 38 % of the reached mutants of {@link Ripup} killed): each pass on a routing made badly by
 * hand, whose better form is known.
 */
class RipupTest {
  private boolean was;

  @BeforeEach
  void checkEveryUndo() {
    was = Ripup.checkUndo;
    Ripup.checkUndo = true; // (a try that is not kept leaves the board exactly as it was)
  }

  @AfterEach
  void restore() {
    Ripup.checkUndo = was;
  }

  /**
   * A wall at x 15 with a gap at y 5 and one at y 15, each with room for one trace. Net 0 (y 14) and net 1 (y {@code y1})
   * are nearest the upper gap.
   */
  private static Board gaps(double y1) {
    Board board = Board.rectangle(30, 20, new Rules(0.2, 0.2), null);
    board.pads.add(Pad.circle(0, 12, 14, 0.4, 0));
    board.pads.add(Pad.circle(1, 18, 14, 0.4, 0));
    board.pads.add(Pad.circle(2, 12, y1, 0.4, 1));
    board.pads.add(Pad.circle(3, 18, y1, 0.4, 1));
    for (double[] y : new double[][] {{0, 4.65}, {5.35, 14.65}, {15.35, 20}}) {
      board.addKeepout(
          List.of(new double[] {14.5, y[0]}, new double[] {15.5, y[0]}, new double[] {15.5, y[1]}, new double[] {14.5, y[1]}),
          null);
    }
    return board;
  }

  private static Context context(Board board) {
    Options options = new Options();
    options.portfolio = 1;
    options.slide = false;
    return ContextTest.context(board, options);
  }

  private static Connection of(Context ctx, int net) {
    return ctx.conns.values().stream().filter(c -> c.netId == net && c.parent == null).findFirst().orElseThrow();
  }

  private static void place(Context ctx, Connection c) {
    assertTrue(Paths.place(ctx, c, Paths.find(ctx, c, Paths.how().hardCap(true)), Paths.how().hardCap(true)));
  }

  private static double copper(Context ctx, Connection c) {
    return ctx.copper().get(c.wireId);
  }

  private static void assertSound(Context ctx) {
    for (Layer layer : ctx.layers) {
      assertTrue(layer.state.overflowedGates().isEmpty());
      assertEquals(List.of(), layer.state.invariantErrors());
    }
  }

  /** Net 1 holds the upper gap and net 0, which is nearer to it, goes by the lower one. */
  private static Context wrongWayRound() {
    Context ctx = context(gaps(11));
    place(ctx, of(ctx, 1));
    place(ctx, of(ctx, 0));
    assertTrue(copper(ctx, of(ctx, 0)) > 15, "net 0 goes by the lower gap");
    assertTrue(copper(ctx, of(ctx, 1)) < 12);
    return ctx;
  }

  @Test
  void refineTakesTheShortWayOnceItIsFree() {
    Context ctx = wrongWayRound();
    ctx.rip(of(ctx, 1).wireId);
    Connection c = of(ctx, 0);
    assertEquals(0, Ripup.refine(ctx, 2, Set.of(c.wireId)), "held");
    assertTrue(copper(ctx, c) > 15);
    assertEquals(1, Ripup.refine(ctx, 2, Set.of()));
    assertTrue(copper(ctx, c) < 7);
    assertEquals(0, Ripup.refine(ctx, 2, Set.of()), "nothing more to win");
    assertSound(ctx);
  }

  @Test
  void untangleMovesTheTraceInTheShortWay() {
    Context ctx = wrongWayRound();
    double before = copper(ctx, of(ctx, 0)) + copper(ctx, of(ctx, 1));
    assertEquals(1, Ripup.untangle(ctx, Set.of(), 3));
    assertTrue(copper(ctx, of(ctx, 0)) < 7);
    assertTrue(copper(ctx, of(ctx, 0)) + copper(ctx, of(ctx, 1)) < before - 2);
    assertTrue(ctx.unrouted.isEmpty());
    assertSound(ctx);
  }

  @Test
  void untangleLeavesAHeldTraceWhereItIs() {
    for (int held = 0; held < 2; held++) {
      Context ctx = wrongWayRound();
      double long0 = copper(ctx, of(ctx, 0));
      double short1 = copper(ctx, of(ctx, 1));
      assertEquals(0, Ripup.untangle(ctx, Set.of(of(ctx, held).wireId), 3));
      assertEquals(long0, copper(ctx, of(ctx, 0)), 1e-9);
      assertEquals(short1, copper(ctx, of(ctx, 1)), 1e-9);
    }
  }

  @Test
  void untangleKeepsNothingThatWinsNothing() {
    Context ctx = context(gaps(11));
    place(ctx, of(ctx, 0));
    place(ctx, of(ctx, 1));
    assertEquals(0, Ripup.untangle(ctx, Set.of(), 3));
    assertSound(ctx);
  }

  @Test
  void settleFromTheWrongWayRoundEndsShort() {
    Context ctx = wrongWayRound();
    Ripup.settle(ctx);
    assertTrue(copper(ctx, of(ctx, 0)) < 7);
    assertTrue(ctx.unrouted.isEmpty());
    assertSound(ctx);
  }

  /**
   * Two layers; net 1's pads sit against the top and bottom edge, so whatever of net 0 (left to right) comes after it must
   * go over it through vias.
   */
  private static Context over() {
    Board board = Board.rectangle(30, 20, new Rules(0.2, 0.2), List.of("F.Cu", "B.Cu"));
    board.pads.add(Pad.circle(0, 5, 10, 0.5, 0, "", Set.of(0), false));
    board.pads.add(Pad.circle(1, 25, 10, 0.5, 0, "", Set.of(0), false));
    board.pads.add(Pad.circle(2, 15, 0.9, 0.5, 1, "", Set.of(0), false));
    board.pads.add(Pad.circle(3, 15, 19.1, 0.5, 1, "", Set.of(0), false));
    Context ctx = context(board);
    place(ctx, of(ctx, 1));
    place(ctx, of(ctx, 0));
    assertEquals(2, Ripup.activeVias(ctx));
    return ctx;
  }

  @Test
  void replanDropsViasThatAreNoLongerNeeded() {
    Context ctx = over();
    ctx.rip(of(ctx, 1).wireId);
    Connection c = of(ctx, 0);
    double before = copper(ctx, c);
    assertEquals(0, Ripup.refine(ctx, 2, Set.of()), "what goes through vias is replan's");
    assertEquals(0, Ripup.replan(ctx, 3, Set.of(c.wireId)), "held");
    assertEquals(2, Ripup.activeVias(ctx));
    assertEquals(1, Ripup.replan(ctx, 3, Set.of()));
    assertEquals(0, Ripup.activeVias(ctx));
    assertEquals(0, c.sites.length);
    assertTrue(c.routed());
    assertTrue(copper(ctx, c) <= before);
    assertSound(ctx);
  }

  @Test
  void replanLeavesViasThatAreNeeded() {
    Context ctx = over();
    double before = copper(ctx, of(ctx, 0));
    Ripup.replan(ctx, 3, Set.of()); // (it may find them a better place)
    assertEquals(2, Ripup.activeVias(ctx));
    assertTrue(of(ctx, 0).routed());
    assertTrue(copper(ctx, of(ctx, 0)) <= before);
    assertSound(ctx);
  }

  @Test
  void aViaIsWorthTheRoomItTakesOnEveryLayer() {
    assertEquals(2 * (0.6 + 2 * 0.2 + 0.2), Ripup.viaWorth(over()), 1e-9);
  }

  /** Both nets through the upper gap, which has room for one: the capacity not looked at. */
  private static Context overfull(Board board) {
    Context ctx = context(board);
    for (int net = 0; net < 2; net++) {
      Connection c = of(ctx, net);
      assertTrue(Paths.place(ctx, c, Paths.find(ctx, c, Paths.how().congestion(false)), Paths.how()));
    }
    assertTrue(Ripup.overFull(ctx));
    return ctx;
  }

  @Test
  void tryLegaliseMovesOneTraceOutOfAnOverFullGate() {
    for (int violator = 0; violator < 2; violator++) {
      Context ctx = overfull(gaps(11));
      int w = of(ctx, violator).wireId;
      double stays = copper(ctx, of(ctx, violator));
      int[] done = Ripup.tryLegalise(ctx, Set.of(w));
      assertEquals(1, done[0], "moved");
      assertTrue(done[2] > 0, "gates over-full at the start");
      assertTrue(ctx.unrouted.isEmpty());
      assertEquals(stays, copper(ctx, of(ctx, violator)), 1e-9, "the one not in violation gives way first");
      assertTrue(copper(ctx, of(ctx, 1 - violator)) > 12, "by the other gap");
      assertSound(ctx);
    }
  }

  /** Only the upper gap: nowhere for either to go. */
  private static Board oneGap() {
    Board board = gaps(11);
    board.addKeepout(List.of(new double[] {14.5, 4}, new double[] {15.5, 4}, new double[] {15.5, 6}, new double[] {14.5, 6}), null);
    return board;
  }

  @Test
  void tryLegaliseLeavesWhatCannotGoElsewhereAsItWas() {
    Context ctx = overfull(oneGap());
    double a = copper(ctx, of(ctx, 0));
    double b = copper(ctx, of(ctx, 1));
    int[] done = Ripup.tryLegalise(ctx, Set.of());
    assertEquals(0, done[0]);
    assertTrue(done[1] >= 2, "each was tried");
    assertTrue(Ripup.overFull(ctx));
    assertEquals(a, copper(ctx, of(ctx, 0)), 1e-9);
    assertEquals(b, copper(ctx, of(ctx, 1)), 1e-9);
  }

  @Test
  void legaliseTakesOffWhatIsOverAndPlacesItWhereThereIsRoom() {
    Context ctx = overfull(gaps(11));
    Ripup.legalise(ctx);
    assertTrue(ctx.unrouted.isEmpty());
    assertSound(ctx);
    ctx = overfull(oneGap());
    Ripup.legalise(ctx);
    assertEquals(1, ctx.unrouted.size());
    assertSound(ctx);
  }

  @Test
  void legaliseTakesOffThePrizedNetLast() {
    for (int prized = 0; prized < 2; prized++) {
      Board board = oneGap();
      board.prized = Set.of(prized);
      Context ctx = overfull(board);
      Ripup.legalise(ctx);
      assertTrue(of(ctx, prized).routed(), "net " + prized);
      assertFalse(of(ctx, 1 - prized).routed());
    }
  }
}
