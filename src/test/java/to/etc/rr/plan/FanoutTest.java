package to.etc.rr.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashSet;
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

/** Vias down to planes ({@link Fanout}), on a board with nothing routed. */
class FanoutTest {
  /**
   * A pad of a plane net on the front at (5, 10), 1.0 x 1.4 mm; the net's plane is on the back,
   * from x = 1 to {@code right}.
   */
  static Board lonelyPad(double right) {
    Board board = Board.rectangle(30, 20, new Rules(0.25, 0.2), List.of("F.Cu", "B.Cu"));
    board.pads.add(Pad.rect(0, 5, 10, 1.0, 1.4, 0, 0, "", Set.of(0)));
    board.planeNets = new LinkedHashSet<>(Set.of(0));
    board.pours = new ArrayList<>(List.of(new Pour(0, 1, Geo.box(1, 1, right, 19))));
    return board;
  }

  static Fanout.Result fan(Board board) {
    return Fanout.fanout(board, Map.of(), Map.of(), Map.of(), List.of());
  }

  static double apart(double[] a, double[] b) {
    return Geo.hypot(a[0] - b[0], a[1] - b[1]);
  }

  /** By itself the pad gets a via right beside it, on the side tried first. */
  @Test
  void aLonelyPadGetsAViaBesideIt() {
    Fanout.Result r = fan(lonelyPad(29));
    assertEquals(1, r.vias().size());
    assertEquals(1, r.traces().size());
    assertTrue(r.left().isEmpty());
    double[] at = r.vias().get(0).centre();
    assertEquals(10.0, at[1], 1e-9);
    assertTrue(at[0] > 5.8 && at[0] < 5.95, () -> "via at " + at[0]);
  }

  /**
   * A pin in a row whose pins stand apart by exactly the clearance (0.3 mm pins at 0.5 mm under 0.2): a stub as wide
   * as the pin, in line with it, is nearer to the pins beside it than the 0.201 the routing keeps, and no other stub
   * leaves the pin. A step narrower it passes, and the pin gets its via ({@link Fanout#STUB_FITS}).
   */
  @Test
  void aPinInARowAtTheClearanceGetsItsViaWithAStubAStepNarrower() {
    Rules rules = new Rules(0.3, 0.201);
    rules.margin = 0.001;
    rules.minWidth = 0.2;
    Board board = Board.rectangle(30, 20, rules, List.of("F.Cu", "B.Cu"));
    board.pads.add(Pad.rect(0, 10.0, 10, 0.3, 1.5, 0, 0, "U1-2", Set.of(0)));
    board.pads.add(Pad.rect(1, 9.5, 10, 0.3, 1.5, 1, 0, "U1-1", Set.of(0)));
    board.pads.add(Pad.rect(2, 10.5, 10, 0.3, 1.5, 2, 0, "U1-3", Set.of(0)));
    // (the pins beside it get no trace of their own: what narrows the stub is their pads, not their ends)
    board.planeNets = new LinkedHashSet<>(Set.of(0));
    board.pours = new ArrayList<>(List.of(new Pour(0, 1, Geo.box(1, 1, 29, 19))));

    Fanout.Result r = fan(board);

    assertTrue(Fanout.STUB_FITS);
    assertTrue(r.left().isEmpty(), () -> "left " + r.left().size());
    assertEquals(1, r.vias().size());
    assertEquals(1, r.traces().size());
    double[] at = r.vias().get(0).centre();
    assertEquals(10.0, at[0], 1e-9); // (in line with the pin)
    assertEquals(0.295, r.traces().get(0).cap(), 1e-9);
    Geometry stub = Geo.buffer(Geo.line(r.traces().get(0).points()), 0.295 / 2.0);
    assertTrue(stub.distance(board.pads.get(1).shape) >= 0.201 - 1e-9);
    assertTrue(stub.distance(board.pads.get(2).shape) >= 0.201 - 1e-9);
  }

  /**
   * A via of the pad's net that the board has already, standing in the net's plane (a dog-bone
   * under a BGA beside a capacitor's pad): the pad is joined to it, and gets no via of its own on
   * top of it.
   */
  @Test
  void aPadBesideAViaOfItsNetInItsPlaneIsJoinedToIt() {
    Board board = lonelyPad(29);
    board.pads.add(Pad.circle(1, 6.1, 10, 0.3, 0, "via1", null, true));
    Fanout.Result r = fan(board);
    assertTrue(r.vias().isEmpty());
    assertTrue(r.left().isEmpty());
    assertEquals(1, r.traces().size());
    List<double[]> line = r.traces().get(0).points();
    assertEquals(0.0, apart(line.get(0), new double[] {5, 10}), 1e-9);
    assertEquals(0.0, apart(line.get(line.size() - 1), new double[] {6.1, 10}), 1e-9);
  }

  /**
   * A via of the pad's net outside the plane joins nothing, so the pad gets its own; its hole keeps
   * the rules' distance from the hole of the one there, though their copper is of one net.
   */
  @Test
  void aNewViaKeepsItsHoleFromTheHoleOfAViaOfItsNet() {
    Board board = lonelyPad(6.2); // (a via's centre lands in the plane up to x = 5.9)
    double[] old = {6.25, 10};
    board.pads.add(Pad.circle(1, old[0], old[1], 0.3, 0, "via1", null, true));
    Fanout.Result r = fan(board);
    assertEquals(1, r.vias().size());
    assertTrue(r.left().isEmpty());
    double[] at = r.vias().get(0).centre();
    Rules rules = board.rules;
    assertTrue(
        apart(at, old) >= rules.viaDrill + rules.holeToHole - 1e-9,
        () -> "holes " + (apart(at, old) - rules.viaDrill) + " mm apart");
    // (without the other via it would stand 0.4 mm from where that one is)
    double[] alone = fan(lonelyPad(6.2)).vias().get(0).centre();
    assertTrue(apart(alone, old) < rules.viaDrill + rules.holeToHole);
  }

  /**
   * An area that forbids vias and lets traces through, round the pad: the via stands outside it,
   * its copper too, and the trace to it crosses the area. With such an area over all the pad can
   * reach, the pad is left.
   */
  @Test
  void aPlaneViaStaysOutOfAnAreaThatForbidsVias() {
    Board board = lonelyPad(29);
    board.addViaKeepout(
        List.of(
            new double[] {3.5, 8}, new double[] {6.5, 8}, new double[] {6.5, 12}, new double[] {3.5, 12}));
    Geometry area = board.viaKeepouts.get(0);
    Fanout.Result r = fan(board);
    assertEquals(1, r.vias().size());
    assertTrue(r.left().isEmpty());
    assertFalse(r.vias().get(0).shape.intersects(area));
    assertTrue(Geo.line(r.traces().get(0).points()).intersects(area));
    // (it would have stood in it)
    assertTrue(fan(lonelyPad(29)).vias().get(0).shape.intersects(area));

    Board shut = lonelyPad(29);
    shut.addViaKeepout(
        List.of(new double[] {0, 0}, new double[] {30, 0}, new double[] {30, 20}, new double[] {0, 20}));
    Fanout.Result none = fan(shut);
    assertTrue(none.vias().isEmpty());
    assertEquals(1, none.left().size());
  }

  /**
   * An area on the back that keeps traces out and lets vias through (KiCad's rule area that
   * forbids tracks and not vias, under a crystal): the via stands in it where it would stand
   * without it (T25). A keepout of the same area keeps the via out.
   */
  @Test
  void aPlaneViaMayStandInAnAreaThatKeepsTracesOut() {
    List<double[]> square =
        List.of(new double[] {3.5, 8}, new double[] {6.5, 8}, new double[] {6.5, 12}, new double[] {3.5, 12});
    double[] alone = fan(lonelyPad(29)).vias().get(0).centre();

    Board board = lonelyPad(29);
    board.addKeepout(square, Set.of(1));
    board.obstacles.get(0).tracesOnly = true;
    Geometry area = board.obstacles.get(0).shape;
    Fanout.Result r = fan(board);
    assertEquals(1, r.vias().size());
    assertTrue(r.left().isEmpty());
    assertTrue(r.vias().get(0).shape.intersects(area));
    assertEquals(0.0, apart(r.vias().get(0).centre(), alone), 1e-9);

    Board kept = lonelyPad(29);
    kept.addKeepout(square, Set.of(1));
    Fanout.Result out = fan(kept);
    assertEquals(1, out.vias().size());
    assertFalse(out.vias().get(0).shape.intersects(area));
  }

  /**
   * Before routing ({@link Fanout#before}): the via and the stub are pads of the board the routing
   * is done on, the pad is no end any more, and the fanout after the routing passes it by. The
   * board given is not changed.
   */
  @Test
  void beforeRoutingTheViaAndTheStubBecomePartOfTheBoard() {
    Board board = lonelyPad(29);
    Dogbone.Result r = Fanout.before(board);
    assertEquals(1, board.pads.size());
    assertTrue(board.pads.get(0).terminal());
    assertEquals(1, r.bones().size());
    Dogbone.Bone bone = r.bones().get(0);
    assertEquals(1.0, bone.cap(), 1e-9); // (the pad's narrow side)
    assertEquals(3, r.board().pads.size());
    Pad pad = r.board().pads.get(0);
    Pad via = r.board().pads.stream().filter(p -> p.isVia).findFirst().orElseThrow();
    Pad stub = r.board().pads.stream().filter(p -> p.padId == bone.stub()).findFirst().orElseThrow();
    assertEquals(via.padId, pad.boned);
    assertFalse(pad.terminal());
    assertTrue(via.fanout);
    assertEquals(0, via.boneOf);
    assertEquals(via.padId, bone.via());
    assertEquals(0, stub.boneOf);
    assertEquals(Set.of(0), stub.layers);
    assertTrue(stub.shape.intersects(pad.shape) && stub.shape.intersects(via.shape));
    assertTrue(Fanout.lonely(r.board()).isEmpty());
    assertTrue(fan(r.board()).traces().isEmpty());

    // nothing to place: the board as it was
    Board shut = lonelyPad(29);
    shut.addViaKeepout(
        List.of(new double[] {0, 0}, new double[] {30, 0}, new double[] {30, 20}, new double[] {0, 20}));
    assertSame(shut, Fanout.before(shut).board());
  }

  /**
   * A pad that is left says why ({@link Diagnosis}): its plane out of reach, with how far it is; or
   * the plane there and every place for the via refused, with what refuses them (here an area that
   * forbids vias: the board's own). On the empty board {@link Fanout#before} hands that on.
   */
  @Test
  void aPadThatIsLeftSaysWhy() {
    Board far = lonelyPad(29);
    far.pours = new ArrayList<>(List.of(new Pour(0, 1, Geo.box(20, 1, 29, 19))));
    Fanout.Result none = fan(far);
    assertEquals(1, none.left().size());
    assertEquals(1, none.why().size());
    Diagnosis.Open why = none.why().get(0);
    assertTrue(why.planePad());
    assertEquals(0, why.src());
    assertEquals(0, why.net());
    assertEquals(Diagnosis.Cause.NO_PLANE, why.cause());
    assertEquals(20 - 5.5, why.far(), 0.3); // (the fill stops a little short of its outline)
    assertTrue(why.blockers().isEmpty());

    Board shut = lonelyPad(29);
    shut.addViaKeepout(
        List.of(new double[] {0, 0}, new double[] {30, 0}, new double[] {30, 20}, new double[] {0, 20}));
    Diagnosis.Open closed = fan(shut).why().get(0);
    assertEquals(Diagnosis.Cause.NO_PLACE, closed.cause());
    assertEquals(1, closed.blockers().size());
    assertEquals(Diagnosis.Kind.COPPER, closed.blockers().get(0).kind());
    assertFalse(closed.blockers().get(0).kind().own());
    assertEquals(0, closed.free()); // (no place that only the router's own copper is in the way of)
    List<Diagnosis.Open> said = new ArrayList<>();
    Fanout.before(shut, said);
    assertEquals(List.of(closed), said);

    assertTrue(fan(lonelyPad(29)).why().isEmpty());
  }

  /** The middle between four balls that {@link #underArray} puts the pad beside. */
  static final double[] MIDDLE = {19.5, 19.5};

  /**
   * 5 x 5 balls of 0.5 mm at 1.0 mm on the front of a three-layer board, and on the back a pad of a
   * plane net beside the middle between four of them. The net's plane is on the inner layer: a
   * little square round that middle, and {@code more}. The via is 0.02 mm smaller than what just
   * fits between the balls, so it may stand within a few hundredths of the middle only.
   */
  static Board underArray(List<Geometry> more) {
    Rules rules = new Rules(0.2, 0.15);
    double r = Math.sqrt(0.5) - 0.25 - rules.clearance - 0.02;
    rules.viaDiameter = 2 * r;
    rules.viaDrill = 0.2;
    Board board = Board.rectangle(40, 40, rules, List.of("F.Cu", "In1.Cu", "B.Cu"));
    to.etc.rr.board.Component u1 = new to.etc.rr.board.Component("U1");
    for (int i = 0; i < 5; i++) {
      for (int j = 0; j < 5; j++) {
        int id = 100 + i * 5 + j;
        board.pads.add(Pad.circle(id, 18.0 + i, 18.0 + j, 0.25, id, "U1-" + id, Set.of(0), false));
        u1.pads.add(id);
      }
    }
    board.components.add(u1);
    board.pads.add(Pad.rect(0, MIDDLE[0] + 0.6, MIDDLE[1] + 0.08, 0.5, 0.5, 0, 0, "C1-1", Set.of(2)));
    board.planeNets = new LinkedHashSet<>(Set.of(0));
    double half = r + 0.06;
    board.pours = new ArrayList<>(List.of(new Pour(0, 1, Geo.box(MIDDLE[0] - half, MIDDLE[1] - half, MIDDLE[0] + half, MIDDLE[1] + half))));
    for (Geometry g : more) {
      board.pours.add(new Pour(0, 1, g));
    }
    return board;
  }

  /**
   * Under an area array a via fits only in the middle between four balls, within a few hundredths
   * of a millimetre: no place tried on the rays from the pad comes that near, and the pad still gets
   * its via, at the middle.
   */
  @Test
  void aPadUnderAnArrayGetsItsViaInTheMiddleBetweenFourBalls() {
    Board board = underArray(List.of());
    Pad pad = board.pads.get(board.pads.size() - 1);
    for (double[] tr : Fanout.tries(pad, board.rules.viaDiameter / 2)) {
      assertTrue(apart(new double[] {tr[2], tr[3]}, MIDDLE) > 0.03, () -> "a ray's place at the middle: " + tr[2] + ", " + tr[3]);
    }
    Fanout.Result f = fan(board);
    assertTrue(f.left().isEmpty(), () -> "left: " + f.why());
    assertEquals(1, f.vias().size());
    assertEquals(0.0, apart(f.vias().get(0).centre(), MIDDLE), 1e-9);
  }

  /**
   * The same pad with its plane also outside the array, where a ray from the pad does find a place:
   * the via stands there, as it did. The middles are for a pad the rays give no place (a middle
   * taken wherever it is nearer put vias into the ball field that need not be there).
   */
  @Test
  void aPadUnderAnArrayWithAPlaceOnARayKeepsIt() {
    Board board = underArray(List.of(Geo.box(19.6, 16.6, 20.6, 17.6)));
    Fanout.Result f = fan(board);
    assertTrue(f.left().isEmpty(), () -> "left: " + f.why());
    assertEquals(1, f.vias().size());
    assertTrue(apart(f.vias().get(0).centre(), MIDDLE) > 1.0, () -> "at " + java.util.Arrays.toString(f.vias().get(0).centre()));
  }

  /**
   * A stub's copper as the router keeps clear of it holds all of the copper the file has: the round
   * end of a 2 mm stub too (mainboard, 2026-11-22: a trace 0.1908 mm from such an end where 0.2 is
   * asked, the polygon's sides cutting 19 um inside the circle).
   */
  @Test
  void aStubsPolygonHoldsItsRoundEnds() {
    List<double[]> line = List.of(new double[] {93.6075, 109.11}, new double[] {94.0216, 107.5645});
    Geometry kept = Room.stroke(line, 1.0);
    Geometry exact = Geo.buffer(Geo.line(line), 1.0, 256);
    assertTrue(exact.difference(kept).getArea() < 1e-9, "copper outside the polygon");
    // and no more than 2 % beyond it
    assertTrue(Geo.buffer(Geo.line(line), 1.0 * 1.02, 256).covers(kept));
  }

  /**
   * Between pads of one net at a fine pitch the nearest place to a pad is on its neighbour; with
   * the other pads of the net given ({@code -Dwe.planes.offPads}) the via goes to the nearest place
   * clear of them all, and on one of them only where nothing else is allowed.
   */
  @Test
  void aViaIsPutClearOfTheOtherPadsOfItsNet() {
    // (four pads 0.3 x 0.8 mm at 0.5 mm, the second the one the via is for)
    List<Pad> row = new ArrayList<>();
    for (int i = 0; i < 4; i++) {
      row.add(Pad.rect(i, 10 + 0.5 * i, 10, 0.3, 0.8, 0, 0, "", Set.of(0)));
    }
    Pad pad = row.get(1);
    List<Pad> others = List.of(row.get(0), row.get(2), row.get(3));
    double r = 0.225;
    java.util.function.Function<double[], Double> nearest =
        at -> others.stream().mapToDouble(p -> p.shape.distance(Geo.point(at[0], at[1]))).min().orElseThrow();

    double[] plain = Fanout.spot(pad, r, (x, y) -> true, List.of());
    assertTrue(nearest.apply(plain) < r, "the nearest place is on the next pad: " + nearest.apply(plain) + " mm from it");

    double[] clear = Fanout.spot(pad, r, (x, y) -> true, others);
    assertTrue(nearest.apply(clear) >= r + Fanout.GAP - 1e-9, "the via is " + nearest.apply(clear) + " mm from a pad of its net");
    assertTrue(pad.shape.distance(Geo.point(clear[0], clear[1])) - r < 0.1, "and still beside its pad");

    // only among the pads to its right allowed: every place there is on a pad of the net
    Fanout.Legal narrow = (x, y) -> x > 10.8 && x < 11.6 && Math.abs(y - 10) < 0.5;
    double[] forced = Fanout.spot(pad, r, narrow, others);
    assertEquals(apart(Fanout.spot(pad, r, narrow, List.of()), forced), 0.0, 1e-12, "no place clear of them: the nearest of all");
    assertTrue(nearest.apply(forced) < r + Fanout.GAP);
  }

  /**
   * The pads a via keeps clear of are the other pads of its net on its side, not a pad several
   * times the via across: a thermal pad is joined by the via in its edge of the pin beside it.
   */
  @Test
  void aViaMayStandInAThermalPadOfItsNet() {
    Pad pin = Pad.rect(0, 10, 10, 0.8, 0.25, 0, 0, "", Set.of(0));
    Pad next = Pad.rect(1, 10, 10.5, 0.8, 0.25, 0, 0, "", Set.of(0));
    Pad thermal = Pad.rect(2, 12, 10, 2.6, 2.6, 0, 0, "", Set.of(0));
    Pad other = Pad.rect(3, 10, 9.5, 0.8, 0.25, 1, 0, "", Set.of(0));
    Pad through = Pad.rect(4, 9, 10, 0.8, 0.8, 0, 0, "", null);
    Pad far = Pad.rect(5, 20, 10, 0.8, 0.25, 0, 0, "", Set.of(0));
    assertEquals(List.of(next), Fanout.others(List.of(pin, next, thermal, other, through, far), pin, 0.225, 2));
  }

  /**
   * A pad of a plane net at (15, 10), {@code side} mm square, on the front, with copper of four other nets round it
   * as the pins of its part are (a closed frame 0.3 mm from it, 0.8 mm wide); the net's plane is on the back.
   */
  static Board framedPad(double side) {
    Board board = Board.rectangle(30, 20, new Rules(0.25, 0.2), List.of("F.Cu", "B.Cu"));
    board.pads.add(Pad.rect(0, 15, 10, side, side, 0, 0, "", Set.of(0)));
    double in = side / 2.0 + 0.3;
    double mid = in + 0.4;
    double len = 2.0 * (in + 0.8);
    board.pads.add(Pad.rect(1, 15, 10 - mid, len, 0.8, 1, 0, "", Set.of(0)));
    board.pads.add(Pad.rect(2, 15, 10 + mid, len, 0.8, 2, 0, "", Set.of(0)));
    board.pads.add(Pad.rect(3, 15 - mid, 10, 0.8, len, 3, 0, "", Set.of(0)));
    board.pads.add(Pad.rect(4, 15 + mid, 10, 0.8, len, 4, 0, "", Set.of(0)));
    board.planeNets = new LinkedHashSet<>(Set.of(0));
    board.pours = new ArrayList<>(List.of(new Pour(0, 1, Geo.box(1, 1, 29, 19))));
    return board;
  }

  /**
   * A part's thermal pad with its pins all round it has no place for a via beside it, and no trace gets to it
   * between the pins: its via stands in the pad, the whole of it, beside the middle.
   */
  @Test
  void aLargePadWithNoPlaceBesideItGetsItsViaInside() {
    Board board = framedPad(5.0);
    Fanout.Result r = fan(board);
    assertTrue(r.left().isEmpty());
    assertEquals(1, r.vias().size());
    assertEquals(1, r.traces().size());
    Pad via = r.vias().get(0);
    assertTrue(board.pads.get(0).shape.contains(via.shape), () -> "via at " + via.centre()[0] + ", " + via.centre()[1]);
    double off = apart(via.centre(), new double[] {15, 10});
    assertTrue(off > 0.05 && off < 0.25, () -> "off the middle by " + off);
    assertTrue(r.traces().get(0).copper().getArea() > 0.0);
  }

  /** A pad a via does not fit well into is left without one, as it was: a via in a small pad would have to be filled and capped. */
  @Test
  void aSmallPadWithNoPlaceBesideItIsLeft() {
    Fanout.Result r = fan(framedPad(1.5));
    assertTrue(r.vias().isEmpty());
    assertEquals(1, r.left().size());
  }

  /**
   * A small plane pad that the board's own pads shut in is one that only a via on the pad itself joins: not said
   * whether such are made, it is left and listed; made, the via stands on its middle; refused, it is left.
   */
  @Test
  void aSmallPadShutInGetsAViaOnItselfOnlyWhereSuchAreMade() {
    Board board = framedPad(0.6);
    Fanout.Result unsaid = Fanout.fanout(board, Map.of(), Map.of(), Map.of(), List.of(), null, Set.of(), "");
    assertTrue(unsaid.vias().isEmpty());
    assertEquals(1, unsaid.left().size());
    assertEquals(1, unsaid.wantOnPad().size());
    assertEquals(0, unsaid.wantOnPad().get(0).padId);
    Fanout.Result made = Fanout.fanout(board, Map.of(), Map.of(), Map.of(), List.of(), null, Set.of(), "true");
    assertTrue(made.left().isEmpty());
    assertTrue(made.wantOnPad().isEmpty());
    assertEquals(1, made.vias().size());
    assertEquals(0.0, apart(made.vias().get(0).centre(), new double[] {15, 10}), 1e-9);
    Fanout.Result refused = Fanout.fanout(board, Map.of(), Map.of(), Map.of(), List.of(), null, Set.of(), "false");
    assertTrue(refused.vias().isEmpty());
    assertEquals(1, refused.left().size());
    assertTrue(refused.wantOnPad().isEmpty());
  }

  /** A small pad with no place for a via beside it but a way out for a trace is not such a pad: left, and not listed. */
  @Test
  void aSmallPadWithAWayOutIsNotListedForAViaOnItself() {
    Board board = framedPad(0.6);
    board.pads.remove(4); // (the frame's right side: open)
    board.pads.add(Pad.rect(4, 15 + 0.6 / 2.0 + 0.3 + 0.4, 12.0, 0.8, 1.0, 4, 0, "", Set.of(0)));
    Fanout.Result r = Fanout.fanout(board, Map.of(), Map.of(), Map.of(), List.of(), null, Set.of(), "");
    assertTrue(r.wantOnPad().isEmpty());
  }

  /**
   * Two pins of one plane net side by side on the front (0.3 x 1.0 mm at 0.5 mm pitch) between pins of other nets,
   * copper of other nets above and below the row, with a slot above the right one only; the plane is on the back.
   */
  static Board twoPins() {
    Board board = Board.rectangle(30, 20, new Rules(0.2, 0.15), List.of("F.Cu", "B.Cu"));
    board.pads.add(Pad.rect(0, 15.0, 10, 0.3, 1.0, 0, 0, "", Set.of(0)));
    board.pads.add(Pad.rect(1, 15.5, 10, 0.3, 1.0, 0, 0, "", Set.of(0)));
    board.pads.add(Pad.rect(2, 14.5, 10, 0.3, 1.0, 1, 0, "", Set.of(0)));
    board.pads.add(Pad.rect(3, 16.0, 10, 0.3, 1.0, 2, 0, "", Set.of(0)));
    board.pads.add(Pad.rect(4, 14.0875, 11.15, 2.175, 0.8, 3, 0, "", Set.of(0)));
    board.pads.add(Pad.rect(5, 16.9125, 11.15, 2.175, 0.8, 4, 0, "", Set.of(0)));
    board.pads.add(Pad.rect(6, 15.5, 8.85, 5.0, 0.8, 5, 0, "", Set.of(0)));
    board.planeNets = new LinkedHashSet<>(Set.of(0));
    board.pours = new ArrayList<>(List.of(new Pour(0, 1, Geo.box(1, 1, 29, 19))));
    return board;
  }

  /**
   * A pin with no place for a via, beside a pin of its net that has one: a straight stub from pin to pin joins it to
   * that via, though its own turn came first and the straight way to the via itself is shut.
   */
  @Test
  void aPadLeftIsJoinedToThePadOfItsNetBesideIt() {
    Fanout.Result r = Fanout.fanout(twoPins(), Map.of(), Map.of(), Map.of(), List.of(), null, Set.of(), Set.of());
    assertEquals(1, r.vias().size());
    assertTrue(r.left().isEmpty(), () -> "left: " + r.left().size());
    assertTrue(r.why().isEmpty());
    assertEquals(2, r.traces().size());
    Fanout.Trace own = r.traces().get(0);
    Fanout.Trace joined = r.traces().get(1);
    assertEquals(1, own.pad());
    assertEquals(0, joined.pad());
    assertEquals(r.vias().get(0).padId, joined.via());
    double[] end = joined.points().get(joined.points().size() - 1);
    assertEquals(15.5, end[0], 1e-9);
    assertEquals(10.0, end[1], 1e-9);
  }

  /** The same pin with no pin of its net beside it is left, as it was: the board gives it no place. */
  @Test
  void aPadLeftWithNoPadBesideItStaysLeft() {
    Board board = twoPins();
    board.pads.remove(1);
    Fanout.Result r = Fanout.fanout(board, Map.of(), Map.of(), Map.of(), List.of(), null, Set.of(), Set.of());
    assertTrue(r.vias().isEmpty());
    assertEquals(1, r.left().size());
    assertEquals(1, r.why().size());
  }

  /** Before the routing the pin is left, stub or no: it gets a trace to its plane if one can be laid, and the join is for after. */
  @Test
  void beforeTheRoutingAPadLeftIsNotJoinedToThePadBesideIt() {
    Fanout.Result r = fan(twoPins());
    assertEquals(1, r.vias().size());
    assertEquals(1, r.left().size());
    assertEquals(0, r.left().get(0).padId);
    assertEquals(1, r.traces().size());
  }

  /**
   * A pin whose trace to its plane could not be laid gets the join alone: joined where the pin beside it has its via,
   * and not among the pads left where it has none (its open connection says so).
   */
  @Test
  void aPadWhoseTraceCouldNotBeLaidGetsTheJoinAlone() {
    Fanout.Result r = Fanout.fanout(twoPins(), Map.of(), Map.of(), Map.of(), List.of(), null, Set.of(), Set.of(0));
    assertEquals(1, r.vias().size());
    assertTrue(r.left().isEmpty());
    assertEquals(2, r.traces().size());
    assertEquals(0, r.traces().get(1).pad());
    Board alone = twoPins();
    alone.pads.remove(1);
    Fanout.Result none = Fanout.fanout(alone, Map.of(), Map.of(), Map.of(), List.of(), null, Set.of(), Set.of(0));
    assertTrue(none.vias().isEmpty());
    assertTrue(none.traces().isEmpty());
    assertTrue(none.left().isEmpty());
  }
}
