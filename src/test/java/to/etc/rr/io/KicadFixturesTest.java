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
import to.etc.rr.geom.Geo;

/**
 * What the reader makes of small boards that KiCad itself wrote ({@code src/test/resources/kicad},
 * built by {@code make.py} there, which also writes down what KiCad makes of them: {@code
 * truth.json}).
 *
 * <p><b>Some of these tests hold faults that are known and not mended yet</b> (review 3; T43 asks for
 * them to be seen before any is mended). Each such line is marked FAULT with the review's code and
 * what is right: whoever mends it turns that line round.
 */
class KicadFixturesTest {
  private static final Path DIR = Path.of("src/test/resources/kicad");

  @TempDir Path tmp;

  private static Design read(String name) throws Exception {
    Design d = Dsn.readDsn(DIR.resolve(name + ".dsn").toString());
    assertEquals(List.of(), d.kicadProblems);
    return d;
  }

  private static JsonObject truth(String name) throws Exception {
    return JsonParser.parseString(Files.readString(DIR.resolve("truth.json"))).getAsJsonObject().getAsJsonObject(name);
  }

  private static void assertAt(JsonArray at, Point p, String what) {
    assertEquals(at.get(0).getAsDouble(), p.getX(), 1e-6, what);
    assertEquals(at.get(1).getAsDouble(), p.getY(), 1e-6, what);
  }

  /** Of a rule file such as fab houses give: what is taken, what is said not to be, and what is passed over. */
  @Test
  void aRuleFileWithWhatTheRouterDoesNotTake() throws Exception {
    Design d = read("rules");
    assertTrue(d.kicad.contains("3 custom rules for clearances and track widths (clearance, width, both)"), d.kicad);
    assertTrue(d.kicad.contains("rule 'footprint' not used: the function memberOfFootprint() is not supported"), d.kicad);
    assertTrue(d.kicad.contains("rule 'wide traces' not used: the property Width is not supported"), d.kicad);
    for (String rule : List.of("edge", "hole", "hole size", "ring", "via size", "holes apart", "physical", "no vias")) {
      // FAULT (C5): each is left out without a word; it is to be named
      assertFalse(d.kicad.contains("'" + rule + "'"), rule + ": " + d.kicad);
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
      boolean moved = !t.get("hole").equals(t.get("copper"));
      offset += moved ? 1 : 0;
      // FAULT (C19): the hole of a pad with an offset is put in the middle of its copper; it is to be at "hole"
      assertAt(t.getAsJsonArray(moved ? "copper" : "hole"), p.hole.getCentroid(), p.ref + "-" + p.number + " hole");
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
    // FAULT (F3): the pour is taken to fill its hole; it is not to contain that place
    assertTrue(d.board.pours.get(0).outline().contains(Geo.point(10, -10)));
    // FAULT (F3): the hole's outline is read as a second zone on top of the first; there is one, of 288 mm2
    List<Kicad.Zone> zones = Kicad.readKicad(DIR.resolve("zonehole.kicad_pcb").toString()).zones;
    assertEquals(2, zones.size());
    assertEquals(324.0, zones.get(0).outline().getArea(), 1e-6);
    assertEquals(36.0, zones.get(1).outline().getArea(), 1e-6);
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
    // FAULT (F9): one zone on a layer of no such name, so its settings are lost; there are to be two, F.Cu and B.Cu
    assertTrue(zones.stream().allMatch(z -> z.layer().equals("F&B.Cu")), zones::toString);
  }
}
