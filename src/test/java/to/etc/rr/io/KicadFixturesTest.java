package to.etc.rr.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.locationtech.jts.geom.Point;
import to.etc.rr.board.BadInput;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;

/**
 * What the reader makes of small boards that KiCad itself wrote ({@code src/test/resources/kicad},
 * built by {@code make.py} there, which also writes down what KiCad makes of them: {@code
 * truth.json}).
 *
 * <p>A test may hold a fault that is known and not mended yet: such a line is marked FAULT, with what
 * is right, and whoever mends it turns the line round. (None is left of those of review 3.)
 */
class KicadFixturesTest {
  private static final Path DIR = Path.of("src/test/resources/kicad");

  @TempDir Path tmp;

  private static Design read(String name) throws Exception {
    return Dsn.readDsn(DIR.resolve(name + ".dsn").toString());
  }

  private static JsonObject truth(String name) throws Exception {
    return JsonParser.parseString(Files.readString(DIR.resolve("truth.json"))).getAsJsonObject().getAsJsonObject(name);
  }

  private static void assertAt(JsonArray at, Point p, String what) {
    assertEquals(at.get(0).getAsDouble(), p.getX(), 1e-6, what);
    assertEquals(at.get(1).getAsDouble(), p.getY(), 1e-6, what);
  }

  /** Of a rule file such as fab houses give: what is taken, and a warning for each thing that is not. */
  @Test
  void aRuleFileWithWhatTheRouterDoesNotTake() throws Exception {
    Design d = read("rules");
    assertTrue(d.kicad.contains("5 custom rules for clearances and track widths (clearance, width, footprint, wide traces, both)"), d.kicad);
    String not = "the router does not keep to ";
    String check = ": check the result with KiCad";
    assertEquals(
        List.of(
            not + "physical_clearance, which custom rule 'physical' asks" + check,
            not + "disallow, which custom rule 'no vias' asks" + check,
            "custom rule 'wide traces': the property Width is not supported; its clearance of 0.8 mm is kept wherever it may"
                + " hold, where it is the larger"),
        d.kicadProblems);
    Rules r = d.board.rules;
    assertEquals(0.7, r.viaDiameter, 1e-9); // (the ring of 0.15 round the hole of 0.3 is 0.6)
    assertEquals(0.3, r.viaDrill, 1e-9);
    assertEquals("Via[0-1]_700:300_um", d.viaPadstack);
    assertEquals(0.5, r.holeToHole, 1e-9);
    assertEquals(0.35, r.holeClearance, 1e-9);
    assertEquals(0.4, d.limits.edge(0.1).most(), 1e-9);
  }

  /** Rules that ask nothing of the routing, or nothing at all, bring no warning; one no net meets does. */
  @Test
  void whichRulesBringNoWarning() throws Exception {
    for (String e : List.of("dsn", "kicad_pcb")) {
      Files.copy(DIR.resolve("rules." + e), tmp.resolve("rules." + e));
    }
    Files.writeString(
        tmp.resolve("rules.kicad_dru"),
        """
        (version 1)
        (rule "silk" (constraint silk_clearance (min 0.2mm)))
        (rule "off" (severity ignore) (constraint length (max 40mm)))
        (rule "pair" (constraint skew (max 0.1mm) (within_diff_pairs)) (constraint diff_pair_gap (min 0.1mm)))
        (rule "some layer" (layer inner) (condition "A.NetName == 'A'") (constraint clearance (min 0.3mm)))
        (rule "one" (condition "A.NetName == 'A' && A.Layer == 'B.Cu'") (constraint track_width (max 0.2mm)))
        (rule "nobody" (condition "A.hasNetclass('Power')") (constraint track_width (min 0.5mm)))
        """,
        StandardCharsets.UTF_8);
    assertEquals(
        List.of("custom rule 'nobody' (track_width) holds for no net of this board as the router reads it"),
        Dsn.readDsn(tmp.resolve("rules.dsn").toString()).kicadProblems);
  }

  /**
   * {@code A.NetClass == 'X'} holds for a net that has X among its classes, as KiCad 10.0.9 has it (asked on
   * a board with a net of X, which sets no width of its own, so that its class is written "X,Default").
   * Net A here is of "X,Default", net B of the default class.
   */
  @Test
  void aRuleForANetClassHoldsForANetOfSeveral() throws Exception {
    String dsn = Files.readString(DIR.resolve("rules.dsn"));
    int at = dsn.indexOf("    (class kicad_default");
    String classes = "    (class kicad_default B (circuit (use_via \"Via[0-1]_600:300_um\")) (rule (width 200) (clearance 200)))\n"
        + "    (class \"X,Default\" A (circuit (use_via \"Via[0-1]_600:300_um\")) (rule (width 200) (clearance 200)))\n";
    Files.writeString(tmp.resolve("rules.dsn"), dsn.substring(0, at) + classes + "  )\n  (wiring)\n)\n", StandardCharsets.UTF_8);
    Files.copy(DIR.resolve("rules.kicad_pcb"), tmp.resolve("rules.kicad_pcb"));
    // condition -> whether it holds for A, for B
    Object[][] said = {
      {"A.NetClass == 'X'", true, false},
      {"A.NetClass == 'x'", true, false},
      {"A.NetClass == 'X*'", true, false},
      {"A.NetClass == 'X,Default'", true, false},
      {"A.NetClass == 'Default'", true, true},
      {"A.NetClass != 'X'", false, true},
      {"A.NetClass != 'Default'", false, false},
      {"A.hasNetclass('X')", true, false},
    };
    for (Object[] s : said) {
      Files.writeString(
          tmp.resolve("rules.kicad_dru"),
          "(version 1)\n(rule \"r\" (condition \"" + s[0] + "\") (constraint track_width (max 0.15mm)))\n",
          StandardCharsets.UTF_8);
      Design d = Dsn.readDsn(tmp.resolve("rules.dsn").toString());
      assertEquals((boolean) s[1] ? 0.15 : 0.2, d.board.rules.widthIn(d.netIds.get("A"), 0, 0L), 1e-9, s[0] + " for A");
      assertEquals((boolean) s[2] ? 0.15 : 0.2, d.board.rules.widthIn(d.netIds.get("B"), 0, 0L), 1e-9, s[0] + " for B");
    }
  }

  /** A pad's drill offset: the copper is moved by it and the hole stays at the pad's position. */
  @Test
  void aDrillOffsetMovesTheCopperNotTheHole() throws Exception {
    JsonObject truth = truth("offset");
    for (Pad p : read("offset").board.pads) {
      assertAt(truth.getAsJsonObject(p.name).getAsJsonArray("copper"), p.shape.getCentroid(), p.name + " copper");
    }
    int offset = 0;
    for (Kicad.KicadPad p : Kicad.readKicad(DIR.resolve("offset.kicad_pcb").toString()).pads) {
      JsonObject t = truth.getAsJsonObject(p.ref + "-" + p.number);
      offset += t.get("hole").equals(t.get("copper")) ? 0 : 1;
      assertAt(t.getAsJsonArray("hole"), p.hole.getCentroid(), p.ref + "-" + p.number + " hole");
    }
    assertEquals(2, offset);
  }

  /** A zone with a hole in its outline: KiCad fills round the hole. */
  @Test
  void aZoneWithAHoleInIt() throws Exception {
    JsonObject truth = truth("zonehole");
    assertFalse(truth.get("fill_at_hole_centre").getAsBoolean());
    assertTrue(truth.get("fill_beside_it").getAsBoolean());
    Design d = read("zonehole");
    assertEquals(1, d.board.pours.size());
    assertTrue(d.board.pours.get(0).outline().contains(Geo.point(5, -5)));
    assertFalse(d.board.pours.get(0).outline().contains(Geo.point(10, -10)));
    List<Kicad.Zone> zones = Kicad.readKicad(DIR.resolve("zonehole.kicad_pcb").toString()).zones;
    assertEquals(1, zones.size());
    assertEquals(288.0, zones.get(0).outline().getArea(), 1e-6);
  }

  /** A locked trace that is an arc: the DSN has the straight line between its ends, the copper is along the arc. */
  @Test
  void aKeptTraceThatIsAnArc() throws Exception {
    JsonObject truth = truth("arc");
    assertTrue(truth.get("copper_at_its_middle").getAsBoolean());
    assertFalse(truth.get("copper_at_the_chord").getAsBoolean());
    Design d = read("arc");
    assertEquals(1, d.board.obstacles.size());
    assertTrue(d.board.obstacles.get(0).shape.contains(Geo.point(10, -2)));
    assertFalse(d.board.obstacles.get(0).shape.intersects(Geo.point(10, -5)));
    assertTrue(d.board.obstacles.get(0).wired);
  }

  /** A pad in a zone of its net with "no connection" to it: the zone does not join it, and it is given a way of its own. */
  @Test
  void aPadItsZoneDoesNotJoin() throws Exception {
    assertEquals(1, truth("join").get("open").getAsInt());
    Design d = read("join");
    assertEquals(List.of("J2-1"), to.etc.rr.plan.Fanout.lonely(d.board).stream().map(p -> p.name).toList());
  }

  /** More rule areas in the rules than the router keeps apart: refused with a message, no rule dropped (C17). */
  @Test
  void moreThan64RuleAreasInARuleFile() {
    BadInput e = assertThrows(BadInput.class, () -> Dsn.readDsn(DIR.resolve("areas.dsn").toString()));
    assertTrue(e.getMessage().contains("more than 64 rule areas"), e.getMessage());
    assertTrue(e.getMessage().contains("'area64'"), e.getMessage());
  }

  /**
   * A zone on both outer layers as KiCad 6 to 9 write it, {@code (layers "F&B.Cu")}; KiCad 10 writes
   * the layers out. (Found in the originals of three of the boards of T43's wide set.)
   */
  @Test
  void aZoneOnBothOuterLayersAsKicad9WritesIt() throws Exception {
    String now = Files.readString(DIR.resolve("zonehole.kicad_pcb"));
    String was = now.replaceFirst("\\(zone(\\s+)\\(net \"A\"\\)(\\s+)\\(layer \"F.Cu\"\\)", "(zone$1(net 1)$1(net_name \"A\")$1(layers \"F&B.Cu\")");
    assertTrue(!was.equals(now));
    Path old = tmp.resolve("old.kicad_pcb");
    Files.writeString(old, was, StandardCharsets.UTF_8);
    List<Kicad.Zone> zones = Kicad.readKicad(old.toString()).zones;
    assertEquals("A", zones.get(0).net());
    assertEquals(List.of("F.Cu", "B.Cu"), zones.stream().map(Kicad.Zone::layer).toList());
  }
}
