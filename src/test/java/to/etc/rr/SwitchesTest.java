package to.etc.rr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** The list of the switches ({@link Switches}) against the code that reads them and the documentation. */
class SwitchesTest {
  private static final Pattern READ = Pattern.compile("\"(we\\.[A-Za-z0-9_.]*[A-Za-z0-9_])\"");

  /** A name in the table of every switch, and its status. */
  private static final Pattern ROW =
      Pattern.compile("^\\| `(we\\.[A-Za-z0-9_.]+)` \\|[^|]*\\| *(\\w+) *\\|", Pattern.MULTILINE);

  @Test
  void theListIsWhatTheCodeReads() throws IOException {
    Set<String> read = new TreeSet<>();
    try (var files = Files.walk(Path.of("src/main/java"))) {
      for (Path p : files.filter(f -> f.toString().endsWith(".java") && !f.endsWith("Switches.java")).toList()) {
        Matcher m = READ.matcher(Files.readString(p));
        while (m.find()) {
          read.add(m.group(1));
        }
      }
    }
    assertEquals(read, new TreeSet<>(Switches.NAMES));
  }

  @Test
  void theDocumentationListsEverySwitch() throws IOException {
    Set<String> said = new TreeSet<>();
    Set<String> out = new TreeSet<>();
    Matcher m = ROW.matcher(Files.readString(Path.of("docs/switches/index.md")));
    while (m.find()) {
      said.add(m.group(1));
      if (m.group(2).equals("out")) {
        out.add(m.group(1));
      }
    }
    Set<String> all = new TreeSet<>(Switches.NAMES);
    all.addAll(Switches.OUT);
    assertEquals(all, said);
    assertTrue(out.containsAll(Switches.OUT), "said to be there still: " + Switches.OUT);
  }

  @Test
  void aNameTheRouterDoesNotHaveIsRefused() {
    assertEquals("", Switches.wrong(List.of("we.tidy", "we.pairs.stop")));
    assertEquals(
        "there is no switch -Dwe.pairs.stopp (is -Dwe.pairs.stop meant?)", Switches.wrong(List.of("we.pairs.stopp")));
    assertEquals("there is no switch -Dwe.nothingOfTheKind.atAll", Switches.wrong(List.of("we.nothingOfTheKind.atAll")));
    assertEquals("the switch -Dwe.keptNoBone was taken out of the router", Switches.wrong(List.of("we.keptNoBone")));
    assertFalse(Switches.NAMES.stream().anyMatch(Switches.OUT::contains));
  }
}
