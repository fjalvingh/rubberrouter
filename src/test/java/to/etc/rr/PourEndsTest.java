package to.etc.rr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Geometry;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pour;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;
import to.etc.rr.realize.LastCheck;

/** T69 ({@link PourEnds}): a trace that meets a pour of its net by a touch goes on into it. */
class PourEndsTest {
  static final int BUS = 0;
  static final int OTHER = 1;

  /**
   * BUS 2 mm wide, with a pour on the trace layer from (20, 10) to (30, 20) that holds its pad U1-1 at (28, 18). Its
   * trace comes from Q1-1 at (5, 5).
   */
  static Board board() {
    Rules rules = new Rules(0.2, 0.2);
    rules.netWidth.put(BUS, 2.0);
    rules.minWidth = 0.15;
    Board b = Board.rectangle(40, 30, rules, List.of("F.Cu", "B.Cu"));
    b.netNames = Map.of(BUS, "BUS", OTHER, "OTHER");
    b.pads.add(Pad.rect(0, 5, 5, 2.0, 2.0, BUS, 0.0, "Q1-1", Set.of(0)));
    b.pads.add(Pad.rect(1, 28, 18, 1.0, 1.0, BUS, 0.0, "U1-1", Set.of(0)));
    b.loosePours = new ArrayList<>(List.of(new Pour(BUS, 0, Geo.box(20, 10, 30, 20))));
    return b;
  }

  static LastTry.Drawn drawn(Board b, double[]... line) {
    return new LastTry.Drawn(b, Map.of(0, List.of(line)), Map.of(0, BUS), Map.of(0, 0), Map.of(), Map.of(0, 2.0), Map.of(), List.of(), Map.of());
  }

  /** The copper the traces of {@code r} and the pour have in common, at its widest across. */
  static double across(Board b, LastTry.Drawn r) {
    List<Geometry> traces = new ArrayList<>();
    r.polylines().forEach((w, line) -> traces.add(Geo.buffer(Geo.line(line), r.wireWidth().get(w) / 2.0, 8)));
    Geometry over = Geo.intersection(Geo.union(traces), b.loosePours.get(0).outline());
    return over.isEmpty() ? 0.0 : Math.hypot(over.getEnvelopeInternal().getWidth(), over.getEnvelopeInternal().getHeight());
  }

  /** The trace ends beside the pour's corner, its round end 0.3 mm or so into it: a piece of its width goes on into the pour. */
  @Test
  void aTouchAtTheCornerBecomesAnOverlapOfTheTracesWidth() {
    Board b = board();
    LastTry.Drawn was = drawn(b, new double[] {5, 5}, new double[] {19.4, 5}, new double[] {19.4, 9.3});
    assertTrue(across(b, was) > 0.0 && across(b, was) < 1.0, "a touch: " + across(b, was));
    LastTry.Drawn is = PourEnds.joined(b, was);
    assertEquals(2, is.polylines().size(), "one piece added");
    assertTrue(across(b, is) >= 2.0, "over its width now: " + across(b, is));
    assertEquals(2.0, is.wireWidth().get(1), 1e-9, "of the trace's own width");
    assertTrue(LastCheck.faults(b, is).isEmpty(), () -> LastCheck.faults(b, is).toString());
    // (the piece starts on the trace's line and ends a full half width inside the pour)
    double[] end = is.polylines().get(1).get(1);
    assertTrue(end[0] >= 21.0 - 1e-6 && end[1] >= 11.0 - 1e-6, end[0] + ", " + end[1]);
    assertSame(is, PourEnds.joined(b, is), "asked again, it adds nothing");
  }

  /** A trace that ends well inside the pour, and one that does not reach it, are left alone. */
  @Test
  void aTraceWellInsideOrApartIsLeft() {
    Board b = board();
    LastTry.Drawn in = drawn(b, new double[] {5, 5}, new double[] {25, 5}, new double[] {25, 15});
    assertSame(in, PourEnds.joined(b, in));
    LastTry.Drawn apart = drawn(b, new double[] {5, 5}, new double[] {15, 5});
    assertSame(apart, PourEnds.joined(b, apart));
  }

  /** Another net's pad in the corner of the pour: the fill keeps clear of it, the piece goes to where its width has room, and no rule is broken. */
  @Test
  void anotherNetsCopperInTheCornerIsKeptClearOf() {
    Board b = board();
    b.pads.add(Pad.rect(2, 22.5, 11.2, 0.6, 0.6, OTHER, 0.0, "R1-1", Set.of(0)));
    b.pads.add(Pad.rect(3, 22.5, 25, 0.6, 0.6, OTHER, 0.0, "R1-2", Set.of(0)));
    LastTry.Drawn was = drawn(b, new double[] {5, 5}, new double[] {19.4, 5}, new double[] {19.4, 9.3});
    LastTry.Drawn is = PourEnds.joined(b, was);
    assertEquals(2, is.polylines().size(), "one piece added");
    assertTrue(LastCheck.faults(b, is).isEmpty(), () -> LastCheck.faults(b, is).toString());
    assertTrue(is.wireWidth().get(1) <= 2.0 + 1e-9 && is.wireWidth().get(1) >= 1.0 - 1e-9, "its width: " + is.wireWidth().get(1));
    assertTrue(across(b, is) >= is.wireWidth().get(1), "over its width: " + across(b, is));
  }

  /** Off by default, and the switch is known. */
  @Test
  void theSwitchIsKnown() {
    assertTrue(Switches.NAMES.contains("we.pours.overlap"));
  }
}
