package to.etc.rr;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import org.locationtech.jts.geom.Geometry;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pair;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;
import to.etc.rr.io.Check;
import to.etc.rr.io.Design;
import to.etc.rr.io.Kicad;
import to.etc.rr.io.PairNames;
import to.etc.rr.util.Num;

/**
 * Sets the rules of a board that was read as the user asks: what the DSN and the KiCad files beside it say, what is
 * given for this run in its place, and the margin routed with. The command line ({@code cli.Cli#prepare}) and the
 * window ({@link Settings#applyRules}) both do it here, so that a board is the same board in either (T47).
 */
public final class SetUp {
  /** Drop the DSN's keepouts. */
  public boolean ignoreKeepouts;

  /** Sizes in place of the board's, in mm; 0: the board's own. */
  public double traceWidth;

  public double clearance;
  public double viaDiameter;
  public double viaDrill;
  public double pairWidth;
  public double pairGap;

  /**
   * Which of the nets that KiCad's rule pairs by name, and the router's does not ({@link
   * Pair#kicads}), are pairs all the same: names with wildcards ({@code *}, {@code ?}), separated by
   * commas; one that fits either net's name takes the two. "": none.
   */
  public String pairNames = "";

  /** The copper's clearance to the board's edge; null: what the project says, else the clearance. */
  public Double edgeClearance;

  /** The KiCad project file to read the edge clearance from; none is read when it is not there. */
  public String project;

  public double margin;

  /** Go on with the DSN alone where the KiCad board beside it cannot be read. */
  public boolean dsnAlone;

  public boolean poursAsPlanes;
  public boolean routePowerLayers;

  /** The notes are for the window: they name its settings, not the command line's options. */
  public boolean window;

  /** The clearances to check the routing against: the rules' own, without the margin. */
  public record Wanted(double clearance, double edge) {}

  /** What copper keeps from the board's edge where the project asks less ({@link Rules#OWN_CLEARANCE}). */
  private static double least(Rules rules) {
    return Rules.OWN_CLEARANCE ? rules.clearance : rules.widestClearance();
  }

  /**
   * Sets the rules of {@code design.board} (in place), saying what it does line by line.
   *
   * @throws IOException for a KiCad file beside the DSN that cannot be read, where nothing given makes up for it
   */
  public Wanted apply(Design design, Consumer<String> say) throws IOException {
    Rules rules = design.board.rules;
    if (ignoreKeepouts) {
      List<Obstacle> kept = new ArrayList<>();
      for (Obstacle o : design.board.obstacles) {
        // (T123: a hole without plating, a text or a drawing on copper has no net either and is no keepout area:
        // with those dropped too, tracks and vias were laid through a connector's locating holes)
        if (o.netId >= 0 || o.copper) {
          kept.add(o);
        }
      }
      say.accept(
          "ignoring "
              + (design.board.obstacles.size() - kept.size() + design.board.viaKeepouts.size())
              + " keepout areas");
      design.board.obstacles = kept;
      design.board.viaKeepouts = new ArrayList<>();
      design.board.planeTraceKeepouts = new ArrayList<>();
      design.board.traceKeepouts = 0;
    }
    if (traceWidth != 0.0) {
      rules.traceWidth = traceWidth;
    }
    if (clearance != 0.0) {
      rules.setClearance(clearance); // one for every net
    }
    double wasDiameter = rules.viaDiameter;
    double wasDrill = rules.viaDrill;
    double wasRing = Kicad.narrowestRing(rules);
    if (viaDiameter != 0.0) {
      rules.viaDiameter = viaDiameter;
    }
    if (viaDrill != 0.0) {
      rules.viaDrill = viaDrill;
    }
    if (Math.abs(rules.viaDiameter - wasDiameter) > 1e-9 || Math.abs(rules.viaDrill - wasDrill) > 1e-9) {
      // (the session's vias are of the size routed with: KiCad draws what the padstack's name and shape say, not the rules)
      design.viaShapes = new ArrayList<>();
      design.viaPadstack =
          "Via[0-" + (design.board.layers.size() - 1) + "]_" + Num.roundToLong(rules.viaDiameter * 1000) + ":" + Num.roundToLong(rules.viaDrill * 1000) + "_um";
      viaHoles(design, wasRing, say);
    }
    String loose = pairsByName(design);
    if (pairWidth != 0.0 || pairGap != 0.0) {
      // (the size the pairs are to be made with, where the net class says another: a rule area's gap stays)
      List<Pair> sized = new ArrayList<>();
      for (Pair p : design.board.pairs) {
        sized.add(new Pair(p.name(), p.p(), p.n(), pairGap != 0.0 ? pairGap : p.gap(), pairWidth != 0.0 ? pairWidth : p.width(), p.skew(), p.areaGap()));
      }
      design.board.pairs = sized;
    }
    Map<String, Boolean> given = new LinkedHashMap<>();
    given.put("trace_width", traceWidth != 0.0);
    given.put("clearance", clearance != 0.0);
    given.put("via_diameter", viaDiameter != 0.0);
    given.put("via_drill", viaDrill != 0.0);
    List<String> missing = new ArrayList<>();
    for (var e : design.defaulted.entrySet()) {
      if (!given.get(e.getKey())) {
        missing.add(e.getValue());
      }
    }
    if (!missing.isEmpty() && !window) { // (the window has warned of each: Settings.undetected)
      say.accept("not in the DSN, defaults used: " + String.join(", ", missing));
    }
    if (!design.droppedWiring.isEmpty()) {
      say.accept(design.droppedWiring);
    }
    if (!design.kicad.isEmpty()) {
      say.accept(design.kicad);
    }
    for (String problem : design.kicadProblems) {
      say.accept("WARNING: " + problem);
    }
    List<String> broken = new ArrayList<>();
    for (String name : design.netIds.keySet()) {
      if (name.indexOf('\n') >= 0) {
        broken.add(to.etc.rr.io.Ses.oneLine(name));
      }
    }
    if (!broken.isEmpty()) { // (T123)
      say.accept(
          "WARNING: " + broken.size() + (broken.size() == 1 ? " net has" : " nets have") + " a line break in the name (written \\n here: "
              + String.join(", ", broken.subList(0, Math.min(5, broken.size()))) + (broken.size() > 5 ? ", ..." : "")
              + "), which a sheet's name that ends in one gives. They are routed, but KiCad's own import of a session finds no"
              + " net by such a name and leaves their tracks without one (the plugin gives them their net by their place)."
              + " Better: rename the sheet and export again");
    }
    if (design.boardUnread != null && !dsnAlone) {
      throw new to.etc.rr.board.BadInput(
          design.boardUnread + ". Mend or remove that file, or route without it all the same (" + (window ? "Settings, Rules" : "--dsn-alone") + ")");
    }
    String grid = design.gridNote(margin);
    if (grid != null) {
      say.accept("WARNING: " + grid);
    }
    say.accept(
        "rules: trace "
            + Num.g(rules.traceWidth)
            + " mm, clearance "
            + clearances(design)
            + " mm, via "
            + rules.viasNote()
            + " mm; "
            + design.board.layers.size()
            + " layers, "
            + design.board.pads.size()
            + " pads");
    String paired = pairsNote(design.board.pairs);
    if (!paired.isEmpty()) {
      say.accept(paired);
    }
    if (!loose.isEmpty()) {
      say.accept(loose);
    }
    for (String tight : to.etc.rr.plan.PairFit.notes(design.board)) {
      say.accept(tight);
    }
    if (edgeClearance != null) {
      rules.edgeClearance = edgeClearance;
    } else if (project != null && Files.exists(Path.of(project))) {
      Map<String, Double> read;
      try {
        read = Check.kicadProjectRules(project);
      } catch (RuntimeException e) { // (not what a project file holds)
        throw new IOException(
            Path.of(project).getFileName() + " could not be read as a KiCad project (" + Kicad.said(e) + "); give the edge"
                + (window ? " clearance in Settings, Rules, to route without it" : " clearance with --edge-clearance to route without it"));
      }
      boolean ignored = Kicad.SEVERITY && Kicad.ignored(project, "copper_edge_clearance");
      rules.edgeClearance =
          ignored
              ? Kicad.IGNORED_EDGE // (the project ignores it: copper only stays on the board)
              : Math.max(Kicad.edge(design, read.get("edge_clearance"), say), least(rules));
      String stem = stem(project);
      double hole = read.getOrDefault("hole_clearance", 0.0);
      say.accept(
          "from "
              + Path.of(project).getFileName()
              + ": edge clearance "
              + Num.g(rules.edgeClearance)
              + " mm"
              + (hole != 0.0 && !Files.exists(Path.of(stem + ".kicad_pcb"))
                  ? " (hole clearance "
                      + Num.g(hole)
                      + " mm is not kept: a DSN has no drill sizes, and there is no "
                      + Path.of(stem).getFileName()
                      + ".kicad_pcb beside it)"
                  : ""));
    } else if (design.limits != null && design.limits.hasEdge()) {
      rules.edgeClearance = Math.max(Kicad.edge(design, 0.0, say), least(rules));
      say.accept("edge clearance " + Num.g(rules.edgeClearance) + " mm");
    } else {
      say.accept(
          "edge clearance "
              + Num.g(rules.widestClearance())
              + " mm (the DSN does not carry one; set it " + (window ? "in Settings, Rules" : "with --edge-clearance or --kicad-pro") + ")");
    }
    // (as the router will take them: the pours on layers that carry traces sorted, plan.Pours)
    java.util.Set<Integer> planeNets =
        poursAsPlanes ? design.board.planeNets : to.etc.rr.plan.Pours.sort(design.board).board().planeNets;
    if (!planeNets.isEmpty()) {
      Map<Integer, String> names = design.netNames();
      List<String> planes = new ArrayList<>();
      for (int n : planeNets) {
        planes.add(names.get(n));
      }
      planes.sort(null);
      say.accept(
          planeNets.size()
              + " nets have a copper plane and are not routed as traces: "
              + String.join(", ", planes));
    }
    if (!design.board.powerRouted.isEmpty()) {
      List<String> outer = new ArrayList<>();
      for (int i : design.board.powerRouted) {
        outer.add(design.board.layers.get(i));
      }
      say.accept(
          outer.size() == 1
              ? "layer " + outer.get(0) + " is typed power and carries surface-mount pads: traces are routed on it as on a signal layer, a zone there is a pour among them"
              : "layers " + String.join(", ", outer) + " are typed power and carry surface-mount pads: traces are routed on them as on signal layers, a zone there is a pour among them");
    }
    if (!design.board.powerLayers.isEmpty()) {
      List<String> power = new ArrayList<>();
      for (int i : design.board.powerLayers) {
        power.add(design.board.layers.get(i));
      }
      say.accept(
          (power.size() == 1 ? "layer " : "layers ")
              + String.join(", ", power)
              + (routePowerLayers
                  ? (power.size() == 1 ? " is a power plane" : " are power planes")
                      + ", routed on all the same (--route-power-layers)"
                  : (power.size() == 1 ? " is a power plane" : " are power planes")
                      + ": vias pass, no trace is routed there"
                      + (window ? "" : " (--route-power-layers routes on them too)")));
    }
    // (an inner layer that a zone covers, called a signal layer: ulx3s' ground and supply)
    for (int i = 1; i + 1 < design.board.layers.size(); i++) {
      Map<Integer, Double> area = new LinkedHashMap<>();
      for (to.etc.rr.board.Pour p : design.board.traces(i) ? design.board.pours : List.<to.etc.rr.board.Pour>of()) {
        if (p.layer() == i) {
          area.merge(p.net(), p.outline().getArea(), Double::sum);
        }
      }
      for (var e : area.entrySet()) {
        if (e.getValue() > 0.8 * design.board.outline.getArea()) {
          say.accept("layer " + design.board.layers.get(i) + " is nearly all a zone of " + design.board.netNames.get(e.getKey())
              + " and is a signal layer by the board's setup: traces may be routed on it (make it a power plane there to keep them off)");
        }
      }
    }
    if (!design.board.viaKeepouts.isEmpty()) {
      int n = design.board.viaKeepouts.size();
      say.accept(
          n + (n == 1 ? " area forbids" : " areas forbid") + " vias and lets traces through");
    }
    if (routePowerLayers && !design.board.planeTraceKeepouts.isEmpty()) {
      // traces are routed on the power layers: the areas that keep traces out of them count
      design.board.obstacles.addAll(design.board.planeTraceKeepouts);
      design.board.traceKeepouts += design.board.planeTraceKeepouts.size();
      design.board.planeTraceKeepouts = new ArrayList<>();
    }
    if (design.board.traceKeepouts > 0 || !design.board.planeTraceKeepouts.isEmpty()) {
      int n = design.board.traceKeepouts;
      int m = design.board.planeTraceKeepouts.size();
      say.accept(
          (n + m)
              + (n + m == 1 ? " area forbids" : " areas forbid")
              + " traces and not vias: "
              + (n > 0 ? n + " kept clear of by traces (fan-out vias may stand in it, routed vias not)" : "")
              + (n > 0 && m > 0 ? ", " : "")
              + (m > 0 ? m + " on power-plane layers, where no trace is routed, left out" : ""));
    }
    // Route slightly wider than the rules; report against the rules themselves.
    double wantClearance = rules.clearance;
    double wantEdge = rules.edgeClearanceOrDefault();
    rules.addMargin(margin);
    rules.edgeClearance = wantEdge + margin;
    return new Wanted(wantClearance, wantEdge);
  }

  /**
   * What the vias' holes ask, for the size given: the project's hole clearance was reckoned for the ring of the DSN's via
   * ({@code io.Kicad}), and a narrower ring leaves the copper beside a via nearer to its hole. {@code wasRing}: the
   * narrowest ring there was.
   */
  private static void viaHoles(Design design, double wasRing, Consumer<String> say) {
    Rules rules = design.board.rules;
    if (rules.holeClearance > 0.0) {
      rules.viaClearance = Math.max(0.0, rules.holeClearance - (rules.viaDiameter - rules.viaDrill) / 2.0);
      if (rules.viaClearance > 1e-9) {
        say.accept("the hole clearance, " + Num.g(rules.holeClearance) + " mm, kept from the vias of the size given");
      }
    }
    double grow = wasRing - Kicad.narrowestRing(rules);
    if (Math.abs(grow) > 1e-9) { // (round net ties and the pads a rule keeps vias off, grown by the hole's clearance less the ring)
      List<Geometry> off = new ArrayList<>();
      for (Geometry g : design.board.viaOffPads) {
        Geometry grown = Geo.buffer(g, grow);
        if (!grown.isEmpty()) {
          off.add(grown);
        }
      }
      design.board.viaOffPads = off;
    }
  }

  /**
   * Takes the pairs {@link #pairNames} names, and returns the line on those KiCad sees by their names
   * and the router does not ("" for none).
   */
  private String pairsByName(Design design) {
    Map<Integer, String> names = design.board.netNames;
    PairNames chosen = PairNames.of(pairNames, design.unpaired, names);
    if (!chosen.taken().isEmpty()) {
      List<Pair> all = new ArrayList<>(design.board.pairs);
      all.addAll(chosen.taken());
      design.board.pairs = all;
      design.unpaired = new ArrayList<>(chosen.left());
    }
    for (String p : chosen.none()) {
      design.kicadProblems.add("no two nets that KiCad pairs by name, and the router does not already, are named " + p);
    }
    String line = chosen.leftLine(names, "routed", 8);
    return line.isEmpty()
        ? ""
        : line + (window ? " (Settings, Rules, names those that are)" : " (--pair-names names those that are)");
  }

  private static String stem(String path) {
    return Settings.rsplitDot(path);
  }

  /**
   * "0.13", or "0.13 to 0.15" for the smallest and the largest of the values (those not known left
   * out; "" if none is).
   */
  private static String span(List<Double> values) {
    double low = Double.POSITIVE_INFINITY;
    double high = Double.NEGATIVE_INFINITY;
    for (double v : values) {
      if (!Double.isNaN(v)) {
        low = Math.min(low, v);
        high = Math.max(high, v);
      }
    }
    return low > high ? "" : low == high ? Num.g(low) : Num.g(low) + " to " + Num.g(high);
  }

  /**
   * The line of the board's differential pairs ({@code board.Pair}) for where its rules are said:
   * how many, and the gap, width and skew limit the input gives them ("" for a board without
   * pairs).
   */
  public static String pairsNote(List<Pair> pairs) {
    if (pairs.isEmpty()) {
      return "";
    }
    List<Double> gaps = new ArrayList<>();
    List<Double> widths = new ArrayList<>();
    List<Double> skews = new ArrayList<>();
    List<Double> inAreas = new ArrayList<>();
    Set<String> areas = new TreeSet<>();
    for (Pair p : pairs) {
      gaps.add(p.gap());
      widths.add(p.width());
      skews.add(p.skew());
      inAreas.addAll(p.areaGap().values());
      areas.addAll(p.areaGap().keySet());
    }
    List<String> known = new ArrayList<>();
    if (!span(gaps).isEmpty()) {
      known.add(
          "gap "
              + span(gaps)
              + " mm"
              + (areas.isEmpty()
                  ? ""
                  : ", "
                      + span(inAreas)
                      + " mm in "
                      + areas.size()
                      + (areas.size() == 1 ? " rule area" : " rule areas")));
    }
    if (!span(widths).isEmpty()) {
      known.add("width " + span(widths) + " mm");
    }
    if (!span(skews).isEmpty()) {
      known.add("skew limit " + span(skews) + " mm");
    }
    int bare = 0;
    for (Pair p : pairs) {
      bare += p.skewDefault() ? 1 : 0;
    }
    if (bare > 0) {
      known.add(
          "WARNING: "
              + (bare == pairs.size() ? "none has a" : bare + " have no")
              + " skew limit in the input, the default "
              + Num.g(Pair.DEFAULT_SKEW)
              + " mm is taken");
    }
    return pairs.size()
        + (pairs.size() == 1 ? " differential pair" : " differential pairs")
        + (known.isEmpty() ? "" : " (" + String.join("; ", known) + ")")
        + (to.etc.rr.plan.PairNets.ON
            ? ": routed as pairs; reported on after the routing"
            : ": not routed as pairs (-Dwe.pairs=false), each net by itself; reported on after the routing");
  }

  /**
   * The clearance as the rules line gives it: the default class's, and the others with the number
   * of nets that keep each ("0.15 (0.2 for 34 nets)").
   */
  static String clearances(Design design) {
    Rules rules = design.board.rules;
    java.util.TreeMap<Double, Integer> others = new java.util.TreeMap<>();
    for (double c : rules.netClearance.values()) {
      others.merge(c, 1, Integer::sum);
    }
    StringBuilder out = new StringBuilder(Num.g(rules.clearance));
    if (!others.isEmpty()) {
      List<String> parts = new ArrayList<>();
      for (var e : others.entrySet()) {
        parts.add(Num.g(e.getKey()) + " for " + e.getValue() + (e.getValue() == 1 ? " net" : " nets"));
      }
      out.append(" (").append(String.join(", ", parts)).append(")");
    }
    return out.toString();
  }
}
