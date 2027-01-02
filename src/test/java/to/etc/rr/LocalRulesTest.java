package to.etc.rr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import to.etc.rr.board.Board;
import to.etc.rr.board.Locals;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;
import to.etc.rr.io.Check;
import to.etc.rr.io.Design;
import to.etc.rr.io.Dru;
import to.etc.rr.io.Dsn;
import to.etc.rr.io.Kicad;
import to.etc.rr.io.Ses;
import to.etc.rr.realize.Drc;

/**
 * Design rules that hold in places or for some items: KiCad's custom rules ({@code .kicad_dru})
 * read beside a board, as KiCad checks them, and the neck-downs inside fine-pitch parts.
 */
class LocalRulesTest {
  @TempDir Path tmp;

  /** T98: a trace that only just reaches into a part's courtyard is not in it for KiCad (10.0.9: in from 5 um, a rule area from 0.5). */
  @Test
  void aTraceThatOnlyJustReachesInIsNotInTheArea() {
    Geometry square = Geo.F.toGeometry(new Envelope(0.0, 10.0, 0.0, 10.0));
    double[] ums = {0.4, 0.6, 4.9, 5.1};
    boolean[][] in = {{false, true, true, true}, {false, false, false, true}};
    double[] by = {Kicad.AREA_WITHIN, Kicad.YARD_WITHIN};
    for (int k = 0; k < 2; k++) {
      Locals l = new Locals();
      int bit = l.area("a", Kicad.within(square, by[k]), null);
      l.prepare(0.5);
      for (int i = 0; i < ums.length; i++) {
        double x = 10.0 + 0.1 - ums[i] / 1000.0; // (a trace 0.2 wide: its round end, then its side)
        for (double[][] s : new double[][][] {{{x, 5.0}, {x + 3.0, 5.0}}, {{x, 4.0}, {x, 6.0}}}) {
          assertEquals(in[k][i], (l.ofSegment(s[0], s[1], 0.1, 0)[0] >> bit & 1L) != 0, by[k] + " mm, " + ums[i] + " um");
        }
      }
    }
  }

  @Test
  void theRulesFileIsReadWithItsUnitsAndConditions() {
    List<Dru.Rule> rules =
        Dru.parse(
            """
            (version 1)
            # a comment
            (rule "a"
              (layer outer)
              (condition "A.intersectsArea('X') && !B.hasNetclass('Power')")
              (constraint clearance (min 0.1mm)))
            (rule "b" (constraint track_width (min 4mil) (opt 0.15mm) (max 0.3)))
            """);
    assertEquals(2, rules.size());
    assertEquals(List.of("outer"), rules.get(0).layers());
    assertEquals(0.1, rules.get(0).constraints().get("clearance").min(), 1e-12);
    Dru.Limits w = rules.get(1).constraints().get("track_width");
    assertEquals(0.1016, w.min(), 1e-12);
    assertEquals(0.15, w.opt(), 1e-12);
    assertTrue(Double.isNaN(w.max())); // no unit: KiCad ignores it, and says nothing
    assertEquals(1, rules.get(1).unitless().size());

    assertTrue(Dru.parseCondition("A.Type == 'Track' || (B.NetName != '/x*' && A.Layer == 'F.Cu')") != null);
    assertEquals("the property Width is not supported", Dru.unknown(Dru.parseCondition("A.Width > 0.2mm")));
    assertEquals("", Dru.unknown(Dru.parseCondition("A.isPlated()")));
    assertThrows(IllegalArgumentException.class, () -> Dru.parseCondition("A.Width >"));
    assertTrue(Dru.matches("PCIE_*", "pcie_rx_p"));
    assertTrue(Dru.matches("/mpu/ETH_TRD?_N", "/mpu/ETH_TRD3_N"));
    assertFalse(Dru.matches("PCIE_*", "/PCIE_RX"));
    // a net of several classes has each of them (its class is written as one name, joined by commas)
    assertTrue(Dru.hasClass("Power", "Power,Default"));
    assertTrue(Dru.hasClass("default", "Power,Default"));
    assertTrue(Dru.hasClass("Power,Default", "Power,Default"));
    assertTrue(Dru.hasClass("Pow*", "Signal,Power"));
    assertFalse(Dru.hasClass("Power", "PowerHigh,Default"));
    assertFalse(Dru.matches("Power", "Power,Default"));
  }

  /**
   * The check of a session holds a trace to an area's rule where its copper is in the area, as
   * KiCad does, not only where its centre line is. On the mainboard a pair's trace 0.205 wide runs
   * along the top edge of NECK_JACK (y = -68.88), 0.105 from a trace of another net above it: with
   * its centre line 0.01 outside the area its copper is 0.09 inside, and the area's 0.1 holds; 0.12
   * outside its copper is clear of the area and its class's 0.2 holds.
   */
  @Test
  void theCheckTakesATracesAreasFromItsCopper() throws Exception {
    Design design = Dsn.readDsn("boards-large/omnibone-mainboard.dsn");
    for (double out : new double[] {0.01, 0.12}) {
      double y = -68.88 + out;
      Path ses = tmp.resolve("edge" + out + ".ses");
      Files.writeString(
          ses,
          String.format(
              java.util.Locale.ROOT,
              """
              (session edge
                (routes
                  (resolution um 10)
                  (network_out
                    (net /mpu/ETH_TRD1_N
                      (wire (path F.Cu 2050 400000 %1$d 410000 %1$d)))
                    (net "Net-(J1601-MXCT2)"
                      (wire (path F.Cu 2000 400000 %2$d 410000 %2$d))))))
              """,
              Math.round(y * 10000),
              Math.round((y + 0.105 + 0.2025) * 10000)),
          StandardCharsets.UTF_8);
      Check.Measured m = Check.measure(design, ses.toString());
      // (given as against the default class's 0.15: the gap less what is asked beyond it)
      assertEquals(out < 0.1 ? 0.105 + 0.05 : 0.105 - 0.05, m.trackToTrack, 1e-6, "centre line " + out + " outside");
      assertEquals("/mpu/ETH_TRD1_N and Net-(J1601-MXCT2) on F.Cu at (40.000, " + to.etc.rr.util.Num.fixed(y, 3) + ")", m.where.get("trace-trace"));
    }
  }

  /**
   * The router's own check of its drawing holds a trace to an area's rule where its copper is in the
   * area, as KiCad and the check of a session do ({@link #theCheckTakesATracesAreasFromItsCopper}):
   * the same two traces at the top edge of NECK_JACK, whose 0.1 holds for the pair's trace with its
   * centre line 0.01 outside, not with it 0.12 outside.
   */
  @Test
  void theDrawingCheckTakesATracesAreasFromItsCopper() throws Exception {
    Design design = Dsn.readDsn("boards-large/omnibone-mainboard.dsn");
    int pair = design.netIds.get("/mpu/ETH_TRD1_N");
    int other = design.netIds.get("Net-(J1601-MXCT2)");
    for (double out : new double[] {0.01, 0.12}) {
      double y = -68.88 + out;
      double y2 = y + 0.105 + 0.2025;
      java.util.Map<Integer, List<double[]>> lines = new java.util.LinkedHashMap<>();
      lines.put(1, List.of(new double[] {40, y}, new double[] {41, y}));
      lines.put(2, List.of(new double[] {40, y2}, new double[] {41, y2}));
      java.util.Map<Integer, Integer> nets = java.util.Map.of(1, pair, 2, other);
      boolean apart = Drc.checkExact(design.board, lines, nets, 0).stream()
          .noneMatch(v -> v.wires.length == 2 && v.kind.equals("spacing"));
      assertEquals(out < 0.1, apart, "centre line " + out + " outside");
    }
  }

  /**
   * The same where an area asks more: inside HV (above y = -5) 0.5 mm from other copper, elsewhere
   * 0.2. A trace of A has its centre line 0.05 below the area's edge and its copper 0.05 in it; a
   * trace of B runs below it, outside the area, 0.3 from it. KiCad holds A to the area's 0.5: so must
   * the router's check, which by the centre line held it to 0.2 and let it through.
   */
  @Test
  void theDrawingCheckHoldsATraceToAStricterAreaItsCopperIsIn() throws Exception {
    Path dir = hvBoard();
    Design design = Dsn.readDsn(dir.resolve("hv.dsn").toString());
    assertTrue(design.board.rules.local(), design.kicad);
    java.util.Map<Integer, List<double[]>> lines = new java.util.LinkedHashMap<>();
    lines.put(1, List.of(new double[] {3, -5.05}, new double[] {17, -5.05}));
    lines.put(2, List.of(new double[] {3, -5.55}, new double[] {17, -5.55}));
    java.util.Map<Integer, Integer> nets = java.util.Map.of(1, design.netIds.get("A"), 2, design.netIds.get("B"));
    List<Drc.Violation> found = Drc.checkExact(design.board, lines, nets, 0);
    assertTrue(found.stream().anyMatch(v -> v.wires.length == 2 && v.kind.equals("spacing") && v.required > 0.45), found::toString);
  }

  /**
   * A trace with a point twice over (a segment of no length) where it enters an area: that segment
   * is in other areas than its neighbours (its copper a disc wholly inside), and as a piece of its
   * own it was a line of one point, which the board outline does not "contain": an "outline"
   * violation 92 mm inside the edge, which shut PCIE_REFCLK's way on the mainboard (2026-12-12).
   */
  @Test
  void aTracesPointTwiceOverIsNoPieceOfItsOwn() throws Exception {
    Path dir = hvBoard();
    Design design = Dsn.readDsn(dir.resolve("hv.dsn").toString());
    List<double[]> line = List.of(new double[] {3, -7}, new double[] {10, -4}, new double[] {10, -4}, new double[] {17, -7});
    int a = design.netIds.get("A");
    for (Drc.Piece p : Drc.pieces(design.board.rules, 1, a, line, 0)) {
      assertTrue(p.line().getLength() > 0.0, "a piece of no length");
    }
    List<Drc.Violation> found = Drc.checkExact(design.board, java.util.Map.of(1, line), java.util.Map.of(1, a), 0);
    assertTrue(found.stream().noneMatch(v -> v.kind.equals("outline")), found::toString);
  }

  /**
   * T123: "a track of this net narrower than 0.5 mm is an error" ({@code A.Width < 0.5mm} with a least track width of
   * 0.5) is a least width of 0.5 for that net; the term is not a part the router cannot tell. Beside a second thing
   * asked of the width, or under an "or", it stays one.
   */
  @Test
  void aRuleThatNamesTheWidthItBitesUnderIsALeastWidth() throws Exception {
    Dru.Expr e = Dru.parseCondition("A.NetName == 'A' && A.Width < 0.5mm");
    assertEquals(0.5, Dru.widthFloor(e), 1e-12);
    assertEquals("", Dru.unknown(Dru.withoutWidthFloor(e)));
    assertEquals(0.0254, Dru.widthFloor(Dru.parseCondition("A.Width < 1mil && A.Type == 'Track'")), 1e-12);
    assertTrue(Double.isNaN(Dru.widthFloor(Dru.parseCondition("A.NetName == 'A' || A.Width < 0.5mm"))));
    assertTrue(Double.isNaN(Dru.widthFloor(Dru.parseCondition("A.Width > 0.5mm"))));
    assertTrue(Double.isNaN(Dru.widthFloor(Dru.parseCondition("B.Width < 0.5mm"))));
    assertTrue(Double.isNaN(Dru.widthFloor(Dru.parseCondition("!(A.Width < 0.5mm)"))));
    Path dir = hvBoard();
    Files.writeString(
        dir.resolve("hv.kicad_dru"),
        """
        (version 1)
        (rule "A: below 0.5 is an error"
          (condition "A.NetName == 'A' && A.Width < 0.5mm")
          (constraint track_width (min 0.8mm)))
        (rule "B: a band"
          (condition "A.NetName == 'B' && A.Width >= 0.3mm && A.Width < 0.6mm")
          (constraint track_width (min 0.6mm)))
        """,
        StandardCharsets.UTF_8);
    Design design = Dsn.readDsn(dir.resolve("hv.dsn").toString());
    Rules rules = design.board.rules;
    rules.minWidth = 0.1;
    long none = rules.maskAt(10, -8, 0);
    assertEquals(0.5, rules.leastIn(design.netIds.get("A"), 0, none), 1e-9); // (the smaller of 0.8 and 0.5)
    assertEquals(0.1, rules.leastIn(design.netIds.get("B"), 0, none), 1e-9); // (a band is no least width)
    assertTrue(design.kicadProblems.stream().noneMatch(m -> m.contains("'A: below 0.5 is an error'")), design.kicadProblems::toString);
    assertTrue(design.kicadProblems.stream().anyMatch(m -> m.contains("'B: a band'") && m.contains("Width is not supported")), design.kicadProblems::toString);
  }

  /**
   * T123: the most a rule lets a track be wide in an area holds beside the area as far as a track's copper reaches:
   * KiCad counts a track as in the area when its copper touches it, and a trace of 0.2 mm 0.05 mm outside an area
   * whose most is 0.1 has copper in it.
   */
  @Test
  void theMostWidthOfAnAreaHoldsBesideItAsFarAsCopperReaches() throws Exception {
    Path dir = hvBoard();
    Files.writeString(
        dir.resolve("hv.kicad_dru"),
        """
        (version 1)
        (rule "thin in HV"
          (condition "A.Type == 'Track' && A.insideArea('HV')")
          (constraint track_width (min 0.05mm) (opt 0.08mm) (max 0.1mm)))
        """,
        StandardCharsets.UTF_8);
    Design design = Dsn.readDsn(dir.resolve("hv.dsn").toString());
    Rules rules = design.board.rules;
    int a = design.netIds.get("A");
    assertEquals(0.08, rules.widthIn(a, 0, rules.maskAt(10, -4, 0)), 1e-9); // (in the area: what the rule would best have)
    assertEquals(0.1, rules.widthIn(a, 0, rules.maskAt(10, -5.05, 0)), 1e-9); // (beside it: the most, no more)
    assertEquals(0.1, rules.widthIn(a, 0, rules.maskAt(10, -5.1, 0)), 1e-9); // (half the widest trace away: its copper still touches)
    assertEquals(0.2, rules.widthIn(a, 0, rules.maskAt(10, -5.2, 0)), 1e-9); // (clear of it: the class's width)
    assertEquals(0.05, rules.locals.leastWidth(a), 1e-9); // (the rule's least is not doubled)
  }

  /**
   * T123: "no via in or against a surface-mount pad" ({@code physical_hole_clearance}, a distance between a hole and
   * copper whatever the nets). The pads the rule holds for keep every via off, one of their own net too: each is grown
   * so that a via whose copper stays out of it has its hole the distance away.
   */
  @Test
  void aHoleRuleBetweenAViaAndAPadKeepsViasOffThePad() throws Exception {
    Path dir = hvBoard();
    Files.writeString(
        dir.resolve("hv.kicad_dru"),
        """
        (version 1)
        (rule "no via at a pad"
          (condition "A.Type == 'Via' && B.Type == 'Pad' && B.Pad_Type == 'SMD' && B.NetName != 'B'")
          (constraint physical_hole_clearance (min 0.25mm)))
        """,
        StandardCharsets.UTF_8);
    Design design = Dsn.readDsn(dir.resolve("hv.dsn").toString());
    Board board = design.board;
    assertEquals(2, board.viaOffPads.size(), design.kicad + " | " + design.kicadProblems); // (the two pads of net A)
    // the default via is 0.6 with a hole of 0.3: its ring is 0.15, so the pad (0.2 square) is grown by 0.1
    assertEquals(0.4, board.viaOffPads.get(0).getEnvelopeInternal().getWidth(), 1e-9);
    Geometry none = board.noVias(0.3);
    assertTrue(none.contains(Geo.point(1.0 + 0.1 + 0.25 + 0.15 - 0.01, -5.05)), "a hole 0.24 mm from the pad of its own net");
    assertFalse(none.contains(Geo.point(1.0 + 0.1 + 0.25 + 0.15 + 0.01 + board.rules.margin, -5.05)), "a hole 0.26 mm from it");
    assertFalse(none.contains(Geo.point(1.3, -5.55)), "net B's pad is not the rule's");
    assertTrue(design.kicad.contains("vias kept 0.25 mm with their holes from 2 pads"), design.kicad);
    assertTrue(design.kicadProblems.stream().noneMatch(m -> m.contains("physical_hole_clearance")), design.kicadProblems::toString);
    assertTrue(board.viaKeepouts.isEmpty()); // (no keepout area: the option that drops those leaves the rule)

    Files.writeString(
        dir.resolve("hv.kicad_dru"),
        """
        (version 1)
        (rule via_in_pad
          (constraint physical_hole_clearance (min 0.1mm))
          (condition "B.Pad_Type == 'SMD'"))
        """,
        StandardCharsets.UTF_8);
    design = Dsn.readDsn(dir.resolve("hv.dsn").toString());
    assertEquals(4, design.board.viaOffPads.size(), design.kicad);
    // (less than the ring: a via's copper may overlap the pad's edge by 0.05, its hole 0.1 off)
    assertEquals(0.1, design.board.viaOffPads.get(0).getEnvelopeInternal().getWidth(), 1e-9);

    // the project sets the hole clearance to be ignored: the board's own check lets such a via pass, the router too
    Files.writeString(
        dir.resolve("hv.kicad_pro"),
        """
        {"board": {"design_settings": {"rule_severities": {"hole_clearance": "ignore"}, "rules": {}}}}
        """,
        StandardCharsets.UTF_8);
    design = Dsn.readDsn(dir.resolve("hv.dsn").toString());
    assertTrue(design.board.viaOffPads.isEmpty(), design.kicad);
    assertTrue(design.kicad.contains("is not kept: the project sets the hole clearance to be ignored"), design.kicad);
  }

  /** A board 20 x 10 with nets A and B and an area HV (board y above -5) asking 0.5 mm. */
  private Path hvBoard() throws Exception {
    Path dir = Files.createDirectories(tmp.resolve("hv"));
    Files.writeString(
        dir.resolve("hv.dsn"),
        """
        (pcb hv
          (parser (host_cad weaveengine))
          (resolution um 10)
          (unit um)
          (structure
            (layer F.Cu (type signal))
            (boundary (path pcb 0 0 0 20000 0 20000 -10000 0 -10000 0 0))
            (rule (width 200) (clearance 200))
          )
          (placement
            (component IMG (place P1 1000 -5050 front 0) (place P2 19000 -5050 front 0)
                           (place P3 1000 -5550 front 0) (place P4 19000 -5550 front 0))
          )
          (library
            (image IMG (pin SQ 1 0 0))
            (padstack SQ (shape (polygon F.Cu 0 -100 -100 100 -100 100 100 -100 100 -100 -100)) (attach off))
          )
          (network
            (net A (pins P1-1 P2-1))
            (net B (pins P3-1 P4-1))
            (class kicad_default A B (rule (width 200) (clearance 200)))
          )
          (wiring)
        )
        """,
        StandardCharsets.UTF_8);
    Files.writeString(
        dir.resolve("hv.kicad_pcb"),
        """
        (kicad_pcb (version 20240108) (generator "test")
          (layers (0 "F.Cu" signal))
          (zone (net 0) (net_name "") (layers "F.Cu") (name "HV")
            (keepout (tracks allowed) (vias allowed) (pads allowed) (copperpour allowed) (footprints allowed))
            (polygon (pts (xy 0 0) (xy 20 0) (xy 20 5) (xy 0 5))))
        )
        """,
        StandardCharsets.UTF_8);
    Files.writeString(
        dir.resolve("hv.kicad_dru"),
        """
        (version 1)
        (rule "hv"
          (condition "A.intersectsArea('HV')")
          (constraint clearance (min 0.5mm)))
        """,
        StandardCharsets.UTF_8);
    return dir;
  }

  /** The omnibone mainboard's own rules: clearances relaxed in the FPGA's courtyard and escape area. */
  @Test
  void theMainboardsRulesHoldWhereTheySay() throws Exception {
    Design design = Dsn.readDsn("boards-large/omnibone-mainboard.dsn");
    Rules rules = design.board.rules;
    assertTrue(rules.local());
    assertTrue(design.kicad.contains("6 custom rules"), design.kicad);
    int power = design.netIds.get("+1V8");
    int pair = design.netIds.get("/mpu/ETH_TRD0_N");
    int plain = design.netIds.get("/+15");
    int five = design.netIds.get("+5V");
    long u1 = rules.maskAt(139.5, -137.5, 0); // ball A1 of the FPGA: its courtyard and escape area
    long none = rules.maskAt(10, -10, 0);
    assertEquals(0.15, rules.pair(Rules.track(power, 0, u1), Rules.track(plain, 0, u1)), 1e-9);
    assertEquals(0.2, rules.pair(Rules.track(power, 0, none), Rules.track(plain, 0, none)), 1e-9);
    assertEquals(0.15, rules.pair(Rules.track(plain, 0, none), Rules.track(plain + 1, 0, none)), 1e-9);
    // In the escape area (not the courtyard) a pair keeps its class against a power net.
    long escape = rules.maskAt(130, -165, 0);
    assertEquals(0.2, rules.pair(Rules.track(pair, 0, escape), Rules.track(power, 0, escape)), 1e-9);
    assertEquals(0.15, rules.pair(Rules.track(plain, 0, escape), Rules.track(power, 0, escape)), 1e-9);
    // A pair necks down to 0.1 / 0.1 at the FPGA's pins, and keeps its width away from them.
    long neck = rules.maskAt(144, -140, 0);
    assertEquals(0.1, rules.widthIn(pair, 0, neck), 1e-9);
    assertEquals(0.1, rules.pair(Rules.track(pair, 0, neck), Rules.track(plain, 0, neck)), 1e-9);
    assertEquals(0.205, rules.widthIn(pair, 0, none), 1e-9);
    // +5V may not be narrower than 0.5 mm, wherever it may be (but in a NECK_PWR area).
    assertEquals(2.0, rules.widthIn(five, 0, none), 1e-9);
    assertEquals(0.5, rules.locals.leastWidth(five), 1e-9);
    assertEquals(0.0, rules.locals.leastWidth(plain), 1e-9);
    // A stub no wider than its pad: down to the pad's width, but not below a rule's minimum there
    // or the board's.
    assertEquals(0.5, rules.leastIn(five, 0, none), 1e-9);
    assertEquals(rules.minWidth, rules.leastIn(power, 0, none), 1e-9);
    assertEquals(0.5, rules.cappedIn(five, 0, none, 0.3), 1e-9);
    assertEquals(1.0, rules.cappedIn(five, 0, none, 1.0), 1e-9);
    assertEquals(2.0, rules.cappedIn(five, 0, none, 3.0), 1e-9);
    assertEquals(0.3, rules.cappedIn(power, 0, none, 0.3), 1e-9);
    assertEquals(rules.minWidth, rules.cappedIn(power, 0, none, 0.01), 1e-9);
  }

  /**
   * A net made after the rules were read (a differential pair's lead or wide net) and given its
   * pair's class in the copy of the rules the routing uses is of that class to the custom rules:
   * in the mainboard's escape area it keeps the pairs' 0.2, not the 0.15 of every other net.
   */
  @Test
  void aNetMadeAfterTheRulesIsOfTheClassItIsGiven() throws Exception {
    Design design = Dsn.readDsn("boards-large/omnibone-mainboard.dsn");
    Rules rules = design.board.rules.copy();
    int pair = design.netIds.get("/mpu/ETH_TRD0_N");
    int power = design.netIds.get("+1V8");
    int made = 100000;
    rules.netClearance.put(made, rules.clearance(pair));
    long escape = rules.maskAt(130, -165, 0);
    assertEquals(0.15, rules.pair(Rules.track(made, 0, escape), Rules.track(power, 0, escape)), 1e-9);
    rules.locals.netClass.put(made, rules.locals.classOf(pair));
    assertEquals(0.2, rules.pair(Rules.track(made, 0, escape), Rules.track(power, 0, escape)), 1e-9);
    // (the rules as read do not know it)
    assertEquals("Default", design.board.rules.locals.classOf(made));
  }

  /**
   * What a fixed item is inflated by ({@code Locals.View.owed}): all it asks where the class
   * clearances hold; where a rule lets the differential pairs closer (the neck-down at the FPGA's
   * pins), only the pairs' clearance: every other net carries the rest itself, and inflating the
   * item by all it asks counted that twice.
   */
  @Test
  void whereARuleLetsSomeNetsCloserAnItemIsInflatedForThem() throws Exception {
    Design design = Dsn.readDsn("boards-large/omnibone-mainboard.dsn");
    Rules rules = design.board.rules;
    Locals.View view = rules.view(design.board.nets().keySet());
    int gnd = design.netIds.get("GND");
    int plain = design.netIds.get("/+15");
    Locals.Place neck = rules.locals.placeAt(144, -140, 0);
    Locals.Place ball = rules.locals.placeAt(150.5, -150.5, 0); // in the FPGA's courtyard, no neck-down
    Locals.Place none = rules.locals.placeAt(10, -10, 0);
    assertEquals(0.15, view.ask(gnd, Locals.VIA, neck), 1e-9);
    assertEquals(0.1, view.baseClearance(neck), 1e-9);
    assertEquals(0.1, view.owed(gnd, Locals.VIA, neck), 1e-9);
    assertEquals(0.1, view.owed(plain, Locals.PAD, neck), 1e-9);
    for (Locals.Place p : new Locals.Place[] {ball, none}) {
      assertEquals(view.ask(gnd, Locals.VIA, p), view.owed(gnd, Locals.VIA, p), 1e-9);
      assertEquals(view.ask(plain, Locals.PAD, p), view.owed(plain, Locals.PAD, p), 1e-9);
    }
  }

  /**
   * A plan near the edge of an area keeps what either side of it asks: where a vertex may be in the
   * area or not, a power trace there may be held to its class.
   */
  @Test
  void aPlaceNearTheEdgeOfAnAreaAsksTheLargerClearance() throws Exception {
    Design design = Dsn.readDsn("boards-large/omnibone-mainboard.dsn");
    Rules rules = design.board.rules;
    Locals.View view = rules.view(design.board.nets().keySet());
    int power = design.netIds.get("+1V8");
    Locals.Place deep = rules.locals.placeAt(150, -148, 0);
    Locals.Place edge = rules.locals.placeAt(126, -148, 0); // on the escape area's edge
    Locals.Place out = rules.locals.placeAt(100, -60, 0);
    assertEquals(0.15, view.ask(power, Locals.TRACK, deep), 1e-9);
    assertEquals(0.2, view.ask(power, Locals.TRACK, edge), 1e-9); // the area's rule may not hold
    assertEquals(0.2, view.ask(power, Locals.TRACK, out), 1e-9);
    assertEquals(1.0, view.scale(out), 1e-12); // nothing changed there
    assertTrue(view.scale(deep) <= 1.0);
  }

  /** The traces checked as KiCad does: the rule of the place each stretch is in. */
  @Test
  void theCheckOfTracesKeepsTheRuleOfThePlaceTheyAreIn() throws Exception {
    Design design = gapBoard(true);
    Rules rules = design.board.rules;
    assertTrue(rules.local());
    // A trace through the gap, 0.175 from each wall: clean in the area, where 0.15 holds.
    List<double[]> through = List.of(new double[] {2, -5}, new double[] {18, -5});
    assertTrue(Drc.check(design.board, java.util.Map.of(1, through), java.util.Map.of(1, 0), 0).isEmpty());
    // The same trace without the rules is too close to the walls.
    design = gapBoard(false);
    assertFalse(Drc.check(design.board, java.util.Map.of(1, through), java.util.Map.of(1, 0), 0).isEmpty());
  }

  /** A gap only the area's rule lets a trace through: routed with it, not without. */
  @Test
  void anAreaThatRelaxesTheClearanceLetsATraceThrough() throws Exception {
    for (boolean withRules : new boolean[] {false, true}) {
      Design design = gapBoard(withRules);
      RoutingResult result = Router.routeBoard(design.board);
      assertEquals(withRules ? 0 : 1, result.unrouted.size(), "with the rules " + withRules);
      assertTrue(result.violations.isEmpty(), result.violations::toString);
      if (withRules) {
        Path ses = tmp.resolve("gap.ses");
        Ses.writeSes(design, result, ses.toString());
        Check.Measured m = Check.measure(design, ses.toString());
        assertTrue(m.ok(), m::toString);
      }
    }
  }

  /**
   * A ball field at 1.0 mm with 0.5 mm balls, the clearance 0.16: a 0.2 mm trace cannot pass
   * between two balls, so the middle ball (two rings in) is unreachable on one layer. Necked down inside the
   * part's courtyard, its trace passes, and is written narrower there and at its width outside.
   */
  @Test
  void aTraceNecksDownBetweenTheBallsOfAFinePitchPart() throws Exception {
    Design design = ballBoard(true);
    Router.Necked n = Router.neck(design.board);
    // (0.14 while a ball's 16-gon had a corner on each axis: two corners faced each other across a gap)
    assertTrue(n.said().contains("U1 to 0.15 mm"), n.said());
    // Only the nets that end on the part are necked in there: a trace of another net keeps its
    // width, so none narrows in the courtyard, passes through and widens again.
    to.etc.rr.board.Pad ball = null;
    for (to.etc.rr.board.Component c : n.board().components) {
      if (c.reference.equals("U1")) {
        for (to.etc.rr.board.Pad p : n.board().pads) {
          if (p.padId == c.pads.get(0)) {
            ball = p;
          }
        }
      }
    }
    assertTrue(ball != null && ball.netId >= 0);
    Rules necked = n.board().rules;
    long inside = necked.maskAt(ball.centre()[0], ball.centre()[1], 0);
    assertEquals(0.15, necked.widthIn(ball.netId, 0, inside), 1e-9);
    assertEquals(0.2, necked.widthIn(987654, 0, inside), 1e-9); // a net with no pad on U1
    RoutingResult result = Router.routeBoard(design.board);
    assertEquals(0, result.unrouted.size(), result.stats.necked);
    assertTrue(result.violations.isEmpty(), result.violations::toString);
    // the remark on it names the part, for the notes (the plugin's window goes to it)
    assertTrue(
        result.stats.remarks.stream().anyMatch(r -> r.topic().equals("necked") && r.parts().equals(List.of("U1"))),
        result.stats.remarks::toString);
    Path ses = tmp.resolve("balls.ses");
    Ses.writeSes(design, result, ses.toString(), false);
    String text = Files.readString(ses);
    Matcher m = Pattern.compile("\\(wire \\(path F\\.Cu (\\d+) ").matcher(text);
    java.util.Set<String> widths = new java.util.TreeSet<>();
    while (m.find()) {
      widths.add(m.group(1));
    }
    assertEquals(java.util.Set.of("1500", "2000"), widths, text); // 0.1 um units
    Check.Measured measured = Check.measure(design, ses.toString());
    assertTrue(measured.ok(), measured::toString);

    // Without the board's minimum width (no KiCad files), nothing is necked: unreachable.
    Design plain = ballBoard(false);
    assertNull(plain.board.rules.locals);
    assertEquals("", Router.neck(plain.board).said());
    assertEquals(1, Router.routeBoard(plain.board).unrouted.size());
  }

  /**
   * One net of the board is narrower than the rest (a class of its own here; a net narrowed to
   * reach a fine-pitch pad is the same to the maps). Every other net then weighs more than the
   * narrowest trace, by its class; but inside the ball field it is necked down like any other, and
   * the gap between two balls that has room for one necked trace must take it. (It took none: the
   * whole class weight was put on the gate, and on a board with one such net no trace passed
   * between two balls of any fine-pitch part.)
   */
  @Test
  void aNarrowerNetElsewhereDoesNotCloseTheGapsBetweenTheBalls() throws Exception {
    Design design = ballBoard(true, true);
    Rules rules = design.board.rules;
    int mid = design.netIds.get("MID");
    assertEquals(0.127, rules.baseWidth(), 1e-9);
    assertEquals(0.2, rules.width(mid), 1e-9);
    RoutingResult result = Router.routeBoard(design.board);
    assertEquals(0, result.unrouted.size(), "the middle ball's trace passes between the balls");
    assertTrue(result.violations.isEmpty(), result.violations::toString);
    Path ses = tmp.resolve("balls-thin.ses");
    Ses.writeSes(design, result, ses.toString(), false);
    Check.Measured measured = Check.measure(design, ses.toString());
    assertTrue(measured.ok(), measured::toString);

    // What a wire puts on a gate: inside the part less than its weight, outside all of it.
    Board necked = Router.neck(design.board).board();
    Locals.View view = necked.rules.view(necked.nets().keySet());
    double[] inside = view.shares(necked.rules.locals.placeAt(10.5, -5.5, 0));
    double[] outside = view.shares(necked.rules.locals.placeAt(2.0, -5.0, 0));
    assertSame(Locals.View.WHOLE, outside);
    assertTrue(inside[view.kind(mid)] < 0.9, java.util.Arrays.toString(inside));
    assertEquals(1.0, inside[view.kind(design.netIds.get("THIN"))], 1e-12);
  }

  /**
   * A net of a 1.0 mm class between two 0.4 mm pads, with pads of another net 0.4 mm either side of
   * the first: at its full width the trace cannot leave that pad (it would come 0.1 mm from them).
   * Near the pads it ends on it is no wider than they are, and at its width between; with that
   * switched off the whole net is narrowed to reach the pad ({@code Router.reach}).
   */
  @Test
  void aWideTraceIsNoWiderThanThePadItEndsOn() throws Exception {
    Design design = endsBoard();
    Router.Necked n = Router.ends(design.board);
    assertEquals("1 net ends no wider than the pads they end on", n.said());
    RoutingResult result = Router.routeBoard(design.board);
    assertEquals(0, result.unrouted.size(), result.stats.necked);
    assertTrue(result.violations.isEmpty(), result.violations::toString);
    Path ses = tmp.resolve("ends.ses");
    Ses.writeSes(design, result, ses.toString(), false);
    String text = Files.readString(ses);
    Matcher m = Pattern.compile("\\(wire \\(path F\\.Cu (\\d+) ").matcher(text);
    java.util.Set<String> widths = new java.util.TreeSet<>();
    while (m.find()) {
      widths.add(m.group(1));
    }
    if (Widen.ON) { // (wider again where nothing is near: never over the class's, never under what the end had)
      assertTrue(widths.containsAll(java.util.Set.of("10000", "2000")) && widths.stream().allMatch(w -> w.equals("2000") || Integer.parseInt(w) >= 4000 && Integer.parseInt(w) <= 10000), widths::toString);
    } else {
      assertEquals(java.util.Set.of("10000", "2000", "4000"), widths, text); // 0.1 um units
    }
    Check.Measured measured = Check.measure(design, ses.toString());
    assertTrue(measured.ok(), measured::toString);
    // what it did, net by net, and the note on it names the net and its pads (for the plugin's window)
    assertEquals(2, n.ends().size(), "its two ends, apart"); // (one net)
    Router.EndNarrowed e = n.ends().get(0);
    assertEquals(e.net(), n.ends().get(1).net());
    assertEquals(1.0, e.width(), 1e-9);
    assertTrue(e.to() < 1.0 && e.to() > 0.0, e::toString);
    assertEquals(n.ends(), result.stats.endsNarrowed);
    Path notes = tmp.resolve("ends.notes.json");
    to.etc.rr.cli.Notes.write(notes, "ends.dsn", design, result, measured, ses.toString(), to.etc.rr.cli.Notes.exit(result, measured));
    com.google.gson.JsonArray read =
        com.google.gson.JsonParser.parseString(Files.readString(notes)).getAsJsonObject().getAsJsonArray("notes");
    List<com.google.gson.JsonObject> remarks = new java.util.ArrayList<>();
    read.forEach(x -> remarks.add(x.getAsJsonObject()));
    remarks.removeIf(x -> !x.get("kind").getAsString().equals("remark"));
    // (what the files ask and the router does without is a remark too, a warning)
    assertEquals(design.kicadProblems.size(), remarks.stream().filter(x -> x.get("severity").getAsString().equals("warning")).count());
    remarks.removeIf(x -> x.get("severity").getAsString().equals("warning"));
    assertEquals(1, remarks.size(), read::toString);
    com.google.gson.JsonObject r = remarks.get(0);
    String net = design.board.netNames.get(e.net());
    assertEquals(net, r.get("net").getAsString());
    assertEquals(2, r.getAsJsonArray("pads").size(), r::toString); // (one note for the net, both ends)
    assertTrue(r.get("title").getAsString().startsWith(net + ": "), r::toString);
    assertFalse(r.get("text").getAsString().contains(Router.ENDS_SAID), "the count is not said as well");

    // with that off the pad cannot be left at the net's width, and is left,
    to.etc.rr.plan.Options off = new to.etc.rr.plan.Options();
    off.ends = false;
    RoutingResult none = Router.routeBoard(endsBoard().board, Router.args().options(off));
    assertFalse(none.stats.buriedPads.isEmpty());
    assertTrue(none.stats.narrowed.isEmpty());
    // unless whole nets may be narrowed: then all of it is
    off.narrowNets = true;
    Design plain = endsBoard();
    RoutingResult without = Router.routeBoard(plain.board, Router.args().options(off));
    assertEquals(0, without.unrouted.size());
    assertFalse(without.stats.narrowed.isEmpty());
    Path other = tmp.resolve("ends-off.ses");
    Ses.writeSes(plain, without, other.toString(), false);
    String narrowed = Files.readString(other);
    assertTrue(narrowed.contains("(path F.Cu "), narrowed);
    assertFalse(narrowed.contains("(path F.Cu 10000 "), "the whole net is narrowed");
  }

  /**
   * A pad that stands nearer to the pads beside it than a trace of its net may come to them leaves
   * a trace as wide as itself no room: the end on it is narrower than the pad by twice what is
   * short, and a step.
   */
  @Test
  void theEndOnAPadPinchedByItsNeighboursIsNarrowerThanThePad() throws Exception {
    Design design = endsBoard();
    to.etc.rr.board.Pad first = null;
    for (to.etc.rr.board.Pad p : design.board.pads) {
      double[] c = p.centre();
      if (Math.abs(c[0] - 4.0) < 1e-6 && Math.abs(c[1] + 5.0) < 1e-6) {
        first = p;
      }
    }
    assertTrue(first != null);
    // the pads beside it are 0.4 mm away and 0.2 is asked: nothing is short
    assertEquals(0.0, Math.max(0.0, Router.pinched(design.board, first)), 1e-9);
    assertEquals(0.4, Router.endWidth(design.board, first, 0.4), 1e-9);
    design.board.rules.addMargin(0.21); // now 0.41 is asked
    assertEquals(0.01, Router.pinched(design.board, first), 1e-9);
    assertEquals(0.375, Router.endWidth(design.board, first, 0.4), 1e-9);
  }

  /**
   * An end area is made whatever the trace's width against the pad's where the trace would stand
   * out of the pad by more than the routing margin (or the pad is pinched): the 0.4 mm pad with a
   * margin of 0.01 needs one for a 0.43 mm trace, not for a 0.42 mm one. (Before, this went by
   * the 5 um rounding of the end's width: a 0.561 mm pad got one, a 0.56 mm pad not.)
   */
  @Test
  void anEndAreaWhereTheTraceStandsOutOfThePadByMoreThanTheMargin() throws Exception {
    Design design = endsBoard();
    to.etc.rr.board.Pad first = null;
    for (to.etc.rr.board.Pad p : design.board.pads) {
      double[] c = p.centre();
      if (Math.abs(c[0] - 4.0) < 1e-6 && Math.abs(c[1] + 5.0) < 1e-6) {
        first = p;
      }
    }
    assertTrue(first != null);
    design.board.rules.margin = 0.01;
    assertFalse(Router.squeezed(design.board, first, 0.4, 0.42));
    assertTrue(Router.squeezed(design.board, first, 0.4, 0.43));
    assertFalse(Router.squeezed(design.board, first, 0.4, 0.4));
    design.board.rules.addMargin(0.21); // pinched now (0.41 is asked beside it)
    assertTrue(Router.squeezed(design.board, first, 0.4, 0.4));
  }

  /**
   * The area in which a wide trace stays as narrow as the pad it ends on reaches over the foreign
   * pads beside that pad, as far as the trace at its full width keeps from them: where the full
   * width begins it is clear of them.
   */
  @Test
  void theAreaOfANarrowedEndReachesOverThePadsBesideIt() throws Exception {
    Design design = endsBoard();
    to.etc.rr.board.Pad first = null;
    for (to.etc.rr.board.Pad p : design.board.pads) {
      double[] c = p.centre();
      if (Math.abs(c[0] - 4.0) < 1e-6 && Math.abs(c[1] + 5.0) < 1e-6) {
        first = p;
      }
    }
    assertTrue(first != null);
    org.locationtech.jts.geom.Geometry zone = Router.endZone(design.board, first, 1.0);
    // the pad is 0.4 across at (4, -5): grown by the trace's width it reaches y = -3.8; the pad of
    // the other net beside it ends at y = -4.0, and a 1.0 mm trace keeps 0.5 + 0.2 from it
    assertTrue(zone.contains(to.etc.rr.geom.Geo.point(4.0, -3.9)));
    assertTrue(zone.contains(to.etc.rr.geom.Geo.point(4.0, -3.35)));
    assertFalse(zone.contains(to.etc.rr.geom.Geo.point(4.0, -3.2)));
    // away from the pads beside it, the trace's width from the pad and no more
    assertTrue(zone.contains(to.etc.rr.geom.Geo.point(5.15, -5.0)));
    assertFalse(zone.contains(to.etc.rr.geom.Geo.point(5.3, -5.0)));
  }

  /**
   * A plane pad with no place for a via is joined by a trace to a via of its net, and the area in which that trace
   * stays narrow at the via reaches over the foreign pad beside the via, as far as the trace at its full width keeps
   * from it: the via grown by the trace's width alone leaves the wide trace too near that pad on its far side.
   */
  @Test
  void theAreaOfABranchAtItsViaReachesOverThePadBesideTheVia() throws Exception {
    Design design = endsBoard();
    Board board = design.board;
    Pad far = null;
    for (Pad p : board.pads) {
      double[] c = p.centre();
      if (Math.abs(c[0] - 16.0) < 1e-6 && Math.abs(c[1] + 5.0) < 1e-6) {
        far = p;
      }
    }
    assertTrue(far != null);
    int id = 0;
    for (Pad p : board.pads) {
      id = Math.max(id, p.padId + 1);
    }
    // a via of W in its plane at (5, -5.8), 0.5 mm from the pad of B at (4, -5.8)
    Pad via = Pad.circle(id, 5.0, -5.8, 0.3, far.netId);
    via.isVia = true;
    via.fanout = true;
    board.pads.add(via);
    board.planeNets = new java.util.LinkedHashSet<>(java.util.Set.of(far.netId));
    to.etc.rr.plan.Diagnosis.Open left =
        new to.etc.rr.plan.Diagnosis.Open(
            -1, far.netId, far.padId, -1, to.etc.rr.plan.Diagnosis.Cause.NO_PLANE, List.of(), List.of(), Double.NaN, 0, "");
    Router.Branched b = Router.branches(board, List.of(left));
    assertEquals(1, b.pairs().size());
    assertEquals(via.padId, b.pairs().get(0).b());
    Locals l = b.board().rules.locals;
    Geometry zone = null;
    for (int bit : l.ends.keySet()) {
      if (l.areas.get(bit).name.startsWith("branches of ")) {
        zone = l.areas.get(bit).shape;
      }
    }
    assertTrue(zone != null);
    assertTrue(zone.contains(Geo.point(5.0, -5.8))); // the via
    assertTrue(zone.contains(Geo.point(6.2, -5.8))); // the trace's width from it
    // west of the pad of B (its side at x = 3.8), 1.8 mm from the via: a 1.0 mm trace keeps 0.5 + 0.2 from the pad
    assertTrue(zone.contains(Geo.point(3.2, -5.8)));
    assertFalse(zone.contains(Geo.point(2.9, -5.8)));
  }

  /**
   * Net W (1.0 mm) ends on a 0.4 mm pad between two pads of B, on a 0.6 mm pad with nothing beside
   * it, and on a row of four 0.4 mm pins of one part: an end area at 0.4 round the first, one of
   * its own at 0.6 round the second (6 mm away: not as narrow as the first), and none over the
   * row, which the trace lies across as on one pad 1.2 mm wide (the user, 2026-11-22, of BUS_5V_F
   * on Q2's pins 5 to 8). Routed with no violation.
   */
  @Test
  void eachEndAreaHasItsOwnWidthAndARowOfPinsIsOnePad() throws Exception {
    Design design = rowsBoard();
    Router.Necked n = Router.ends(design.board);
    to.etc.rr.board.Locals l = n.board().rules.locals;
    java.util.Map<String, to.etc.rr.board.Pad> pads = new java.util.HashMap<>();
    for (to.etc.rr.board.Pad p : design.board.pads) {
      pads.put(p.name, p);
    }
    List<Double> widths = new java.util.ArrayList<>();
    for (var e : l.ends.entrySet()) {
      to.etc.rr.board.Locals.Area area = l.areas.get(e.getKey());
      if (!area.name.equals("ends of W")) {
        continue;
      }
      widths.add(e.getValue().width());
      for (int k = 1; k <= 4; k++) {
        assertFalse(area.shape.intersects(pads.get("Q1-" + k).shape), "the row is not narrowed: Q1-" + k);
      }
      if (area.shape.intersects(pads.get("P1-1").shape)) {
        assertEquals(0.4, e.getValue().width(), 1e-9);
        assertFalse(area.shape.intersects(pads.get("P3-1").shape));
      } else {
        assertTrue(area.shape.intersects(pads.get("P3-1").shape));
        assertEquals(0.6, e.getValue().width(), 1e-9);
      }
    }
    assertEquals(2, widths.size(), widths::toString);
    RoutingResult result = Router.routeBoard(design.board);
    assertEquals(0, result.unrouted.size(), result.stats.necked);
    assertTrue(result.violations.isEmpty(), result.violations::toString);
  }

  /**
   * T117 ({@code we.ends.rowBeside}): two pins of W and two of V stand side by side in a part (0.25 mm pins at
   * 0.5 mm; both nets 0.8 mm, keeping 0.2). Each pair is a row, and each pin at the seam gets an end as wide as fits
   * on its middle: by the other net's pin alone that is 0.35 mm, and two such ends on the two pins at the seam have
   * 0.15 mm between them. By the other's end it is what two equal ends share of the 0.5 mm: 0.3.
   */
  @Test
  void twoRowsOfTwoNetsSideBySideShareWhatIsBetweenTheirPins() throws Exception {
    Path dir = Files.createDirectories(tmp.resolve("rowsbeside"));
    Files.writeString(
        dir.resolve("rowsbeside.dsn"),
        """
        (pcb rowsbeside
          (parser (host_cad weaveengine))
          (resolution um 10)
          (unit um)
          (structure
            (layer F.Cu (type signal))
            (boundary (path pcb 0 0 0 20000 0 20000 -10000 0 -10000 0 0))
            (rule (width 200) (clearance 200))
          )
          (placement
            (component IMG6 (place P3 4000 -3000 front 0) (place X1 4000 -7000 front 0))
            (component ROW (place Q1 14000 -6000 front 0))
          )
          (library
            (image IMG6 (pin SQ6 1 0 0))
            (image ROW (pin BAR 1 0 0) (pin BAR 2 0 500) (pin BAR 3 0 1000) (pin BAR 4 0 1500))
            (padstack SQ6 (shape (polygon F.Cu 0 -500 -500 500 -500 500 500 -500 500 -500 -500)) (attach off))
            (padstack BAR (shape (polygon F.Cu 0 -600 -125 600 -125 600 125 -600 125 -600 -125)) (attach off))
          )
          (network
            (net W (pins P3-1 Q1-1 Q1-2))
            (net V (pins X1-1 Q1-3 Q1-4))
            (class wide W V (rule (width 800) (clearance 200)))
          )
          (wiring)
        )
        """,
        StandardCharsets.UTF_8);
    Files.writeString(
        dir.resolve("rowsbeside.kicad_pcb"),
        """
        (kicad_pcb (version 20240108) (generator "test")
          (layers (0 "F.Cu" signal))
          (footprint "IMG6" (layer "F.Cu") (at 4 3)
            (property "Reference" "P3" (at 0 0) (layer "F.SilkS"))
            (fp_rect (start -0.8 -0.8) (end 0.8 0.8) (stroke (width 0.05) (type solid)) (fill none) (layer "F.CrtYd")))
        )
        """,
        StandardCharsets.UTF_8);
    Design design = Dsn.readDsn(dir.resolve("rowsbeside.dsn").toString());
    java.util.Map<String, to.etc.rr.board.Pad> pads = new java.util.HashMap<>();
    for (to.etc.rr.board.Pad p : design.board.pads) {
      pads.put(p.name, p);
    }
    // by the pin of V alone: 0.375 from the middle to it, 0.2 of clearance: twice 0.175 fits, less the step
    double alone = Router.rowFits(design.board, pads.get("Q1-2"));
    assertEquals(0.345, alone, 1e-9);
    // by an end as wide on that pin: 0.5 between the middles less 0.2 of clearance, less the step
    double shared = Router.rowFits(design.board, pads.get("Q1-2"), java.util.Set.of(pads.get("Q1-3").padId));
    assertEquals(0.295, shared, 1e-9);
    Router.Necked n = Router.ends(design.board);
    to.etc.rr.board.Locals l = n.board().rules.locals;
    double w = Double.NaN;
    double v = Double.NaN;
    for (var e : l.ends.entrySet()) {
      to.etc.rr.board.Locals.Area area = l.areas.get(e.getKey());
      if (area.shape.intersects(pads.get("Q1-2").shape) && area.name.equals("ends of W")) {
        w = e.getValue().width();
      }
      if (area.shape.intersects(pads.get("Q1-3").shape) && (area.name.equals("ends of V") || area.name.equals("ends of W"))) {
        v = e.getValue().width();
      }
    }
    // the two ends on the pins at the seam, 0.5 mm from middle to middle, keep the traces' 0.2 mm
    assertTrue(w / 2.0 + v / 2.0 + 0.2 <= 0.5 + 1e-9, w + " " + v);
    RoutingResult result = Router.routeBoard(design.board);
    assertEquals(0, result.unrouted.size(), String.valueOf(result.unrouted));
  }

  /**
   * T117 ({@code we.ends.rowFits}): two pins of W (1.0 mm) stand side by side in a part, a pin of B on either side of
   * the two (0.4 mm pins, 0.2 mm apart). The two are a row 1.0 mm wide, which the trace would lie across as on one pad;
   * but it ends on one pin's middle, and 1.0 mm wide there it would lie over the pin of B beside it. Each of the two
   * gets an end no wider than fits on its own middle, and the board is routed without a violation.
   */
  @Test
  void aRowOfPinsBetweenForeignPinsIsNarrowedToWhatFitsOnOnePin() throws Exception {
    Path dir = Files.createDirectories(tmp.resolve("rowbeside"));
    Files.writeString(
        dir.resolve("rowbeside.dsn"),
        """
        (pcb rowbeside
          (parser (host_cad weaveengine))
          (resolution um 10)
          (unit um)
          (structure
            (layer F.Cu (type signal))
            (boundary (path pcb 0 0 0 20000 0 20000 -10000 0 -10000 0 0))
            (rule (width 200) (clearance 200))
          )
          (placement
            (component IMG6 (place P3 4000 -3000 front 0) (place X1 4000 -7000 front 0))
            (component ROW (place Q1 14000 -6000 front 0))
          )
          (library
            (image IMG6 (pin SQ6 1 0 0))
            (image ROW (pin BAR 1 0 0) (pin BAR 2 0 600) (pin BAR 3 0 1200) (pin BAR 4 0 1800))
            (padstack SQ6 (shape (polygon F.Cu 0 -500 -500 500 -500 500 500 -500 500 -500 -500)) (attach off))
            (padstack BAR (shape (polygon F.Cu 0 -600 -200 600 -200 600 200 -600 200 -600 -200)) (attach off))
          )
          (network
            (net W (pins P3-1 Q1-2 Q1-3))
            (net B (pins X1-1 Q1-1 Q1-4))
            (class kicad_default B (rule (width 200) (clearance 200)))
            (class wide W (rule (width 1000) (clearance 200)))
          )
          (wiring)
        )
        """,
        StandardCharsets.UTF_8);
    Files.writeString(
        dir.resolve("rowbeside.kicad_pcb"),
        """
        (kicad_pcb (version 20240108) (generator "test")
          (layers (0 "F.Cu" signal))
          (footprint "IMG6" (layer "F.Cu") (at 4 3)
            (property "Reference" "P3" (at 0 0) (layer "F.SilkS"))
            (fp_rect (start -0.8 -0.8) (end 0.8 0.8) (stroke (width 0.05) (type solid)) (fill none) (layer "F.CrtYd")))
        )
        """,
        StandardCharsets.UTF_8);
    Design design = Dsn.readDsn(dir.resolve("rowbeside.dsn").toString());
    java.util.Map<String, to.etc.rr.board.Pad> pads = new java.util.HashMap<>();
    for (to.etc.rr.board.Pad p : design.board.pads) {
      pads.put(p.name, p);
    }
    // 0.6 from a pin's middle to the middle of the pin beside it, 0.2 of that pin, 0.2 of clearance: 0.4 fits, less the step
    double fits = Router.rowFits(design.board, pads.get("Q1-2"));
    assertTrue(fits < 0.4 + 1e-9 && fits > 0.37, String.valueOf(fits));
    Router.Necked n = Router.ends(design.board);
    to.etc.rr.board.Locals l = n.board().rules.locals;
    int areas = 0;
    for (var e : l.ends.entrySet()) {
      to.etc.rr.board.Locals.Area area = l.areas.get(e.getKey());
      if (area.name.equals("ends of W") && area.shape.intersects(pads.get("Q1-2").shape)) {
        areas++;
        assertTrue(area.shape.intersects(pads.get("Q1-3").shape));
        assertTrue(e.getValue().width() <= 0.4 + 1e-9, String.valueOf(e.getValue().width()));
      }
    }
    assertEquals(1, areas, n.said());
    RoutingResult result = Router.routeBoard(design.board);
    assertEquals(0, result.unrouted.size(), result.stats.necked);
    assertTrue(result.violations.isEmpty(), result.violations::toString);
  }

  /**
   * T117 ({@code we.ends.onMiddle}): a part at 45 degrees, three pins 0.4 mm wide and 0.6 mm apart; the middle one is
   * of W (1.0 mm), the two beside it of B. The pin's box is 1.13 mm square, wider than the trace, so by its box the
   * pin needed no end; but a 1.0 mm trace on its middle lies over both pins beside it. It gets an end as wide as fits
   * on its middle, and the board is routed without a violation.
   */
  @Test
  void aPinAtAnAngleGetsAnEndWhereTheTraceDoesNotFitOnItsMiddle() throws Exception {
    Path dir = Files.createDirectories(tmp.resolve("slanted"));
    Files.writeString(
        dir.resolve("slanted.dsn"),
        """
        (pcb slanted
          (parser (host_cad weaveengine))
          (resolution um 10)
          (unit um)
          (structure
            (layer F.Cu (type signal))
            (boundary (path pcb 0 0 0 20000 0 20000 -12000 0 -12000 0 0))
            (rule (width 200) (clearance 200))
          )
          (placement
            (component IMG6 (place P3 4000 -3000 front 0) (place X1 4000 -9000 front 0))
            (component ROW (place Q1 14000 -6000 front 0))
          )
          (library
            (image IMG6 (pin SQ6 1 0 0))
            (image ROW (pin BAR 1 0 0) (pin BAR 2 -424 424) (pin BAR 3 -848 848))
            (padstack SQ6 (shape (polygon F.Cu 0 -500 -500 500 -500 500 500 -500 500 -500 -500)) (attach off))
            (padstack BAR (shape (polygon F.Cu 0 283 566 566 283 -283 -566 -566 -283 283 566)) (attach off))
          )
          (network
            (net W (pins P3-1 Q1-2))
            (net B (pins X1-1 Q1-1 Q1-3))
            (class kicad_default B (rule (width 200) (clearance 200)))
            (class wide W (rule (width 1000) (clearance 200)))
          )
          (wiring)
        )
        """,
        StandardCharsets.UTF_8);
    Files.writeString(
        dir.resolve("slanted.kicad_pcb"),
        """
        (kicad_pcb (version 20240108) (generator "test")
          (layers (0 "F.Cu" signal))
          (footprint "IMG6" (layer "F.Cu") (at 4 3)
            (property "Reference" "P3" (at 0 0) (layer "F.SilkS"))
            (fp_rect (start -0.8 -0.8) (end 0.8 0.8) (stroke (width 0.05) (type solid)) (fill none) (layer "F.CrtYd")))
        )
        """,
        StandardCharsets.UTF_8);
    Design design = Dsn.readDsn(dir.resolve("slanted.dsn").toString());
    to.etc.rr.board.Pad pin = null;
    for (to.etc.rr.board.Pad p : design.board.pads) {
      if (p.name.equals("Q1-2")) {
        pin = p;
      }
    }
    org.locationtech.jts.geom.Envelope box = pin.shape.getEnvelopeInternal();
    assertTrue(Math.min(box.getWidth(), box.getHeight()) > 1.0, "the pin's box is wider than the trace");
    Router.Necked n = Router.ends(design.board);
    to.etc.rr.board.Locals l = n.board().rules.locals;
    int areas = 0;
    for (var e : l.ends.entrySet()) {
      to.etc.rr.board.Locals.Area area = l.areas.get(e.getKey());
      if (area.name.equals("ends of W") && area.shape.intersects(pin.shape)) {
        areas++;
        assertTrue(e.getValue().width() <= 0.4 + 1e-9 && e.getValue().width() > 0.37, String.valueOf(e.getValue().width()));
      }
    }
    assertEquals(1, areas, n.said());
    // a net whose width nothing changes (a pair joined into one, whose own pads lie under its joined end) gets no such end
    to.etc.rr.board.Board fixed = design.board.shallowCopy();
    fixed.rules = design.board.rules.copy();
    fixed.rules.fixedWidth.add(pin.netId);
    Router.Necked none = Router.ends(fixed);
    to.etc.rr.board.Locals lf = none.board().rules.locals;
    if (lf != null) {
      for (var e : lf.ends.entrySet()) {
        assertFalse(lf.areas.get(e.getKey()).shape.intersects(pin.shape), "an end at the pin of a net of fixed width: " + none.said());
      }
    }
    RoutingResult result = Router.routeBoard(design.board);
    assertEquals(0, result.unrouted.size(), result.stats.necked);
    assertTrue(result.violations.isEmpty(), result.violations::toString);
  }

  // -- boards ------------------------------------------------------------------------------

  /**
   * As {@link #endsBoard}, with W's far pad replaced: a 0.6 mm pad P3 at (10, -2) and a part Q1 of
   * four 1.2 x 0.4 mm pins of W at x 16, y -8 to -6.2 (0.6 mm apart).
   */
  private Design rowsBoard() throws Exception {
    Path dir = Files.createDirectories(tmp.resolve("rows"));
    String dsn =
        """
        (pcb rows
          (parser (host_cad weaveengine))
          (resolution um 10)
          (unit um)
          (structure
            (layer F.Cu (type signal))
            (boundary (path pcb 0 0 0 20000 0 20000 -10000 0 -10000 0 0))
            (rule (width 200) (clearance 200))
          )
          (placement
            (component IMG (place P1 4000 -5000 front 0) (place X1 4000 -4200 front 0) (place X2 4000 -5800 front 0))
            (component IMG6 (place P3 10000 -2000 front 0))
            (component ROW (place Q1 16000 -8000 front 0))
          )
          (library
            (image IMG (pin SQ 1 0 0))
            (image IMG6 (pin SQ6 1 0 0))
            (image ROW (pin BAR 1 0 0) (pin BAR 2 0 600) (pin BAR 3 0 1200) (pin BAR 4 0 1800))
            (padstack SQ (shape (polygon F.Cu 0 -200 -200 200 -200 200 200 -200 200 -200 -200)) (attach off))
            (padstack SQ6 (shape (polygon F.Cu 0 -300 -300 300 -300 300 300 -300 300 -300 -300)) (attach off))
            (padstack BAR (shape (polygon F.Cu 0 -600 -200 600 -200 600 200 -600 200 -600 -200)) (attach off))
          )
          (network
            (net W (pins P1-1 P3-1 Q1-1 Q1-2 Q1-3 Q1-4))
            (net B (pins X1-1 X2-1))
            (class kicad_default B (rule (width 200) (clearance 200)))
            (class wide W (rule (width 1000) (clearance 200)))
          )
          (wiring)
        )
        """;
    Files.writeString(dir.resolve("rows.dsn"), dsn, StandardCharsets.UTF_8);
    Files.writeString(
        dir.resolve("rows.kicad_pcb"),
        """
        (kicad_pcb (version 20240108) (generator "test")
          (layers (0 "F.Cu" signal))
          (footprint "IMG6" (layer "F.Cu") (at 10 2)
            (property "Reference" "P3" (at 0 0) (layer "F.SilkS"))
            (fp_rect (start -0.5 -0.5) (end 0.5 0.5) (stroke (width 0.05) (type solid)) (fill none) (layer "F.CrtYd")))
        )
        """,
        StandardCharsets.UTF_8);
    return Dsn.readDsn(dir.resolve("rows.dsn").toString());
  }

  /**
   * The map notes, per vertex, the base width the copper it stands on was grown for ({@code
   * PlanarMap.vBase}): a pad just outside a neck's area is grown for the board's base, though a
   * point of its grown outline may be in the area, where the place's own base is the neck's; a
   * pad deep in the area is grown for the neck's.
   */
  @Test
  void theMapKnowsTheBaseItsCopperWasGrownFor() throws Exception {
    Design design = endsBoard();
    to.etc.rr.board.Board board = design.board;
    to.etc.rr.board.Locals l = new to.etc.rr.board.Locals();
    int bit =
        l.area(
            "neck",
            to.etc.rr.geom.Geo.F.toGeometry(new org.locationtech.jts.geom.Envelope(4.3, 19.0, -8.0, -2.0)),
            null);
    l.necks.put(bit, 0.1);
    l.prepare(to.etc.rr.io.Kicad.reach(board.rules, l));
    board.rules.locals = l;
    to.etc.rr.topo.PlanarMap m = to.etc.rr.topo.PlanarMap.build(board, 0);
    assertTrue(m.vBase != null);
    int outside = 0;
    int maybe = 0;
    int inside = 0;
    for (int v = 0; v < m.numVertices; v++) {
      if (Math.hypot(m.vx[v] - 4.0, m.vy[v] + 5.0) < 0.75) { // on P1, 0.1 mm outside the area
        assertEquals(0.2, m.vBase[v], 1e-12);
        outside++;
        if (m.view.baseWidth(l.placeAt(m.vx[v], m.vy[v], 0)) < 0.15) {
          maybe++;
        }
      } else if (Math.hypot(m.vx[v] - 16.0, m.vy[v] + 5.0) < 0.75) { // on P2, 2.8 mm inside it
        assertEquals(0.1, m.vBase[v], 1e-12);
        inside++;
      }
    }
    assertTrue(outside >= 4, "vertices on P1: " + outside);
    assertTrue(maybe >= 1, "a vertex of P1's grown outline whose place may be the neck's");
    assertTrue(inside >= 4, "vertices on P2: " + inside);
    // a gate's capacity with no base known for its ends is the place's own
    to.etc.rr.board.Locals.Place p = l.placeAt(4.6, -5.0, 0);
    assertEquals(m.view.capacity(0.3, p, m.pitch), m.view.capacity(0.3, p, m.pitch, Double.NaN, Double.NaN), 0.0);
  }

  /**
   * 20 x 10 mm, one layer; a net W of a class 1.0 mm wide between 0.4 mm pads at (4, -5) and (16,
   * -5); pads of a net B at (4, -4.2) and (4, -5.8), 0.4 mm from the first pad of W. With a KiCad
   * board beside it (for the minimum width).
   */
  /**
   * T121: two pads of one part, of different nets, 0.15 mm apart under a rule that lets copper come to 0.1 mm of that
   * part's pads, while two traces keep 0.2 mm. An end as wide as its pad (0.2 mm) on each lay 0.15 mm from the other:
   * each is narrow enough for the two to keep the traces' clearance, and the board is clean by the measure of the
   * file written.
   */
  @Test
  void twoEndsOnPadsNearerThanTracesMayCome() throws Exception {
    Path dir = Files.createDirectories(tmp.resolve("beside"));
    String dsn =
        """
        (pcb beside
          (parser (host_cad weaveengine))
          (resolution um 10)
          (unit um)
          (structure
            (layer F.Cu (type signal))
            (boundary (path pcb 0 0 0 20000 0 20000 -10000 0 -10000 0 0))
            (rule (width 250) (clearance 200))
          )
          (placement
            (component LGA (place U7 10000 -3000 front 0))
            (component ONE (place P1 9000 -8000 front 0) (place P2 11350 -8000 front 0))
          )
          (library
            (image LGA (pin FINE 1 0 0) (pin FINE 2 350 0))
            (image ONE (pin SQ 1 0 0))
            (padstack FINE (shape (polygon F.Cu 0 -100 -160 100 -160 100 160 -100 160 -100 -160)) (attach off))
            (padstack SQ (shape (polygon F.Cu 0 -400 -400 400 -400 400 400 -400 400 -400 -400)) (attach off))
          )
          (network
            (net A (pins U7-1 P1-1))
            (net B (pins U7-2 P2-1))
            (class kicad_default A B (rule (width 250) (clearance 200)))
          )
          (wiring)
        )
        """;
    Files.writeString(dir.resolve("beside.dsn"), dsn, StandardCharsets.UTF_8);
    Files.writeString(
        dir.resolve("beside.kicad_pcb"),
        """
        (kicad_pcb (version 20240108) (generator "test")
          (layers (0 "F.Cu" signal))
        )
        """,
        StandardCharsets.UTF_8);
    Files.writeString(
        dir.resolve("beside.kicad_dru"),
        """
        (version 1)
        (rule "fine" (constraint clearance (min 0.1mm)) (condition "A.memberOfFootprint('U7') || B.memberOfFootprint('U7')"))
        (rule "least" (constraint track_width (min 0.12mm)))
        """,
        StandardCharsets.UTF_8);
    Design design = Dsn.readDsn(dir.resolve("beside.dsn").toString());
    assertEquals(List.of(), design.kicadProblems);
    assertTrue(design.board.rules.minWidth > 0.0 && design.board.rules.minWidth <= 0.145, () -> "least width " + design.board.rules.minWidth);
    for (var pad : design.board.pads) {
      if (pad.name.startsWith("U7")) { // (0.05: what the two ends lack between them at the pads' width)
        assertEquals(0.05, to.etc.rr.plan.Fanout.besideEnds(design.board, pad), 1e-6, pad.name);
        assertEquals(0.145, to.etc.rr.plan.Fanout.stubCap(design.board, pad), 1e-9, pad.name);
      } else {
        assertEquals(0.0, Math.max(0.0, to.etc.rr.plan.Fanout.besideEnds(design.board, pad)), 1e-9, pad.name);
      }
    }
    RoutingResult result = Router.routeBoard(design.board);
    assertEquals(0, result.unrouted.size(), result.stats.necked);
    assertTrue(result.violations.isEmpty(), result.violations::toString);
    assertEquals(2, result.stats.endsNarrowed.size(), result.stats.endsNarrowed::toString);
    for (Router.EndNarrowed e : result.stats.endsNarrowed) {
      assertEquals(0.145, e.to(), 1e-9, e::toString);
    }
    Path ses = tmp.resolve("beside.ses");
    Ses.writeSes(design, result, ses.toString(), false);
    Check.Measured measured = Check.measure(design, ses.toString());
    assertTrue(measured.ok(), measured::toString);
  }

  private Design endsBoard() throws Exception {
    Path dir = Files.createDirectories(tmp.resolve("ends"));
    String dsn =
        """
        (pcb ends
          (parser (host_cad weaveengine))
          (resolution um 10)
          (unit um)
          (structure
            (layer F.Cu (type signal))
            (boundary (path pcb 0 0 0 20000 0 20000 -10000 0 -10000 0 0))
            (rule (width 200) (clearance 200))
          )
          (placement
            (component IMG (place P1 4000 -5000 front 0) (place P2 16000 -5000 front 0)
              (place X1 4000 -4200 front 0) (place X2 4000 -5800 front 0))
          )
          (library
            (image IMG (pin SQ 1 0 0))
            (padstack SQ (shape (polygon F.Cu 0 -200 -200 200 -200 200 200 -200 200 -200 -200)) (attach off))
          )
          (network
            (net W (pins P1-1 P2-1))
            (net B (pins X1-1 X2-1))
            (class kicad_default B (rule (width 200) (clearance 200)))
            (class wide W (rule (width 1000) (clearance 200)))
          )
          (wiring)
        )
        """;
    Files.writeString(dir.resolve("ends.dsn"), dsn, StandardCharsets.UTF_8);
    Files.writeString(
        dir.resolve("ends.kicad_pcb"),
        """
        (kicad_pcb (version 20240108) (generator "test")
          (layers (0 "F.Cu" signal))
          (footprint "IMG" (layer "F.Cu") (at 16 5)
            (property "Reference" "P2" (at 0 0) (layer "F.SilkS"))
            (fp_rect (start -0.5 -0.5) (end 0.5 0.5) (stroke (width 0.05) (type solid)) (fill none) (layer "F.CrtYd")))
        )
        """,
        StandardCharsets.UTF_8);
    return Dsn.readDsn(dir.resolve("ends.dsn").toString());
  }

  /**
   * 20 x 10 mm, one layer, pads of net A at x 2 and 18; a wall across at x 10 with a gap of 0.55 mm
   * round y -5: a 0.2 mm trace at the clearance of 0.2 needs 0.6. With the rules, a rule area GAP
   * over the gap where the clearance is 0.15.
   */
  private Design gapBoard(boolean withRules) throws Exception {
    Path dir = Files.createDirectories(tmp.resolve(withRules ? "gap-rules" : "gap"));
    String dsn =
        """
        (pcb gap
          (parser (host_cad weaveengine))
          (resolution um 10)
          (unit um)
          (structure
            (layer F.Cu (type signal))
            (boundary (path pcb 0 0 0 20000 0 20000 -10000 0 -10000 0 0))
            (keepout "" (polygon F.Cu 0 9500 1000 10500 1000 10500 -4725 9500 -4725))
            (keepout "" (polygon F.Cu 0 9500 -5275 10500 -5275 10500 -11000 9500 -11000))
            (rule (width 200) (clearance 200))
          )
          (placement
            (component IMG (place P1 2000 -5000 front 0) (place P2 18000 -5000 front 0))
          )
          (library
            (image IMG (pin SQ 1 0 0))
            (padstack SQ (shape (polygon F.Cu 0 -400 -400 400 -400 400 400 -400 400 -400 -400)) (attach off))
          )
          (network
            (net A (pins P1-1 P2-1))
            (class kicad_default A (rule (width 200) (clearance 200)))
          )
          (wiring)
        )
        """;
    Files.writeString(dir.resolve("gap.dsn"), dsn, StandardCharsets.UTF_8);
    if (withRules) {
      Files.writeString(
          dir.resolve("gap.kicad_pcb"),
          """
          (kicad_pcb (version 20240108) (generator "test")
            (layers (0 "F.Cu" signal))
            (zone (net 0) (net_name "") (layers "F.Cu") (name "GAP")
              (keepout (tracks allowed) (vias allowed) (pads allowed) (copperpour allowed) (footprints allowed))
              (polygon (pts (xy 9 4) (xy 11 4) (xy 11 6) (xy 9 6))))
          )
          """,
          StandardCharsets.UTF_8);
      Files.writeString(
          dir.resolve("gap.kicad_dru"),
          """
          (version 1)
          (rule "gap"
            (condition "A.intersectsArea('GAP') && B.intersectsArea('GAP')")
            (constraint clearance (min 0.15mm)))
          """,
          StandardCharsets.UTF_8);
    }
    return Dsn.readDsn(dir.resolve("gap.dsn").toString());
  }

  /**
   * One layer; a part U1 of 25 0.5 mm balls at 1.0 mm round (10, -5), each of its own net but the
   * middle one, which goes to a pad at (18, -5); the clearance 0.16, the width 0.2. With the KiCad
   * board, U1's courtyard (6 x 6 mm) and the board's minimum width (0.127).
   */
  private Design ballBoard(boolean withKicad) throws Exception {
    return ballBoard(withKicad, false);
  }

  /**
   * The same, and with {@code thin} a net THIN of a 0.127 mm class between two pads at the left
   * edge, well away from the part.
   */
  private Design ballBoard(boolean withKicad, boolean thin) throws Exception {
    Path dir = Files.createDirectories(tmp.resolve((withKicad ? "balls-kicad" : "balls") + (thin ? "-thin" : "")));
    StringBuilder pins = new StringBuilder();
    StringBuilder nets = new StringBuilder();
    int k = 0;
    for (int i = -2; i <= 2; i++) {
      for (int j = -2; j <= 2; j++) {
        k++;
        pins.append("(pin RND ").append(k).append(' ').append(i * 1000).append(' ').append(j * 1000).append(") ");
        if (i != 0 || j != 0) {
          nets.append("(net N").append(k).append(" (pins U1-").append(k).append(")) ");
        }
      }
    }
    String dsn =
        """
        (pcb balls
          (parser (host_cad weaveengine))
          (resolution um 10)
          (unit um)
          (structure
            (layer F.Cu (type signal))
            (boundary (path pcb 0 0 0 20000 0 20000 -10000 0 -10000 0 0))
            (rule (width 200) (clearance 160))
          )
          (placement
            (component BGA (place U1 10000 -5000 front 0))
            (component PADS (place P1 18000 -5000 front 0)%s)
          )
          (library
            (image BGA %s)
            (image PADS (pin SQ 1 0 0))
            (padstack RND (shape (circle F.Cu 500)) (attach off))
            (padstack SQ (shape (polygon F.Cu 0 -400 -400 400 -400 400 400 -400 400 -400 -400)) (attach off))
          )
          (network
            (net MID (pins U1-13 P1-1))
            %s
            (class kicad_default MID (rule (width 200) (clearance 160)))
            %s
          )
          (wiring)
        )
        """
            .formatted(
                thin ? " (place P2 2000 -2000 front 0) (place P3 2000 -8000 front 0)" : "",
                pins,
                nets,
                thin ? "(net THIN (pins P2-1 P3-1)) (class thin THIN (rule (width 127) (clearance 160)))" : "");
    Files.writeString(dir.resolve("balls.dsn"), dsn, StandardCharsets.UTF_8);
    if (withKicad) {
      Files.writeString(
          dir.resolve("balls.kicad_pcb"),
          """
          (kicad_pcb (version 20240108) (generator "test")
            (layers (0 "F.Cu" signal))
            (footprint "BGA" (layer "F.Cu") (at 10 5)
              (property "Reference" "U1" (at 0 0) (layer "F.SilkS"))
              (fp_rect (start -3 -3) (end 3 3) (stroke (width 0.05) (type solid)) (fill none) (layer "F.CrtYd")))
          )
          """,
          StandardCharsets.UTF_8);
    }
    Design d = Dsn.readDsn(dir.resolve("balls.dsn").toString());
    for (Pad p : d.board.pads) {
      assertTrue(p.radius == null || Math.abs(p.radius - 0.25) < 1e-9);
    }
    return d;
  }
}
