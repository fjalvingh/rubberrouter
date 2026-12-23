package to.etc.rr.bench;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The bench boards are what they are taken for: each lies beside its KiCad files, and its DSN asks what its
 * project asks. (Until 2026-12-23 the bench's ulx3s was the whole board exported with KiCad's default rules,
 * 0.2 mm where its designer has 0.127: a third of it routed, and nobody saw why.)
 */
class BenchBoardsTest {
  private static List<Path> boards() throws Exception {
    try (Stream<Path> s = Files.list(Path.of("boards"))) {
      return s.filter(p -> p.toString().endsWith(".dsn")).sorted().toList();
    }
  }

  private static double number(String text, String pattern) {
    Matcher m = Pattern.compile(pattern).matcher(text);
    assertTrue(m.find(), pattern);
    return Double.parseDouble(m.group(1)) / 1000.0;
  }

  @Test
  void everyBoardHasItsKicadFilesAndItsProjectsRules() throws Exception {
    List<Path> boards = boards();
    assertTrue(boards.size() >= 12, "boards: " + boards.size());
    for (Path dsn : boards) {
      String stem = dsn.toString().replaceFirst("\\.dsn$", "");
      assertTrue(Files.exists(Path.of(stem + ".kicad_pcb")), stem + ".kicad_pcb");
      String text = Files.readString(dsn);
      String structure = text.substring(0, text.indexOf("(placement"));
      JsonObject project = JsonParser.parseString(Files.readString(Path.of(stem + ".kicad_pro"))).getAsJsonObject();
      JsonObject own = null;
      for (JsonElement c : project.getAsJsonObject("net_settings").getAsJsonArray("classes")) {
        if ("Default".equals(c.getAsJsonObject().get("name").getAsString())) {
          own = c.getAsJsonObject();
        }
      }
      assertEquals(own.get("track_width").getAsDouble(), number(structure, "\\(rule\\s*\\(width ([\\d.]+)\\)"), 0.001, stem + ": the trace's width");
      assertEquals(own.get("clearance").getAsDouble(), number(structure, "\\(clearance ([\\d.]+)\\)"), 0.001, stem + ": the clearance");
      assertEquals(own.get("via_diameter").getAsDouble(), number(structure, "\\(via \"?[^\\s\"]*?_([\\d.]+):[\\d.]+_um"), 0.001, stem + ": the via's diameter");
      assertEquals(own.get("via_drill").getAsDouble(), number(structure, "\\(via \"?[^\\s\"]*?_[\\d.]+:([\\d.]+)_um"), 0.001, stem + ": the via's drill");
    }
  }

  /** What {@code tools/bench.sh} routes, what its reference holds and what lies in {@code boards/} are the same boards. */
  @Test
  void theBenchItsReferencesAndTheDirectoryNameTheSameBoards() throws Exception {
    List<String> there = boards().stream().map(p -> p.getFileName().toString().replaceFirst("\\.dsn$", "")).sorted().toList();
    String script = Files.readString(Path.of("tools/bench.sh"));
    String list = script.substring(script.indexOf("BOARDS='") + 8);
    list = list.substring(0, list.indexOf('\''));
    assertEquals(there, list.lines().map(l -> l.substring(0, l.indexOf('|'))).sorted().toList(), "tools/bench.sh");
    assertEquals(there, names("tools/bench-reference.sha256", ".*  (\\S+)\\.ses"), "tools/bench-reference.sha256");
    assertEquals(there, names("tools/bench-kicad.txt", "(\\S+) .*"), "tools/bench-kicad.txt");
  }

  private static List<String> names(String file, String pattern) throws Exception {
    return Files.readAllLines(Path.of(file)).stream()
        .filter(l -> !l.isBlank() && !l.startsWith("#"))
        .map(l -> l.replaceFirst("^" + pattern + "$", "$1"))
        .sorted()
        .toList();
  }
}
