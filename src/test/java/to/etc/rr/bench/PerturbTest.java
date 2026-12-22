package to.etc.rr.bench;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** What judges a change of the routing: the comparison of two perturbed sets ({@link Perturb#compare}). */
class PerturbTest {
  @TempDir Path tmp;

  static Perturb.Row row(String board, String run, int routed, int connections, int vias, double copper, int violations) {
    Perturb.Row r = new Perturb.Row();
    r.board = board;
    r.run = run;
    r.status = "ok";
    r.routed = routed;
    r.connections = connections;
    r.vias = vias;
    r.copper = copper;
    r.violations = violations;
    r.ok = true;
    r.wall = 2.0;
    return r;
  }

  private Path set(String name, Perturb.Row... rows) throws IOException {
    Path dir = Files.createDirectories(tmp.resolve(name));
    Files.writeString(dir.resolve("summary.json"), new Gson().toJson(Map.of("rows", List.of(rows))));
    return dir;
  }

  /** The cells of the table's row for {@code board}. */
  private static String[] cells(String table, String board) {
    for (String line : table.split("\\R")) {
      if (line.startsWith("| " + board + " |")) {
        return line.substring(2, line.length() - 2).split(" \\| ");
      }
    }
    throw new AssertionError("no row for " + board + " in\n" + table);
  }

  @Test
  void theMedianAndTheSpread() {
    assertEquals(2.0, Perturb.median(List.of(3.0, 1.0, 2.0)));
    assertEquals(2.5, Perturb.median(List.of(4.0, 1.0, 2.0, 3.0)));
    assertEquals("-", Perturb.spread(List.of(), 0));
    assertEquals("7.0", Perturb.spread(List.of(7.0, 7.0), 1));
    assertEquals("2 (1 to 9)", Perturb.spread(List.of(9.0, 1.0, 2.0), 0));
  }

  /**
   * By the connections left open: in "a" B leaves fewer open, in "b" more, "c" is alike, and in "d" as
   * many are open though B counts two connections more. Vias and copper only of "c" and "d", where as
   * much is open with as many violations; not of "e", with a violation more.
   */
  @Test
  void aSetAgainstAnother() throws IOException {
    Path a = set("A", row("X", "a", 8, 10, 5, 100, 0), row("X", "b", 9, 10, 5, 100, 0),
        row("X", "c", 10, 10, 5, 100, 0), row("X", "d", 9, 10, 5, 200, 0), row("X", "e", 10, 10, 5, 100, 0));
    Path b = set("B", row("X", "e", 10, 10, 50, 900, 1), row("X", "d", 11, 12, 8, 190, 0),
        row("X", "c", 10, 10, 6, 101, 0), row("X", "b", 7, 10, 50, 900, 0), row("X", "a", 10, 10, 50, 900, 0));
    String said = Perturb.compare(a, b);
    String[] x = cells(said, "X");
    assertEquals("5", x[1]);
    assertEquals("9 (8 to 10) / 10", x[2]);
    assertEquals("10 (7 to 11) / 12", x[3]);
    assertEquals("1 (0 to 2)", x[4]);
    assertEquals("0 (0 to 3)", x[5]);
    assertEquals("1 / 3 / 1", x[6]); // (B routed more / same / fewer)
    assertEquals("2 (1 to 3)", x[11]);
    assertEquals("-2.00 (-5.00 to 1.00)", x[12]);
    assertFalse(said.contains("NOT COMPARED"));
    assertFalse(said.contains("LEFT OUT"));
  }

  /** What one side lacks or failed is named, and is in no figure. */
  @Test
  void whatCannotBeComparedIsNamed() throws IOException {
    Perturb.Row failed = row("X", "b", 0, 0, 0, 0, 0);
    failed.status = "failed (exit 8, see x.log)";
    Path a = set("A", row("X", "a", 10, 10, 5, 100, 0), row("X", "b", 9, 10, 5, 100, 0), row("X", "c", 1, 10, 5, 100, 0),
        row("Y", "a", 3, 3, 0, 10, 0));
    Path b = set("B", row("X", "a", 10, 10, 5, 100, 0), failed, row("X", "d", 1, 10, 5, 100, 0), row("Z", "a", 3, 3, 0, 10, 0));
    String said = Perturb.compare(a, b);
    assertEquals("1", cells(said, "X")[1]);
    assertEquals("0 / 1 / 0", cells(said, "X")[6]);
    assertTrue(said.contains("NOT COMPARED (5)"), said);
    for (String s : List.of("Z: not in A", "Y: not in B", "X b: A ok, B failed (exit 8, see x.log)", "X c: not in B", "X d: not in A")) {
      assertTrue(said.contains("  - " + s + "\n"), s + " in\n" + said);
    }
  }

  /** A run whose race lost a variant to a fault is compared, and named. */
  @Test
  void aVariantLeftOutIsNamed() throws IOException {
    Perturb.Row lost = row("X", "a", 10, 10, 5, 100, 0);
    lost.dropped = 2;
    String said = Perturb.compare(set("A", row("X", "a", 10, 10, 5, 100, 0)), set("B", lost));
    assertEquals("1", cells(said, "X")[1]);
    assertTrue(said.contains("VARIANTS LEFT OUT OF B"), said);
    assertTrue(said.contains("  - X a: 2\n"), said);
    assertFalse(said.contains("OF A"), said);
  }

  @Test
  void thePerturbationsAndTheirNames() {
    assertEquals(9, Perturb.RUNS.size());
    assertEquals("base", Perturb.RUNS.get(0).name());
    assertEquals(List.of(Perturb.RUNS.get(0)), Perturb.select("base"));
    assertEquals(4L << 30, Perturb.parseBytes("4g"));
    assertEquals("ulx3s", Perturb.boardName(Path.of("boards/ulx3s.dsn")));
  }
}
