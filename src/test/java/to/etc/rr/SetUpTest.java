package to.etc.rr;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.locationtech.jts.geom.Geometry;
import to.etc.rr.cli.Cli;
import to.etc.rr.io.Design;
import to.etc.rr.io.Dsn;

/**
 * The window and the command line set a board up alike: what is measured through the command line is what the
 * plugin's user gets, who routes in the window (T47).
 */
class SetUpTest {
  @TempDir Path tmp;

  /** Every field of the board, its rules, the options and the prices as text, by its path. */
  private static Map<String, String> told(Object... named) throws Exception {
    Map<String, String> out = new LinkedHashMap<>();
    for (int i = 0; i < named.length; i += 2) {
      tell((String) named[i], named[i + 1], out, new IdentityHashMap<>(), 0);
    }
    return out;
  }

  private static void tell(String at, Object o, Map<String, String> out, IdentityHashMap<Object, Object> seen, int depth) throws Exception {
    if (o == null || o instanceof Number || o instanceof Boolean || o instanceof CharSequence || o instanceof Character || o instanceof Enum) {
      out.put(at, String.valueOf(o));
    } else if (o instanceof Geometry g) {
      out.put(at, g.toText());
    } else if (seen.put(o, o) != null) {
      out.put(at, "(told already)");
    } else if (o.getClass().isArray()) {
      for (int i = 0; i < Array.getLength(o); i++) {
        tell(at + "[" + i + "]", Array.get(o, i), out, seen, depth + 1);
      }
      out.put(at + ".length", String.valueOf(Array.getLength(o)));
    } else if (o instanceof Map<?, ?> m) {
      Map<String, Object> sorted = new java.util.TreeMap<>();
      m.forEach((k, v) -> sorted.put(String.valueOf(k), v));
      for (var e : sorted.entrySet()) {
        tell(at + "{" + e.getKey() + "}", e.getValue(), out, seen, depth + 1);
      }
      out.put(at + ".size", String.valueOf(m.size()));
    } else if (o instanceof Collection<?> c) {
      List<Object> all = new ArrayList<>(c);
      if (o instanceof java.util.Set) {
        all.sort(java.util.Comparator.comparing(String::valueOf));
      }
      for (int i = 0; i < all.size(); i++) {
        tell(at + "[" + i + "]", all.get(i), out, seen, depth + 1);
      }
      out.put(at + ".size", String.valueOf(all.size()));
    } else if (o.getClass().getName().startsWith("to.etc.rr.")) {
      for (Class<?> k = o.getClass(); k != null && k != Object.class; k = k.getSuperclass()) {
        for (Field f : k.getDeclaredFields()) {
          if (!Modifier.isStatic(f.getModifiers()) && !f.isSynthetic()) {
            f.setAccessible(true);
            tell(at + "." + f.getName(), f.get(o), out, seen, depth + 1);
          }
        }
      }
    } else {
      out.put(at, o.getClass().getName());
    }
  }

  private static final PrintStream QUIET = new PrintStream(OutputStream.nullOutputStream());

  private static Map<String, String> byCommandLine(Path dsn, String... more) throws Exception {
    List<String> a = new ArrayList<>(List.of(dsn.toString()));
    a.addAll(List.of(more));
    Cli.Prepared p = Cli.prepare(Cli.parse(a), QUIET);
    return told("board", p.design().board, "clearance", p.wantClearance(), "edge", p.wantEdge(), "options", p.options());
  }

  private static Map<String, String> byWindow(Path dsn, Consumer<Settings> set) throws Exception {
    Settings settings = new Settings();
    set.accept(settings);
    Design design = Dsn.readDsn(dsn.toString());
    Settings.Applied applied = settings.applyRules(design, dsn.toString());
    return told("board", design.board, "clearance", applied.clearance(), "edge", applied.edge(), "options", settings.options());
  }

  private static List<String> differences(String what, Map<String, String> line, Map<String, String> window) {
    List<String> out = new ArrayList<>();
    java.util.Set<String> all = new java.util.LinkedHashSet<>(line.keySet());
    all.addAll(window.keySet());
    for (String k : all) {
      if (!java.util.Objects.equals(line.get(k), window.get(k)) && out.size() < 12) {
        out.add(what + ": " + k + " command line " + brief(line.get(k)) + ", window " + brief(window.get(k)));
      }
    }
    return out;
  }

  private static String brief(String s) {
    return s == null ? "(not there)" : s.length() > 60 ? s.substring(0, 60) + "..." : s;
  }

  private static List<Path> boards() throws Exception {
    try (Stream<Path> s = Files.list(Path.of("boards"))) {
      return s.filter(p -> p.toString().endsWith(".dsn")).sorted().toList();
    }
  }

  @Test
  void everyBenchBoardIsSetUpAlike() throws Exception {
    List<String> d = new ArrayList<>();
    for (Path dsn : boards()) {
      d.addAll(differences(dsn.getFileName().toString(), byCommandLine(dsn), byWindow(dsn, s -> {})));
    }
    assertEquals("", String.join("\n", d));
  }

  /**
   * T123: the option that ignores the keepout areas drops those, and leaves what else has no net: a hole without
   * plating, a text or a drawing on copper.
   */
  @Test
  void ignoringTheKeepoutsLeavesTheHolesAndTheCopperOfNoNet() throws Exception {
    Design design = Dsn.readDsn("boards/pic-programmer.dsn");
    design.board.obstacles.clear();
    org.locationtech.jts.geom.Polygon square = to.etc.rr.geom.Geo.box(1, -2, 2, -1);
    to.etc.rr.board.Obstacle area = new to.etc.rr.board.Obstacle(square, -1, null);
    to.etc.rr.board.Obstacle hole = new to.etc.rr.board.Obstacle(square, -1, null);
    hole.copper = true;
    to.etc.rr.board.Obstacle fixed = new to.etc.rr.board.Obstacle(square, 0, null);
    design.board.obstacles.addAll(List.of(area, hole, fixed));
    SetUp s = new SetUp();
    s.ignoreKeepouts = true;
    List<String> said = new ArrayList<>();
    s.apply(design, said::add);
    assertEquals(List.of(hole, fixed), design.board.obstacles);
    assertEquals(1, said.stream().filter(m -> m.startsWith("ignoring 1 keepout areas")).count(), said.toString());
  }

  @Test
  void theKeepoutsAreIgnoredAlike() throws Exception {
    List<String> d = new ArrayList<>();
    for (Path dsn : boards()) {
      d.addAll(differences(dsn.getFileName().toString(), byCommandLine(dsn, "--ignore-keepouts"), byWindow(dsn, s -> s.ignoreKeepouts = true)));
    }
    assertEquals("", String.join("\n", d));
  }

  @Test
  void theRulesGivenAreTakenAlike() throws Exception {
    Path dsn = Path.of("boards/stm32h7-hdmi-sodimm.dsn");
    List<String> d = differences("sizes", byCommandLine(dsn, "--trace-width", "0.15", "--clearance", "0.12", "--via", "0.5", "0.25", "--edge-clearance", "0.4", "--margin", "0.002"),
        byWindow(dsn, s -> {
          s.traceWidth = 0.15;
          s.clearance = 0.12;
          s.viaDiameter = 0.5;
          s.viaDrill = 0.25;
          s.edgeClearance = 0.4;
          s.margin = 0.002;
        }));
    assertEquals("", String.join("\n", d));
  }

  /** A via of another size than the DSN's is written as that size: KiCad draws what the padstack's name says, 0.6 mm vias where 0.25 mm ones were routed. */
  @Test
  void aViaSizeGivenIsTheSessionsToo() throws Exception {
    to.etc.rr.io.Design design = to.etc.rr.io.Dsn.readDsn("boards/stm32h7-hdmi-sodimm.dsn");
    String was = design.viaPadstack;
    double d = design.board.rules.viaDiameter;
    double drill = design.board.rules.viaDrill;
    SetUp same = new SetUp();
    same.viaDiameter = d;
    same.viaDrill = drill;
    same.apply(design, m -> {});
    assertEquals(was, design.viaPadstack, "the same size: the DSN's own padstack");
    SetUp s = new SetUp();
    s.viaDiameter = 0.25;
    s.viaDrill = 0.15;
    s.apply(design, m -> {});
    assertEquals("Via[0-" + (design.board.layers.size() - 1) + "]_250:150_um", design.viaPadstack);
    assertEquals(List.of(), design.viaShapes);
  }

  /** The hole clearance is reckoned anew for the ring of the via given: for the DSN's via's, tracks came 19 um too near the holes of smaller vias. */
  @Test
  void theHoleClearanceIsKeptFromAViaSizeGiven() throws Exception {
    Path dsn = Path.of("boards/stm32h7-hdmi-sodimm.dsn"); // (0.6/0.3 vias, 0.25 mm from hole to copper)
    for (double[] c : new double[][] {{0.45, 0.25, 0.15, 0.05}, {0.9, 0.3, 0.0, -0.15}}) { // via, drill, what it asks beyond its ring, what the areas grow
      Design design = Dsn.readDsn(dsn.toString());
      assertEquals(0.25, design.board.rules.holeClearance, 1e-9);
      assertEquals(0.1, design.board.rules.viaClearance, 1e-9);
      design.board.rules.netVia.clear();
      design.board.viaOffPads = new ArrayList<>(List.of(to.etc.rr.geom.Geo.box(0.0, 0.0, 1.0, 1.0)));
      SetUp s = new SetUp();
      s.viaDiameter = c[0];
      s.viaDrill = c[1];
      s.apply(design, m -> {});
      assertEquals(c[2], design.board.rules.viaClearance, 1e-9);
      assertEquals(1.0 + 2.0 * c[3], design.board.viaOffPads.get(0).getEnvelopeInternal().getWidth(), 1e-6);
    }
  }

  @Test
  void theOptionsAreGivenAlike() throws Exception {
    Path dsn = Path.of("boards/ulx3s.dsn"); // (it has pairs)
    List<String> d = differences("options", byCommandLine(dsn, "--pair", "0.18", "0.21", "--pair-names", "GP?", "--heat", "2", "--no-breakout", "--fast", "--no-dogbone", "--no-vias"),
        byWindow(dsn, s -> {
          s.pairWidth = 0.18;
          s.pairGap = 0.21;
          s.pairNames = "GP?";
          s.heat = 2;
          s.breakoutBgas = false;
          s.fast = true;
          s.dogboneBgas = false;
          s.useVias = false;
        }));
    assertEquals("", String.join("\n", d));
  }

  /** What the window gives the router beside the rules: the prices, the seed and the rounds, as when none are given. */
  @Test
  void theRoutersOwnArgumentsAreTheDefaults() throws Exception {
    Router.Args window = Session.routerArgs(new Settings());
    to.etc.rr.topo.CostParams plain = new to.etc.rr.topo.CostParams();
    to.etc.rr.topo.CostParams set = new to.etc.rr.topo.CostParams();
    for (var e : window.overrides.entrySet()) {
      set.set(e.getKey(), e.getValue());
    }
    assertEquals(told("prices", plain), told("prices", set));
    assertEquals(Router.args().seed, window.seed);
    assertEquals(Router.args().drcRounds, window.drcRounds);
  }

  /** A project that ignores the clearance to the board's edge: the copper only has to stay on the board. */
  @Test
  void anIgnoredEdgeClearanceIsIgnoredAlike() throws Exception {
    Path dsn = copy("rp2040-minimal");
    Path pro = tmp.resolve("rp2040-minimal.kicad_pro");
    String text = Files.readString(pro);
    String changed = text.replaceFirst("\"copper_edge_clearance\": \"[a-z]+\"", "\"copper_edge_clearance\": \"ignore\"");
    assertEquals(false, text.equals(changed));
    Files.writeString(pro, changed);
    assertEquals("", String.join("\n", differences("ignored edge", byCommandLine(dsn), byWindow(dsn, s -> {}))));
  }

  /** Files beside the DSN that cannot be read: both refuse to route, and say which file it is. */
  @Test
  void aFileThatCannotBeReadIsRefusedAlike() throws Exception {
    for (String kind : List.of("kicad_pro", "kicad_pcb")) {
      Path dsn = copy("rp2040-minimal");
      Files.writeString(tmp.resolve("rp2040-minimal." + kind), "{ this is no such file");
      assertEquals(said(() -> byCommandLine(dsn)).split(";|\\. Mend")[0], said(() -> byWindow(dsn, s -> {})).split(";|\\. Mend")[0], kind);
      assertEquals(true, said(() -> byWindow(dsn, s -> {})).startsWith("refuses: rp2040-minimal." + kind), kind);
      assertEquals("routes", said(() -> byWindow(dsn, s -> {
        s.dsnAlone = kind.equals("kicad_pcb");
        s.edgeClearance = kind.equals("kicad_pro") ? 0.3 : 0.0;
      })), kind);
    }
  }

  private interface Work {
    Object run() throws Exception;
  }

  private static String said(Work w) {
    try {
      w.run();
      return "routes";
    } catch (Exception e) {
      return "refuses: " + e.getMessage();
    }
  }

  private Path copy(String name) throws Exception {
    for (String e : List.of("dsn", "kicad_pcb", "kicad_pro")) {
      Files.copy(Path.of("boards", name + "." + e), tmp.resolve(name + "." + e), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }
    return tmp.resolve(name + ".dsn");
  }
}
