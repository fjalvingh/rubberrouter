package to.etc.rr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import to.etc.rr.board.Board;
import to.etc.rr.board.Component;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pair;
import to.etc.rr.board.Rules;
import to.etc.rr.realize.LastCheck;

/** T16 ({@link Widen}): a wide net's narrowed trace is as wide as there is room for, when the board is finished. */
class WidenTest {
  static final int BUS = 0;
  static final int OTHER = 1;

  /** BUS, 2 mm wide, from a fuse's pad of 1.25 mm at (10, 10) to a wide one at (32, 10); one layer. */
  static Board board() {
    Rules rules = new Rules(0.2, 0.2);
    rules.netWidth.put(BUS, 2.0);
    rules.minWidth = 0.15;
    Board board = Board.rectangle(40, 20, rules, null);
    board.netNames.put(BUS, "BUS");
    board.netNames.put(OTHER, "OTHER");
    board.pads.add(Pad.rect(0, 10, 10, 1.25, 1.75, BUS, 0.0, "F1-2", null));
    board.pads.add(Pad.rect(1, 32, 10, 3, 3, BUS, 0.0, "J1-1", null));
    return board;
  }

  /** The trace of BUS along {@code line} at 0.8 mm for its first 3 mm, as the router's narrowed end leaves it, and more traces of OTHER at 0.2. */
  @SafeVarargs
  static LastTry.Drawn drawn(Board board, List<double[]> narrow, List<double[]> rest, List<double[]>... others) {
    Map<Integer, List<double[]>> lines = new LinkedHashMap<>();
    Map<Integer, Integer> nets = new LinkedHashMap<>();
    Map<Integer, Integer> layers = new LinkedHashMap<>();
    lines.put(0, narrow);
    lines.put(1, rest);
    nets.put(0, BUS);
    nets.put(1, BUS);
    for (List<double[]> o : others) {
      nets.put(lines.size(), OTHER);
      lines.put(lines.size(), o);
    }
    lines.keySet().forEach(w -> layers.put(w, 0));
    return new LastTry.Drawn(board, lines, nets, layers, Map.of(), new LinkedHashMap<>(Map.of(0, 0.8)), Map.of(), List.of(), Map.of());
  }

  static LastTry.Drawn straight(Board board, List<double[]>... others) {
    return drawn(board, List.of(new double[] {10, 10}, new double[] {13, 10}), List.of(new double[] {13, 10}, new double[] {32, 10}), others);
  }

  /** The width BUS is drawn with at {@code x} of a trace along y = 10. */
  static double at(LastTry.Drawn d, double x) {
    double w = 0.0;
    for (var e : d.polylines().entrySet()) {
      double[] a = e.getValue().get(0);
      double[] b = e.getValue().get(e.getValue().size() - 1);
      if (d.wireNet().get(e.getKey()) == BUS && a[0] < x && x < b[0]) {
        w = Math.max(w, d.wireWidth().getOrDefault(e.getKey(), 2.0));
      }
    }
    return w;
  }

  @Test
  void withNothingNearItIsAsWideAsItsClassUpToThePad() {
    Board board = board();
    LastTry.Drawn is = Widen.widened(board, straight(board));
    for (double x = 10.05; x < 32; x += 0.1) {
      assertEquals(2.0, at(is, x), 1e-9, "at " + x);
    }
    assertEquals(2, is.polylines().size(), "nothing was cut that did not have to be");
  }

  /** A trace of another net 0.95 mm beside it from x = 12 on leaves room there only for a narrower one. */
  @Test
  void besideAnotherTraceItIsAsWideAsFits() {
    Board board = board();
    LastTry.Drawn was = straight(board, List.of(new double[] {12, 10.95}, new double[] {12, 14}));
    LastTry.Drawn is = Widen.widened(board, was);
    assertEquals(2.0, at(is, 10.3), 1e-9);
    // (0.95 to its middle, less 0.1 its half width and 0.2 the clearance: 0.65 a side; in steps of 0.05)
    assertEquals(1.3, at(is, 11.95), 0.051);
    assertTrue(at(is, 11.95) <= 1.3 + 1e-9);
    assertTrue(LastCheck.fresh(LastCheck.faults(board, was), LastCheck.faults(board, is)).isEmpty());
  }

  /** The case an earlier try broke: a trace that leaves the pad at an angle, past the corner of another net's pad beside it. */
  @Test
  void atAnAnglePastANeighboursCornerItKeepsClear() {
    Board board = board();
    board.pads.add(Pad.rect(2, 12.2, 10, 1.25, 1.75, OTHER, 0.0, "F1-1", null));
    LastTry.Drawn was =
        drawn(board, List.of(new double[] {10, 10}, new double[] {12, 13}), List.of(new double[] {12, 13}, new double[] {15, 16}));
    assertTrue(LastCheck.faults(board, was).isEmpty(), "the narrow one is right");
    LastTry.Drawn is = Widen.widened(board, was);
    assertTrue(LastCheck.faults(board, is).isEmpty());
    double least = 2.0;
    double most = 0.0;
    for (int w : is.wireWidth().keySet()) {
      least = Math.min(least, is.wireWidth().get(w));
      most = Math.max(most, is.wireWidth().get(w));
    }
    assertTrue(least >= 0.8, "none narrower than it was: " + least);
    assertTrue(most > 1.2, "wider away from the corner: " + most);
  }

  @Test
  void aPairAndANetToLeaveAreLeftAlone() {
    Board board = board();
    LastTry.Drawn was = straight(board);
    assertTrue(Widen.widen(board, was, Set.of(0)).pieces().isEmpty());
    board.pairs = List.of(new Pair("D", BUS, OTHER));
    assertSame(was, Widen.widened(board, was));
  }

  /** What is narrow by a rule of the board stays so; only the router's own narrowing at a pad is undone. */
  @Test
  void aRuleOfTheBoardStillHolds() {
    Board board = board();
    Board narrowed = Router.ends(board).board();
    assertEquals(1.25, narrowed.rules.widthAt(BUS, 0, 10, 10), 1e-9);
    LastTry.Drawn was = straight(narrowed);
    was.wireWidth().clear();
    assertEquals(2.0, at(Widen.widened(board, was), 10.3), 1e-9);
  }

  /** A branch to a divider's resistor or a small capacitor may stay narrow; to a low one, a large one, a chip's pin or a part not known it may not. */
  @Test
  void aBranchIsAsWideAsWhatHangsOnItAsks() {
    Map<String, Double> want = new LinkedHashMap<>();
    want.put("R1 10k", 0.4);
    want.put("C1 100n", 0.4);
    want.put("TP1 x", 0.4);
    want.put("U1 TPS259470", 2.0);
    want.put("R1 0.01", 2.0);
    want.put("R1 what", 2.0);
    want.put("C1 47u", 2.0);
    want.put("F1 7A fast", 2.0);
    want.put("Q1 AO4407A", 2.0);
    for (var e : want.entrySet()) {
      Board board = board();
      board.pads.add(Pad.rect(2, 20, 4, 0.8, 0.95, BUS, 0.0, "X-1", null));
      String[] part = e.getKey().split(" ", 2);
      Component c = new Component(part[0]);
      c.value = part[1];
      c.pads.add(2);
      board.components.add(c);
      Map<Integer, List<double[]>> lines = new LinkedHashMap<>();
      lines.put(0, List.of(new double[] {10, 10}, new double[] {20, 10}));
      lines.put(1, List.of(new double[] {20, 10}, new double[] {32, 10}));
      lines.put(2, List.of(new double[] {20, 10}, new double[] {20, 4}));
      LastTry.Drawn was =
          new LastTry.Drawn(board, lines, Map.of(0, BUS, 1, BUS, 2, BUS), Map.of(0, 0, 1, 0, 2, 0), Map.of(), Map.of(2, 0.4), Map.of(), List.of(), Map.of());
      assertEquals(e.getValue(), Widen.widened(board, was).wireWidth().get(2), 1e-9, e.getKey());
    }
  }
}
