package to.etc.rr.io;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.Polygon;
import to.etc.rr.board.Board;
import to.etc.rr.board.Locals;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pair;
import to.etc.rr.board.Pour;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;
import to.etc.rr.geom.Spatial;
import to.etc.rr.util.Num;

/**
 * What a KiCad board says that its Specctra export does not.
 *
 * <p>KiCad's DSN export carries the pads, the outline, the zones and the net classes, and leaves
 * out much the board's own design rules check holds traces to: text and drawings on copper layers,
 * the local clearances of parts and pads, the drill of every hole (so the hole clearance), what a
 * rule area forbids (every one is written as a plain keepout), and the board's own minimums.
 * (Drawings on the Margin layer, which KiCad's check holds to the edge clearance, are not taken as
 * edge: boards draw there what is not an edge, closer to their own pads than that, and taken as
 * edge those pads could not be reached. Only the vias and traces that join pads to planes keep
 * clear of them, being optional: {@code Board.margin}.) When the board ({@code .kicad_pcb}) and
 * project ({@code .kicad_pro}) of the same name lie beside the DSN, they are read for these, and
 * with the custom rules ({@code .kicad_dru}) for what the differential pairs ask ({@link #pairs}).
 *
 * <p>Coordinates here are those of KiCad's DSN export: millimetres, y turned over.
 *
 * <p>The s-expressions are those of {@link Dsn#parseSexpr}. The STRtree queries return their hits
 * in index order, so the pads a drawing touches are unioned in the order of the board's pads.
 */
public final class Kicad {
  private Kicad() {}

  /** Segments of a drawn arc or circle. */
  static final int ARC_STEPS = 16;

  /**
   * A circle's polygon is drawn round it, never inside (a 3.4 mm hole inside: 0.03 mm short).
   */
  static final double AROUND = 1.0 / Math.cos(Math.PI / ARC_STEPS);

  /**
   * Width of a character of KiCad's stroke font, of the font width (its widest, '>', and room
   * about it).
   */
  static final double CHAR = 1.3;

  /**
   * The advance of each printable ASCII character (32 to 126) of KiCad's stroke font, of the font
   * width, the space after it included (measured with pcbnew 10: the outline of "I" + c + "I" less
   * that of "II", at size 10). Others take {@link #CHAR}. (With {@code CHAR} for every character a
   * text's box came out about 1.7 times its width: on PCBWorld's 0026 the box of "AC_IN" covered a
   * pad its outline is clear of, and that pad and two more were taken for unreachable.)
   */
  static final double[] ADVANCE = {0.762, 0.476, 0.762, 1.0, 0.952, 1.143, 1.238, 0.476, 0.667, 0.667, 0.762, 1.238, 0.476, 1.238, 0.476, 1.048, 0.952, 0.952, 0.952, 0.952, 0.952, 0.952, 0.952, 0.952, 0.952, 0.952, 0.476, 0.476, 1.238, 1.238, 1.238, 0.857, 1.286, 0.857, 1.0, 1.0, 1.0, 0.905, 0.857, 1.0, 1.048, 0.476, 0.762, 1.0, 0.81, 1.143, 1.048, 1.048, 1.0, 1.048, 1.0, 0.952, 0.762, 1.048, 0.857, 1.143, 0.952, 0.857, 0.952, 0.667, 0.667, 0.667, 0.571, 0.762, 0.381, 0.905, 0.905, 0.857, 0.905, 0.857, 0.571, 0.905, 0.905, 0.476, 0.476, 0.81, 0.524, 1.333, 0.905, 0.905, 0.905, 0.905, 0.619, 0.81, 0.571, 0.905, 0.762, 1.048, 0.81, 0.762, 0.81, 0.667, 0.952, 0.667, 0.714};

  /** A line's width in font widths, by {@link #ADVANCE}. */
  static double advance(String line) {
    double w = 0;
    for (int i = 0; i < line.length(); ) {
      int c = line.codePointAt(i);
      w += c >= 32 && c <= 126 ? ADVANCE[c - 32] : CHAR;
      i += Character.charCount(c);
    }
    return w;
  }

  /** Experiment switch ({@code -Dwe.oldText}): every character as wide as {@link #CHAR}, as before. */
  static final boolean OLD_TEXT = Boolean.getBoolean("we.oldText");

  /** Line spacing, of the font height. */
  static final double LINE = 1.62;

  /**
   * mm: no trace is narrowed below this, whatever the rules allow (5 mil: what board makers make
   * at their standard price).
   */
  static final double NARROWEST = 0.127;

  /** Height of a line of text as KiCad's own check sees it, of the font height. */
  static final double TALL = 1.8;

  /** A solder-mask layer and the copper it covers. */
  static final Map<String, String> MASKED;

  static {
    Map<String, String> m = new LinkedHashMap<>();
    m.put("F.Mask", "F.Cu");
    m.put("B.Mask", "B.Cu");
    MASKED = Collections.unmodifiableMap(m);
  }

  /** A pad of the KiCad board. */
  public static final class KicadPad {
    public String ref;
    public String number;
    public double x;
    public double y;

    /** Copper layers it has copper on (canonical names; "*" = all). */
    public Set<String> layers;

    /** The smaller side of its hole (0: none). */
    public double drill = 0.0;

    public boolean plated = true;

    /** The smaller side of the pad. */
    public double size = 0.0;

    /**
     * The angle of its thermal relief's spokes on the board where the pad gives its own ({@code
     * thermal_bridge_angle}), turned with the pad, in the router's frame, degrees modulo 90; NaN
     * where it does not (KiCad's default then: 45 degrees for a round pad, along its sides for any other).
     */
    public double spokeAngle = Double.NaN;

    /** Its local clearance, else its part's (0: none). */
    public double clearance = 0.0;

    /** How a zone's fill joins it, its own or its part's {@code zone_connect} (null: as the zone says). */
    public Pour.Join join;

    /** Its hole if that is round: {x, y, diameter}. */
    public double[] round;

    /** The hole as a shape, if it has one. */
    public Geometry hole;

    /**
     * A slot with plating, of a pad without a net, that reaches past the pad's copper ({@link #SLOT_BARE}): the hole
     * is kept clear of on every layer, as one without plating is.
     */
    public boolean slotBare;

    /** A custom pad's copper, as placed and as placed mirrored (see {@link #apply}). */
    public List<Polygon> outlines = List.of();

    /**
     * How far its solder-mask opening reaches past its copper, its own or its part's (null: the
     * board's; -1: it has no opening).
     */
    public Double mask;

    public KicadPad(String ref, String number, double x, double y, Set<String> layers) {
      this.ref = ref;
      this.number = number;
      this.x = x;
      this.y = y;
      this.layers = layers;
    }
  }

  /** The smaller side of a pad as the DSN has it. */
  private static double smallerSide(Pad pad) {
    return pad.radius != null ? 2.0 * pad.radius : new org.locationtech.jts.algorithm.MinimumDiameter(pad.shape).getLength();
  }

  /** Copper that is not a pad: its shape, canonical layer and what it is. */
  /**
   * Copper that is no pad: a drawing or a text. {@code tie}: drawn in a footprint that declares a net
   * tie ({@code net_tie_pad_groups}), so that KiCad lets the pads' nets touch it (T27).
   */
  /**
   * T27 (on since 2026-12-06; {@code -Dwe.tieDeclared=false} is the way back): copper of a footprint
   * that joins two nets is a net tie only where the footprint declares one ({@code
   * net_tie_pad_groups}), as in KiCad; off, every such copper is taken as a tie (its pads cut out of
   * it, its nets let touch it).
   */
  public static final boolean TIE_DECLARED = !"false".equals(System.getProperty("we.tieDeclared"));

  /**
   * T123, on ({@code -Dwe.tieHoles=false} off): the hole of a via keeps the board's hole clearance from the copper of a
   * net tie, whatever the via's net. To KiCad that copper has no net, so the hole of a via of a tied net is held to it
   * as any other is, while the via's copper may touch it. The router cuts the tie's pads out of its copper, and where
   * a tie reaches into a large pad of one of its nets (a sense line tied to the pad of a shunt) a via of that net inside
   * the pad stood against copper the router no longer had: mp2-esc, a ground via 0.2 mm from the tie where 0.25 is asked.
   * Not where the project has the hole clearance ignored (the board's hole clearance is 0 then).
   */
  static final boolean TIE_HOLES = !"false".equals(System.getProperty("we.tieHoles"));

  /** The narrowest ring of the board's vias, the default's and every class's. */
  private static double narrowestRing(Rules rules) {
    double ring = (rules.viaDiameter - rules.viaDrill) / 2.0;
    for (double[] v : rules.netVia.values()) {
      ring = Math.min(ring, (v[0] - v[1]) / 2.0);
    }
    return ring;
  }

  public record Copper(Geometry shape, String layer, String what, boolean tie) {
    public Copper(Geometry shape, String layer, String what) {
      this(shape, layer, what, false);
    }
  }

  /**
   * Solder mask left open on purpose: its shape, canonical copper layer, and whether the board's
   * margin widens it.
   */
  public record Opening(Geometry shape, String layer, boolean widened) {}

  /** A named rule area: its shape and the canonical copper layers it is on ("*.Cu": all). */
  public record Area(String name, Geometry shape, List<String> layers) {}

  /** A zone whose fill has its corners rounded or cut. */
  public record Rounded(
      String net, String layer, Geometry outline, double radius, boolean chamfered) {}

  /**
   * A copper zone: its net ("" for none), canonical layer and outline, its priority (where two
   * zones overlap the one of higher priority is filled, the other kept clear of it), the clearance
   * it keeps, and whether it is a teardrop.
   */
  public record Zone(
      String net, String layer, Geometry outline, int priority, double clearance, boolean teardrop, Pour.Fill fill) {}

  /** A trace drawn as an arc: its two ends, the points along it, its width, canonical layer and net. */
  public record Arc(List<double[]> points, double width, String layer, String net) {}

  /** What the KiCad board and project give. */
  public static final class KicadBoard {
    /** Canonical copper layer name -> the name the DSN uses. */
    public Map<String, String> layerNames = new LinkedHashMap<>();

    /** Rule areas that let traces through (no names). */
    public List<Area> openAreas = new ArrayList<>();

    /** Rule areas that keep traces out (no names). */
    public List<Area> closedAreas = new ArrayList<>();

    /** Rule areas that keep the fill of copper zones out, by copper layer (canonical name; "*.Cu": all). */
    public List<Copper> noFill = new ArrayList<>();

    public List<KicadPad> pads = new ArrayList<>();

    /** (shape, canonical layer, what it is) on copper layers. */
    public List<Copper> copper = new ArrayList<>();

    /** The project's minimums ({@link #projectRules}). */
    public Map<String, Double> rules = new LinkedHashMap<>();

    /**
     * The project sets KiCad's solder-mask bridge check to "ignore" ({@link #SEVERITY}): a pad's
     * mask opening then asks no more clearance than its copper.
     */
    public boolean maskBridgeIgnored;

    /** The board's solder-mask opening past a pad's copper. */
    public double mask = 0.0;

    /** Drawings on the Margin layer (lines, as drawn). */
    public List<Geometry> margin = new ArrayList<>();

    /** The circles of the board's edge (Edge.Cuts): each {x, y of the centre, radius}. */
    public List<double[]> edgeCircles = new ArrayList<>();

    /** The arcs of the board's edge (Edge.Cuts): each {start x, y, mid x, y, end x, y}. */
    public List<double[]> edgeArcs = new ArrayList<>();

    /** Solder mask left open on purpose. */
    public List<Opening> openings = new ArrayList<>();

    /** Zones whose fill has its corners rounded or cut. */
    public List<Rounded> rounded = new ArrayList<>();

    /** The copper zones, one entry for each outline on each layer. */
    public List<Zone> zones = new ArrayList<>();

    /** The traces that are arcs: a DSN has only a straight line between their ends. */
    public List<Arc> arcs = new ArrayList<>();

    /** The project ignores the clearance to holes. */
    public boolean holeIgnored;

    /** The project ignores the angles between joined pieces of track. */
    public boolean angleIgnored;

    /** Rule areas that have a name (several may share one), for the custom rules. */
    public List<Area> areas = new ArrayList<>();

    /** The library names of the parts ({@code library:footprint}) by reference, for the custom rules. */
    public Map<String, Set<String>> libraryNames = new LinkedHashMap<>();

    /** Each part's courtyard (reference -> front, back; either null), for the custom rules. */
    public Map<String, Geometry[]> courtyards = new LinkedHashMap<>();

    /** The custom rules file beside the board (null: none). */
    public String dru;

    /**
     * Net class -> the gap and the width its differential pairs are drawn with ({@link
     * #projectPairs}).
     */
    public Map<String, double[]> pairClasses = new LinkedHashMap<>();
  }

  // -- the project ------------------------------------------------------------------

  /** A .kicad_pro file as strict JSON: nothing lenient is taken, nor anything after the value. */
  static JsonElement readJson(String path) throws IOException {
    String text = Files.readString(Path.of(path), StandardCharsets.UTF_8);
    JsonReader reader = new JsonReader(new StringReader(text));
    reader.setStrictness(Strictness.STRICT);
    JsonElement e = JsonParser.parseReader(reader);
    if (reader.peek() != com.google.gson.stream.JsonToken.END_DOCUMENT) {
      throw new JsonParseException("Extra data");
    }
    return e;
  }

  /**
   * {@code json["board"]["design_settings"]["rules"]}. A project that holds no such part (a project file written
   * before its board was set up has only its libraries and sheets) has the rules KiCad gives a board of its own
   * accord ({@link #NO_RULES}): KiCad opens such a project and checks the board by those.
   */
  static JsonObject projectRulesNode(String path) throws IOException {
    JsonElement at = readJson(path).getAsJsonObject();
    for (String key : List.of("board", "design_settings", "rules")) {
      at = at.getAsJsonObject().get(key);
      if (at == null) {
        return NO_RULES.deepCopy();
      }
    }
    return at.getAsJsonObject();
  }

  /** The rules of a project that gives none: what KiCad takes for a new board (mm). */
  private static final JsonObject NO_RULES = new JsonObject();

  static {
    NO_RULES.addProperty("min_copper_edge_clearance", 0.5);
    NO_RULES.addProperty("min_hole_clearance", 0.25);
    NO_RULES.addProperty("min_clearance", 0.0);
    NO_RULES.addProperty("min_track_width", 0.2);
    NO_RULES.addProperty("min_via_annular_width", 0.1);
    NO_RULES.addProperty("min_via_diameter", 0.5);
    NO_RULES.addProperty("min_through_hole_diameter", 0.3);
    NO_RULES.addProperty("min_hole_to_hole", 0.25);
  }

  /** {@code float(rules.get(key) or 0.0)}. */
  private static double getOrZero(JsonObject rules, String key) {
    JsonElement v = rules.get(key);
    if (v == null || v.isJsonNull()) {
      return 0.0;
    }
    if (v.isJsonPrimitive()) {
      JsonPrimitive p = v.getAsJsonPrimitive();
      if (p.isBoolean()) {
        return p.getAsBoolean() ? 1.0 : 0.0;
      }
      if (p.isNumber()) {
        return p.getAsDouble();
      }
      String s = p.getAsString();
      return s.isEmpty() ? 0.0 : Num.parse(s);
    }
    if ((v.isJsonArray() && v.getAsJsonArray().isEmpty())
        || (v.isJsonObject() && v.getAsJsonObject().isEmpty())) {
      return 0.0;
    }
    throw new ClassCastException("float() argument must be a string or a real number");
  }

  /**
   * On ({@code -Dwe.severity=false} off): a rule the project sets to "ignore" in its rule severities is
   * not kept (KiCad does not check it): the hole clearance not at all, the edge clearance at
   * {@link #IGNORED_EDGE} (copper stays on the board).
   */
  public static final boolean SEVERITY = !"false".equals(System.getProperty("we.severity"));

  /** mm: the edge clearance where the project ignores it. */
  public static final double IGNORED_EDGE = 0.001;

  /** Whether the project's design settings set the check {@code name} to "ignore". */
  public static boolean ignored(String path, String name) {
    try {
      JsonElement sev = readJson(path).getAsJsonObject().get("board").getAsJsonObject()
          .get("design_settings").getAsJsonObject().get("rule_severities");
      if (sev == null || !sev.isJsonObject()) {
        return false;
      }
      JsonElement v = sev.getAsJsonObject().get(name);
      return v != null && v.isJsonPrimitive() && "ignore".equals(v.getAsString());
    } catch (IOException | RuntimeException e) {
      return false;
    }
  }

  /** An exception's message, or its kind where it has none. */
  public static String said(Exception e) {
    return e.getMessage() != null && !e.getMessage().isBlank() ? e.getMessage() : e.getClass().getSimpleName();
  }

  /** Board-level minimums from a .kicad_pro file that a DSN does not carry (0: not set). */
  public static Map<String, Double> projectRules(String path) throws IOException {
    JsonObject rules = projectRulesNode(path);
    Map<String, Double> out = new LinkedHashMap<>();
    out.put("edge_clearance", SEVERITY && ignored(path, "copper_edge_clearance") ? IGNORED_EDGE : getOrZero(rules, "min_copper_edge_clearance"));
    out.put("hole_clearance", SEVERITY && ignored(path, "hole_clearance") ? 0.0 : getOrZero(rules, "min_hole_clearance"));
    out.put("min_clearance", getOrZero(rules, "min_clearance"));
    out.put("min_track_width", getOrZero(rules, "min_track_width"));
    out.put("via_annulus", getOrZero(rules, "min_via_annular_width"));
    out.put("via_diameter", getOrZero(rules, "min_via_diameter"));
    out.put("min_drill", getOrZero(rules, "min_through_hole_diameter"));
    out.put("hole_to_hole", getOrZero(rules, "min_hole_to_hole"));
    return out;
  }

  /**
   * Net class -> the gap and the width of its differential pairs, in mm (NaN: not set), from the
   * {@code net_settings} of a .kicad_pro file.
   */
  public static Map<String, double[]> projectPairs(String path) throws IOException {
    Map<String, double[]> out = new LinkedHashMap<>();
    JsonElement settings = readJson(path).getAsJsonObject().get("net_settings");
    JsonElement classes =
        settings != null && settings.isJsonObject()
            ? settings.getAsJsonObject().get("classes")
            : null;
    if (classes == null || !classes.isJsonArray()) {
      return out;
    }
    for (JsonElement c : classes.getAsJsonArray()) {
      if (!c.isJsonObject() || !c.getAsJsonObject().has("name")) {
        continue;
      }
      JsonObject cls = c.getAsJsonObject();
      double gap = getOrZero(cls, "diff_pair_gap");
      double width = getOrZero(cls, "diff_pair_width");
      out.put(
          cls.get("name").getAsString(),
          new double[] {gap > 0.0 ? gap : Double.NaN, width > 0.0 ? width : Double.NaN});
    }
    return out;
  }

  /** {@code os.path.splitext(path)[0]}. */
  static String stem(String path) {
    int slash = Math.max(path.lastIndexOf('/'), path.lastIndexOf(java.io.File.separatorChar));
    int dot = path.lastIndexOf('.');
    if (dot <= slash + 1) {
      return path;
    }
    // (a name of dots only, or starting with its only dot, has no extension)
    String base = path.substring(slash + 1);
    int lead = 0;
    while (lead < base.length() && base.charAt(lead) == '.') {
      lead++;
    }
    if (dot - slash - 1 < lead) {
      return path;
    }
    return path.substring(0, dot);
  }

  /** The board and project beside {@code dsnPath} (same name), or null if there is no board. */
  public static KicadBoard readKicad(String dsnPath) {
    return readKicad(dsnPath, new ArrayList<>());
  }

  /**
   * {@link #readKicad(String)}; a file that is there and cannot be read is named in {@code problems}
   * with what the board is then routed without (a file left out without a word looks the same as a
   * file that is not there, and the board would be routed on other rules than its own).
   */
  public static KicadBoard readKicad(String dsnPath, List<String> problems) {
    String stem = stem(dsnPath);
    String base = Path.of(stem).getFileName().toString();
    if (!Files.exists(Path.of(stem + ".kicad_pcb"))) {
      return null;
    }
    String without =
        ": the board is routed on the DSN alone, without the board file's pad shapes, pad clearances, holes,"
            + " zones and rule areas, and without the project's and the custom rules";
    List<Object> root;
    try {
      root = Dsn.parseSexpr(Dsn.readText(Path.of(stem + ".kicad_pcb")));
    } catch (IOException | IllegalArgumentException | IndexOutOfBoundsException e) {
      problems.add(base + ".kicad_pcb could not be read (" + said(e) + ")" + without);
      return null;
    }
    if (root.isEmpty() || !"kicad_pcb".equals(root.get(0))) {
      problems.add(base + ".kicad_pcb is not a KiCad board file" + without);
      return null;
    }
    KicadBoard out = new KicadBoard();
    if (Files.exists(Path.of(stem + ".kicad_pro"))) {
      try {
        out.rules = projectRules(stem + ".kicad_pro");
        out.holeIgnored = SEVERITY && ignored(stem + ".kicad_pro", "hole_clearance");
        out.angleIgnored = SEVERITY && ignored(stem + ".kicad_pro", Dru.ANGLE);
        out.maskBridgeIgnored = SEVERITY && ignored(stem + ".kicad_pro", "solder_mask_bridge");
      } catch (IOException
          | RuntimeException e) { // (unreadable, or not what a project file holds)
        problems.add(
            base + ".kicad_pro could not be read (" + said(e) + "): the project's hole clearance and its other"
                + " board rules are not kept");
      }
      try {
        out.pairClasses = projectPairs(stem + ".kicad_pro");
      } catch (IOException | RuntimeException e) {
        // (said above where the file cannot be read at all; a project without net classes has none)
      }
    }
    if (Files.exists(Path.of(stem + ".kicad_dru"))) {
      try {
        out.dru = Dsn.readText(Path.of(stem + ".kicad_dru"));
      } catch (IOException e) {
        problems.add(base + ".kicad_dru could not be read (" + said(e) + "): the board's custom rules are not kept");
      }
    }
    for (List<Object> layer : children(child(root, "layers"), null)) {
      if (layer.size() >= 3 && layer.get(1) instanceof String name && name.endsWith(".Cu")) {
        out.layerNames.put(
            name, layer.size() > 3 && layer.get(3) instanceof String s ? s : name);
      }
    }
    List<Object> setup = child(root, "setup");
    List<Object> margin = setup != null ? child(setup, "pad_to_mask_clearance") : null;
    out.mask =
        margin != null && margin.size() > 1 && isNumber(margin.get(1))
            ? Num.parse(margin.get(1))
            : 0.0;
    for (Object x : root.subList(1, root.size())) {
      if (!(x instanceof List<?>)) {
        continue;
      }
      List<Object> item = Dsn.asList(x);
      String kind = Dsn.str(item.get(0));
      if (kind.equals("zone")) {
        ruleArea(item, out);
      } else if (kind.equals("footprint") || kind.equals("module")) {
        footprint(item, out);
      } else if (kind.equals("gr_text") || kind.equals("gr_text_box")) {
        text(item, place(0.0, 0.0, 0.0), out, kind, 0.0, "");
      } else if (kind.startsWith("gr_")) {
        drawing(item, place(0.0, 0.0, 0.0), out, kind, "", false);
      } else if (kind.equals("arc")) {
        arcTrack(item, out);
      }
    }
    return out;
  }

  /** A trace that is an arc ({@code (arc (start x y) (mid x y) (end x y) (width w) (layer l) (net n))}). */
  private static void arcTrack(List<Object> item, KicadBoard out) {
    Place place = place(0.0, 0.0, 0.0);
    double[] start = pt(child(item, "start"), place);
    double[] mid = pt(child(item, "mid"), place);
    double[] end = pt(child(item, "end"), place);
    List<Object> net = child(item, "net");
    if (start == null || mid == null || end == null) {
      return;
    }
    // (up to KiCad 9 the net is its number in the file: no name then)
    String name = net != null && net.size() > 1 ? Dsn.str(net.get(net.size() - 1)) : "";
    for (String layer : layers(item)) {
      out.arcs.add(new Arc(arc(start, mid, end), number(child(item, "width"), 0.0), layer, name));
    }
  }

  /** The copper layers of a zone or rule area by their own names ({@code F&B.Cu} is two; {@code *.Cu} stays). */
  private static List<String> copperLayers(List<Object> item) {
    List<String> out = new ArrayList<>();
    for (String l : layers(item)) {
      if (l.equals("F&B.Cu")) {
        out.add("F.Cu");
        out.add("B.Cu");
      } else if (l.endsWith(".Cu")) {
        out.add(l);
      }
    }
    return out;
  }

  /**
   * The outline of a zone or rule area: its first polygon, without those after it, which are the holes
   * in it (KiCad has one outline a zone). An arc in it is followed. Empty where it has none.
   */
  private static Geometry zoneOutline(List<Object> item) {
    Geometry out = null;
    for (List<Object> polygon : children(item, "polygon")) {
      List<double[]> pts = new ArrayList<>();
      Place place = place(0.0, 0.0, 0.0);
      for (List<Object> p : children(child(polygon, "pts"), null)) {
        if ("xy".equals(p.get(0))) {
          pts.add(need(pt(p, place)));
        } else if ("arc".equals(p.get(0))) {
          double[] start = pt(child(p, "start"), place);
          double[] mid = pt(child(p, "mid"), place);
          double[] end = pt(child(p, "end"), place);
          if (start != null && mid != null && end != null) {
            pts.addAll(arc(start, mid, end));
          }
        }
      }
      if (pts.size() < 3) {
        continue;
      }
      Geometry one = Geo.buffer(Geo.polygon(pts), 0);
      out = out == null ? one : Geo.difference(out, one);
    }
    return out == null ? Geo.F.createPolygon() : out;
  }

  /** An outline with its holes filled. */
  private static Geometry shell(Geometry g) {
    boolean holed = false;
    List<Geometry> parts = new ArrayList<>();
    for (Polygon p : Geo.polygons(g)) {
      holed |= p.getNumInteriorRing() > 0;
      parts.add(Geo.F.createPolygon(p.getExteriorRing()));
    }
    return holed ? Geo.union(parts) : g;
  }

  /** The number a list such as {@code (min_thickness 0.25)} gives, or {@code or} where it is none. */
  private static double number(List<Object> item, double or) {
    return item != null && item.size() > 1 && isNumber(item.get(1)) ? Num.parse(item.get(1)) : or;
  }

  /**
   * A copper zone: what a DSN leaves out of it. Its priority and clearance ({@link Zone}), and
   * whether its fill has its corners rounded or cut ({@code smoothing}): the DSN gives only its
   * outline, which reaches further into each corner.
   */
  private static void zone(List<Object> item, KicadBoard out) {
    List<Object> fill = child(item, "fill");
    List<Object> smoothing = fill != null ? child(fill, "smoothing") : null;
    List<Object> radius = fill != null ? child(fill, "radius") : null;
    boolean smooth =
        smoothing != null
            && smoothing.size() >= 2
            && !"none".equals(smoothing.get(1))
            && radius != null
            && isNumber(radius.get(1))
            && Num.parse(radius.get(1)) > 0;
    List<Object> net = child(item, "net_name");
    if (net == null) {
      net = child(item, "net");
    }
    String name =
        net != null && net.size() > 1 && net.get(1) instanceof String s && !isNumber(s) ? s : "";
    List<Object> ranked = child(item, "priority");
    int priority =
        ranked != null && ranked.size() > 1 && isNumber(ranked.get(1))
            ? (int) Math.rint(Num.parse(ranked.get(1)))
            : 0;
    List<Object> joins = child(item, "connect_pads");
    List<Object> kept = joins != null ? child(joins, "clearance") : null;
    double clearance =
        kept != null && kept.size() > 1 && isNumber(kept.get(1)) ? Num.parse(kept.get(1)) : 0.0;
    List<Object> attr = child(item, "attr");
    boolean teardrop = attr != null && child(attr, "teardrop") != null;
    // how the fill is made (plan.Planes counts what the routing leaves of it): the least width,
    // the thermal relief's gap and spokes, how a pad is joined ((connect_pads yes ...): solid;
    // no: not; thru_hole_only: spokes for through-hole pads only; nothing said: spokes)
    Pour.Join join = Pour.Join.SPOKES;
    if (joins != null && joins.size() > 1 && joins.get(1) instanceof String how) {
      join =
          switch (how) {
            case "yes" -> Pour.Join.SOLID;
            case "no" -> Pour.Join.NONE;
            case "thru_hole_only" -> Pour.Join.SPOKES_THROUGH;
            default -> Pour.Join.SPOKES;
          };
    }
    Pour.Fill how =
        new Pour.Fill(
            clearance,
            number(child(item, "min_thickness"), 0.0),
            number(fill != null ? child(fill, "thermal_gap") : null, 0.0),
            number(fill != null ? child(fill, "thermal_bridge_width") : null, 0.0),
            join);
    Geometry outline = zoneOutline(item);
    if (outline.isEmpty()) {
      return;
    }
    for (String on : copperLayers(item)) {
      for (String layer : on.equals("*.Cu") ? List.copyOf(out.layerNames.keySet()) : List.of(on)) {
        out.zones.add(new Zone(name, layer, outline, priority, clearance, teardrop, how));
        if (smooth) {
          out.rounded.add(
              new Rounded(name, layer, outline, Num.parse(radius.get(1)), "chamfer".equals(smoothing.get(1))));
        }
      }
    }
  }

  /**
   * {@code shape} with each corner rounded to {@code radius} (or cut back by it), as KiCad smooths
   * a zone's fill: never by more than half of either side, so a small zone is rounded less, not
   * lost.
   */
  static Geometry smoothed(Geometry shape, double radius, boolean chamfer) {
    List<Geometry> parts = new ArrayList<>();
    for (int g = 0; g < shape.getNumGeometries(); g++) {
      Polygon p = (Polygon) shape.getGeometryN(g);
      List<org.locationtech.jts.geom.LinearRing> holes = new ArrayList<>();
      for (int h = 0; h < p.getNumInteriorRing(); h++) {
        holes.add(Geo.ring(ring(p.getInteriorRingN(h), radius, chamfer)));
      }
      Polygon q =
          Geo.F.createPolygon(
              Geo.ring(ring(p.getExteriorRing(), radius, chamfer)),
              holes.toArray(new org.locationtech.jts.geom.LinearRing[0]));
      parts.add(Geo.buffer(q, 0));
    }
    return Geo.union(parts);
  }

  private static List<double[]> ring(LineString coords, double radius, boolean chamfer) {
    Coordinate[] cs = coords.getCoordinates();
    List<double[]> pts = new ArrayList<>();
    for (int i = 0; i < cs.length - 1; i++) {
      pts.add(new double[] {cs[i].x, cs[i].y});
    }
    List<double[]> out = new ArrayList<>();
    int n = pts.size();
    for (int i = 0; i < n; i++) {
      double[] c = pts.get(i);
      double[] p = pts.get(Math.floorMod(i - 1, n));
      double[] q = pts.get((i + 1) % n);
      double ax = p[0] - c[0];
      double ay = p[1] - c[1];
      double bx = q[0] - c[0];
      double by = q[1] - c[1];
      double la = Geo.hypot(ax, ay);
      double lb = Geo.hypot(bx, by);
      double cos = la > 1e-9 && lb > 1e-9 ? (ax * bx + ay * by) / (la * lb) : -1.0;
      if (cos <= -1.0 + 1e-9) { // (no corner)
        out.add(c);
        continue;
      }
      ax /= la;
      ay /= la;
      bx /= lb;
      by /= lb;
      if (chamfer) {
        double d = Math.min(radius, Math.min(la / 2.0, lb / 2.0));
        out.add(new double[] {c[0] + ax * d, c[1] + ay * d});
        out.add(new double[] {c[0] + bx * d, c[1] + by * d});
        continue;
      }
      double half = Math.acos(Math.max(-1.0, Math.min(1.0, cos))) / 2.0;
      double r =
          Math.min(radius, Math.min(0.5 * la * Math.tan(half), 0.5 * lb * Math.tan(half)));
      double d = r / Math.tan(half); // vertex to where the arc starts
      double h = r / Math.sin(half); // and to its centre
      double ux = ax + bx;
      double uy = ay + by;
      double lu = Geo.hypot(ux, uy);
      double ox = c[0] + ux / lu * h;
      double oy = c[1] + uy / lu * h;
      double start = Math.atan2(c[1] + ay * d - oy, c[0] + ax * d - ox);
      double sweep =
          Num.floorMod(Math.atan2(c[1] + by * d - oy, c[0] + bx * d - ox) - start + Math.PI, 2.0 * Math.PI)
              - Math.PI;
      // (a hair under, so that a quarter turn is 8 steps whatever the last bit of the angle)
      int steps = Math.max(2, (int) Math.ceil(Math.abs(sweep) / (Math.PI / 16.0) - 1e-9));
      for (int k = 0; k <= steps; k++) {
        out.add(
            new double[] {
              ox + r * Math.cos(start + sweep * k / steps),
              oy + r * Math.sin(start + sweep * k / steps)
            });
      }
    }
    return out;
  }

  // -- the s-expression ---------------------------------------------------------------

  /** The first list after the head of {@code node} named {@code name} (null for no node). */
  static List<Object> child(List<Object> node, String name) {
    if (node == null) {
      return null;
    }
    for (Object x : node.subList(Math.min(1, node.size()), node.size())) {
      if (x instanceof List<?> l && !l.isEmpty() && name.equals(l.get(0))) {
        return Dsn.asList(l);
      }
    }
    return null;
  }

  /** The lists after the head of {@code node} named {@code name} (all of them for null). */
  static List<List<Object>> children(List<Object> node, String name) {
    List<List<Object>> out = new ArrayList<>();
    if (node == null) {
      return out;
    }
    for (Object x : node.subList(Math.min(1, node.size()), node.size())) {
      if (x instanceof List<?> l && !l.isEmpty() && (name == null || name.equals(l.get(0)))) {
        out.add(Dsn.asList(l));
      }
    }
    return out;
  }

  /** {@code [float(v) for v in node[1:1 + n]] if node else []}. */
  static List<Double> numbers(List<Object> node, int n) {
    List<Double> out = new ArrayList<>();
    if (node == null || node.isEmpty()) {
      return out;
    }
    for (Object v : node.subList(1, Math.min(node.size(), 1 + n))) {
      out.add(Num.parse(v));
    }
    return out;
  }

  static List<String> layers(List<Object> item) {
    List<Object> one = child(item, "layer");
    if (one != null) {
      return List.of(Dsn.str(one.get(1)));
    }
    List<Object> many = child(item, "layers");
    List<String> out = new ArrayList<>();
    if (many != null) {
      for (Object x : many.subList(1, many.size())) {
        if (x instanceof String s) {
          out.add(s);
        }
      }
    }
    return out;
  }

  // -- placing a part's own coordinates on the board ---------------------------------

  /** From a footprint's own coordinates to the board's (DSN) ones. */
  @FunctionalInterface
  interface Place {
    double[] at(double u, double v);
  }

  /**
   * A function from a footprint's own coordinates (KiCad's, y down) to the DSN's (y up): turned by
   * {@code angle} degrees and moved to x y. A part on the back is stored in the file already
   * turned over.
   */
  static Place place(double x, double y, double angle) {
    double a = Math.toRadians(angle);
    double c = Math.cos(a);
    double s = Math.sin(a);
    return (u, v) -> new double[] {x + u * c + v * s, -(y - u * s + v * c)};
  }

  private static double at(List<Double> values, int i) {
    return i < values.size() ? values.get(i) : 0.0;
  }

  private static void footprint(List<Object> item, KicadBoard out) {
    List<Double> at = numbers(child(item, "at"), 3);
    double fx = at(at, 0);
    double fy = at(at, 1);
    double angle = at(at, 2);
    Place place = place(fx, fy, angle);
    String ref = "";
    for (List<Object> prop : children(item, "property")) {
      if (prop.size() > 2 && "Reference".equals(prop.get(1))) {
        ref = Dsn.str(prop.get(2));
      }
    }
    for (List<Object> text : children(item, "fp_text")) {
      if (text.size() > 2 && "reference".equals(text.get(1))) {
        ref = Dsn.str(text.get(2));
      }
    }
    if (item.size() > 1 && item.get(1) instanceof String library) {
      out.libraryNames.computeIfAbsent(ref, k -> new LinkedHashSet<>()).add(library);
    }
    double own = localClearance(item);
    Double mask = maskMargin(item);
    Pour.Join joined = zoneConnect(item, null);
    List<List<Geometry>> yard = List.of(new ArrayList<>(), new ArrayList<>());
    for (List<Object> pad : children(item, "pad")) {
      pad(pad, place, angle, ref, own, out);
      out.pads.get(out.pads.size() - 1).join = zoneConnect(pad, joined);
      boolean opening = false;
      for (String l : layers(pad)) {
        opening |= l.endsWith(".Mask");
      }
      Double own2 = maskMargin(pad);
      out.pads.get(out.pads.size() - 1).mask =
          !opening ? Double.valueOf(-1.0) : own2 != null ? own2 : mask;
    }
    for (Object o : item.subList(1, item.size())) {
      if (!(o instanceof List<?>)) {
        continue;
      }
      List<Object> x = Dsn.asList(o);
      Object head = x.get(0);
      if ("fp_text".equals(head)
          || "fp_text_box".equals(head)
          || ("property".equals(head) && child(x, "layer") != null)) {
        text(x, place, out, (String) head, angle, ref);
      } else if (Dsn.str(head).startsWith("fp_")) {
        drawing(x, place, out, (String) head, ref, child(item, "net_tie_pad_groups") != null);
        List<String> on = layers(x);
        for (int side = 0; side < 2; side++) {
          if (on.contains(side == 0 ? "F.CrtYd" : "B.CrtYd")) {
            Geometry line = outline(x, place, (String) head);
            if (line != null) {
              yard.get(side).add(line);
            }
          }
        }
      }
    }
    if (!ref.isEmpty()) {
      Geometry[] both = new Geometry[2];
      for (int side = 0; side < 2; side++) {
        both[side] = enclosed(yard.get(side));
      }
      if (both[0] != null || both[1] != null) {
        out.courtyards.put(ref, both);
      }
    }
  }

  /**
   * The outline of a drawn line, rectangle, circle, arc or polygon as drawn (its centre line, or a
   * closed shape), placed by {@code place}; null if it is none of those.
   */
  static Geometry outline(List<Object> item, Place place, String kind) {
    String name = kind.length() > 3 ? kind.substring(3) : "";
    switch (name) {
      case "line" -> {
        double[] a = pt(child(item, "start"), place);
        double[] b = pt(child(item, "end"), place);
        return a != null && b != null ? Geo.line(a, b) : null;
      }
      case "rect" -> {
        List<Double> a = numbers(child(item, "start"), 2);
        List<Double> b = numbers(child(item, "end"), 2);
        if (a.size() != 2 || b.size() != 2) {
          return null;
        }
        return Geo.polygon(
            List.of(
                place.at(a.get(0), a.get(1)),
                place.at(b.get(0), a.get(1)),
                place.at(b.get(0), b.get(1)),
                place.at(a.get(0), b.get(1))));
      }
      case "circle" -> {
        double[] c = pt(child(item, "center"), place);
        double[] e = pt(child(item, "end"), place);
        return c != null && e != null
            ? Geo.buffer(Geo.point(c[0], c[1]), Geo.hypot(c[0] - e[0], c[1] - e[1]), ARC_STEPS / 4)
            : null;
      }
      case "arc" -> {
        double[] start = pt(child(item, "start"), place);
        double[] mid = pt(child(item, "mid"), place);
        double[] end = pt(child(item, "end"), place);
        return start != null && mid != null && end != null ? Geo.line(arc(start, mid, end)) : null;
      }
      case "poly" -> {
        List<double[]> pts = new ArrayList<>();
        for (List<Object> xy : children(child(item, "pts"), "xy")) {
          pts.add(need(pt(xy, place)));
        }
        return pts.size() >= 3 ? Geo.polygon(pts) : null;
      }
      default -> {
        return null;
      }
    }
  }

  /** The area the outlines enclose (lines joined end to end, and closed shapes): null if none. */
  static Geometry enclosed(List<Geometry> outlines) {
    if (outlines.isEmpty()) {
      return null;
    }
    List<Geometry> areas = new ArrayList<>();
    List<Geometry> lines = new ArrayList<>();
    for (Geometry g : outlines) {
      if (g instanceof Polygon) {
        areas.add(g);
      } else {
        lines.add(g);
      }
    }
    if (!lines.isEmpty()) {
      org.locationtech.jts.operation.polygonize.Polygonizer poly =
          new org.locationtech.jts.operation.polygonize.Polygonizer();
      // (ends that miss each other by a hair still close the outline)
      Geometry noded = Geo.union(lines);
      poly.add(noded);
      // (the polygonizer gives them in no fixed order, each from any of its corners)
      List<Geometry> found = new ArrayList<>();
      for (Object o : poly.getPolygons()) {
        found.add(((Geometry) o).norm());
      }
      Collections.sort(found);
      areas.addAll(found);
    }
    if (areas.isEmpty()) {
      return null;
    }
    Geometry all = Geo.buffer(Geo.union(areas), 0);
    return all.isEmpty() ? null : all;
  }

  /** {@code (zone_connect n)} of a pad or a part, or {@code or} where it has none. */
  private static Pour.Join zoneConnect(List<Object> item, Pour.Join or) {
    List<Object> node = child(item, "zone_connect");
    return switch (node != null && node.size() > 1 ? Dsn.str(node.get(1)) : "") {
      case "0" -> Pour.Join.NONE;
      case "1" -> Pour.Join.SPOKES;
      case "2" -> Pour.Join.SOLID;
      case "3" -> Pour.Join.SPOKES_THROUGH;
      default -> or;
    };
  }

  private static Double maskMargin(List<Object> item) {
    List<Object> node = child(item, "solder_mask_margin");
    return node != null && node.size() > 1 && isNumber(node.get(1))
        ? Num.parse(node.get(1))
        : null;
  }

  static double localClearance(List<Object> item) {
    for (String name : new String[] {"clearance", "local_clearance"}) {
      List<Object> node = child(item, name);
      if (node != null && node.size() > 1) {
        return Num.parse(node.get(1));
      }
    }
    return 0.0;
  }

  private static void pad(
      List<Object> item, Place place, double fpAngle, String ref, double own, KicadBoard out) {
    String number = item.size() > 1 && item.get(1) instanceof String s ? s : "";
    Object kind = item.size() > 2 ? item.get(2) : "";
    List<Double> at = numbers(child(item, "at"), 3);
    double px = at(at, 0);
    double py = at(at, 1);
    double[] xy = place.at(px, py);
    double x = xy[0];
    double y = xy[1];
    List<Double> size = numbers(child(item, "size"), 2);
    Set<String> layers = new LinkedHashSet<>();
    List<String> itemLayers = layers(item);
    for (String name : itemLayers) {
      if (name.equals("*.Cu") || name.equals("F&B.Cu")) {
        layers.add("*");
      } else if (name.endsWith(".Cu")) {
        layers.add(name);
      }
    }
    KicadPad pad = new KicadPad(ref, number, x, y, layers);
    pad.plated = !"np_thru_hole".equals(kind);
    pad.size = size.isEmpty() ? 0.0 : Collections.min(size);
    double local = localClearance(item);
    pad.clearance = local != 0.0 ? local : own;
    List<String> bared = new ArrayList<>();
    for (String l : itemLayers) {
      if (MASKED.containsKey(l)) {
        bared.add(MASKED.get(l));
      }
    }
    if (bared.isEmpty() && (itemLayers.contains("*.Mask") || itemLayers.contains("F&B.Mask"))) {
      bared.addAll(MASKED.values());
    }
    double turn = at.size() > 2 ? at.get(2) : 0.0;
    List<Object> bridge = child(item, "thermal_bridge_angle");
    if (bridge != null && bridge.size() > 1 && isNumber(bridge.get(1))) {
      pad.spokeAngle = (((-(Num.parse(bridge.get(1)) + turn)) % 90.0) + 90.0) % 90.0; // (y down in the file, up here)
    }
    if (layers.isEmpty() && !bared.isEmpty() && size.size() == 2) {
      // a pad of mask only: copper bared where there is no pad
      double w = size.get(0);
      double h = size.get(1);
      Object shape = item.size() > 3 ? item.get(3) : "rect";
      Geometry opening;
      if ("circle".equals(shape) || ("oval".equals(shape) && Math.abs(w - h) < 1e-9)) {
        opening = Geo.buffer(Geo.point(x, y), w / 2.0 * AROUND, ARC_STEPS / 4);
      } else {
        double c = Math.cos(Math.toRadians(turn));
        double s = Math.sin(Math.toRadians(turn));
        Place corner = (u, v) -> new double[] {x + u * c + v * s, y + u * s - v * c};
        opening =
            Geo.polygon(
                List.of(
                    corner.at(-w / 2, -h / 2),
                    corner.at(w / 2, -h / 2),
                    corner.at(w / 2, h / 2),
                    corner.at(-w / 2, h / 2)));
      }
      Double margin = maskMargin(item);
      opening = margin != null && margin != 0.0 ? Geo.buffer(opening, margin) : opening;
      for (String layer : bared) {
        out.openings.add(new Opening(opening, layer, margin == null));
      }
    }
    if (item.size() > 3 && "custom".equals(item.get(3))) {
      List<Polygon> outlines = new ArrayList<>();
      for (boolean mirrored : new boolean[] {false, true}) {
        Polygon o = custom(item, x, y, turn, size, mirrored);
        if (o != null) {
          outlines.add(o);
        }
      }
      pad.outlines = outlines;
    }
    List<Object> drill = child(item, "drill");
    if (drill != null && ("thru_hole".equals(kind) || "np_thru_hole".equals(kind))) {
      List<Double> values = new ArrayList<>();
      for (Object v : drill.subList(1, drill.size())) {
        if (v instanceof String s && isNumber(s)) {
          values.add(Num.parse(s));
        }
      }
      boolean oval = drill.subList(1, drill.size()).contains("oval");
      if (!values.isEmpty()) {
        double w = values.get(0);
        double h = oval && values.size() > 1 ? values.get(1) : values.get(0);
        pad.drill = Math.min(w, h);
        // (a drill's offset moves the pad's copper, not the hole: the hole is where the pad is)
        double[] hxy = place.at(px, py);
        pad.round = oval && Math.abs(w - h) > 1e-9 ? null : new double[] {hxy[0], hxy[1], w};
        // An oval hole is a slot (a stadium: a line with round ends), not an ellipse, which falls
        // inside it.
        double[] run =
            w >= h
                ? new double[] {Math.abs(w - h) / 2.0, 0.0}
                : new double[] {0.0, Math.abs(w - h) / 2.0};
        Geometry hole =
            oval && Math.abs(w - h) > 1e-9
                ? Geo.buffer(
                    Geo.line(new double[] {-run[0], -run[1]}, run),
                    Math.min(w, h) / 2.0 * AROUND,
                    ARC_STEPS / 4)
                : Geo.buffer(Geo.point(0, 0), w / 2.0 * AROUND, ARC_STEPS / 4);
        if (SLOT_BARE && oval && Math.abs(w - h) > 1e-9 && size.size() == 2 && netless(item)) {
          // (the pad's copper about the hole, both before they are turned)
          List<Double> off = numbers(child(drill, "offset"), 2);
          double[] c = {at(off, 0), at(off, 1)};
          double cw = size.get(0);
          double ch = size.get(1);
          Object shape = item.size() > 3 ? item.get(3) : "rect";
          Geometry copper =
              "custom".equals(shape)
                  ? null
                  : "circle".equals(shape) || ("oval".equals(shape) && Math.abs(cw - ch) < 1e-9)
                      ? Geo.buffer(Geo.point(c[0], c[1]), cw / 2.0)
                      : "oval".equals(shape)
                          ? Geo.buffer(
                              cw >= ch
                                  ? Geo.line(new double[] {c[0] - (cw - ch) / 2.0, c[1]}, new double[] {c[0] + (cw - ch) / 2.0, c[1]})
                                  : Geo.line(new double[] {c[0], c[1] - (ch - cw) / 2.0}, new double[] {c[0], c[1] + (ch - cw) / 2.0}),
                              Math.min(cw, ch) / 2.0)
                          : Geo.box(c[0] - cw / 2.0, c[1] - ch / 2.0, c[0] + cw / 2.0, c[1] + ch / 2.0);
          pad.slotBare = copper != null && !Geo.buffer(copper, 0.01).contains(hole);
        }
        // (the pad's angle in the file includes its part's)
        pad.hole = Geo.translate(Geo.affinityRotate(hole, turn), hxy[0], hxy[1]);
      }
    }
    out.pads.add(pad);
  }

  /**
   * A custom pad's copper: its anchor and its primitives, turned by the pad's angle (which includes
   * its part's) and put at (x, y) in the board's coordinates (y up); {@code mirrored}, the same
   * flipped about the pad's axis. Null if it is not one piece.
   */
  private static Polygon custom(
      List<Object> item, double x, double y, double turn, List<Double> size, boolean mirrored) {
    double c = Math.cos(Math.toRadians(turn));
    double s = Math.sin(Math.toRadians(turn));
    double flip = mirrored ? 1.0 : -1.0; // the file's y is down
    Place place = (u, v) -> new double[] {x + u * c - flip * v * s, y + u * s + flip * v * c};
    List<Object> options = child(item, "options");
    List<Object> anchor = options != null ? child(options, "anchor") : null;
    double w = at(size, 0);
    double h = at(size, 1);
    List<Geometry> parts = new ArrayList<>();
    if (anchor != null && anchor.size() > 1 && "rect".equals(anchor.get(1))) {
      parts.add(
          Geo.polygon(
              List.of(
                  place.at(-w / 2, -h / 2),
                  place.at(w / 2, -h / 2),
                  place.at(w / 2, h / 2),
                  place.at(-w / 2, h / 2))));
    } else if (w > 0) {
      parts.add(Geo.buffer(Geo.point(x, y), w / 2.0 * AROUND, ARC_STEPS / 4));
    }
    List<Object> primitives = child(item, "primitives");
    if (primitives != null) {
      for (Object o : primitives.subList(1, primitives.size())) {
        if (o instanceof List<?> l && Dsn.str(l.get(0)).startsWith("gr_")) {
          Geometry shape = shape(Dsn.asList(l), place, (String) l.get(0));
          if (shape != null) {
            parts.add(shape);
          }
        }
      }
    }
    Geometry shape = parts.isEmpty() ? null : Geo.union(parts);
    return shape instanceof Polygon p && !p.isEmpty() ? p : null;
  }

  /** {@code float(text)} would succeed (a list is not a number). */
  private static boolean isNumber(Object text) {
    return text instanceof String s && Num.isNumber(s);
  }

  // -- what is drawn and written on copper -------------------------------------------

  private static double width(List<Object> item) {
    List<Object> stroke = child(item, "stroke");
    List<Object> node = stroke != null ? child(stroke, "width") : child(item, "width");
    return node != null && node.size() > 1 ? Num.parse(node.get(1)) : 0.0;
  }

  private static boolean filled(List<Object> item) {
    List<Object> fill = child(item, "fill");
    if (fill == null || fill.size() <= 1) {
      return false;
    }
    Object f = fill.get(1);
    return "solid".equals(f) || "yes".equals(f) || "true".equals(f);
  }

  /** Points along the circle through three points, from start to end through mid. */
  static List<double[]> arc(double[] start, double[] mid, double[] end) {
    double ax = start[0];
    double ay = start[1];
    double bx = mid[0];
    double by = mid[1];
    double cx = end[0];
    double cy = end[1];
    double d = 2.0 * (ax * (by - cy) + bx * (cy - ay) + cx * (ay - by));
    if (Math.abs(d) < 1e-12) {
      return new ArrayList<>(List.of(start, end));
    }
    double ux =
        ((ax * ax + ay * ay) * (by - cy)
                + (bx * bx + by * by) * (cy - ay)
                + (cx * cx + cy * cy) * (ay - by))
            / d;
    double uy =
        ((ax * ax + ay * ay) * (cx - bx)
                + (bx * bx + by * by) * (ax - cx)
                + (cx * cx + cy * cy) * (bx - ax))
            / d;
    double r = Geo.hypot(ax - ux, ay - uy);
    double t0 = Math.atan2(start[1] - uy, start[0] - ux);
    double t1 = Math.atan2(end[1] - uy, end[0] - ux);
    double tm = Math.atan2(mid[1] - uy, mid[0] - ux);
    double span = Num.floorMod(t1 - t0, 2 * Math.PI);
    if (Num.floorMod(tm - t0, 2 * Math.PI) > span) { // mid is the other way round
      span -= 2 * Math.PI;
    }
    List<double[]> out = new ArrayList<>();
    for (int i = 0; i <= ARC_STEPS; i++) {
      out.add(
          new double[] {
            ux + r * Math.cos(t0 + span * i / ARC_STEPS),
            uy + r * Math.sin(t0 + span * i / ARC_STEPS)
          });
    }
    return out;
  }

  static void drawing(
      List<Object> item, Place place, KicadBoard out, String kind, String ref, boolean tie) {
    List<String> names = layers(item);
    List<String> copper = new ArrayList<>();
    List<String> bared = new ArrayList<>();
    for (String l : names) {
      if (l.endsWith(".Cu")) {
        copper.add(l);
      }
      if (MASKED.containsKey(l)) {
        bared.add(MASKED.get(l));
      }
    }
    if (names.contains("Edge.Cuts") && kind.endsWith("circle")) {
      double[] c = pt(child(item, "center"), place);
      double[] e = pt(child(item, "end"), place);
      if (c != null && e != null) {
        out.edgeCircles.add(new double[] {c[0], c[1], Geo.hypot(c[0] - e[0], c[1] - e[1])});
      }
    } else if (names.contains("Edge.Cuts") && kind.endsWith("arc")) {
      double[] s = pt(child(item, "start"), place);
      double[] m = pt(child(item, "mid"), place);
      double[] e = pt(child(item, "end"), place);
      if (s != null && m != null && e != null) {
        out.edgeArcs.add(new double[] {s[0], s[1], m[0], m[1], e[0], e[1]});
      }
    }
    if (names.contains("Margin")) {
      Geometry shape = shape(item, place, kind);
      if (shape != null) {
        out.margin.add(shape instanceof Polygon ? shape.getBoundary() : shape);
      }
    }
    if (copper.isEmpty() && bared.isEmpty()) {
      return;
    }
    Geometry shape = shape(item, place, kind);
    if (shape == null) {
      return;
    }
    for (String layer : bared) {
      out.openings.add(new Opening(shape, layer, false));
    }
    String what = !ref.isEmpty() ? "a drawing of " + ref : "a drawing";
    for (String layer : copper) {
      out.copper.add(new Copper(shape, layer, what, tie));
    }
  }

  /** The node's two numbers as a point, placed by {@code place}; null for no node. */
  static double[] pt(List<Object> node, Place place) {
    if (node == null || node.isEmpty()) {
      return null;
    }
    List<Double> xy = numbers(node, 2);
    if (xy.size() != 2) {
      throw new ClassCastException("a point needs two coordinates");
    }
    return place.at(xy.get(0), xy.get(1));
  }

  private static double[] need(double[] p) {
    if (p == null) {
      throw new NullPointerException("a point is missing");
    }
    return p;
  }

  /**
   * The copper of a drawn line, rectangle, circle, arc or polygon ({@code fp_}, {@code gr_}, or a
   * custom pad's primitive), placed by {@code place}; null if empty.
   */
  private static Geometry shape(List<Object> item, Place place, String kind) {
    double width = width(item);
    Geometry shape = null;
    boolean solid = filled(item);
    String name = kind.length() > 3 ? kind.substring(3) : "";
    switch (name) {
      case "line" ->
          shape =
              Geo.line(
                  need(pt(child(item, "start"), place)), need(pt(child(item, "end"), place)));
      case "rect" -> { // (its corners placed one by one: a turned part turns it)
        List<Double> a = numbers(child(item, "start"), 2);
        List<Double> b = numbers(child(item, "end"), 2);
        if (a.size() != 2 || b.size() != 2) {
          throw new IllegalArgumentException("not enough values to unpack");
        }
        double x0 = a.get(0);
        double y0 = a.get(1);
        double x1 = b.get(0);
        double y1 = b.get(1);
        shape =
            Geo.buffer(
                Geo.polygon(
                    List.of(
                        place.at(x0, y0), place.at(x1, y0), place.at(x1, y1), place.at(x0, y1))),
                0);
      }
      case "circle" -> {
        double[] c = need(pt(child(item, "center"), place));
        double[] e = need(pt(child(item, "end"), place));
        shape =
            Geo.buffer(
                Geo.point(c[0], c[1]),
                Geo.hypot(c[0] - e[0], c[1] - e[1]) * AROUND,
                ARC_STEPS / 4);
      }
      case "arc" -> {
        double[] start = pt(child(item, "start"), place);
        double[] mid = pt(child(item, "mid"), place);
        double[] end = pt(child(item, "end"), place);
        if (start != null && mid != null && end != null) {
          shape = Geo.line(arc(start, mid, end));
        }
      }
      case "poly", "curve" -> {
        List<double[]> pts = new ArrayList<>();
        List<Object> ptsNode = child(item, "pts");
        if (ptsNode != null) {
          for (Object o : ptsNode.subList(1, ptsNode.size())) {
            if (o instanceof List<?> l && "xy".equals(l.get(0))) {
              pts.add(need(pt(Dsn.asList(l), place)));
            } else if (o instanceof List<?> l && "arc".equals(l.get(0))) {
              List<Object> node = Dsn.asList(l);
              pts.addAll(
                  arc(
                      need(pt(child(node, "start"), place)),
                      need(pt(child(node, "mid"), place)),
                      need(pt(child(node, "end"), place))));
            }
          }
        }
        if (pts.size() >= 3 && name.equals("poly")) {
          shape = Geo.buffer(Geo.polygon(pts), 0);
          // a polygon on copper is filled unless it says not
          solid = solid || child(item, "fill") == null;
        } else if (pts.size() >= 2) {
          shape = Geo.line(pts);
        }
      }
      default -> {}
    }
    if (shape == null || shape.isEmpty()) {
      return null;
    }
    if (shape instanceof Polygon p && !solid) {
      shape = p.getExteriorRing();
    }
    return !(shape instanceof Polygon && width <= 0) ? stroked(shape, Math.max(width, 1e-3) / 2.0) : shape;
  }

  /**
   * T123, on ({@code -Dwe.drawnStroke=false} off): the copper of a drawing's line is held whole. A drawing on copper
   * (a rectangle, a polygon, a line, a custom pad's primitive) has a line width, and its copper reaches half of that
   * beyond its points, round at every corner. As a buffer of four segments a quarter, that round corner lay inside the
   * true one by up to 2 % of the half width (0.96 um for a line of 0.1 mm), and a trace that rounds the corner at its
   * clearance was that much too near: 0.0991 mm where 0.1 is asked, by the board's own check.
   */
  static final boolean DRAWN_STROKE = !"false".equals(System.getProperty("we.drawnStroke"));

  /**
   * {@code shape} with a line of {@code half} the width round it (a polygon: and its inside): every straight side
   * exactly, every corner and end a polygon drawn round the true circle ({@code Geo.stroke}).
   */
  static Geometry stroked(Geometry shape, double half) {
    if (DRAWN_STROKE && (shape instanceof org.locationtech.jts.geom.LineString || shape instanceof Polygon)) {
      List<Geometry> parts = new ArrayList<>();
      List<org.locationtech.jts.geom.LineString> lines = new ArrayList<>();
      if (shape instanceof Polygon p) {
        parts.add(p);
        lines.add(p.getExteriorRing());
        for (int i = 0; i < p.getNumInteriorRing(); i++) {
          lines.add(p.getInteriorRingN(i));
        }
      } else {
        lines.add((org.locationtech.jts.geom.LineString) shape);
      }
      for (org.locationtech.jts.geom.LineString line : lines) {
        List<double[]> pts = new ArrayList<>();
        for (org.locationtech.jts.geom.Coordinate c : line.getCoordinates()) {
          pts.add(new double[] {c.x, c.y});
        }
        parts.add(Geo.stroke(pts, half));
      }
      Geometry whole = parts.size() == 1 ? parts.get(0) : Geo.union(parts);
      if (whole instanceof Polygon && !whole.isEmpty()) {
        return whole;
      }
    }
    return Geo.buffer(shape, half, 4);
  }

  private static final Set<String> TEXT_KINDS =
      Set.of("reference", "value", "user", "Reference", "Value");

  /**
   * Text on a copper layer, as the box it fills (KiCad's stroke font is not modelled: a box a
   * little larger than the letters).
   */
  static void text(
      List<Object> item, Place place, KicadBoard out, String kind, double fpAngle, String ref) {
    List<String> layers = new ArrayList<>();
    for (String l : layers(item)) {
      if (l.endsWith(".Cu")) {
        layers.add(l);
      }
    }
    List<Object> rest = item.subList(1, item.size());
    if (layers.isEmpty() || child(item, "hide") != null || rest.contains("hide")) {
      return;
    }
    List<Object> effects = child(item, "effects");
    if (effects != null
        && (effects.subList(1, effects.size()).contains("hide")
            || child(effects, "hide") != null)) {
      return;
    }
    String text = "";
    for (Object x : rest) {
      if (x instanceof String s && !TEXT_KINDS.contains(s) && !isNumber(s)) {
        text = s;
        break;
      }
    }
    if (kind.equals("property") || kind.equals("fp_text")) {
      // (fp_text reference "R1"): its kind first
      text = item.size() > 2 && item.get(2) instanceof String s ? s : "";
    } else if (kind.equals("gr_text") || kind.equals("gr_text_box") || kind.equals("fp_text_box")) {
      // its text first, which may be a number ("4")
      text = item.size() > 1 && item.get(1) instanceof String s ? s : "";
    }
    if (text.strip().isEmpty()) {
      return;
    }
    List<Object> font = effects != null ? child(effects, "font") : null;
    List<Double> size = font != null ? numbers(child(font, "size"), 2) : List.of();
    double height = size.size() > 0 ? size.get(0) : 1.0;
    double width = size.size() > 1 ? size.get(1) : 1.0;
    List<Object> thickness = font != null ? child(font, "thickness") : null;
    double thick = thickness != null ? Num.parse(thickness.get(1)) : 0.15 * height;
    String[] lines = text.contains("\\n") ? text.split("\\\\n", -1) : text.split("\n", -1);
    double longest = 0;
    for (String line : lines) {
      longest = Math.max(longest, OLD_TEXT ? line.codePointCount(0, line.length()) * CHAR : advance(line));
    }
    double w = longest * width + 2.0 * thick;
    double h = (lines.length - 1) * LINE * height + TALL * height + 2.0 * thick;
    List<Object> justify = effects != null ? child(effects, "justify") : null;
    Set<Object> flags = justify != null ? Set.copyOf(justify.subList(1, justify.size())) : Set.of();
    boolean leftOrRight = flags.contains("left") || flags.contains("right");
    double left = !leftOrRight ? -w / 2.0 : (flags.contains("left") ? 0.0 : -w);
    if (flags.contains("mirror")) {
      left = -w - left;
    }
    boolean topOrBottom = flags.contains("top") || flags.contains("bottom");
    double bottom = !topOrBottom ? -h / 2.0 : (flags.contains("top") ? -h : 0.0);
    List<Double> at = numbers(child(item, "at"), 3);
    double tx = at(at, 0);
    double ty = at(at, 1);
    double angle = at.size() > 2 ? at.get(2) : 0.0;
    Geometry shape = Geo.box(left, bottom, left + w, bottom + h); // around the anchor, y up
    shape = Geo.affinityRotate(shape, angle, 0, 0); // (the angle in the file includes a part's)
    double[] xy = place.at(tx, ty);
    shape = Geo.translate(shape, xy[0], xy[1]);
    int cut = text.offsetByCodePoints(0, Math.min(20, text.codePointCount(0, text.length())));
    String what = "text '" + text.substring(0, cut) + "'" + (!ref.isEmpty() ? " of " + ref : "");
    for (String layer : layers) {
      out.copper.add(new Copper(shape, layer, what));
    }
  }

  private static void ruleArea(List<Object> item, KicadBoard out) {
    List<Object> keepout = child(item, "keepout");
    if (keepout == null) {
      zone(item, out);
      return; // a copper zone, not a rule area
    }
    List<Object> named = child(item, "name");
    if (named != null && named.size() > 1 && named.get(1) instanceof String name && !name.isEmpty()) {
      Geometry shape = zoneOutline(item);
      if (!shape.isEmpty()) {
        out.areas.add(new Area(name, shape, copperLayers(item)));
      }
    }
    for (List<Object> rule : children(keepout, "copperpour")) {
      if (rule.size() > 1 && "not_allowed".equals(rule.get(1))) {
        Geometry shape = zoneOutline(item);
        for (String l : shape.isEmpty() ? List.<String>of() : copperLayers(item)) {
          out.noFill.add(new Copper(shape, l, "rule area", false));
        }
      }
    }
    boolean open = true;
    for (List<Object> rule : children(keepout, "tracks")) {
      if (rule.size() > 1 && "not_allowed".equals(rule.get(1))) {
        open = false; // it does keep traces out
      }
    }
    Geometry shape = zoneOutline(item);
    if (!shape.isEmpty()) {
      (open ? out.openAreas : out.closedAreas).add(new Area("", shape, copperLayers(item)));
    }
  }

  /**
   * Whether a DSN's keepout is a rule area that lets traces through: one of that shape on that layer, and
   * none there that keeps them out. By its bounding box alone, as it was, a keepout went where an open
   * area on another layer, or of another shape, had the same box (review 3, C18).
   *
   * @param layer the DSN's name of the keepout's layer; one that is no copper layer's stands for all
   */
  static boolean open(KicadBoard kicad, Geometry shape, String layer) {
    return among(kicad, kicad.openAreas, shape, layer) && !among(kicad, kicad.closedAreas, shape, layer);
  }

  private static boolean among(KicadBoard kicad, List<Area> areas, Geometry shape, String layer) {
    for (Area area : areas) {
      boolean on = area.layers().contains("*.Cu") || !kicad.layerNames.containsValue(layer);
      for (String l : area.layers()) {
        on |= layer.equals(kicad.layerNames.getOrDefault(l, l));
      }
      if (on && (same(area.shape(), shape) || same(shell(area.shape()), shape))) {
        return true;
      }
    }
    return false;
  }

  /** Whether two outlines are one, but for 0.01 mm along their edges (an arc is drawn with other chords). */
  private static boolean same(Geometry a, Geometry b) {
    double[] p = Geo.bounds(a);
    double[] q = Geo.bounds(b);
    for (int i = 0; i < 4; i++) {
      if (!(Math.abs(p[i] - q[i]) < 0.01)) {
        return false;
      }
    }
    return Geo.difference(a, b).getArea() + Geo.difference(b, a).getArea() < 0.01 * a.getLength();
  }

  // -- putting it into the design ----------------------------------------------------

  private record Key(String ref, String number) {}

  /** {@code pad.name.split("@")[0].rpartition("-")}: (ref, number). */
  private static Key keyOf(String name) {
    int at = name.indexOf('@');
    String s = at >= 0 ? name.substring(0, at) : name;
    int dash = s.lastIndexOf('-');
    return dash < 0 ? new Key("", s) : new Key(s.substring(0, dash), s.substring(dash + 1));
  }

  /**
   * T123, on ({@code -Dwe.customHeld=false} off): a custom pad whose DSN shape falls short of its copper takes the
   * board file's own shape. KiCad's export writes a custom pad as the hull of its copper with each round corner as two
   * straight pieces, which lie up to 8 % of the corner's radius inside the true arc (3.8 um for a drawn line of 0.1
   * mm); a trace that rounds the corner at its clearance was that much too near (0.1972 mm for 0.2, by the board's own
   * check). Before, only a pad whose copper is clearly less than its hull (a bent one) took its own shape.
   */
  static final boolean CUSTOM_HELD = !"false".equals(System.getProperty("we.customHeld"));

  /** Whether {@code copper} reaches more than half a micrometre outside {@code read}. */
  private static boolean short_(Geometry read, Geometry copper) {
    for (org.locationtech.jts.geom.Coordinate c : copper.getCoordinates()) {
      if (read.distance(Geo.point(c.x, c.y)) > 0.0005) {
        return true;
      }
    }
    return false;
  }

  /**
   * T120, on ({@code -Dwe.edgeArcs=false} off): the board's edge where it is round. A DSN has a circle or an arc of
   * the edge as straight pieces between points on it. Where the curve bends into the board (a round cut-out, a notch)
   * those pieces lie in the cut, off the board, and the board as read reached past its true edge by the sag of each
   * piece: a trace at the edge clearance from the pieces was that much too near the edge (0.198 mm where 0.2 is
   * asked at a cut-out of 3 mm radius, by the board's own check). The board file has the circle and the arc
   * themselves: what lies between the straight pieces and the true curve is taken off the board. A curve that bends
   * outward (a rounded corner) has its pieces inside the board and is left as it is.
   */
  static final boolean EDGE_ARCS = !"false".equals(System.getProperty("we.edgeArcs"));

  /** {@code outline} without what the edge's circles and arcs of {@code kicad} cut from it ({@link #EDGE_ARCS}). */
  static Polygon trueEdge(Polygon outline, KicadBoard kicad) {
    if (!EDGE_ARCS || kicad == null || (kicad.edgeCircles.isEmpty() && kicad.edgeArcs.isEmpty())) {
      return outline;
    }
    Geometry out = outline;
    for (double[] c : kicad.edgeCircles) {
      // (a cut-out: its middle is off the board; a round board's own edge has it on the board)
      if (c[2] > 1e-6 && !outline.contains(Geo.point(c[0], c[1]))) {
        out = Geo.difference(out, around(c[0], c[1], c[2], 0.0, 2.0 * Math.PI, true));
      }
    }
    for (double[] a : kicad.edgeArcs) {
      double d = 2.0 * (a[0] * (a[3] - a[5]) + a[2] * (a[5] - a[1]) + a[4] * (a[1] - a[3]));
      if (Math.abs(d) < 1e-12) {
        continue;
      }
      double sa = a[0] * a[0] + a[1] * a[1];
      double sb = a[2] * a[2] + a[3] * a[3];
      double sc = a[4] * a[4] + a[5] * a[5];
      double ux = (sa * (a[3] - a[5]) + sb * (a[5] - a[1]) + sc * (a[1] - a[3])) / d;
      double uy = (sa * (a[4] - a[2]) + sb * (a[0] - a[4]) + sc * (a[2] - a[0])) / d;
      double r = Geo.hypot(a[0] - ux, a[1] - uy);
      double t0 = Math.atan2(a[1] - uy, a[0] - ux);
      double span = Num.floorMod(Math.atan2(a[5] - uy, a[4] - ux) - t0, 2.0 * Math.PI);
      if (Num.floorMod(Math.atan2(a[3] - uy, a[2] - ux) - t0, 2.0 * Math.PI) > span) { // (mid is the other way round)
        span -= 2.0 * Math.PI;
      }
      // (a notch: just inside the arc is off the board; a rounded corner has the board there)
      if (r > 1e-6 && !outline.contains(Geo.point(ux + 0.9 * (a[2] - ux), uy + 0.9 * (a[3] - uy)))) {
        out = Geo.difference(out, around(ux, uy, r, t0, span, false));
      }
    }
    Polygon best = null;
    for (int i = 0; i < out.getNumGeometries(); i++) {
      if (out.getGeometryN(i) instanceof Polygon p && (best == null || p.getArea() > best.getArea())) {
        best = p;
      }
    }
    return best == null ? outline : best;
  }

  /**
   * The part of a circle from angle {@code t0} over {@code span}, as a polygon drawn round it (its sides touch the
   * circle): all of the circle, or what lies between the arc and its chord.
   */
  private static Geometry around(double x, double y, double r, double t0, double span, boolean whole) {
    int n = Math.max(2, (int) Math.ceil(Math.abs(span) / (Math.PI / 32.0)));
    double step = span / n;
    double reach = r / Math.cos(step / 2.0);
    List<double[]> pts = new ArrayList<>();
    if (!whole) {
      pts.add(new double[] {x + r * Math.cos(t0), y + r * Math.sin(t0)});
    }
    for (int i = 0; i < n; i++) {
      double t = t0 + (i + 0.5) * step;
      pts.add(new double[] {x + reach * Math.cos(t), y + reach * Math.sin(t)});
    }
    if (!whole) {
      pts.add(new double[] {x + r * Math.cos(t0 + span), y + r * Math.sin(t0 + span)});
    }
    return Geo.buffer(Geo.polygon(pts), 0);
  }

  /**
   * T123: the key of a design pad among the parts whose references are {@code refs}. Two parts of one reference (two
   * fiducials both called Fid6, logos, mounting holes) are written to the DSN as REF and REF_1 (REF_2, ...): a name
   * the board does not have, by which the second part found nothing of its own there (its clearance, its mask
   * opening, how a zone joins it). Such a name is the board's REF; which of the parts it is, its place says.
   */
  private static Key keyOf(String name, Set<String> refs) {
    Key k = keyOf(name);
    int u = k.ref().lastIndexOf('_');
    if (u > 0 && !refs.contains(k.ref()) && k.ref().substring(u + 1).matches("\\d+") && refs.contains(k.ref().substring(0, u))) {
      return new Key(k.ref().substring(0, u), k.number());
    }
    return k;
  }

  /**
   * Puts into {@code design} (as {@link Dsn#readDsn} made it) what {@code kicad} adds: the board's
   * minimum clearance, vias as large as its minimum ring and drill, the hole clearance (from vias,
   * from pads whose ring is narrow, and from holes on layers their pad has no copper on), local
   * clearances, text and drawings on copper; and on the board's differential pairs what is asked
   * of them ({@link #pairs}). Returns a line saying what was taken, or "" if nothing was.
   */
  public static String apply(Design design, KicadBoard kicad) {
    Board board = design.board;
    Rules rules = board.rules;
    Map<String, Double> r = kicad.rules;
    List<String> said = new ArrayList<>();
    Map<String, Integer> index = new LinkedHashMap<>();
    for (int i = 0; i < board.layers.size(); i++) {
      index.put(board.layers.get(i), i);
    }
    java.util.function.Function<String, Integer> on =
        canonical -> index.get(kicad.layerNames.getOrDefault(canonical, canonical));
    rules.minWidth = Math.max(r.getOrDefault("min_track_width", 0.0), NARROWEST);
    // (a floor under every class's clearance; not under a custom rule's: KiCad lets one ask less)
    double least = r.getOrDefault("min_clearance", 0.0);
    if (least > rules.baseClearance() + 1e-9) {
      if (least > rules.clearance + 1e-9) {
        rules.clearance = least;
      }
      rules.netClearance.replaceAll((n, c) -> Math.max(c, least));
      rules.netClearance.values().removeIf(c -> Math.abs(c - rules.clearance) < 1e-12);
      said.add("the board's minimum clearance, " + Num.g(least) + " mm");
    }
    // (a class may ask less than the board's minimum: KiCad reports every trace of it)
    double thin = r.getOrDefault("min_track_width", 0.0);
    int widened = 0;
    if (rules.traceWidth < thin - 1e-9) {
      rules.traceWidth = thin;
      widened++;
    }
    for (var e : rules.netWidth.entrySet()) {
      if (e.getValue() < thin - 1e-9) {
        e.setValue(thin);
        widened++;
      }
    }
    if (widened > 0) {
      rules.netWidth.values().removeIf(w -> Math.abs(w - rules.traceWidth) < 1e-12);
      said.add("the board's minimum track width, " + Num.g(thin) + " mm, where a net class asks less");
    }
    Limits limits = limits(design, kicad, on);
    design.limits = limits;
    double drill = Math.max(rules.viaDrill, r.getOrDefault("min_drill", 0.0));
    double diameter =
        Math.max(
            rules.viaDiameter + drill - rules.viaDrill,
            Math.max(
                drill + 2.0 * r.getOrDefault("via_annulus", 0.0),
                r.getOrDefault("via_diameter", 0.0)));
    if (diameter > rules.viaDiameter + 1e-9 || drill > rules.viaDrill + 1e-9) {
      rules.viaDiameter = diameter;
      rules.viaDrill = drill;
      design.viaShapes = new ArrayList<>();
      design.viaPadstack =
          "Via[0-"
              + (board.layers.size() - 1)
              + "]_"
              + Num.roundToLong(diameter * 1000)
              + ":"
              + Num.roundToLong(drill * 1000)
              + "_um";
      said.add(
          "vias of "
              + Num.g(diameter)
              + "/"
              + Num.g(drill)
              + " mm, the board's minimum ring and drill");
    }
    // the classes' own vias, raised to the same minimum ring and drill
    for (var e : rules.netVia.entrySet()) {
      double[] v = e.getValue();
      double d = Math.max(v[1], r.getOrDefault("min_drill", 0.0));
      double dia =
          Math.max(
              v[0] + d - v[1],
              Math.max(d + 2.0 * r.getOrDefault("via_annulus", 0.0), r.getOrDefault("via_diameter", 0.0)));
      e.setValue(new double[] {dia, d});
    }
    if (r.getOrDefault("hole_to_hole", 0.0) > 0.0) {
      rules.holeToHole = r.get("hole_to_hole");
    }
    double hole = r.getOrDefault("hole_clearance", 0.0);
    double padHole = hole;
    if (limits != null) {
      design.kicadProblems.addAll(limits.problems);
      viaSizes(design, r, limits, said);
      if (limits.has(Limits.HOLES)) {
        rules.holeToHole = kept(design, said, "distance between holes", limits.holes(rules.holeToHole), rules.holeToHole);
      }
      if (limits.has(Limits.HOLE) && !kicad.holeIgnored) {
        padHole = kept(design, said, "clearance to a pad's hole", limits.padHole(hole), hole);
        hole = kept(design, said, "clearance to a via's hole", limits.viaHole(hole), hole);
      }
    }
    rules.holeClearance = hole;
    if (hole > (rules.viaDiameter - rules.viaDrill) / 2.0 + 1e-9) {
      rules.viaClearance = hole - (rules.viaDiameter - rules.viaDrill) / 2.0;
    }
    // Custom pads: their own copper. A DSN gives only its convex hull, which can
    // cover another pad (a reversible part's jumpers, bent round each other's pins).
    Set<String> refs = new HashSet<>(); // (the board's references: `keyOf`)
    for (KicadPad kp : kicad.pads) {
      refs.add(kp.ref);
    }
    Map<Key, List<KicadPad>> customs = new LinkedHashMap<>();
    for (KicadPad kp : kicad.pads) {
      if (!kp.outlines.isEmpty()) {
        customs.computeIfAbsent(new Key(kp.ref, kp.number), k -> new ArrayList<>()).add(kp);
      }
    }
    int shaped = 0;
    if (!customs.isEmpty()) {
      for (Pad pad : board.pads) {
        double bestOff = 0;
        Polygon bestOutline = null;
        KicadPad bestPad = null;
        for (KicadPad kp : customs.getOrDefault(keyOf(pad.name, refs), List.of())) {
          // (as placed and mirrored: the one whose hull is the DSN's)
          for (Polygon outline : kp.outlines) {
            double off =
                Geo.symDifference(outline.convexHull(), pad.shape).getArea()
                    / Math.max(pad.shape.getArea(), 1e-9);
            if (off < 0.05 && (bestOutline == null || off < bestOff)) {
              bestOff = off;
              bestOutline = outline;
              bestPad = kp;
            }
          }
        }
        if (bestOutline != null && bestOutline.getArea() < pad.shape.getArea() * 0.98) {
          pad.shape = bestOutline;
          pad.anchor = new double[] {bestPad.x, bestPad.y};
          shaped++;
        } else if (bestOutline != null && CUSTOM_HELD && short_(pad.shape, bestOutline)) {
          pad.shape = bestOutline; // (its copper is its hull: traces join it where they did, at its middle)
          shaped++;
        }
      }
    }
    if (shaped > 0) {
      said.add("the shapes of " + shaped + " custom pads (a DSN has only their outline's hull)");
    }
    // Pads: their local clearance, and what the hole clearance asks where the ring is narrow.
    Map<Key, List<KicadPad>> found = new LinkedHashMap<>();
    for (KicadPad kp : kicad.pads) {
      found.computeIfAbsent(new Key(kp.ref, kp.number), k -> new ArrayList<>()).add(kp);
    }
    int local = 0;
    int narrow = 0;
    int masked = 0;
    for (Pad pad : board.pads) {
      List<KicadPad> mine = found.get(keyOf(pad.name, refs));
      if (mine == null || mine.isEmpty()) {
        continue;
      }
      double[] c = pad.centre();
      double cx = c[0];
      double cy = c[1];
      KicadPad kp = null;
      double best = 0;
      double unlike = 0;
      for (KicadPad p : mine) {
        double d = (p.x - cx) * (p.x - cx) + (p.y - cy) * (p.y - cy);
        if (kp != null && d > best + 1e-6) {
          continue;
        }
        // (of two pads of one number on one centre, a thermal pad and the hole in its middle, the one of this size)
        double off = mine.size() < 2 ? 0.0 : Math.abs(p.size - smallerSide(pad));
        if (kp == null || d < best - 1e-6 || off < unlike - 1e-6) {
          kp = p;
          best = d;
          unlike = off;
        }
      }
      if (best > 4.0) {
        continue;
      }
      pad.spokeAngle = kp.spokeAngle;
      double need = kp.clearance;
      double cl = rules.clearance(pad.netId); // what its class asks already
      if (kp.clearance > cl + 1e-9) {
        local++;
      }
      // Foreign copper inside a pad's solder-mask opening is bared beside it: KiCad's "solder
      // mask bridge".
      double opening = kp.mask == null ? kicad.mask : kp.mask;
      if (!kicad.maskBridgeIgnored && opening > cl - rules.margin + 1e-9) {
        masked++;
        need = Math.max(need, opening);
      }
      if (kp.drill != 0.0 && kp.plated && padHole > (kp.size - kp.drill) / 2.0 + 1e-9) {
        if (padHole - (kp.size - kp.drill) / 2.0 > cl + 1e-9) {
          narrow++;
        }
        need = Math.max(need, padHole - (kp.size - kp.drill) / 2.0);
      }
      pad.join = kp.join;
      pad.clearance = Math.max(pad.clearance, need);
      pad.override = kp.clearance; // (as given: where it is less than the class asks, the check goes by it)
    }
    if (local > 0) {
      said.add("local clearances on " + local + " pads");
    }
    if (masked > 0) {
      said.add("solder-mask openings wider than the clearance on " + masked + " pads");
    }
    // Holes where no copper of their pad is: on every layer for one without plating, else on the
    // layers it lacks.
    int holes = 0;
    Set<Integer> every = new TreeSet<>();
    for (int i = 0; i < board.layers.size(); i++) {
      every.add(i);
    }
    for (KicadPad kp : kicad.pads) {
      if (kp.hole == null) {
        continue;
      }
      if (kp.round != null) {
        design.holes.add(kp.round);
      }
      Set<Integer> has = new TreeSet<>();
      if (kp.layers.contains("*")) {
        has.addAll(every);
      } else {
        for (String l : kp.layers) {
          Integer i = on.apply(l);
          if (i != null) {
            has.add(i);
          }
        }
      }
      Set<Integer> bare = new TreeSet<>(every);
      if (kp.plated && !kp.slotBare) {
        bare.removeAll(has);
      }
      if (!bare.isEmpty()) {
        // (a local clearance of the pad holds its hole too: a mounting hole's 1.55 mm, against the
        // board's 0.15)
        Dsn.addObstacle(
            board,
            kp.hole,
            -1,
            bare.equals(every) ? null : bare,
            Math.max(padHole, kp.clearance),
            true);
        holes++;
      }
    }
    List<String> kept = new ArrayList<>();
    if (rules.viaClearance != 0.0) {
      kept.add("vias");
    }
    if (narrow > 0) {
      kept.add(narrow + " pads with a narrow ring");
    }
    if (holes > 0) {
      kept.add(holes + " holes");
    }
    if (!kept.isEmpty() && Math.max(hole, padHole) > 0) {
      said.add(
          "the hole clearance, " + Num.g(Math.max(hole, padHole)) + " mm, kept from " + String.join(", ", kept));
    } else if (holes > 0) {
      said.add(holes + " holes kept clear");
    }
    // Copper that is not a pad: its net is that of the pads it touches. One that joins two nets is
    // of no net to KiCad. In a footprint that declares a net tie KiCad lets the tied nets touch it:
    // the pads are cut out of it and every trace keeps clear of the rest (the check lets the tied
    // nets touch it). Else it is measured whole, against the traces of its pads' nets too: a solder
    // jumper's bridge, which reaches into its two pads (ulx3s RP1 to RP3; T27), stays whole, and a
    // trace or teardrop that lands on such a pad keeps clear of the part inside the pad as well.
    List<Pad> pads = new ArrayList<>(board.pads);
    List<Polygon> padShapes = new ArrayList<>();
    for (Pad p : pads) {
      padShapes.add(p.shape);
    }
    Spatial.Tree tree = pads.isEmpty() ? null : new Spatial.Tree(padShapes);
    int drawn = 0;
    for (Copper cu : kicad.copper) {
      Geometry shape = cu.shape();
      Integer i = on.apply(cu.layer());
      if (i == null) {
        continue;
      }
      List<Pad> touched = new ArrayList<>();
      if (tree != null) {
        for (int j : tree.intersects(shape)) {
          if (pads.get(j).layers == null || pads.get(j).layers.contains(i)) {
            touched.add(pads.get(j));
          }
        }
      }
      Set<Integer> nets = new LinkedHashSet<>();
      for (Pad p : touched) {
        nets.add(p.netId);
      }
      boolean tie = nets.size() > 1 && (cu.tie() || !TIE_DECLARED);
      if (tie && TIE_HOLES && board.rules.holeClearance > 0.0) {
        // (the whole of it, the part inside its pads too: grown so that a via whose copper stays out has its hole
        // the hole clearance off, as for the pads a rule keeps vias off)
        double grow = board.rules.holeClearance - narrowestRing(board.rules);
        Geometry off = Math.abs(grow) < 1e-9 ? shape : Geo.buffer(shape, grow);
        if (!off.isEmpty()) {
          board.viaOffPads.add(off);
        }
      }
      if (tie) {
        List<Geometry> ts = new ArrayList<>();
        for (Pad p : touched) {
          ts.add(p.shape);
        }
        shape = Geo.difference(shape, Geo.union(ts));
        if (shape.isEmpty()) {
          continue;
        }
      }
      int net = nets.size() == 1 ? nets.iterator().next() : -1;
      int at = board.obstacles.size();
      Dsn.addObstacle(board, shape, net, Set.of(i), 0.0, true);
      if (tie) {
        for (Obstacle o : board.obstacles.subList(at, board.obstacles.size())) {
          o.tied = Set.copyOf(nets);
        }
      }
      drawn++;
    }
    if (drawn > 0) {
      said.add(drawn + " texts and drawings on copper");
    }
    // Solder mask left open on purpose (drawn on a mask layer, or a pad of mask only): a trace of
    // another net there would be bared beside what is there (KiCad's "solder mask bridge").
    // Copper of the one net it already bares may.
    int opened = 0;
    double leastAsked = kicad.openings.isEmpty() ? 0.0 : leastRuled(kicad);
    for (Opening op : kicad.openings) {
      Geometry shape = op.shape();
      Integer i = on.apply(op.layer());
      if (i == null || shape.isEmpty()) {
        continue;
      }
      if (op.widened() && kicad.mask > 0) {
        shape = Geo.buffer(shape, kicad.mask);
      }
      Set<Integer> nets = new LinkedHashSet<>();
      List<Geometry> held = new ArrayList<>(); // (where the pads in it keep copper of other nets out themselves)
      if (tree != null) {
        for (int j : tree.intersects(shape)) {
          Pad p = pads.get(j);
          if (p.layers == null || p.layers.contains(i)) {
            nets.add(p.netId);
            double c = Math.min(leastAsked, rules.clearance(p.netId) - rules.margin);
            held.add(Geo.buffer(p.shape, p.override > 0 ? Math.min(c, p.override) : c));
          }
        }
      }
      if (nets.size() > 1) {
        continue;
      }
      int net = !nets.isEmpty() ? nets.iterator().next() : -1;
      // T119: an opening drawn over a pad and a little larger than it asks nothing more than the pad does: a trace has to
      // stay out of the opening, not the clearance away from it. Taken as copper of the pad's net it shut the pins
      // beside it in, in a row at 0.5 mm (110 pads of two connectors, each with an opening 0.055 mm larger).
      if (net >= 0 && Geo.union(held).covers(shape)) {
        continue;
      }
      Dsn.addObstacle(board, shape, net, Set.of(i), 0.0, net >= 0);
      opened++;
    }
    if (opened > 0) {
      said.add(opened + " openings in the solder mask");
    }
    board.margin = new ArrayList<>(kicad.margin);
    String custom = locals(design, kicad, on);
    if (!custom.isEmpty()) {
      said.add(custom);
    }
    String paired = pairs(design, kicad);
    if (!paired.isEmpty()) {
      said.add(paired);
    }
    List<Zone> own = new ArrayList<>();
    for (int k = 0; k < board.pours.size(); k++) {
      Pour pour = board.pours.get(k);
      Zone zone = zoneOf(pour, design, kicad, on);
      own.add(zone);
      if (zone != null && zone.fill() != null) {
        // (the holes drawn in the zone, which a DSN does not have: no fill there)
        Geometry holed = Geo.difference(shell(zone.outline()), zone.outline());
        Geometry left = holed.isEmpty() ? pour.outline() : Geo.difference(pour.outline(), holed);
        board.pours.set(k, new Pour(pour.net(), pour.layer(), left, zone.fill()));
      }
    }
    board.loosePours.replaceAll(pour -> { // (how it is filled, for a pour of a single pad as well)
      Zone zone = zoneOf(pour, design, kicad, on);
      return zone != null && zone.fill() != null ? new Pour(pour.net(), pour.layer(), pour.outline(), zone.fill()) : pour;
    });
    // A pour whose fill has rounded corners has no copper in the corners of its outline
    // (plan.Fanout).
    for (int k = 0; k < board.pours.size(); k++) {
      Pour pour = board.pours.get(k);
      for (Rounded rd : kicad.rounded) {
        Integer layer = on.apply(rd.layer());
        Integer netId = design.netIds.get(rd.net());
        if (layer != null
            && layer == pour.layer()
            && netId != null
            && netId == pour.net()
            && Geo.symDifference(rd.outline(), pour.outline()).getArea()
                < 0.01 * pour.outline().getArea()) {
          Geometry smooth = smoothed(pour.outline(), rd.radius(), rd.chamfered());
          if (!smooth.isEmpty()) {
            board.pours.set(k, pour.within(smooth));
          }
          break;
        }
      }
    }
    // (where a rule area keeps the fill out: T38's estimate of the fill takes it out, plan.Planes)
    for (Copper cu : kicad.noFill) {
      for (int i = 0; i < board.layers.size(); i++) {
        if (cu.layer().equals("*.Cu") || Integer.valueOf(i).equals(on.apply(cu.layer()))) {
          board.noFill.add(new Pour(-1, i, cu.shape()));
        }
      }
    }
    int overlaid = overlaid(design, kicad, on, own);
    if (overlaid > 0) {
      said.add(overlaid + " planes without the area a zone of higher priority takes from them");
    }
    return String.join(", ", said);
  }

  /** The clearance to the board's edge: the project's, or what the custom rules ask in its place. */
  public static double edge(Design design, double base, java.util.function.Consumer<String> say) {
    if (design.limits == null || !design.limits.hasEdge()) {
      return base;
    }
    List<String> said = new ArrayList<>();
    int had = design.kicadProblems.size();
    double e = kept(design, said, "clearance to the board's edge", design.limits.edge(base), base);
    said.forEach(say);
    for (String p : design.kicadProblems.subList(had, design.kicadProblems.size())) {
      say.accept("WARNING: " + p); // (the others have been said)
    }
    return e;
  }

  /** Takes what the rules ask of something the router has one value for: the most, and says what is kept. */
  static double kept(Design design, List<String> said, String what, Limits.Asked asked, double base) {
    if (asked.rules().isEmpty()) {
      return asked.most();
    }
    String by = (asked.rules().size() == 1 ? "custom rule " : "custom rules ") + String.join(", ", asked.rules().stream().map(n -> "'" + n + "'").toList());
    if (asked.varies() && asked.most() > base + 1e-9) {
      design.kicadProblems.add(
          "the " + what + " is " + Num.g(asked.most()) + " mm on the whole board: the router has one value for it, and "
              + by + (asked.rules().size() == 1 ? " asks" : " ask") + " that much for a part of it");
    } else {
      said.add(
          "the " + what + ", " + Num.g(asked.most()) + " mm"
              + (asked.varies() ? " (" + by + " would let it be less for a part of the board)" : ", by " + by));
    }
    return asked.most();
  }

  /** The smallest clearance a custom rule gives, wherever it holds (rules that cannot be read give none); infinite without one. */
  private static double leastRuled(KicadBoard kicad) {
    double least = Double.POSITIVE_INFINITY;
    if (kicad.dru != null) {
      try {
        for (Dru.Rule r : Dru.parse(kicad.dru)) {
          Dru.Limits c = r.constraints().get("clearance");
          if (c != null && !Double.isNaN(c.min())) {
            least = Math.min(least, c.min());
          }
        }
      } catch (RuntimeException e) {
        // (said where the rules are applied)
      }
    }
    return Math.max(0.0, least);
  }

  /** The nets' vias at least as large as the custom rules ask ({@link Limits#via}), in place of the board's minimums. */
  private static void viaSizes(Design design, Map<String, Double> r, Limits limits, List<String> said) {
    if (!limits.has(Limits.DRILL) && !limits.has(Limits.RING) && !limits.has(Limits.VIA)) {
      return;
    }
    Rules rules = design.board.rules;
    Map<List<Double>, List<Integer>> sizes = new LinkedHashMap<>(); // of the nets with the default via
    Set<String> by = new LinkedHashSet<>();
    Set<String> over = new LinkedHashSet<>();
    int grown = 0;
    for (int net : design.board.netNames.keySet()) {
      double d0 = rules.viaDiameter(net);
      double h0 = rules.viaDrill(net);
      Limits.Asked drill = limits.via(Limits.DRILL, net, r.getOrDefault("min_drill", 0.0));
      Limits.Asked ring = limits.via(Limits.RING, net, r.getOrDefault("via_annulus", 0.0));
      Limits.Asked least = limits.via(Limits.VIA, net, r.getOrDefault("via_diameter", 0.0));
      double h = Math.max(h0, drill.most());
      double d = Math.max(d0 + h - h0, Math.max(h + 2.0 * ring.most(), least.most()));
      if (d > d0 + 1e-9 || h > h0 + 1e-9) {
        grown++;
        by.addAll(drill.rules());
        by.addAll(ring.rules());
        by.addAll(least.rules());
      } else {
        d = d0;
        h = h0;
      }
      over.addAll(limits.over(net, d, h));
      if (rules.netVia.containsKey(net)) {
        rules.netVia.put(net, new double[] {d, h});
      } else {
        sizes.computeIfAbsent(List.of(d, h), k -> new ArrayList<>()).add(net);
      }
    }
    if (!over.isEmpty()) {
      design.kicadProblems.add("the vias are larger than custom rules " + String.join(", ", over) + " let them be: check the result with KiCad");
    }
    if (grown == 0) {
      return;
    }
    // the size most of them have is the default; the others' is their own
    List<Double> most = null;
    for (var e : sizes.entrySet()) {
      if (most == null || e.getValue().size() > sizes.get(most).size()) {
        most = e.getKey();
      }
    }
    for (var e : sizes.entrySet()) {
      for (int net : e.getKey().equals(most) ? List.<Integer>of() : e.getValue()) {
        rules.netVia.put(net, new double[] {e.getKey().get(0), e.getKey().get(1)});
        design.netViaPadstack.put(net, design.viaPadstack); // (the writer names it by its size)
      }
    }
    if (most != null && (most.get(0) != rules.viaDiameter || most.get(1) != rules.viaDrill)) {
      rules.viaDiameter = most.get(0);
      rules.viaDrill = most.get(1);
      design.viaShapes = new ArrayList<>();
      design.viaPadstack =
          "Via[0-" + (design.board.layers.size() - 1) + "]_" + Num.roundToLong(most.get(0) * 1000) + ":" + Num.roundToLong(most.get(1) * 1000) + "_um";
    }
    said.add("vias of " + rules.viasNote() + " mm, by custom rules (" + String.join(", ", by) + ")");
  }

  /** The zone a pour was read from: of its net, on its layer, with its outline (null: none). */
  private static Zone zoneOf(
      Pour pour, Design design, KicadBoard kicad, java.util.function.Function<String, Integer> on) {
    for (Zone z : kicad.zones) {
      Integer layer = on.apply(z.layer());
      Integer net = design.netIds.get(z.net());
      if (layer != null
          && layer == pour.layer()
          && net != null
          && net == pour.net()
          && Geo.symDifference(shell(z.outline()), pour.outline()).getArea()
              < 0.01 * pour.outline().getArea()) {
        return z;
      }
    }
    return null;
  }

  /**
   * Takes out of each pour what zones of other nets and a higher priority cover on its layer, and
   * the clearance round them: KiCad fills the zone of higher priority there and keeps the other
   * clear of it, while the DSN gives both outlines whole and no priority. A via put there for the
   * lower one would stand in the other net's zone and join nothing ({@code plan.Fanout}, {@code
   * plan.Dogbone}); a pad there is not joined by its plane. {@code own}: each pour's zone ({@link
   * #zoneOf}; a pour with none is left as it is). Zones of equal priority are left alone (KiCad
   * reports those as an error), and teardrops, which lie on a pad and its trace. Returns how many
   * pours lost area; one with nothing left is dropped (its net stays a plane net).
   */
  private static int overlaid(
      Design design,
      KicadBoard kicad,
      java.util.function.Function<String, Integer> on,
      List<Zone> own) {
    Board board = design.board;
    Rules rules = board.rules;
    int changed = 0;
    List<Pour> pours = new ArrayList<>();
    for (int k = 0; k < board.pours.size(); k++) {
      Pour pour = board.pours.get(k);
      Zone mine = own.get(k);
      List<Geometry> over = new ArrayList<>();
      if (mine != null) {
        for (Zone z : kicad.zones) {
          Integer layer = on.apply(z.layer());
          Integer net = design.netIds.get(z.net());
          if (layer == null
              || layer != pour.layer()
              || z.teardrop()
              || (net != null && net == pour.net())
              || z.priority() <= mine.priority()
              || !z.outline().intersects(pour.outline())) {
            continue;
          }
          double gap =
              Math.max(
                  Math.max(mine.clearance(), z.clearance()),
                  Math.max(rules.clearance(pour.net()), rules.clearance(net != null ? net : -1)));
          over.add(Geo.buffer(z.outline(), gap));
        }
      }
      if (over.isEmpty()) {
        pours.add(pour);
        continue;
      }
      changed++;
      Geometry left = Geo.difference(pour.outline(), Geo.union(over));
      if (!left.isEmpty()) {
        pours.add(pour.within(left));
      }
    }
    if (changed > 0) {
      board.pours = pours;
    }
    return changed;
  }

  // -- custom rules -------------------------------------------------------------------

  /**
   * T98 ({@code -Dwe.areaEdge=false} turns it off): the areas of the custom rules as KiCad asks for them. {@code intersectsArea} and
   * {@code intersectsCourtyard} do not take an item that only just reaches in: KiCad makes the outline smaller first, a
   * rule area by {@link #AREA_WITHIN}, a courtyard by {@link #YARD_WITHIN} (measured with KiCad 10.0.9, tracks and vias at
   * graded depths). Without it a trace that reaches less than that into a courtyard with a smaller clearance is held to the
   * smaller one here and to its class's by KiCad.
   */
  static final boolean AREA_EDGE = !"false".equals(System.getProperty("we.areaEdge"));

  /** mm: how far into a rule area an item must reach to be in it, for KiCad. */
  public static final double AREA_WITHIN = 0.0005;

  /** mm: how far into a part's courtyard an item must reach to be in it, for KiCad. */
  public static final double YARD_WITHIN = 0.005;

  /** {@code shape} made smaller by {@code by} all round, its corners kept (as it is where nothing would be left). */
  public static Geometry within(Geometry shape, double by) {
    Geometry in = org.locationtech.jts.operation.buffer.BufferOp.bufferOp(shape, -by,
        new org.locationtech.jts.operation.buffer.BufferParameters(8, org.locationtech.jts.operation.buffer.BufferParameters.CAP_ROUND,
            org.locationtech.jts.operation.buffer.BufferParameters.JOIN_MITRE, 5.0));
    return in.isEmpty() ? shape : in;
  }

  /**
   * The custom rules ({@code .kicad_dru}) and the courtyards, as {@link Locals} on the board's
   * rules (none: left null). Returns what was taken, or "". Each rule the router does not keep to is
   * a warning ({@link Design#kicadProblems}).
   */
  static String locals(
      Design design,
      KicadBoard kicad,
      java.util.function.Function<String, Integer> on) {
    Board board = design.board;
    Rules rules = board.rules;
    if (kicad.dru == null && kicad.courtyards.isEmpty()) {
      return "";
    }
    Locals l = named(design, kicad, on);
    l.courtyards.putAll(kicad.courtyards);
    List<String> used = new ArrayList<>();
    Map<Dru.Rule, Locals.Cond> viaRules = Map.of();
    if (kicad.dru != null) {
      List<Dru.Rule> raw;
      try {
        raw = Dru.parse(kicad.dru);
      } catch (RuntimeException e) {
        design.kicadProblems.add("the custom rules could not be read, and none is used: " + e.getMessage());
        raw = List.of();
      }
      // (T123: a distance between a via's hole and a pad whatever their nets: the pads it holds for keep vias off)
      Map<Dru.Rule, Locals.Cond> offPads = new LinkedHashMap<>();
      for (Dru.Rule r : raw) {
        Dru.Limits hole = r.constraints().get(HOLE_PHYSICAL);
        if (VIA_OFF_PADS && hole != null && hole.min() > 0.0 && !r.severity().equals("ignore") && kicad.holeIgnored) {
          // (the board's own check does not look at holes at all: what it lets pass, the router does not forbid itself)
          l.notes.add("rule '" + r.name() + "' (" + HOLE_PHYSICAL + ") is not kept: the project sets the hole clearance to be ignored");
        } else if (VIA_OFF_PADS && hole != null && hole.min() > 0.0 && !r.severity().equals("ignore")) {
          try {
            offPads.put(r, compile(Dru.parseCondition(r.condition()), l, kicad, on, board));
          } catch (to.etc.rr.board.BadInput e) {
            throw e;
          } catch (IllegalArgumentException e) {
            // (not understood: named with the rules the router does not keep to)
          }
        }
      }
      viaRules = offPads;
      design.kicadProblems.addAll(notTaken(raw, offPads.keySet()));
      for (Dru.Rule r : raw) {
        Dru.Limits angle = r.constraints().get(Dru.ANGLE);
        if (angle != null && angle.min() > 0.0 && !r.severity().equals("ignore") && !kicad.angleIgnored) {
          design.angleRules.add(r.name());
        }
      }
      for (Dru.Rule r : raw) {
        Dru.Limits clearance = r.constraints().get("clearance");
        Dru.Limits width = r.constraints().get("track_width");
        if (clearance == null && width == null) {
          continue; // nothing the router keeps to
        }
        for (String u : r.unitless()) {
          l.notes.add("rule '" + r.name() + "': " + u + " has no unit, so KiCad ignores it too");
        }
        if (r.severity().equals("ignore")) {
          l.notes.add("rule '" + r.name() + "' is set to be ignored");
          continue;
        }
        Locals.Cond cond;
        String unknown;
        Dru.Expr parsed;
        try {
          Dru.Expr e = Dru.parseCondition(r.condition());
          // (T123: "narrower than this is an error" is a least width of that; not beside a clearance, which the
          // term would then no longer bound, nor beside another thing asked of the width)
          double floor = width == null || clearance != null || Double.isNaN(width.min()) ? Double.NaN : Dru.widthFloor(e);
          if (!Double.isNaN(floor) && !Dru.unknown(Dru.withoutWidthFloor(e)).contains("Width")) {
            e = Dru.withoutWidthFloor(e);
            width = new Dru.Limits(Math.min(width.min(), floor), width.opt(), width.max());
          }
          unknown = Dru.unknown(e);
          cond = compile(e, l, kicad, on, board);
          parsed = e;
        } catch (to.etc.rr.board.BadInput e) { // (too many areas: not one rule left out, the board refused)
          throw e;
        } catch (IllegalArgumentException e) {
          design.kicadProblems.add(
              "custom rule '" + r.name() + "' (" + String.join(", ", r.constraints().keySet()) + ") is not used: " + e.getMessage());
          continue;
        }
        Set<Integer> layers = layersOf(r, l);
        double c = clearance == null ? Double.NaN : clearance.min();
        double[] w =
            width == null
                ? new double[] {Double.NaN, Double.NaN, Double.NaN}
                : new double[] {width.min(), width.opt(), width.max()};
        Locals.Rule rule = new Locals.Rule(r.name(), cond, layers, c, w[0], w[1], w[2]);
        if (Double.isNaN(c) && !rule.width()) {
          continue;
        }
        beside(r.name(), rule, parsed, layers, rules, l, kicad, on, board);
        l.rules.add(rule);
        used.add(r.name());
        if (!unknown.isEmpty()) {
          design.kicadProblems.add(
              "custom rule '" + r.name() + "': " + unknown
                  + (Double.isNaN(c) ? "" : "; its clearance of " + Num.g(c) + " mm is kept wherever it may hold, where it is the larger")
                  + (rule.width() ? "; its track width is not used where that decides" : ""));
        }
        if (rule.width() && !holdsSomewhere(rule, l, design)) {
          design.kicadProblems.add("custom rule '" + r.name() + "' (track_width) holds for no net of this board as the router reads it");
        }
      }
    }
    List<String> shut = kicad.dru == null ? List.of() : closed(design, l, kicad, on);
    l.prepare(reach(rules, l));
    rules.locals = l;
    List<String> out = new ArrayList<>();
    out.addAll(shut);
    for (var h : viaRules.entrySet()) {
      int n = viasOffPads(design, l, h.getKey(), h.getValue());
      if (n > 0) {
        out.add("vias kept " + Num.g(h.getKey().constraints().get(HOLE_PHYSICAL).min()) + " mm with their holes from " + n
            + " pads, those of their own net too (custom rule '" + h.getKey().name() + "')");
      } else {
        design.kicadProblems.add("custom rule '" + h.getKey().name() + "' (" + HOLE_PHYSICAL + ") holds for no via and pad of this board as the router reads it");
      }
    }
    if (!used.isEmpty()) {
      out.add(used.size() + " custom rules for clearances and track widths (" + String.join(", ", used) + ")");
    }
    for (String n : l.notes) {
      out.add(n);
    }
    return String.join(", ", out);
  }

  /**
   * T123, on ({@code -Dwe.slotBare=false} off): a slot with plating that is longer than its pad's copper, on a pad
   * without a net (a switch's mounting slot drawn as a plated pad smaller than its hole), is kept clear of as a hole
   * is. A pad's hole was kept clear of through its pad, by what the ring lacks of the hole clearance, which goes by
   * the slot's smaller side: a track passed the slot's ends at 0.05 mm where 0.2 is asked.
   */
  static final boolean SLOT_BARE = !"false".equals(System.getProperty("we.slotBare"));

  /** Whether a pad of the board file has no net. */
  private static boolean netless(List<Object> item) {
    List<Object> net = child(item, "net");
    if (net == null || net.size() < 2) {
      return true;
    }
    String last = Dsn.str(net.get(net.size() - 1));
    return last.isEmpty() || (net.size() == 2 && last.equals("0"));
  }

  /** The constraint of a distance between a hole and other copper whatever the nets. */
  static final String HOLE_PHYSICAL = "physical_hole_clearance";

  /**
   * T123, on ({@code -Dwe.viaOffPads=false} off): a custom rule that asks a distance between a via's hole and a pad
   * whatever their nets ({@code physical_hole_clearance}, "no via in or against a surface-mount pad") is kept. The
   * router's own distances are between copper of different nets, so a via of a pad's own net stood on the pad or
   * against it (a pad's via to its plane, a via inside a large pad), and the board's own check called each an error.
   * Not where the project sets the hole clearance to be ignored ({@link #SEVERITY}): KiCad reports this rule under that
   * check, so the board's own check lets every such via pass, and a ball grid could not be left by vias between its
   * balls if the router kept it.
   */
  static final boolean VIA_OFF_PADS = !"false".equals(System.getProperty("we.viaOffPads"));

  /**
   * The pads rule {@code r} keeps vias off, added to {@link Board#viaOffPads}; returns how many. A pad counts where the
   * rule's condition may hold for a via of a net no rule names and the pad, on a layer of the pad; of the pad's kind the
   * condition names ({@code Pad_Type == 'SMD'}: not those with a hole). Each is grown by the distance less the
   * narrowest ring of the board's vias, so that a via whose copper stays out of it has its hole the distance off.
   */
  private static int viasOffPads(Design design, Locals l, Dru.Rule r, Locals.Cond cond) {
    Board board = design.board;
    Rules rules = board.rules;
    double grow = r.constraints().get(HOLE_PHYSICAL).min() - narrowestRing(rules);
    boolean smd = r.condition().matches("(?s).*Pad_Type\\s*==\\s*'SMD'.*");
    boolean holed = r.condition().matches("(?s).*Pad_Type\\s*==\\s*'Through-hole'.*");
    int n = 0;
    for (Pad pad : board.pads) {
      boolean through = pad.drill > 0.0 || (pad.layers == null ? board.layers.size() : pad.layers.size()) > 1;
      if (pad.isVia || (smd && through) || (holed && !through)) {
        continue;
      }
      boolean holds = false;
      for (int layer = 0; layer < board.layers.size() && !holds; layer++) {
        if (pad.layers != null && !pad.layers.contains(layer)) {
          continue;
        }
        Locals.Side via = new Locals.Side(Locals.NEUTRAL, Locals.VIA, layer, 0L, 0L, -1L);
        Locals.Side it = Rules.side(pad.netId, Locals.PAD, layer, rules.maskOf(pad.shape, layer));
        holds = cond.eval(l, via, it) != 0 || cond.eval(l, it, via) != 0;
      }
      if (holds) {
        Geometry g = Math.abs(grow) < 1e-9 ? pad.shape : Geo.buffer(pad.shape, grow);
        if (!g.isEmpty()) {
          board.viaOffPads.add(g);
          n++;
        }
      }
    }
    return n;
  }

  /**
   * The rules that forbid tracks ({@code disallow track}): the layers they close to a net's traces
   * ({@link Rules#netClosed}). Kept where the rule holds for a net's traces wherever they are on the
   * layer; one that holds only in places, or forbids more than tracks, is named as not kept to, as
   * far as it is not. Returns what was taken, a line a rule.
   */
  private static List<String> closed(Design design, Locals l, KicadBoard kicad, java.util.function.Function<String, Integer> on) {
    List<Dru.Rule> raw;
    try {
      raw = Dru.parse(kicad.dru);
    } catch (RuntimeException e) {
      return List.of(); // (said with the other rules)
    }
    List<String> out = new ArrayList<>();
    Board board = design.board;
    for (Dru.Rule r : raw) {
      if (!r.flags().contains(NO_TRACKS) || r.severity().equals("ignore")) {
        continue;
      }
      Locals.Cond cond;
      try {
        // (conditions on areas get no area of the routing's for this: they are seen here only as "perhaps")
        cond = compile(Dru.parseCondition(r.condition()), named(design, kicad, on), kicad, on, board);
      } catch (to.etc.rr.board.BadInput e) {
        throw e;
      } catch (IllegalArgumentException e) {
        design.kicadProblems.add("custom rule '" + r.name() + "' (disallow) is not used: " + e.getMessage());
        continue;
      }
      Set<Integer> layers = layersOf(r, l);
      Set<Integer> nets = new TreeSet<>();
      Set<String> names = new java.util.LinkedHashSet<>();
      boolean partly = false;
      for (int layer = 0; layer < board.layers.size(); layer++) {
        if (layers != null && !layers.contains(layer)) {
          continue;
        }
        for (int net : board.netNames.keySet()) {
          int v = cond.eval(l, new Locals.Side(net, Locals.TRACK, layer, 0L, 0L, -1L), Locals.NONE);
          if (v == 1) {
            board.rules.netClosed.computeIfAbsent(net, k -> new TreeSet<>()).add(layer);
            nets.add(net);
            names.add(l.layerNames.get(layer));
          } else if (v != 0) {
            partly = true;
          }
        }
      }
      if (!nets.isEmpty()) {
        out.add("no traces of " + nets.size() + (nets.size() == 1 ? " net" : " nets") + " on " + String.join(", ", names)
            + " (custom rule '" + r.name() + "')");
      }
      if (partly) {
        design.kicadProblems.add("custom rule '" + r.name()
            + "' (disallow track) holds in places the router does not tell apart, and is not kept to there: check the result with KiCad");
      } else if (nets.isEmpty()) {
        design.kicadProblems.add("custom rule '" + r.name() + "' (disallow track) holds for no net of this board as the router reads it");
      }
    }
    return out;
  }

  private static final String NO_TRACKS = Dru.DISALLOW + " track";

  /** Whether all a rule's {@code disallow} forbids is tracks, which {@link #closed} takes. */
  private static boolean tracksOnly(Dru.Rule r) {
    return r.flags().stream().filter(f -> f.startsWith(Dru.DISALLOW + " ")).allMatch(NO_TRACKS::equals) && r.flags().contains(NO_TRACKS);
  }

  /** Rules' own view of the board's nets and layers, with no area or rule in it yet. */
  private static Locals named(Design design, KicadBoard kicad, java.util.function.Function<String, Integer> on) {
    Board board = design.board;
    Locals l = new Locals();
    l.netClass.putAll(board.rules.netClass);
    l.netNames = board.netNames;
    Map<Integer, String> canonical = new LinkedHashMap<>();
    for (var e : kicad.layerNames.entrySet()) {
      Integer i = on.apply(e.getKey());
      if (i != null) {
        canonical.put(i, e.getKey());
      }
    }
    for (int i = 0; i < board.layers.size(); i++) {
      l.layerNames.add(canonical.getOrDefault(i, board.layers.get(i)));
    }
    return l;
  }

  /** The layers a rule holds on (null: every one). */
  static Set<Integer> layersOf(Dru.Rule r, Locals l) {
    if (r.layers() == null) {
      return null;
    }
    Set<Integer> layers = new TreeSet<>();
    for (String name : r.layers()) {
      for (int i = 0; i < l.layerNames.size(); i++) {
        boolean outer = i == 0 || i == l.layerNames.size() - 1;
        if (name.equals("outer") ? outer : name.equals("inner") ? !outer : Dru.matches(name, l.layerNames.get(i))) {
          layers.add(i);
        }
      }
    }
    return layers;
  }

  /**
   * What the custom rules ask of the edge, the holes and the vias (null: nothing). Its areas are its
   * own: they are not the routing's, which has room for so many.
   */
  private static Limits limits(Design design, KicadBoard kicad, java.util.function.Function<String, Integer> on) {
    if (kicad.dru == null) {
      return null;
    }
    List<Dru.Rule> raw;
    try {
      raw = Dru.parse(kicad.dru);
    } catch (RuntimeException e) {
      return null; // (said with the local rules)
    }
    Locals l = named(design, kicad, on);
    return Limits.of(design.board, l, raw, e -> compile(e, l, kicad, on, design.board));
  }

  /** The constraints the router keeps to: {@link #locals}, {@link #pairs}. */
  private static final Set<String> TAKEN = Set.of("clearance", "track_width", "diff_pair_gap");

  /** Constraints on what no routing changes: the silkscreen, texts, where the parts stand. */
  private static final Set<String> NOT_ROUTING =
      Set.of("silk_clearance", "text_height", "text_thickness", "courtyard_clearance");

  /** How many rules a warning names. */
  private static final int NAMED = 8;

  /**
   * What the rules ask that the router does not keep to, a line for each kind of constraint with the
   * rules that have it. (A rule set to be ignored asks nothing.)
   */
  static List<String> notTaken(List<Dru.Rule> rules, Set<Dru.Rule> viaRules) {
    Map<String, List<String>> by = new LinkedHashMap<>();
    for (Dru.Rule r : rules) {
      if (r.severity().equals("ignore")) {
        continue;
      }
      for (String kind : r.constraints().keySet()) {
        boolean pair = kind.equals("skew") && r.flags().contains(WITHIN) || kind.equals(Dru.DISALLOW) && tracksOnly(r);
        boolean vias = kind.equals(HOLE_PHYSICAL) && viaRules.contains(r);
        if (!TAKEN.contains(kind) && !Limits.KINDS.contains(kind) && !NOT_ROUTING.contains(kind) && !pair && !vias) {
          by.computeIfAbsent(kind, k -> new ArrayList<>()).add("'" + r.name() + "'");
        }
      }
    }
    List<String> out = new ArrayList<>();
    for (var e : by.entrySet()) {
      List<String> names = e.getValue();
      int more = names.size() - NAMED;
      out.add(
          "the router does not keep to " + e.getKey() + ", which custom rule" + (names.size() == 1 ? " " : "s ")
              + String.join(", ", more > 0 ? names.subList(0, NAMED) : names)
              + (more > 0 ? " and " + more + " more" : "")
              + (names.size() == 1 ? " asks" : " ask") + ": check the result with KiCad");
    }
    return out;
  }

  /** Whether the rule may hold for a trace of some net on some layer, whatever areas it is in. */
  private static boolean holdsSomewhere(Locals.Rule rule, Locals l, Design design) {
    for (int net : design.board.netNames.keySet()) {
      for (int layer = 0; layer < l.layerNames.size(); layer++) {
        if (rule.on(layer) && rule.cond().eval(l, new Locals.Side(net, Locals.TRACK, layer, 0L, 0L, -1L), Locals.NONE) != 0) {
          return true;
        }
      }
    }
    return false;
  }

  // -- differential pairs ---------------------------------------------------------------

  /** The word that makes a {@code skew} constraint one between the two nets of a pair. */
  static final String WITHIN = "skew within_diff_pairs";

  /**
   * Puts on the board's differential pairs ({@link Pair}) what the project and the custom rules
   * ask of them: the gap and the width of their net class ({@code diff_pair_gap}, {@code
   * diff_pair_width}; of two classes the larger), a rule's {@code diff_pair_gap} (its {@code opt},
   * else its {@code min}) for the whole board or inside the rule areas its condition names, and a
   * rule's {@code skew} limit that holds within pairs. As for the clearances, the last rule that
   * holds counts. A rule holds for a pair if its condition is true of the two traces both ways
   * round; one that depends on a courtyard or a layer cannot be told and is not used. Nothing here
   * changes the routing or the local rules. Returns what was taken, or "".
   */
  static String pairs(Design design, KicadBoard kicad) {
    Board board = design.board;
    if (board.pairs.isEmpty() && design.unpaired.isEmpty()) {
      return "";
    }
    List<String> problems = board.pairs.isEmpty() ? new ArrayList<>() : design.kicadProblems;
    record Custom(Dru.Rule rule, Dru.Expr cond, List<String> areas) {}
    List<Custom> custom = new ArrayList<>();
    if (kicad.dru != null) {
      List<Dru.Rule> raw;
      try {
        raw = Dru.parse(kicad.dru);
      } catch (RuntimeException e) {
        raw = List.of(); // (said with the local rules)
      }
      for (Dru.Rule r : raw) {
        boolean gap = r.constraints().containsKey("diff_pair_gap");
        boolean skew = r.constraints().containsKey("skew") && r.flags().contains(WITHIN);
        if ((!gap && !skew) || r.severity().equals("ignore")) {
          continue;
        }
        String unused = "custom rule '" + r.name() + "' is not used for the differential pairs: ";
        if (r.layers() != null) {
          problems.add(unused + "it holds on some layers only");
          continue;
        }
        try {
          Dru.Expr cond = Dru.parseCondition(r.condition());
          if (!Dru.unknown(cond).isEmpty()) {
            throw new IllegalArgumentException(Dru.unknown(cond));
          }
          Set<String> named = new LinkedHashSet<>();
          areasOf(cond, named);
          List<String> areas = new ArrayList<>();
          for (String name : named) {
            if (kicad.areas.stream().anyMatch(a -> a.name().equals(name))) {
              areas.add(name);
            }
          }
          custom.add(new Custom(r, cond, areas));
        } catch (IllegalArgumentException e) {
          problems.add(unused + e.getMessage());
        }
      }
    }
    Set<String> used = new LinkedHashSet<>();
    boolean classes = false;
    List<Pair> out = new ArrayList<>();
    List<Pair> all = new ArrayList<>(design.unpaired);
    all.addAll(board.pairs);
    for (Pair pair : all) {
      if (out.size() == design.unpaired.size()) { // (what is said is of the pairs that are routed)
        used.clear();
        classes = false;
      }
      String[] names = {
        board.netNames.getOrDefault(pair.p(), ""), board.netNames.getOrDefault(pair.n(), "")
      };
      String[] cls = {
        board.rules.netClass.getOrDefault(pair.p(), "Default"),
        board.rules.netClass.getOrDefault(pair.n(), "Default")
      };
      double gap = larger(pairClass(kicad, cls[0])[0], pairClass(kicad, cls[1])[0]);
      double width = larger(pairClass(kicad, cls[0])[1], pairClass(kicad, cls[1])[1]);
      classes |= !Double.isNaN(gap) || !Double.isNaN(width);
      double skew = pair.skew();
      Map<String, Double> areaGap = new LinkedHashMap<>();
      for (Custom c : custom) {
        boolean everywhere = holds(c.cond(), names, cls, Set.of());
        Dru.Limits limit = c.rule().constraints().get("skew");
        if (everywhere
            && limit != null
            && !Double.isNaN(limit.max())
            && c.rule().flags().contains(WITHIN)) {
          skew = limit.max();
          used.add(c.rule().name());
        }
        limit = c.rule().constraints().get("diff_pair_gap");
        double g =
            limit == null ? Double.NaN : Double.isNaN(limit.opt()) ? limit.min() : limit.opt();
        if (Double.isNaN(g)) {
          continue;
        }
        if (everywhere) {
          gap = g;
          areaGap.clear();
          used.add(c.rule().name());
          continue;
        }
        for (String area : c.areas()) {
          if (holds(c.cond(), names, cls, Set.of(area))) {
            areaGap.remove(area); // (the last rule that holds there, in its place)
            areaGap.put(area, g);
            used.add(c.rule().name());
          }
        }
      }
      out.add(
          new Pair(
              pair.name(),
              pair.p(),
              pair.n(),
              gap,
              width,
              skew,
              Collections.unmodifiableMap(areaGap)));
    }
    design.unpaired = new ArrayList<>(out.subList(0, design.unpaired.size()));
    out = new ArrayList<>(out.subList(design.unpaired.size(), out.size()));
    board.pairs = out;
    if (out.isEmpty()) {
      return "";
    }
    List<String> said = new ArrayList<>();
    if (classes || !used.isEmpty()) {
      List<String> from = new ArrayList<>();
      if (classes) {
        from.add("their net classes");
      }
      if (!used.isEmpty()) {
        from.add(used.size() + " custom rules (" + String.join(", ", used) + ")");
      }
      said.add(
          "what "
              + out.size()
              + " differential pairs ask (gap, width, skew limit) from "
              + String.join(" and ", from));
    }
    return String.join(", ", said);
  }

  /** The larger of two values, or the one there is (NaN: neither). */
  private static double larger(double a, double b) {
    return Double.isNaN(a) ? b : Double.isNaN(b) ? a : Math.max(a, b);
  }

  /**
   * The gap and width of a net class's pairs. A net of several classes has them written as one
   * name with commas (in the DSN): the first of them the project sets them for counts.
   */
  private static double[] pairClass(KicadBoard kicad, String cls) {
    double[] got = kicad.pairClasses.get(cls);
    if (got != null) {
      return got;
    }
    for (String part : cls.split(",")) {
      got = kicad.pairClasses.get(part.strip());
      if (got != null) {
        return got;
      }
    }
    return new double[] {Double.NaN, Double.NaN};
  }

  /** The rule areas a condition names, in its order. */
  private static void areasOf(Dru.Expr e, Set<String> into) {
    switch (e) {
      case Dru.Literal lit -> {}
      case Dru.Unknown u -> {}
      case Dru.Compare cmp -> {}
      case Dru.Not n -> areasOf(n.inner(), into);
      case Dru.And and -> {
        areasOf(and.left(), into);
        areasOf(and.right(), into);
      }
      case Dru.Or or -> {
        areasOf(or.left(), into);
        areasOf(or.right(), into);
      }
      case Dru.Call call -> {
        String what = Dru.FUNCTIONS.get(call.function().toLowerCase(java.util.Locale.ROOT));
        if (what.equals("area") || what.equals("enclosed")) {
          into.add(call.argument());
        }
      }
    }
  }

  /**
   * Whether a rule's condition is true of the two traces of a pair, either as its A with the other
   * as B, while both run inside the rule areas named {@code in} and no others.
   */
  static boolean holds(Dru.Expr cond, String[] names, String[] classes, Set<String> in) {
    return truth(cond, names, classes, in, 0) == 1 && truth(cond, names, classes, in, 1) == 1;
  }

  /** A condition for the traces of two nets, the one at {@code a} as A: 1, 0, or 2 for unknown. */
  private static int truth(Dru.Expr e, String[] names, String[] classes, Set<String> in, int a) {
    switch (e) {
      case Dru.Literal lit -> {
        return lit.value() ? 1 : 0;
      }
      case Dru.Unknown u -> {
        return 2;
      }
      case Dru.Not n -> {
        int v = truth(n.inner(), names, classes, in, a);
        return v == 2 ? 2 : 1 - v;
      }
      case Dru.And and -> {
        int u = truth(and.left(), names, classes, in, a);
        int v = truth(and.right(), names, classes, in, a);
        return u == 0 || v == 0 ? 0 : u == 1 && v == 1 ? 1 : 2;
      }
      case Dru.Or or -> {
        int u = truth(or.left(), names, classes, in, a);
        int v = truth(or.right(), names, classes, in, a);
        return u == 1 || v == 1 ? 1 : u == 0 && v == 0 ? 0 : 2;
      }
      case Dru.Call call -> {
        int side = call.side() == 'A' ? a : 1 - a;
        String what = Dru.FUNCTIONS.get(call.function().toLowerCase(java.util.Locale.ROOT));
        return switch (what) {
          case "class" -> Dru.hasClass(call.argument(), classes[side]) ? 1 : 0;
          case "area", "enclosed" -> in.contains(call.argument()) ? 1 : 0;
          case "pair" -> inPair(call.argument(), names[side]) ? 1 : 0;
          case "coupled" -> 1; // (the two of one pair)
          case "member", "plated", "never" -> 0; // (a trace is none of these)
          default -> 2; // a courtyard: where the pair runs is not known
        };
      }
      case Dru.Compare cmp -> {
        int side = cmp.side() == 'A' ? a : 1 - a;
        int v =
            switch (cmp.property().toLowerCase(java.util.Locale.ROOT)) {
              case "type" -> Dru.matches(cmp.value(), "track") ? 1 : 0;
              case "netclass" -> Dru.hasClass(cmp.value(), classes[side]) ? 1 : 0; // (as KiCad: any of its classes)
              case "netname" -> Dru.matches(cmp.value(), names[side]) ? 1 : 0;
              default -> 2; // a layer
            };
        return v == 2 ? 2 : cmp.equal() ? v : 1 - v;
      }
    }
  }

  /**
   * How far copper may reach towards an item, beyond which it cannot meet it: the largest clearance
   * any rule asks (a margin's worth more), and a trace of the default width.
   */
  public static double reach(Rules rules, Locals l) {
    double c = rules.widestClearance();
    for (Locals.Rule r : l.rules) {
      if (!Double.isNaN(r.clearance())) {
        c = Math.max(c, r.clearance());
      }
    }
    return c + 0.02 + rules.traceWidth;
  }

  /** Whether the pair a net of this name is of is called {@code pattern}: its name up to the side, the underscore before it or not. */
  static boolean inPair(String pattern, String net) {
    int at = Pair.side(net);
    if (at < 0) {
      return false;
    }
    String base = net.substring(0, at);
    return Dru.matches(pattern, base) || (base.endsWith("_") && Dru.matches(pattern, base.substring(0, base.length() - 1)));
  }

  /**
   * The pads of the parts called {@code pattern} (a reference, or as KiCad has it a library name where there is a colon in
   * it: {@code Library:Foot*}), as areas of the rules, one for each set of layers they are on: the bits. (What is asked of them is asked of pads only.)
   */
  private static long padsOf(String pattern, Locals l, Board board, KicadBoard kicad) {
    Map<Set<Integer>, List<Geometry>> by = new LinkedHashMap<>();
    Set<String> refs = new HashSet<>(); // (the references but for those with _N: REF_1 is then the second REF)
    for (Pad p : board.pads) {
      String ref = keyOf(p.name).ref();
      int u = ref.lastIndexOf('_');
      if (!(u > 0 && ref.substring(u + 1).matches("\\d+"))) {
        refs.add(ref);
      }
    }
    for (Pad p : board.pads) {
      String ref = keyOf(p.name, refs).ref();
      if (Dru.matches(pattern, keyOf(p.name).ref())
          || Dru.matches(pattern, ref)
          || (pattern.contains(":") && kicad.libraryNames.getOrDefault(ref, Set.of()).stream().anyMatch(n -> Dru.matches(pattern, n)))) {
        by.computeIfAbsent(p.layers == null ? Set.of() : p.layers, k -> new ArrayList<>()).add(p.shape);
      }
    }
    long mask = 0;
    for (var e : by.entrySet()) {
      mask |= 1L << l.area("pads of " + pattern, Geo.union(e.getValue()), e.getKey().isEmpty() ? null : e.getKey());
    }
    if (mask == 0) {
      l.notes.add("no part named '" + pattern + "'");
    }
    return mask;
  }

  /** The condition as the rules evaluate it, its areas named on the board. */
  /**
   * T123, on ({@code -Dwe.widthBeside=false} off): the most a rule lets a track be wide in an area holds beside the
   * area too, as far as a track's copper reaches. KiCad counts a track as in an area ({@code intersectsCourtyard},
   * {@code insideArea}) when its copper touches it; the router gives a trace the width of the areas its centre line
   * is in. A trace wider than the rule's most that runs beside the area, or comes up to it, then has copper in the
   * area at its own width: 1 mm where 0.4 is the most, 26 times on one board by KiCad.
   */
  static final boolean WIDTH_BESIDE = !"false".equals(System.getProperty("we.widthBeside"));

  /**
   * Adds, before {@code rule} (so that it yields to it), the rule that holds its most width in its areas grown by
   * half the widest trace of the board: nearer than that a wider trace's copper is in the area. Nothing for a rule
   * without a most width, one no net is wider than, one whose condition names no area, or one with a "not" in it
   * (grown, its area would then say the opposite).
   */
  private static void beside(
      String name, Locals.Rule rule, Dru.Expr e, Set<Integer> layers, Rules rules, Locals l, KicadBoard kicad,
      java.util.function.Function<String, Integer> on, Board board) {
    if (!WIDTH_BESIDE || Double.isNaN(rule.maxWidth())) {
      return;
    }
    double widest = rules.traceWidth;
    for (double w : rules.netWidth.values()) {
      widest = Math.max(widest, w);
    }
    if (widest <= rule.maxWidth() + 1e-9 || hasNot(e)) {
      return;
    }
    int before = l.areas.size();
    l.grow = widest / 2.0 + 2.0 * YARD_WITHIN;
    Locals.Cond grown;
    try {
      grown = compile(e, l, kicad, on, board);
    } finally {
      l.grow = 0.0;
    }
    if (l.areas.size() > before) {
      l.rules.add(new Locals.Rule(name + " (beside)", grown, layers, Double.NaN, Double.NaN, Double.NaN, rule.maxWidth()));
    }
  }

  private static boolean hasNot(Dru.Expr e) {
    return switch (e) {
      case Dru.Not n -> true;
      case Dru.And a -> hasNot(a.left()) || hasNot(a.right());
      case Dru.Or o -> hasNot(o.left()) || hasNot(o.right());
      default -> false;
    };
  }

  static Locals.Cond compile(
      Dru.Expr e, Locals l, KicadBoard kicad, java.util.function.Function<String, Integer> on, Board board) {
    switch (e) {
      case Dru.Literal lit -> {
        int v = lit.value() ? 1 : 0;
        return (lx, a, b) -> v;
      }
      case Dru.Unknown u -> {
        return (lx, a, b) -> 2;
      }
      case Dru.Not n -> {
        Locals.Cond inner = compile(n.inner(), l, kicad, on, board);
        return (lx, a, b) -> {
          int v = inner.eval(lx, a, b);
          return v == 2 ? 2 : 1 - v;
        };
      }
      case Dru.And and -> {
        Locals.Cond x = compile(and.left(), l, kicad, on, board);
        Locals.Cond y = compile(and.right(), l, kicad, on, board);
        return (lx, a, b) -> {
          int u = x.eval(lx, a, b);
          if (u == 0) {
            return 0;
          }
          int v = y.eval(lx, a, b);
          return v == 0 ? 0 : u == 1 && v == 1 ? 1 : 2;
        };
      }
      case Dru.Or or -> {
        Locals.Cond x = compile(or.left(), l, kicad, on, board);
        Locals.Cond y = compile(or.right(), l, kicad, on, board);
        return (lx, a, b) -> {
          int u = x.eval(lx, a, b);
          if (u == 1) {
            return 1;
          }
          int v = y.eval(lx, a, b);
          return v == 1 ? 1 : u == 0 && v == 0 ? 0 : 2;
        };
      }
      case Dru.Call call -> {
        boolean first = call.side() == 'A';
        String what = Dru.FUNCTIONS.get(call.function().toLowerCase(java.util.Locale.ROOT));
        String arg = call.argument();
        if (what.equals("class")) {
          return (lx, a, b) -> {
            Locals.Side s = first ? a : b;
            return s.kind() < 0 ? 0 : Dru.hasClass(arg, lx.classOf(s.net())) ? 1 : 0;
          };
        }
        if (what.equals("never") || what.equals("plated")) {
          // (every via of the router's is a plated one through the board; of a pad it is not known here)
          return (lx, a, b) ->
              switch ((first ? a : b).kind()) {
                case Locals.VIA -> what.equals("plated") ? 1 : 0;
                case Locals.PAD -> what.equals("plated") ? 2 : 0;
                case Locals.OTHER -> 2;
                default -> 0;
              };
        }
        if (what.equals("pair") || what.equals("coupled")) {
          if (l.paired.isEmpty()) {
            Map<String, String[]> paired = new LinkedHashMap<>();
            for (Pair p : Pair.kicads(board.netNames)) {
              String[] n = {board.netNames.get(p.p()), board.netNames.get(p.n())};
              paired.put(n[0], new String[] {p.name(), n[1]});
              paired.put(n[1], new String[] {p.name(), n[0]});
            }
            l.paired = paired;
          }
          if (what.equals("coupled")) {
            return (lx, a, b) -> {
              String[] p = a.kind() < 0 || b.kind() < 0 ? null : lx.paired.get(lx.nameOf(a.net()));
              return p != null && p[1].equals(lx.nameOf(b.net())) ? 1 : 0;
            };
          }
          return (lx, a, b) -> {
            Locals.Side s = first ? a : b;
            String name = s.kind() < 0 ? "" : lx.nameOf(s.net());
            return lx.paired.containsKey(name) && inPair(arg, name) ? 1 : 0;
          };
        }
        if (what.equals("member")) {
          long pads = padsOf(arg, l, board, kicad);
          return (lx, a, b) -> {
            Locals.Side s = first ? a : b;
            if (s.kind() != Locals.PAD) {
              return s.kind() == Locals.OTHER ? 2 : 0; // (a drawing may be a part's)
            }
            return (s.in() & pads) != 0 ? 1 : (s.maybe() & pads) == 0 ? 0 : 2;
          };
        }
        long mask = 0;
        if (what.equals("area") || what.equals("enclosed")) {
          for (Area area : kicad.areas) {
            if (area.name().equals(arg)) {
              Set<Integer> layers = new TreeSet<>();
              boolean all = false;
              for (String name : area.layers()) {
                if (name.equals("*.Cu")) {
                  all = true;
                }
                Integer i = on.apply(name);
                if (i != null) {
                  layers.add(i);
                }
              }
              mask |=
                  1L << (l.grow > 0.0
                      ? l.area(arg + " (beside)", Geo.buffer(area.shape(), l.grow), all ? null : layers)
                      : l.area(arg, AREA_EDGE && what.equals("area") ? within(area.shape(), AREA_WITHIN) : area.shape(), all ? null : layers));
            }
          }
          if (mask == 0) {
            l.notes.add("no rule area named '" + arg + "'");
          }
        } else {
          Geometry[] yard = kicad.courtyards.get(arg);
          for (int side = 0; side < 2; side++) {
            boolean wanted = what.equals("courtyard") || what.equals(side == 0 ? "front" : "back");
            if (wanted && yard != null && yard[side] != null) {
              String yardName = "courtyard of " + arg + (side == 0 ? " (front)" : " (back)");
              mask |=
                  1L << (l.grow > 0.0
                      ? l.area(yardName + " (beside)", Geo.buffer(yard[side], l.grow), null)
                      : l.area(yardName, AREA_EDGE ? within(yard[side], YARD_WITHIN) : yard[side], null));
            }
          }
          if (mask == 0) {
            l.notes.add("no courtyard of '" + arg + "'");
          }
        }
        long m = mask;
        boolean whole = what.equals("enclosed");
        return (lx, a, b) -> {
          Locals.Side s = first ? a : b;
          if (s.kind() < 0) {
            return 0;
          }
          if (((whole ? s.whole() : s.in()) & m) != 0) {
            return 1;
          }
          return (s.maybe() & m) == 0 ? 0 : 2;
        };
      }
      case Dru.Compare cmp -> {
        boolean first = cmp.side() == 'A';
        boolean equal = cmp.equal();
        String value = cmp.value();
        String prop = cmp.property().toLowerCase(java.util.Locale.ROOT);
        int pattern = prop.equals("netname") ? l.name(value) : -1;
        return (lx, a, b) -> {
          Locals.Side s = first ? a : b;
          if (s.kind() < 0) {
            return 0;
          }
          int v;
          switch (prop) {
            case "type" -> {
              String[] names = {"track", "via", "pad"};
              if (s.kind() == Locals.OTHER) {
                v = value.equalsIgnoreCase("track") || value.equalsIgnoreCase("via") || value.equalsIgnoreCase("pad") ? 0 : 2;
              } else {
                v = Dru.matches(value, names[s.kind()]) ? 1 : 0;
              }
            }
            case "netclass" -> v = Dru.hasClass(value, lx.classOf(s.net())) ? 1 : 0; // (as KiCad: any of its classes)
            case "netname" -> v = Dru.matches(value, lx.nameOf(s.net())) ? 1 : 0;
            default -> v = s.layer() >= 0 && s.layer() < lx.layerNames.size() && Dru.matches(value, lx.layerNames.get(s.layer())) ? 1 : 0;
          }
          return v == 2 ? 2 : equal ? v : 1 - v;
        };
      }
    }
  }
}
