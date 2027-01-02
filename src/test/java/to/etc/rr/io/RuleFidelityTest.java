package to.etc.rr.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import to.etc.rr.SetUp;
import to.etc.rr.board.Locals;
import to.etc.rr.board.Pair;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;

/**
 * T48: what the custom rules and the DSN ask is kept to. What KiCad makes of each was asked of KiCad 10.0.9
 * itself (2026-12-23, {@code notes/18-review-3.md}). The board is the fixture {@code rules}: nets A and B, the
 * parts J1 and J2 with a pad of each.
 */
class RuleFidelityTest {
  private static final Path DIR = Path.of("src/test/resources/kicad");

  @TempDir Path tmp;

  /** The fixture's board with these custom rules and names changed. */
  private Design read(String dru, String... change) throws Exception {
    for (String e : List.of("dsn", "kicad_pcb")) {
      String text = Files.readString(DIR.resolve("rules." + e));
      for (int i = 0; i < change.length; i += 2) {
        assertTrue(!e.equals("dsn") || text.contains(change[i]), change[i]);
        text = text.replace(change[i], change[i + 1]);
      }
      Files.writeString(tmp.resolve("rules." + e), text, StandardCharsets.UTF_8);
    }
    Files.writeString(tmp.resolve("rules.kicad_dru"), "(version 1)\n" + dru, StandardCharsets.UTF_8);
    return Dsn.readDsn(tmp.resolve("rules.dsn").toString());
  }

  private static String rule(String name, String condition, String constraint) {
    return "(rule \"" + name + "\" " + (condition.isEmpty() ? "" : "(condition \"" + condition + "\") ") + "(constraint " + constraint + "))\n";
  }

  private static Locals.Side side(Design d, String net, int kind) {
    return Locals.Side.exact(d.netIds.get(net), kind, 0, 0L, 0L);
  }

  /** The last rule that holds is the value, also where it asks less than the project; one for a part of the board at its most. */
  @Test
  void theEdgeClearanceOfTheRules() throws Exception {
    assertEquals(0.5, read(rule("up", "", "edge_clearance (min 0.5mm)")).limits.edge(0.3).most(), 1e-9);
    assertEquals(0.1, read(rule("down", "", "edge_clearance (min 0.1mm)")).limits.edge(0.3).most(), 1e-9);
    assertEquals(0.2, read(rule("a", "", "edge_clearance (min 0.5mm)") + rule("b", "", "edge_clearance (min 0.2mm)")).limits.edge(0.3).most(), 1e-9);
    Design part = read(rule("B only", "A.NetName == 'B'", "edge_clearance (min 0.5mm)"));
    assertEquals(0.5, part.limits.edge(0.3).most(), 1e-9);
    List<String> said = new ArrayList<>();
    new SetUp().apply(part, said::add);
    assertTrue(said.stream().anyMatch(s -> s.startsWith("WARNING: the clearance to the board's edge is 0.5 mm on the whole board")), said::toString);
    Design less = read(rule("less", "A.NetName == 'B'", "edge_clearance (min 0mm)"));
    assertEquals(0.3, less.limits.edge(0.3).most(), 1e-9);
    assertEquals(0.3, read(rule("pads", "A.Type == 'Pad'", "edge_clearance (min 2mm)")).limits.edge(0.3).most(), 1e-9);
  }

  /**
   * T123: a rule on the angle between joined tracks keeps the teardrops' fans out of the session (sunsprouthub: 199 errors and more by
   * KiCad for 48), unless they are asked for; not one that is ignored, by itself or by the project.
   */
  @Test
  void aRuleOnTheAngleOfTracksKeepsTheFansOut() throws Exception {
    Design free = read(rule("w", "", "track_width (min 0.1mm)"));
    assertTrue(Ses.teardrops(free, null));
    assertEquals("", Ses.teardropsLeftOut(free, null));
    for (String angle : List.of("90", "90deg")) {
      Design d = read(rule("sharp", "A.Type == 'Track'", "track_angle (min " + angle + ")") + rule("both", "", "track_width (min 0.1mm)) (constraint track_angle (min 0)"));
      assertEquals(List.of("sharp"), d.angleRules);
      assertFalse(d.kicad.contains("has no unit"), d.kicad);
      assertFalse(Ses.teardrops(d, null));
      assertTrue(Ses.teardrops(d, true));
      assertTrue(Ses.teardropsLeftOut(d, null).contains("custom rule 'sharp' (track_angle)"));
      assertEquals("", Ses.teardropsLeftOut(d, true));
      assertEquals("", Ses.teardropsLeftOut(d, false));
    }
    assertEquals(List.of(), read("(rule \"sharp\" (severity ignore) (constraint track_angle (min 90)))\n").angleRules);
    Files.writeString(tmp.resolve("rules.kicad_pro"), "{\"board\": {\"design_settings\": {\"rules\": {}, \"rule_severities\": {\"track_angle\": \"ignore\"}}}}");
    assertEquals(List.of(), read(rule("sharp", "", "track_angle (min 90)")).angleRules);
  }

  /** The holes: a rule for vias is not one for pads, and either way round. */
  @Test
  void theHoleClearanceOfTheRules() throws Exception {
    for (String c : List.of("A.Type == 'Via' && B.Type == 'Track'", "A.Type == 'Track' && B.Type == 'Via'")) {
      Design d = read(rule("via", c, "hole_clearance (min 0.4mm)"));
      assertEquals(0.4, d.board.rules.holeClearance, 1e-9, c);
      assertEquals(0.25, d.board.rules.viaClearance, 1e-9, c); // (0.4 less the ring of 0.15)
      assertEquals(0.25, d.limits.padHole(0.25).least(), 1e-9, c);
    }
    assertEquals(0.5, read(rule("apart", "", "hole_to_hole (min 0.5mm)")).board.rules.holeToHole, 1e-9);
    assertEquals(0.1, read(rule("apart", "", "hole_to_hole (min 0.1mm)")).board.rules.holeToHole, 1e-9);
    // (what two nets of the same or of another name ask cannot be told: the most)
    assertEquals(0.5, read(rule("other net", "A.Net != B.Net", "hole_to_hole (min 0.5mm)")).board.rules.holeToHole, 1e-9);
  }

  /** The vias are as large as the rules ask, net by net; too large ones are warned of. */
  @Test
  void theViasOfTheRules() throws Exception {
    Design all = read(rule("ring", "", "annular_width (min 0.2mm)") + rule("drill", "", "hole_size (min 0.35mm)"));
    assertEquals(0.75, all.board.rules.viaDiameter, 1e-9);
    assertEquals(0.35, all.board.rules.viaDrill, 1e-9);
    assertEquals("Via[0-1]_750:350_um", all.viaPadstack);
    assertEquals(Map.of(), all.board.rules.netVia);
    Design one = read(rule("B", "A.NetName == 'B'", "via_diameter (min 0.9mm)"));
    Rules r = one.board.rules;
    int a = one.netIds.get("A");
    int b = one.netIds.get("B");
    assertEquals(0.6, r.viaDiameter(a), 1e-9);
    assertEquals(0.9, r.viaDiameter(b), 1e-9);
    assertTrue(one.netViaPadstack.containsKey(r.netVia.containsKey(a) ? a : b)); // (so that the session writes its size)
    Design small = read(rule("small", "", "via_diameter (min 0.2mm) (max 0.4mm)"));
    assertEquals(0.6, small.board.rules.viaDiameter, 1e-9);
    assertEquals(List.of("the vias are larger than custom rules 'small' (via_diameter) let them be: check the result with KiCad"), small.kicadProblems);
  }

  /** A condition the router cannot tell: the larger clearance, but only where the rest of it may hold. */
  @Test
  void aConditionThatCannotBeTold() throws Exception {
    Design d = read(rule("x", "A.NetName == 'B' && A.Width > 0.5mm", "clearance (min 0.8mm)"));
    Rules r = d.board.rules;
    assertEquals(0.8, r.pair(side(d, "B", Locals.TRACK), side(d, "A", Locals.TRACK)), 1e-9);
    assertEquals(0.2, r.pair(side(d, "A", Locals.TRACK), side(d, "A", Locals.VIA)), 1e-9);
    d = read(rule("less", "A.Width > 0.5mm", "clearance (min 0.1mm)"));
    assertEquals(0.2, d.board.rules.pair(side(d, "B", Locals.TRACK), side(d, "A", Locals.TRACK)), 1e-9);
    // no condition at all: not used, and said
    d = read(rule("broken", "A.NetName == ", "clearance (min 0.8mm)"));
    assertEquals(1, d.kicadProblems.size());
    assertTrue(d.kicadProblems.get(0).startsWith("custom rule 'broken' (clearance) is not used: "), d.kicadProblems::toString);
    for (String unknown : List.of("A.fromTo('U1-1', 'U2-1')", "A.Width >= B.Width", "A.Net != B.Net", "L == 'F.Cu'", "A.Pad_Type == 'SMD'")) {
      assertTrue(!Dru.unknown(Dru.parseCondition(unknown)).isEmpty(), unknown);
    }
    for (String broken : List.of("A.NetName", "A.NetName ==", "(A.Type == 'Via'", "C.Type == 'Via'", "A.inDiffPair()", "A.isPlated('x')")) {
      assertThrows(IllegalArgumentException.class, () -> Dru.parseCondition(broken), broken);
    }
  }

  /**
   * {@code memberOfFootprint} holds for the pads of the parts named, not for a trace beside them. T119: a part may be
   * named by its library name, with the library (measured with KiCad 10.0.9: without it the rule holds for nothing).
   */
  @Test
  void thePadsOfAPart() throws Exception {
    thePadsOfJ1("J1");
    thePadsOfJ1("fixture:J1");
    thePadsOfJ1("FIX*:?1");
    Design none = read(rule("j1", "A.memberOfFootprint('other:J1')", "clearance (min 0.5mm)"));
    for (var pad : none.board.pads) {
      assertEquals(0.2, none.board.rules.pair(Rules.side(pad.netId, Locals.PAD, 0, none.board.rules.maskOf(pad.shape, 0)), side(none, pad.netId == 0 ? "B" : "A", Locals.TRACK)), 1e-9, pad.name);
    }
  }

  private void thePadsOfJ1(String named) throws Exception {
    Design d = read(rule("j1", "A.memberOfFootprint('" + named + "')", "clearance (min 0.5mm)"));
    Rules r = d.board.rules;
    for (var pad : d.board.pads) {
      long[] in = r.maskOf(pad.shape, 0);
      double want = pad.name.startsWith("J1") ? 0.5 : 0.2;
      assertEquals(want, r.pair(Rules.side(pad.netId, Locals.PAD, 0, in), side(d, pad.netId == 0 ? "B" : "A", Locals.TRACK)), 1e-9, pad.name);
      assertEquals(0.2, r.pair(Rules.side(pad.netId, Locals.TRACK, 0, in), side(d, "A", Locals.VIA)), 1e-9, pad.name);
    }
    assertEquals(List.of(), d.kicadProblems);
  }

  /** The two nets of a pair, by KiCad's names, against each other and against others. */
  @Test
  void theNetsOfAPair() throws Exception {
    String[] names = {"(net A", "(net DP0", "(net B", "(net DN0", "kicad_default A B", "kicad_default DP0 DN0", "\"A\"", "\"DP0\"", "\"B\"", "\"DN0\""};
    String text = Files.readString(DIR.resolve("rules.dsn"));
    List<String> change = new ArrayList<>();
    for (int i = 0; i < names.length; i += 2) {
      if (text.contains(names[i])) {
        change.addAll(List.of(names[i], names[i + 1]));
      }
    }
    Design d = read(rule("apart", "A.inDiffPair('*') && !AB.isCoupledDiffPair()", "clearance (min 0.6mm)"), change.toArray(new String[0]));
    Locals.Side p = side(d, "DP0", Locals.TRACK);
    Locals.Side n = side(d, "DN0", Locals.TRACK);
    assertEquals(0.2, d.board.rules.pair(p, n), 1e-9);
    assertEquals(0.6, d.board.rules.pair(p, Locals.Side.exact(-1, Locals.PAD, 0, 0L, 0L)), 1e-9);
    // KiCad's name for the pair: up to the side, the underscore before it or not
    for (Object[] k : new Object[][] {{"*", "/X_P", true}, {"/X", "/X_P", true}, {"/X_", "/X_N", true}, {"/X_P", "/X_P", false}, {"X", "/X_P", false},
        {"D", "DP0", true}, {"DP", "DP0", false}, {"D*", "DN0", true}, {"*", "GND", false}}) {
      assertEquals(k[2], Kicad.inPair((String) k[0], (String) k[1]), k[0] + " of " + k[1]);
    }
    // not a pair of the router's until it is named
    assertEquals(0, d.board.pairs.size());
    assertEquals(1, d.unpaired.size());
    List<String> said = new ArrayList<>();
    new SetUp().apply(d, said::add);
    assertTrue(said.stream().anyMatch(s -> s.startsWith("1 pair of nets is a differential pair to KiCad by the names alone, and not routed as one: DP0 and DN0")), said::toString);
    SetUp set = new SetUp();
    set.pairNames = "dn?";
    d = read("", change.toArray(new String[0]));
    set.apply(d, said::add);
    assertEquals(1, d.board.pairs.size());
    assertEquals(d.netIds.get("DP0"), d.board.pairs.get(0).p());
    assertEquals(0, d.unpaired.size());
  }

  /** KiCad's names for pairs. */
  @Test
  void theNamesKicadPairs() {
    Map<Integer, String> names = new java.util.LinkedHashMap<>();
    for (String n : "USB_DP USB_DN CLK_P0 CLK_N0 /+15 /-15 X_P X_N VPP LAMP SRXP00 SRXN00 P1 TEMP".split(" ")) {
      names.put(names.size(), n);
    }
    assertEquals(List.of("USB_DP/USB_DN", "CLK_P0/CLK_N0", "/+15//-15", "X_P/X_N", "SRXP00/SRXN00"), Pair.kicads(names).stream().map(Pair::name).toList());
    assertEquals(List.of("X"), Pair.named(names).stream().map(Pair::name).toList());
  }

  /** A custom rule may ask less than the board's minimum clearance, as in KiCad; a class may not. */
  @Test
  void aRuleBelowTheBoardsMinimum() throws Exception {
    Files.writeString(
        tmp.resolve("rules.kicad_pro"),
        "{\"board\": {\"design_settings\": {\"rules\": {\"min_clearance\": 0.3}}}}", StandardCharsets.UTF_8);
    Design d = read(rule("less", "A.NetName == 'B'", "clearance (min 0.1mm)"));
    Rules r = d.board.rules;
    assertEquals(0.1, r.pair(side(d, "B", Locals.TRACK), side(d, "A", Locals.TRACK)), 1e-9);
    assertEquals(0.3, r.pair(side(d, "A", Locals.TRACK), side(d, "A", Locals.VIA)), 1e-9);
  }

  /** A class narrower than the board's least track width is routed at that. */
  @Test
  void aClassNarrowerThanTheBoardAllows() throws Exception {
    Files.writeString(
        tmp.resolve("rules.kicad_pro"),
        "{\"board\": {\"design_settings\": {\"rules\": {\"min_track_width\": 0.25}}}}", StandardCharsets.UTF_8);
    Design d = read("");
    assertEquals(0.25, d.board.rules.traceWidth, 1e-9);
    assertTrue(d.kicad.contains("the board's minimum track width, 0.25 mm"), d.kicad);
  }

  /** A via padstack whose name does not give the drill: half the diameter, and said. */
  @Test
  void aDrillThatIsNotKnown() throws Exception {
    Design d = read("", "Via[0-1]_600:300_um", "MYVIA");
    assertEquals(0.3, d.board.rules.viaDrill, 1e-9);
    assertTrue(d.defaulted.containsKey("via_drill"), d.defaulted::toString);
    d = read("");
    assertTrue(!d.defaulted.containsKey("via_drill"), d.defaulted::toString);
  }

  /** A quarter of a circle by its two ends and its centre. */
  @Test
  void aQuarterArc() {
    Dsn.Shape s = Dsn.shape(List.of("qarc", "F.Cu", "0.2", "1", "0", "0", "1", "0", "0"), 1.0, true);
    double h = Math.sqrt(0.5);
    assertTrue(s.geom().contains(Geo.point(h, h)));
    assertTrue(!s.geom().contains(Geo.point(0.5, 0.5)));
    assertEquals(0.2 * Math.PI / 2 + Math.PI * 0.01, s.geom().getArea(), 0.01);
  }
}
