package to.etc.rr.io;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;

/**
 * T116: what the project and the board file add to a DSN ({@link Kicad#apply}): the board's minima, and what pads and
 * holes ask of their own. A limit dropped here is copper too near that no check of the router's sees. The board is
 * the fixture {@code rules}: tracks 0.2, clearance 0.2, vias 0.6/0.3, two nets, J1 and J2 with a 1 mm pad of each.
 */
class ProjectLimitsTest {
  private static final Path DIR = Path.of("src/test/resources/kicad");

  /** J1's pad 1 as the board file has it, up to its layers. */
  private static final String PAD_1 = "(pad \"1\" smd rect\n\t\t\t(at 0 -2)\n\t\t\t(size 1 1)\n\t\t\t(layers \"F.Cu\" \"F.Mask\" \"F.Paste\")";

  @TempDir Path tmp;

  /** The fixture with these project rules, and J1-1 written as {@code pad} (null: as it is); more: DSN from, to. */
  private Design read(String projectRules, String pad, String... dsnChange) throws Exception {
    String dsn = Files.readString(DIR.resolve("rules.dsn"));
    for (int i = 0; i < dsnChange.length; i += 2) {
      assertTrue(dsn.contains(dsnChange[i]), dsnChange[i]);
      dsn = dsn.replace(dsnChange[i], dsnChange[i + 1]);
    }
    String pcb = Files.readString(DIR.resolve("rules.kicad_pcb"));
    if (pad != null) {
      assertTrue(pcb.contains(PAD_1));
      pcb = pcb.replaceFirst(java.util.regex.Pattern.quote(PAD_1), java.util.regex.Matcher.quoteReplacement(pad));
    }
    Files.writeString(tmp.resolve("rules.dsn"), dsn, StandardCharsets.UTF_8);
    Files.writeString(tmp.resolve("rules.kicad_pcb"), pcb, StandardCharsets.UTF_8);
    Files.writeString(
        tmp.resolve("rules.kicad_pro"), "{\"board\": {\"design_settings\": {\"rules\": {" + projectRules + "}}}}", StandardCharsets.UTF_8);
    return Dsn.readDsn(tmp.resolve("rules.dsn").toString());
  }

  private static Pad pad(Design d, String name) {
    return d.board.pads.stream().filter(p -> p.name.startsWith(name)).findFirst().orElseThrow();
  }

  /** A second class, of net B alone, with this width, clearance and via. */
  private static String[] classOfB(int width, int clearance, String via) {
    return new String[] {
      "(class kicad_default A B", "(class fine B (circuit (use_via \"" + via + "\")) (rule (width " + width + ") (clearance " + clearance + ")))\n    (class kicad_default A",
      "(padstack \"Via[0-1]_600:300_um\"",
      "(padstack \"Via[0-1]_500:200_um\" (shape (circle F.Cu 500)) (shape (circle B.Cu 500)) (attach off))\n    (padstack \"Via[0-1]_600:300_um\"",
      "(via \"Via[0-1]_600:300_um\")", "(via \"Via[0-1]_600:300_um\" \"Via[0-1]_500:200_um\")"
    };
  }

  @Test
  void aProjectThatAsksNothingMoreChangesNothing() throws Exception {
    Design d = read("\"min_clearance\": 0.1, \"min_track_width\": 0.15, \"min_drill\": 0.2, \"min_via_annulus\": 0.1", null);
    Rules r = d.board.rules;
    assertEquals(0.2, r.clearance, 1e-9);
    assertEquals(0.2, r.traceWidth, 1e-9);
    assertEquals(0.15, r.minWidth, 1e-9);
    assertEquals(0.6, r.viaDiameter, 1e-9);
    assertEquals(0.3, r.viaDrill, 1e-9);
    assertEquals("Via[0-1]_600:300_um", d.viaPadstack);
    assertFalse(d.kicad.contains("minimum"), d.kicad);
    for (Pad p : d.board.pads) {
      assertEquals(0.0, p.clearance, 1e-9, p.name);
      assertEquals(0.0, p.override, 1e-9, p.name);
    }
  }

  /** The board's least clearance is a floor under each class: one below it is raised, one above it is kept. */
  @Test
  void theBoardsClearanceIsAFloorUnderEveryClass() throws Exception {
    Design d = read("\"min_clearance\": 0.3", null, classOfB(200, 100, "Via[0-1]_600:300_um"));
    Rules r = d.board.rules;
    int a = d.netIds.get("A");
    int b = d.netIds.get("B");
    assertEquals(0.3, r.clearance(a), 1e-9);
    assertEquals(0.3, r.clearance(b), 1e-9);
    assertTrue(d.kicad.contains("the board's minimum clearance, 0.3 mm"), d.kicad);

    d = read("\"min_clearance\": 0.3", null, classOfB(200, 500, "Via[0-1]_600:300_um"));
    assertEquals(0.3, d.board.rules.clearance(d.netIds.get("A")), 1e-9);
    assertEquals(0.5, d.board.rules.clearance(d.netIds.get("B")), 1e-9);
  }

  @Test
  void theBoardsLeastWidthWidensAClassOfItsOwn() throws Exception {
    Design d = read("\"min_track_width\": 0.25", null, classOfB(100, 200, "Via[0-1]_600:300_um"));
    assertEquals(0.25, d.board.rules.width(d.netIds.get("A")), 1e-9);
    assertEquals(0.25, d.board.rules.width(d.netIds.get("B")), 1e-9);
    d = read("\"min_track_width\": 0.25", null, classOfB(400, 200, "Via[0-1]_600:300_um"));
    assertEquals(0.4, d.board.rules.width(d.netIds.get("B")), 1e-9);
  }

  /** The vias grow to the board's least drill, ring and size, the ring kept where the drill grows. */
  @Test
  void theViasAreAsLargeAsTheBoardAsks() throws Exception {
    Object[][] cases = {
      {"\"min_through_hole_diameter\": 0.4", 0.7, 0.4},
      {"\"min_via_annular_width\": 0.2", 0.7, 0.3},
      {"\"min_via_diameter\": 0.8", 0.8, 0.3},
      {"\"min_through_hole_diameter\": 0.4, \"min_via_annular_width\": 0.2", 0.8, 0.4},
    };
    for (Object[] c : cases) {
      Design d = read((String) c[0], null);
      double dia = (Double) c[1];
      double drill = (Double) c[2];
      assertEquals(dia, d.board.rules.viaDiameter, 1e-9, (String) c[0]);
      assertEquals(drill, d.board.rules.viaDrill, 1e-9, (String) c[0]);
      assertEquals("Via[0-1]_" + Math.round(dia * 1000) + ":" + Math.round(drill * 1000) + "_um", d.viaPadstack, (String) c[0]);
      assertTrue(d.viaShapes.isEmpty(), (String) c[0]); // (the session must not write the old size)
    }
  }

  @Test
  void aClassesOwnViaGrowsToo() throws Exception {
    Design d = read("\"min_through_hole_diameter\": 0.25, \"min_via_annular_width\": 0.18", null, classOfB(200, 200, "Via[0-1]_500:200_um"));
    int b = d.netIds.get("B");
    assertArrayEquals(new double[] {0.61, 0.25}, d.board.rules.netVia.get(b), 1e-9);
    d = read("\"min_through_hole_diameter\": 0.25", null, classOfB(200, 200, "Via[0-1]_500:200_um"));
    assertArrayEquals(new double[] {0.55, 0.25}, d.board.rules.netVia.get(b), 1e-9);
    d = read("\"min_via_diameter\": 0.7", null, classOfB(200, 200, "Via[0-1]_500:200_um"));
    assertArrayEquals(new double[] {0.7, 0.2}, d.board.rules.netVia.get(b), 1e-9);
  }

  /** What a hole asks: between holes, and from copper, of which a via's ring gives its 0.15 already. */
  @Test
  void theHoleRulesOfTheProject() throws Exception {
    Design d = read("\"min_hole_to_hole\": 0.5, \"min_hole_clearance\": 0.4", null);
    assertEquals(0.5, d.board.rules.holeToHole, 1e-9);
    assertEquals(0.4, d.board.rules.holeClearance, 1e-9);
    assertEquals(0.25, d.board.rules.viaClearance, 1e-9);
    d = read("\"min_hole_clearance\": 0.1", null);
    assertEquals(0.1, d.board.rules.holeClearance, 1e-9);
    assertEquals(0.0, d.board.rules.viaClearance, 1e-9);
  }

  @Test
  void aPadsOwnClearance() throws Exception {
    Design d = read("", PAD_1 + "\n\t\t\t(clearance 0.5)");
    assertEquals(0.5, pad(d, "J1-1").clearance, 1e-9);
    assertEquals(0.5, pad(d, "J1-1").override, 1e-9);
    assertEquals(0.0, pad(d, "J1-2").clearance, 1e-9);
    assertTrue(d.kicad.contains("local clearances on 1 pads"), d.kicad);
    // less than the class asks: routed by the class, checked by the pad's
    d = read("", PAD_1 + "\n\t\t\t(clearance 0.1)");
    assertEquals(0.1, pad(d, "J1-1").override, 1e-9);
    assertTrue(pad(d, "J1-1").clearance <= 0.2, pad(d, "J1-1").clearance + "");
    assertFalse(d.kicad.contains("local clearances"), d.kicad);
  }

  /** A mask opening past the clearance: foreign copper inside it is bared. */
  @Test
  void aWideMaskOpeningIsKeptClear() throws Exception {
    Design d = read("", PAD_1 + "\n\t\t\t(solder_mask_margin 0.35)");
    assertEquals(0.35, pad(d, "J1-1").clearance, 1e-9);
    assertEquals(0.0, pad(d, "J1-1").override, 1e-9);
    assertTrue(d.kicad.contains("solder-mask openings wider than the clearance on 1 pads"), d.kicad);
    d = read("", PAD_1 + "\n\t\t\t(solder_mask_margin 0.15)");
    assertEquals(0.0, pad(d, "J1-1").clearance, 1e-9);
    assertFalse(d.kicad.contains("solder-mask openings"), d.kicad);
  }

  /** A plated hole in a ring narrower than the hole clearance asks for the rest of it from the ring. */
  @Test
  void aNarrowRingKeepsTheHoleClearance() throws Exception {
    String th = "(pad \"1\" thru_hole rect\n\t\t\t(at 0 -2)\n\t\t\t(size 1 1)\n\t\t\t(drill 0.8)\n\t\t\t(layers \"*.Cu\" \"*.Mask\")";
    Design d = read("\"min_hole_clearance\": 0.4", th);
    assertEquals(0.3, pad(d, "J1-1").clearance, 1e-9);
    assertTrue(d.kicad.contains("1 pads with a narrow ring"), d.kicad);
    assertTrue(d.board.obstacles.isEmpty(), "copper on every layer: no bare hole");
    // wide enough for the clearance of its class: nothing to add past the ring
    d = read("\"min_hole_clearance\": 0.25", th);
    assertEquals(0.15, pad(d, "J1-1").clearance, 1e-9);
    assertFalse(d.kicad.contains("narrow ring"), d.kicad);
    d = read("\"min_hole_clearance\": 0.05", th);
    assertEquals(0.0, pad(d, "J1-1").clearance, 1e-9);
  }

  /** A hole where its pad has no copper is kept clear: of one layer, or, unplated, of all. */
  @Test
  void aBareHoleIsAnObstacle() throws Exception {
    String front = "(pad \"1\" thru_hole rect\n\t\t\t(at 0 -2)\n\t\t\t(size 1 1)\n\t\t\t(drill 0.5)\n\t\t\t(layers \"F.Cu\" \"F.Mask\")";
    Design d = read("\"min_hole_clearance\": 0.3", front);
    List<Obstacle> o = new ArrayList<>(d.board.obstacles);
    assertEquals(1, o.size());
    assertFalse(o.get(0).on(0));
    assertTrue(o.get(0).on(1));
    assertEquals(0.3, o.get(0).clearance, 1e-9);
    assertTrue(o.get(0).shape.covers(Geo.point(2.24, -3)), o.get(0).shape.toString()); // (J1 at 2,5; the pad 2 above)
    assertTrue(d.kicad.contains("1 holes"), d.kicad);

    String npth = "(pad \"1\" np_thru_hole circle\n\t\t\t(at 0 -2)\n\t\t\t(size 1 1)\n\t\t\t(drill 1)\n\t\t\t(clearance 0.6)\n\t\t\t(layers \"*.Cu\" \"*.Mask\")";
    d = read("\"min_hole_clearance\": 0.3", npth);
    o = new ArrayList<>(d.board.obstacles);
    assertEquals(1, o.size());
    assertNull(o.get(0).layers);
    assertEquals(0.6, o.get(0).clearance, 1e-9); // (the pad's own, more than the board's)
    assertEquals(1, d.holes.size());
  }
}
