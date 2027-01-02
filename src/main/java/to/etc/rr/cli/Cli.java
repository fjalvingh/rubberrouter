package to.etc.rr.cli;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import org.locationtech.jts.geom.Geometry;
import to.etc.rr.Accel;
import to.etc.rr.ProgressEstimate;
import to.etc.rr.Router;
import to.etc.rr.RoutingResult;
import to.etc.rr.SetUp;
import to.etc.rr.Version;
import to.etc.rr.board.Board;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;
import to.etc.rr.io.Check;
import to.etc.rr.io.Design;
import to.etc.rr.io.Dsn;
import to.etc.rr.io.Ses;
import to.etc.rr.plan.Connection;
import to.etc.rr.plan.Diagnosis;
import to.etc.rr.plan.Options;
import to.etc.rr.plan.Pairs;
import to.etc.rr.util.Num;
import to.etc.rr.viz.Svg;

/** Command line: read a Specctra DSN, route it, write a SES (and optionally an SVG). */
public final class Cli {
  private Cli() {}

  public static final Map<String, String> WHY_BURIED = new LinkedHashMap<>();

  static {
    WHY_BURIED.put("outside", "lie outside the board edge (a part not yet placed on the board?)");
    WHY_BURIED.put("edge", "sit closer to the board edge than the edge clearance allows");
    WHY_BURIED.put("keepout", "are inside a keepout");
    WHY_BURIED.put(
        "crowded",
        "sit closer to other copper than the clearance and the narrowest trace allow (a fine-pitch"
            + " part: a custom rule in the board's .kicad_dru for an area round it can allow less)");
  }

  /** The least area (mm2) of a pad that a keepout covers for the pad to be said to lie in it: less is a touch. */
  private static final double TOUCH = 1e-6;

  /**
   * Why no trace reaches {@code pad}: a key of {@link #WHY_BURIED}. Only the part of the pad
   * outside the keepouts of its layers counts for the edge: a trace ends where the copper is free
   * ({@code geom.Exits.anchors}). (The gold fingers of a card's edge connector reach the edge, in a
   * keepout; the 8 outer fingers of km11g-big were said to be too near the edge when it was the
   * keepout that kept every trace off them.)
   */
  public static String whyBuried(Board board, Pad pad) {
    if (!board.outline.contains(pad.shape)) {
      return "outside";
    }
    Rules rules = board.rules;
    double edge = rules.edgeClearanceOrDefault();
    List<Integer> layers = new ArrayList<>();
    if (pad.layers == null) {
      for (int i = 0; i < board.layers.size(); i++) {
        layers.add(i);
      }
    } else {
      layers.addAll(new java.util.TreeSet<>(pad.layers));
    }
    List<Obstacle> keepouts = new ArrayList<>();
    for (Obstacle o : board.obstacles) {
      // (one that only touches the pad's edge covers none of it: a connector's area between its pad rows, drawn to
      // where the pads begin, is not why no trace reaches them)
      if (o.netId < 0 && !o.copper && o.shape.intersects(pad.shape) && Geo.intersection(o.shape, pad.shape).getArea() > TOUCH) {
        boolean on = false;
        for (int layer : layers) {
          on |= o.on(layer);
        }
        if (on) {
          keepouts.add(o);
        }
      }
    }
    Geometry free = pad.shape;
    if (!keepouts.isEmpty()) {
      List<Geometry> perLayer = new ArrayList<>();
      for (int layer : layers) {
        List<Geometry> here = new ArrayList<>();
        for (Obstacle o : keepouts) {
          if (o.on(layer)) {
            here.add(o.shape);
          }
        }
        perLayer.add(here.isEmpty() ? pad.shape : Geo.difference(pad.shape, Geo.union(here)));
      }
      free = Geo.union(perLayer);
    }
    if (free.isEmpty()) {
      return "keepout";
    }
    if (free.distance(board.outline.getBoundary()) < edge + rules.baseWidth() / 2.0) {
      return "edge";
    }
    if (!keepouts.isEmpty()) {
      return "keepout";
    }
    return "crowded";
  }

  private static Map<Integer, Pad> pads(Board board) {
    Map<Integer, Pad> out = new LinkedHashMap<>();
    for (Pad p : board.pads) {
      out.put(p.padId, p);
    }
    return out;
  }

  private static String listed(List<String> names) {
    return String.join(", ", names.subList(0, Math.min(12, names.size())))
        + (names.size() > 12 ? " and " + (names.size() - 12) + " more" : "");
  }

  /** The runs of a result's traces that are narrower than their net's class, where it matters. */
  public static List<to.etc.rr.plan.Thin.Run> thin(Design design, RoutingResult result) {
    return to.etc.rr.plan.Thin.of(design.board, to.etc.rr.plan.Thin.pieces(result, result.board), result.vias);
  }

  /** The pairs of a result that run over the edge of a plane. */
  public static List<to.etc.rr.plan.Splits.Crossed> splits(Design design, RoutingResult result) {
    return to.etc.rr.plan.Splits.of(design.board, result.polylines, result.wireNet, result.wireLayer);
  }

  /** What to tell the user about pads no trace can reach, by why; each with its net. */
  public static String unreachableNote(List<Integer> buried, Board board) {
    Map<Integer, Pad> pads = pads(board);
    Map<String, List<String>> groups = new LinkedHashMap<>();
    for (int p : buried) {
      groups
          .computeIfAbsent(whyBuried(board, pads.get(p)), k -> new ArrayList<>())
          .add(pads.get(p).name + (board.netNames.containsKey(pads.get(p).netId) ? " (" + board.netNames.get(pads.get(p).netId) + ")" : ""));
    }
    List<String> parts = new ArrayList<>();
    for (String why : WHY_BURIED.keySet()) {
      List<String> names = new ArrayList<>(groups.getOrDefault(why, List.of()));
      names.sort(null);
      if (!names.isEmpty()) {
        parts.add(names.size() + " " + WHY_BURIED.get(why) + ": " + listed(names));
      }
    }
    return buried.size()
        + " pads cannot be reached by any trace under these rules, and their connections are left"
        + " open. "
        + String.join("; ", parts)
        + ".";
  }

  /** What to tell the user about nets routed narrower than their class to reach their pads. */
  public static String narrowedNote(Map<Integer, Double> narrowed, Map<Integer, String> names) {
    List<String> shown = new ArrayList<>();
    for (var e : narrowed.entrySet()) {
      shown.add(
          names.getOrDefault(e.getKey(), String.valueOf(e.getKey()))
              + " "
              + Num.g(e.getValue())
              + " mm");
    }
    shown.sort(null);
    return shown.size()
        + " nets routed narrower than their class, to reach fine-pitch pads: "
        + listed(shown);
  }

  /**
   * What to tell the user about pads of a plane net that the plane does not reach and no via could
   * be placed for.
   */
  public static String planeLeftNote(List<Integer> left, Board board) {
    Map<Integer, Pad> pads = pads(board);
    List<String> names = new ArrayList<>();
    for (int p : left) {
      names.add(pads.get(p).name);
    }
    names.sort(null);
    if (names.size() == 1) {
      return "1 pad of a plane net is not reached by its plane and has no room beside it for a via: " + names.get(0) + " (join it in KiCad)";
    }
    return names.size()
        + " pads of a plane net are not reached by its plane and have no room beside them for a"
        + " via: "
        + listed(names)
        + " (join them in KiCad)";
  }

  // ---- arguments ----

  /** The parsed arguments. */
  public static final class Args {
    public String dsn;
    public String output;
    public List<String> layers;
    public String svg;
    public boolean noVias;
    public boolean noTeardrops;
    public boolean oneVia;
    public boolean noFanout;
    public boolean fanoutLast;
    public boolean noDogbone;
    public boolean noEscape;
    public boolean noBreakout;
    public boolean fast;
    public boolean breakoutBack;
    public boolean poursAsPlanes;
    public boolean noEnds;
    public boolean noBranches;
    public boolean routePowerLayers;
    public Integer dogboneDepth;
    public boolean noNarrowing;
    public boolean narrowNets;
    public Boolean sesTeardrops; // (null: not said, Ses.teardrops)
    public Double edgeClearance;
    public String kicadPro;
    public Double traceWidth;
    public Double clearance;
    public double[] via;

    /** {width, gap} of every differential pair, in place of what the input says; null: the input's. */
    public double[] pair;
    public boolean ignoreKeepouts;

    /** Route on the DSN alone where the KiCad board beside it cannot be read. */
    public boolean dsnAlone;
    public String pairNames = "";
    public double margin = 0.001;
    public Integer workers;
    public int portfolio = 0;
    public int heat = Router.HEAT;
    public boolean quiet;
    public int seed = 0;

    /** Where checkpoints of the run go ({@code Checkpoint}); null: none. */
    public String checkpoints;

    public int checkpointEvery = 10;

    /** Go on from the checkpoints in {@link #checkpoints}. */
    public boolean goOn;

    /** Go on from another run's checkpoints, in this directory (other settings or program). */
    public String goOnFrom;

    /** Take the pairs as laid alone from the checkpoints in this directory ({@code Checkpoint.Run.pairsFrom}). */
    public String pairsFrom;

    /** Keep each variant's checkpoint from where its repairs begin ({@code Checkpoint.Run.keepRepair}). */
    public boolean checkpointKeepRepair;

    /** Keep each variant's state as its negotiation left it ({@code Checkpoint.Run.keepSettle}). */
    public boolean checkpointKeepSettle;

    /**
     * Where the notes on the result go, as JSON ({@link Notes}); null: beside the session, its name
     * with {@code .notes.json} for {@code .ses} ({@link #notesBeside}), unless {@link #noNotes}.
     */
    public String notes;

    /** {@code --no-notes}: no notes file where none is named. */
    public boolean noNotes;
  }

  /** Thrown for arguments that cannot be parsed: the message, and exit status 2. */
  public static final class Usage extends IllegalArgumentException {
    public final int status;

    Usage(String message, int status) {
      super(message);
      this.status = status;
    }
  }

  static final String PROG = "rr";

  static final String USAGE =
      "usage: rr [-h] [--version] [-o OUTPUT] [--layers LAYER [LAYER ...]] [--svg SVG]\n"
          + "          [--no-vias] [--no-teardrops] [--one-via] [--no-fanout] [--fanout-last]\n"
          + "          [--no-dogbone] [--no-escape] [--no-breakout]\n"
          + "          [--breakout-back] [--no-ends] [--no-branches] [--pours-as-planes]\n"
          + "          [--dogbone-depth N] [--route-power-layers] [--no-narrowing]\n"
          + "          [--[no-]ses-teardrops] [--edge-clearance MM] [--kicad-pro FILE]\n"
          + "          [--trace-width MM] [--clearance MM] [--via DIAMETER DRILL]\n"
          + "          [--pair WIDTH GAP] [--pair-names NAMES]\n"
          + "          [--ignore-keepouts] [--dsn-alone] [--margin MM] [--workers N] [--portfolio N]\n"
          + "          [--heat N] [--fast] [--quiet] [--seed SEED]\n"
          + "          [--checkpoints DIR] [--checkpoint-every N] [--go-on] [--go-on-from DIR]\n"
          + "          [--pairs-from DIR]\n"
          + "          [--notes FILE] [--no-notes]\n"
          + "          dsn\n";

  static final String HELP =
      USAGE
          + "\nRubberRouter: a topological PCB autorouter.\n\n"
          + "positional arguments:\n"
          + "  dsn                   input Specctra DSN file\n\n"
          + "options:\n"
          + "  -h, --help            show this help message and exit\n"
          + "  --version             show program's version number and exit\n"
          + "  -o, --output OUTPUT   output SES file (default: input name with .ses)\n"
          + "  --layers LAYER [LAYER ...]\n"
          + "                        layers to use (default: all in the DSN)\n"
          + "  --svg SVG             also write an SVG picture of the result\n"
          + "  --notes FILE          where the notes on the result go, as JSON: each open\n"
          + "                        connection with why and where, what is left to finish by\n"
          + "                        hand, rules broken, pairs and planes not as asked, remarks\n"
          + "                        (default: the output's name with .notes.json)\n"
          + "  --no-notes            write no notes file\n"
          + "  --no-vias             never use vias: every connection stays on one layer\n"
          + "  --no-teardrops        no teardrops at all\n"
          + "  --one-via             one via where a trace wider than its via changes layer (by\n"
          + "                        default it gets one more for each via's width, where they fit)\n"
          + "  --no-fanout           no vias joining pads to their net's plane: those pads are\n"
          + "                        left for the pour, or for you, to reach\n"
          + "  --fanout-last         place those vias only when the board is routed, where the\n"
          + "                        traces left room (default: before routing, and after it\n"
          + "                        for the pads that had no place then)\n"
          + "  --no-dogbone          no vias put in the gaps of a BGA's balls before routing\n"
          + "                        (the router then looks for room for its own vias)\n"
          + "  --no-breakout         no ways out laid before routing at a BGA (default: a stub\n"
          + "                        from each ball of the outer rows to past the outer row,\n"
          + "                        between the balls outside it; routing starts there). They\n"
          + "                        leave what stays open easy to finish by hand; where the\n"
          + "                        router gets the balls out by itself, fewer may stay open\n"
          + "                        without them\n"
          + "  --breakout-back       also a way out on the far layer from the via of a dog-bone\n"
          + "  --pours-as-planes     take every zone for a plane that joins what it reaches (default:\n"
          + "                        on a layer that carries traces only an island of its net's\n"
          + "                        own pads is; a flood round other nets' pads joins nothing)\n"
          + "                        (off by default: it routed worse on the board it was tried on)\n"
          + "  --no-ends             a trace wider than a pad it ends on keeps its width up to the\n"
          + "                        pad (default: near the pad it is no wider than the pad)\n"
          + "  --no-branches         a pad of a plane net that no via can join to its plane is\n"
          + "                        left (default: a trace joins it to a via in the plane)\n"
          + "  --no-escape           a BGA ball whose connection stays open gets no trace out of\n"
          + "                        the array (default: one to a via outside it, to start\n"
          + "                        routing by hand from)\n"
          + "  --dogbone-depth N     the ring of a BGA from which its balls get a dog-bone via\n"
          + "                        (default 3: the outer two rings leave on their own layer;\n"
          + "                        balls of a net with a plane get one in any ring)\n"
          + "  --route-power-layers  route traces on the layers the DSN declares as power planes\n"
          + "                        too (default: vias pass through them, no trace lies there)\n"
          + "  --no-narrowing        every trace at its class's width: no neck inside a BGA for\n"
          + "                        the nets that end there, no narrower end on a small pad\n"
          + "                        (custom rules still set their widths)\n"
          + "  --narrow-nets         a net whose width cannot reach one of its pads is routed\n"
          + "                        narrower all along (default: a trace is narrowed only\n"
          + "                        where it ends, and such a pad is left open)\n"
          + "  --no-ses-teardrops    keep teardrops out of the SES (they are written as short\n"
          + "                        widening traces; leave them out to use the CAD tool's own\n"
          + "                        teardrops instead)\n"
          + "  --ses-teardrops       write them also on a board with a rule on the angle between\n"
          + "                        joined tracks (default: left out there, as they break it)\n"
          + "  --edge-clearance MM   copper to board edge clearance (a DSN does not carry it;\n"
          + "                        default: the trace clearance)\n"
          + "  --kicad-pro FILE      KiCad project file to take the edge clearance from\n"
          + "                        (default: one next to the DSN, if any)\n"
          + "  --trace-width MM      override the default class trace width from the DSN\n"
          + "  --clearance MM        override the clearance from the DSN\n"
          + "  --via DIAMETER DRILL  override the via size from the DSN (mm)\n"
          + "  --pair WIDTH GAP      the trace width and the gap of every differential pair (mm), in\n"
          + "                        place of the net class's\n"
          + "  --pair-names NAMES    route as pairs nets that KiCad pairs by name and the router does\n"
          + "                        not (the log names them): names with * and ?, separated by\n"
          + "                        commas, for example 'SRX*,CLK_P0'\n"
          + "  --ignore-keepouts     drop the keepout areas of the DSN\n"
          + "  --dsn-alone           where the .kicad_pcb beside the DSN cannot be read: route on the\n"
          + "                        DSN alone, without the board's holes, own clearances, zones and\n"
          + "                        custom rules (default: stop)\n"
          + "  --margin MM           extra clearance to route with, so nothing sits exactly on a\n"
          + "                        limit (default 0.001)\n"
          + "  --workers N           threads to use (default: all cores, at most 12; 1 = no parallelism).\n"
          + "                        The routing is the same with any number\n"
          + "  --portfolio N         routing variants raced per pass, best kept (default 8;\n"
          + "                        1 = off). The workers decide how many run at once\n"
          + "  --heat N              variants raced at once (default 4, never more than the\n"
          + "                        workers); each holds a routing of the whole board, so\n"
          + "                        more at once take more memory\n"
          + "  --fast                quicker and less thorough: what costs most time for what it\n"
          + "                        gains is left out (at most 2 variants raced unless\n"
          + "                        --portfolio says otherwise, a plainer repair), and more\n"
          + "                        connections may stay open (default: all the router can do)\n"
          + "  --quiet               no progress bar\n"
          + "  --seed N              the seed of the router's random draws: the same seed gives the\n"
          + "                        same result\n"
          + "  --checkpoints DIR     write checkpoints of the run to DIR, to go on from where it\n"
          + "                        stopped (--go-on): each variant every so many rounds of\n"
          + "                        its negotiation and at each repair round, a file of its\n"
          + "                        own replaced each time\n"
          + "  --checkpoint-every N  rounds between two checkpoints (default 10)\n"
          + "  --go-on               go on from the checkpoints in DIR: the same program, board and\n"
          + "                        settings are asked, and the result is the one the run that\n"
          + "                        was not stopped would have given\n"
          + "  --go-on-from DIR      go on from another run's checkpoints in DIR, with this run's\n"
          + "                        settings or program: only the board must be the same; what\n"
          + "                        differs is said (new checkpoints go to --checkpoints, if given)\n"
          + "  --pairs-from DIR      take the differential pairs as another run laid them, from that\n"
          + "                        run's checkpoints in DIR, and route the rest from the start: for\n"
          + "                        a run that tries a change which leaves the pairs as they were.\n"
          + "                        Only the board must be the same; what differs is said\n";

  private static final List<String> LONG =
      List.of(
          "--help",
          "--version",
          "--output",
          "--layers",
          "--svg",
          "--notes",
          "--no-notes",
          "--no-vias",
          "--no-teardrops",
          "--one-via",
          "--no-fanout",
          "--fanout-last",
          "--no-dogbone",
          "--no-escape",
          "--no-breakout",
          "--fast",
          "--breakout-back",
          "--pours-as-planes",
          "--no-ends",
          "--no-branches",
          "--route-power-layers",
          "--dogbone-depth",
          "--no-narrowing",
          "--narrow-nets",
          "--no-ses-teardrops",
          "--ses-teardrops",
          "--edge-clearance",
          "--kicad-pro",
          "--trace-width",
          "--clearance",
          "--via",
          "--pair",
          "--pair-names",
          "--ignore-keepouts",
          "--dsn-alone",
          "--margin",
          "--workers",
          "--portfolio",
          "--heat",
          "--quiet",
          "--seed",
          "--checkpoints",
          "--checkpoint-every",
          "--go-on",
          "--go-on-from",
          "--pairs-from",
          "--checkpoint-keep-repair",
          "--checkpoint-keep-settle");

  /** A {@code -Dwe.*} the router does not have is a wrong command ({@link to.etc.rr.Switches}). */
  private static void checkSwitches() {
    try {
      to.etc.rr.Switches.check();
    } catch (to.etc.rr.board.BadInput e) {
      throw new Usage(PROG + ": error: " + e.getMessage() + "\n", 2);
    }
  }

  private static Usage error(String message) {
    return new Usage(USAGE + PROG + ": error: " + message + "\n", 2);
  }

  private static double floatArg(String option, String value) {
    if (!Num.isNumber(value)) {
      throw error("argument " + option + ": invalid float value: '" + value + "'");
    }
    return Num.parse(value);
  }

  private static int intArg(String option, String value) {
    try {
      return Integer.parseInt(value.strip().replace("_", ""));
    } catch (NumberFormatException e) {
      throw error("argument " + option + ": invalid int value: '" + value + "'");
    }
  }

  /**
   * Parses the arguments: options anywhere, long ones by any unique prefix, {@code --opt=value}
   * too. Throws {@link Usage} (an IllegalArgumentException) saying what it cannot take.
   */
  public static Args parse(List<String> argv) {
    Args a = new Args();
    List<String> positional = new ArrayList<>();
    for (int i = 0; i < argv.size(); i++) {
      String arg = argv.get(i);
      String inline = null;
      if (arg.equals("--")) {
        positional.addAll(argv.subList(i + 1, argv.size()));
        break;
      }
      if (!arg.startsWith("-") || arg.equals("-") || isNumber(arg)) {
        positional.add(arg);
        continue;
      }
      String name;
      if (arg.startsWith("--")) {
        int eq = arg.indexOf('=');
        if (eq >= 0) {
          inline = arg.substring(eq + 1);
          arg = arg.substring(0, eq);
        }
        List<String> hits = new ArrayList<>();
        for (String l : LONG) {
          if (l.equals(arg)) {
            hits = List.of(l);
            break;
          }
          if (l.startsWith(arg)) {
            hits.add(l);
          }
        }
        if (hits.isEmpty()) {
          throw error("unrecognized arguments: " + argv.get(i));
        }
        if (hits.size() > 1) {
          throw error("ambiguous option: " + arg + " could match " + String.join(", ", hits));
        }
        name = hits.get(0);
      } else if (arg.startsWith("-o")) {
        name = "--output";
        if (arg.length() > 2) {
          inline = arg.substring(2);
        }
      } else if (arg.equals("-h")) {
        name = "--help";
      } else {
        throw error("unrecognized arguments: " + arg);
      }
      final String opt = name;
      int[] index = {i};
      String given = inline;
      java.util.function.Supplier<String> one =
          () -> {
            if (given != null) {
              return given;
            }
            if (index[0] + 1 >= argv.size() || looksLikeOption(argv.get(index[0] + 1))) {
              throw error("argument " + display(opt) + ": expected one argument");
            }
            index[0]++;
            return argv.get(index[0]);
          };
      switch (name) {
        case "--help" -> throw new Usage(HELP, 0);
        case "--version" -> throw new Usage("RubberRouter " + Version.VERSION + "\n", 0);
        case "--output" -> a.output = one.get();
        case "--svg" -> a.svg = one.get();
        case "--notes" -> a.notes = one.get();
        case "--no-notes" -> a.noNotes = true;
        case "--kicad-pro" -> a.kicadPro = one.get();
        case "--layers" -> {
          List<String> layers = new ArrayList<>();
          if (given != null) {
            layers.add(given);
          }
          while (index[0] + 1 < argv.size() && !looksLikeOption(argv.get(index[0] + 1))) {
            index[0]++;
            layers.add(argv.get(index[0]));
          }
          if (layers.isEmpty()) {
            throw error("argument --layers: expected at least one argument");
          }
          a.layers = layers;
        }
        case "--via" -> {
          if (given != null
              || index[0] + 2 >= argv.size()
              || looksLikeOption(argv.get(index[0] + 1))
              || looksLikeOption(argv.get(index[0] + 2))) {
            throw error("argument --via: expected 2 arguments");
          }
          a.via =
              new double[] {
                floatArg("--via", argv.get(index[0] + 1)), floatArg("--via", argv.get(index[0] + 2))
              };
          index[0] += 2;
        }
        case "--pair" -> {
          if (given != null
              || index[0] + 2 >= argv.size()
              || looksLikeOption(argv.get(index[0] + 1))
              || looksLikeOption(argv.get(index[0] + 2))) {
            throw error("argument --pair: expected 2 arguments");
          }
          a.pair =
              new double[] {
                floatArg("--pair", argv.get(index[0] + 1)), floatArg("--pair", argv.get(index[0] + 2))
              };
          index[0] += 2;
        }
        case "--pair-names" -> a.pairNames = one.get();
        case "--no-vias" -> a.noVias = true;
        case "--no-teardrops" -> a.noTeardrops = true;
        case "--one-via" -> a.oneVia = true;
        case "--no-fanout" -> a.noFanout = true;
        case "--fanout-last" -> a.fanoutLast = true;
        case "--no-dogbone" -> a.noDogbone = true;
        case "--no-escape" -> a.noEscape = true;
        case "--no-breakout" -> a.noBreakout = true;
        case "--fast" -> a.fast = true;
        case "--breakout-back" -> a.breakoutBack = true;
        case "--pours-as-planes" -> a.poursAsPlanes = true;
        case "--no-ends" -> a.noEnds = true;
        case "--no-branches" -> a.noBranches = true;
        case "--route-power-layers" -> a.routePowerLayers = true;
        case "--dogbone-depth" -> a.dogboneDepth = intArg(name, one.get());
        case "--no-narrowing" -> a.noNarrowing = true;
        case "--narrow-nets" -> a.narrowNets = true;
        case "--no-ses-teardrops" -> a.sesTeardrops = false;
        case "--ses-teardrops" -> a.sesTeardrops = true;
        case "--ignore-keepouts" -> a.ignoreKeepouts = true;
        case "--dsn-alone" -> a.dsnAlone = true;
        case "--quiet" -> a.quiet = true;
        case "--edge-clearance" -> a.edgeClearance = floatArg(name, one.get());
        case "--trace-width" -> a.traceWidth = floatArg(name, one.get());
        case "--clearance" -> a.clearance = floatArg(name, one.get());
        case "--margin" -> a.margin = floatArg(name, one.get());
        case "--workers" -> a.workers = intArg(name, one.get());
        case "--portfolio" -> a.portfolio = intArg(name, one.get());
        case "--heat" -> a.heat = intArg(name, one.get());
        case "--seed" -> a.seed = intArg(name, one.get());
        case "--checkpoints" -> a.checkpoints = one.get();
        case "--checkpoint-every" -> a.checkpointEvery = intArg(name, one.get());
        case "--go-on" -> a.goOn = true;
        case "--go-on-from" -> a.goOnFrom = one.get();
        case "--pairs-from" -> a.pairsFrom = one.get();
        case "--checkpoint-keep-repair" -> a.checkpointKeepRepair = true;
        case "--checkpoint-keep-settle" -> a.checkpointKeepSettle = true;
        default -> throw error("unrecognized arguments: " + arg);
      }
      if (given != null
          && !(name.equals("--output")
              || name.equals("--svg")
              || name.equals("--notes")
              || name.equals("--kicad-pro")
              || name.equals("--layers")
              || name.equals("--dogbone-depth")
              || name.equals("--edge-clearance")
              || name.equals("--trace-width")
              || name.equals("--clearance")
              || name.equals("--margin")
              || name.equals("--workers")
              || name.equals("--portfolio")
              || name.equals("--heat")
              || name.equals("--seed")
              || name.equals("--checkpoints")
              || name.equals("--checkpoint-every")
              || name.equals("--go-on-from")
              || name.equals("--pairs-from"))) {
        throw error("argument " + display(name) + ": ignored explicit argument '" + given + "'");
      }
      i = index[0];
    }
    if (positional.isEmpty()) {
      throw error("the following arguments are required: dsn");
    }
    if (positional.size() > 1) {
      throw error(
          "unrecognized arguments: " + String.join(" ", positional.subList(1, positional.size())));
    }
    a.dsn = positional.get(0);
    if (a.goOn && a.checkpoints == null) {
      throw error("argument --go-on: from which checkpoints? (--checkpoints DIR)");
    }
    if (a.goOn && a.goOnFrom != null) {
      throw error("argument --go-on-from: not with --go-on");
    }
    if (a.checkpointKeepRepair && a.checkpoints == null) {
      throw error("argument --checkpoint-keep-repair: among which checkpoints? (--checkpoints DIR)");
    }
    if (a.checkpointKeepSettle && a.checkpoints == null) {
      throw error("argument --checkpoint-keep-settle: among which checkpoints? (--checkpoints DIR)");
    }
    if (a.margin < 0) {
      throw error("argument --margin: not less than 0, not " + Num.g(a.margin));
    }
    if (a.via != null && !(a.via[1] > 0 && a.via[1] < a.via[0])) {
      throw error("argument --via: a hole of " + Num.g(a.via[1]) + " mm in a via of " + Num.g(a.via[0]) + " mm");
    }
    if (a.checkpointEvery < 1) {
      throw error("argument --checkpoint-every: at least 1, not " + a.checkpointEvery);
    }
    return a;
  }

  private static String display(String name) {
    return name.equals("--output") ? "-o/--output" : name;
  }

  private static boolean isNumber(String s) {
    return Num.isNumber(s) && !s.startsWith("--");
  }

  private static boolean looksLikeOption(String s) {
    return s.startsWith("-") && !s.equals("-") && !isNumber(s);
  }

  /**
   * What of the arguments a checkpoint of the run depends on, one a line: every setting but where
   * the output goes, the threads, the progress bar, the checkpoints themselves and the board ({@link
   * #boardOf}).
   */
  public static String settingsOf(Args args) {
    StringBuilder b = new StringBuilder();
    for (java.lang.reflect.Field f : Args.class.getFields()) {
      if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
        continue;
      }
      String n = f.getName();
      if (List.of("output", "svg", "workers", "quiet", "checkpoints", "checkpointEvery", "goOn", "goOnFrom", "pairsFrom", "checkpointKeepRepair", "checkpointKeepSettle", "dsn", "kicadPro")
          .contains(n)) {
        continue;
      }
      try {
        Object v = f.get(args);
        String text =
            v instanceof double[] d ? java.util.Arrays.toString(d)
                : v instanceof int[] d ? java.util.Arrays.toString(d)
                : String.valueOf(v);
        b.append(n).append('=').append(text).append('\n');
      } catch (IllegalAccessException e) {
        throw new IllegalStateException(e);
      }
    }
    return b.toString();
  }

  /** The board and its KiCad project, by what is in them, not where they are. */
  public static String boardOf(Args args) {
    return "board " + digestOf(args.dsn) + (args.kicadPro != null ? " project " + digestOf(args.kicadPro) : "");
  }

  private static String digestOf(String file) {
    try {
      java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
      return java.util.HexFormat.of().formatHex(md.digest(java.nio.file.Files.readAllBytes(java.nio.file.Path.of(file))));
    } catch (java.io.IOException | java.security.NoSuchAlgorithmException e) {
      return "unreadable " + file;
    }
  }

  // ---- the command ----

  /** {@code v} with {@code digits} decimals; "nan", "inf" or "-inf" where it is no number. */
  static String fixed(double v, int digits) {
    if (Double.isNaN(v)) {
      return "nan";
    }
    if (Double.isInfinite(v)) {
      return v > 0 ? "inf" : "-inf";
    }
    return Num.fixed(v, digits);
  }

  public static int main(String[] argv) {
    return main(List.of(argv), System.out, System.err);
  }

  public static int main(List<String> argv) {
    return main(argv, System.out, System.err);
  }

  /** Runs the command; returns its exit status. */
  public static int main(List<String> argv, PrintStream out, PrintStream err) {
    Args args;
    try {
      args = parse(argv);
    } catch (Usage u) {
      (u.status == 0 ? out : err).print(u.getMessage());
      return u.status;
    }
    try {
      return run(args, out, err);
    } catch (IOException | RuntimeException | Error e) {
      return failed(e, err);
    }
  }

  /**
   * Says on {@code err} why a run gave no result, and returns its exit status: a wrong command (an
   * argument may be found wrong only when its file is looked for), an input that cannot be used
   * ({@link Notes#INPUT}), no memory left ({@link Notes#MEMORY}), or a fault of the router, with its
   * stack trace ({@link Notes#FAULT}).
   */
  public static int failed(Throwable e, PrintStream err) {
    if (e instanceof Usage u) {
      err.print(u.getMessage());
      return u.status;
    }
    if (e instanceof OutOfMemoryError) {
      err.println(
          PROG + ": error: out of memory (" + e.getMessage() + "): give Java a larger heap, -Xmx; it had "
              + (Runtime.getRuntime().maxMemory() >> 20) + " MB");
      return Notes.MEMORY;
    }
    if (e instanceof java.nio.file.NoSuchFileException) {
      err.println(PROG + ": error: there is no file " + e.getMessage());
      return Notes.INPUT;
    }
    if (e instanceof IOException || e instanceof java.io.UncheckedIOException || e instanceof IllegalArgumentException) {
      err.println(PROG + ": error: " + e.getMessage());
      return Notes.INPUT;
    }
    err.println(PROG + ": error: the router failed, a fault of its own to report:");
    e.printStackTrace(err);
    return Notes.FAULT;
  }

  /** The board read and its rules set as the arguments say, ready to be routed. */
  public record Prepared(Design design, double wantClearance, double wantEdge, Options options) {}

  /**
   * Reads the DSN and sets its rules as the arguments say, saying what it does on {@code out}: the
   * part of {@code main} before the routing.
   */
  public static Prepared prepare(Args args, PrintStream out) throws IOException {
    checkSwitches();
    Design design = Dsn.readDsn(args.dsn, args.layers);
    String pro = args.kicadPro != null && !args.kicadPro.isEmpty() ? args.kicadPro : null;
    if (pro != null && !Files.exists(Path.of(pro))) {
      throw error("--kicad-pro: there is no file " + pro);
    }
    SetUp set = new SetUp();
    set.ignoreKeepouts = args.ignoreKeepouts;
    set.traceWidth = args.traceWidth != null ? args.traceWidth : 0.0;
    set.clearance = args.clearance != null ? args.clearance : 0.0;
    set.viaDiameter = args.via != null ? args.via[0] : 0.0;
    set.viaDrill = args.via != null ? args.via[1] : 0.0;
    set.pairWidth = args.pair != null ? args.pair[0] : 0.0;
    set.pairGap = args.pair != null ? args.pair[1] : 0.0;
    set.pairNames = args.pairNames;
    set.edgeClearance = args.edgeClearance;
    set.project = pro != null ? pro : rsplitDot(args.dsn) + ".kicad_pro";
    set.margin = args.margin;
    set.dsnAlone = args.dsnAlone;
    set.poursAsPlanes = args.poursAsPlanes;
    set.routePowerLayers = args.routePowerLayers;
    SetUp.Wanted want = set.apply(design, out::println);
    String without = args.noTeardrops ? "" : Ses.teardropsLeftOut(design, args.sesTeardrops);
    if (!without.isEmpty()) {
      out.println(without);
    }
    Options options = new Options();
    options.vias = !args.noVias;
    options.teardrops = !args.noTeardrops;
    options.stitch = !args.oneVia;
    options.portfolio = args.portfolio;
    options.heat = args.heat;
    options.narrow = !args.noNarrowing;
    options.narrowNets = args.narrowNets;
    options.fanout = !args.noFanout;
    options.fanoutFirst = !args.fanoutLast;
    options.dogbone = !args.noDogbone;
    options.escape = !args.noEscape;
    options.breakout = !args.noBreakout;
    options.fast = args.fast;
    options.breakoutBack = args.breakoutBack;
    options.sortPours = !args.poursAsPlanes;
    options.ends = !args.noEnds;
    options.branches = !args.noBranches;
    options.planes = !args.routePowerLayers;
    if (args.dogboneDepth != null) {
      options.dogboneDepth = args.dogboneDepth;
    }
    return new Prepared(design, want.clearance(), want.edge(), options);
  }

  /** Something in the way of an open connection or plane pad, in words. */
  static String said(Diagnosis.Blocker b, Map<Integer, String> names) {
    return b.said(names);
  }

  /** Why one connection or plane pad is open, in words ({@code plan.Diagnosis}). */
  public static String whyNote(Diagnosis.Open o, Board board) {
    Map<Integer, String> names = board.netNames;
    switch (o.cause()) {
      case FITS:
        return "there is room for it now: the room came after it was last tried";
      case VIA:
        {
          List<String> by = new ArrayList<>();
          for (Diagnosis.Blocker b : o.blockers()) {
            if (by.size() < 4 && !by.contains(said(b, names))) {
              by.add(said(b, names));
            }
          }
          return "its way has room, but the via it needs does not fit ("
              + o.note()
              + ")"
              + (by.isEmpty() ? "" : ": beside it " + String.join(", ", by));
        }
      case RULE:
        {
          List<String> with = new ArrayList<>();
          for (Diagnosis.Blocker b : o.blockers()) {
            if (!with.contains(said(b, names))) {
              with.add(said(b, names));
            }
          }
          return "it has room by the count of the gaps, but its trace broke a rule there: "
              + o.note()
              + (o.layer() >= 0 && o.layer() < board.layers.size()
                  ? " on " + board.layers.get(o.layer()) + " at (" + Num.fixed(o.x(), 3) + ", " + Num.fixed(o.y(), 3) + ")"
                  : "")
              + (with.isEmpty() ? "" : ", with " + String.join(", ", with));
        }
      case CHANNEL:
      case CROSSING:
        {
          List<String> parts = new ArrayList<>();
          int crossed = 0;
          for (Diagnosis.Blocker b : o.blockers()) {
            crossed += b.kind() == Diagnosis.Kind.WIRE ? 1 : 0;
          }
          if (o.cause() == Diagnosis.Cause.CROSSING) {
            parts.add("no way but across other traces");
          }
          if (!o.tight().isEmpty()) {
            Diagnosis.Tight t = o.tight().get(0);
            int narrow = 0;
            int closed = 0;
            for (Diagnosis.Tight x : o.tight()) {
              narrow += x.narrow() ? 1 : 0;
              closed += x.lost() > 1e-9 ? 1 : 0;
            }
            parts.add(
                "no room in "
                    + o.tight().size()
                    + (o.tight().size() == 1 ? " gap" : " gaps")
                    + " on its way ("
                    + (narrow > 0 ? narrow + " too narrow for its trace with nothing in it, " : "")
                    + (closed > 0 ? closed + " narrowed after a rule was broken there, " : "")
                    + "the first on "
                    + board.layers.get(t.layer())
                    + " between "
                    + (t.a() == null ? "open space" : said(t.a(), names))
                    + " and "
                    + (t.b() == null ? "open space" : said(t.b(), names))
                    + ")");
          }
          if (crossed > 0) {
            // (which, up to three: a pair's lead in the way of the other's is told apart so)
            List<String> which = new ArrayList<>();
            for (Diagnosis.Blocker b : o.blockers()) {
              if (b.kind() == Diagnosis.Kind.WIRE && which.size() < 3 && !which.contains(said(b, names))) {
                which.add(said(b, names));
              }
            }
            parts.add(crossed + (crossed == 1 ? " trace" : " traces") + " in the way (" + String.join(", ", which) + (crossed > which.size() ? ", ..." : "") + ")");
          }
          return String.join("; ", parts);
        }
      case WALLED:
        {
          List<String> by = new ArrayList<>();
          for (Diagnosis.Blocker b : o.blockers()) {
            if (by.size() < 4 && !by.contains(said(b, names))) {
              by.add(said(b, names));
            }
          }
          return "no way at all, even across other traces"
              + (o.note().isEmpty() ? "" : ": " + o.note() + ", and there is no way on from there")
              + (by.isEmpty() ? "" : "; round it " + String.join(", ", by))
              + (o.tight().isEmpty()
                  ? ""
                  : "; " + o.tight().size() + (o.tight().size() == 1 ? " gap" : " gaps") + " out of there too narrow for its trace");
        }
      case NO_PLANE:
        return "no copper of its plane within reach"
            + (Double.isNaN(o.far()) ? "" : " (the nearest is " + fixed(o.far(), 1) + " mm away)");
      case NO_PLACE:
        {
          List<String> by = new ArrayList<>();
          for (Diagnosis.Blocker b : o.blockers()) {
            if (by.size() < 3 && !by.contains(said(b, names))) {
              by.add(said(b, names));
            }
          }
          if (by.isEmpty()) {
            return "its plane is within reach, but nowhere there wide enough for a via or a stub";
          }
          return "its plane is within reach, but there is no place for a via or a stub"
              + (o.free() > 0
                  ? ": "
                      + o.free()
                      + (o.free() == 1 ? " place" : " places")
                      + " would be free but for the router's own, "
                  : ": in the way ")
              + String.join(", ", by);
        }
      default:
        return "not diagnosed: " + o.note();
    }
  }

  /**
   * What to tell the user about why the open connections and plane pads are open: a line per part
   * that is in their way ({@code plan.Diagnosis.issues}), with what of the router's own stands
   * there, the nets whose traces do, or else what of the board does. Empty if nothing is open.
   */
  public static List<String> whyNotes(List<Diagnosis.Open> why, Board board) {
    List<String> out = new ArrayList<>();
    if (why.isEmpty()) {
      return out;
    }
    Map<Integer, String> names = board.netNames;
    Map<Integer, Pad> pads = pads(board);
    for (Diagnosis.Issue issue : Diagnosis.issues(why, pads)) {
      int conns = 0;
      Map<Diagnosis.Cause, Integer> causes = new TreeMap<>();
      List<String> planePads = new ArrayList<>();
      for (Diagnosis.Open o : issue.open()) {
        causes.merge(o.cause(), 1, Integer::sum);
        if (o.planePad()) {
          planePads.add(end(pads, o.src()));
        } else {
          conns++;
        }
      }
      List<String> what = new ArrayList<>();
      if (conns > 0) {
        what.add(conns + (conns == 1 ? " connection" : " connections"));
      }
      if (!planePads.isEmpty()) {
        planePads.sort(null);
        what.add(
            planePads.size() + (planePads.size() == 1 ? " plane pad (" : " plane pads (") + listed(planePads) + ")");
      }
      List<String> how = new ArrayList<>();
      for (var e : causes.entrySet()) {
        how.add(
            e.getValue()
                + switch (e.getKey()) {
                  case FITS -> " with room now";
                  case VIA -> " whose via does not fit";
                  case RULE -> " whose trace broke a rule";
                  case CHANNEL -> " with no room in a gap";
                  case CROSSING -> " with traces across the way";
                  case WALLED -> " walled in";
                  case NO_PLANE -> " with no copper of the plane within reach";
                  case NO_PLACE -> " with no place for a via";
                  case UNKNOWN -> " not diagnosed";
                });
      }
      // in the way: the router's own vias and stubs, the nets of its traces, the board's own
      Map<String, Integer> ownCount = new LinkedHashMap<>(); // (a via and its stub are one thing here)
      Map<String, Integer> nets = new LinkedHashMap<>();
      Map<String, List<String>> ofPart = new LinkedHashMap<>(); // (the board's pads, by part)
      List<String> other = new ArrayList<>();
      for (var e : issue.blockers().entrySet()) {
        Diagnosis.Blocker b = e.getKey();
        if (b.kind() == Diagnosis.Kind.WIRE) {
          nets.merge(names.getOrDefault(b.net(), String.valueOf(b.net())), e.getValue(), Integer::sum);
        } else if (b.kind().own()) {
          ownCount.merge(said(b, names), e.getValue(), Math::max);
        } else if (b.kind() == Diagnosis.Kind.PAD) {
          ofPart.computeIfAbsent(Diagnosis.part(b.name()), k -> new ArrayList<>()).add(b.name());
        } else if (!other.contains(said(b, names))) {
          other.add(said(b, names));
        }
      }
      List<String> own = new ArrayList<>();
      for (var e : ownCount.entrySet()) {
        own.add(e.getKey() + (e.getValue() > 1 ? " (" + e.getValue() + ")" : ""));
      }
      List<String> fixed = new ArrayList<>();
      for (var e : ofPart.entrySet()) {
        fixed.add(
            e.getValue().size() == 1
                ? "pad " + e.getValue().get(0)
                : e.getValue().size() + " pads of " + e.getKey());
      }
      fixed.addAll(other);
      List<Map.Entry<String, Integer>> byNet = new ArrayList<>(nets.entrySet());
      byNet.sort((x, y) -> Integer.compare(y.getValue(), x.getValue())); // (stable)
      List<String> traces = new ArrayList<>();
      for (var e : byNet) {
        traces.add(e.getKey() + (e.getValue() > 1 ? " (" + e.getValue() + ")" : ""));
      }
      List<String> way = new ArrayList<>();
      if (!own.isEmpty()) {
        way.add("the router's own: " + listed(own));
      }
      if (!traces.isEmpty()) {
        way.add("traces of " + listed(traces));
      }
      if (own.isEmpty() && traces.isEmpty() && !fixed.isEmpty()) {
        way.add("the board's own: " + listed(fixed));
      }
      out.add(
          (issue.net() >= 0
                  ? "the plane of " + names.getOrDefault(issue.net(), String.valueOf(issue.net()))
                  : "at " + issue.at())
              + ": "
              + String.join(" and ", what)
              + " open, "
              + String.join(", ", how)
              + (way.isEmpty() ? "" : ". In the way: " + String.join("; ", way)));
    }
    return out;
  }

  /**
   * What became of a differential pair, in a line: each net's length, layers and vias, and how the
   * two lengths differ against the pair's skew limit.
   */
  public static String pairNote(Pairs.Report r, Board board) {
    String[] sides = new String[2];
    Pairs.Half[] halves = {r.p(), r.n()};
    if (r.routed() && r.p().length() + r.n().length() == 0) {
      // nothing of it was routed and nothing is open: its traces were on the board and are kept
      boolean p = false;
      boolean n = false;
      for (to.etc.rr.board.Obstacle o : board.obstacles) {
        p |= o.wired && o.netId == r.p().net();
        n |= o.wired && o.netId == r.n().net();
      }
      if (p && n) {
        return r.pair().name() + ": on the board already, its traces kept as they are (not measured)";
      }
    }
    for (int i = 0; i < 2; i++) {
      Pairs.Half h = halves[i];
      List<String> on = new ArrayList<>();
      for (int layer : h.layers()) {
        on.add(board.layers.get(layer));
      }
      sides[i] =
          (i == 0 ? "P " : "N ")
              + (h.routed() ? "" : "OPEN, ")
              + (on.isEmpty()
                  ? "no trace"
                  : fixed(h.length(), 3) + " mm on " + String.join(" and ", on))
              + (h.vias() == 0 ? "" : ", " + h.vias() + (h.vias() == 1 ? " via" : " vias"));
    }
    double limit = r.pair().skewLimit();
    boolean bare = r.pair().skewDefault();
    String skew;
    if (!r.routed()) {
      skew = "not routed in full";
    } else {
      skew =
          "lengths differ by "
              + fixed(r.differ(), 3)
              + " mm"
              + (r.over()
                  ? ", OVER the limit of " + Num.g(limit) + (bare ? " (the default)" : "")
                  : " (limit " + Num.g(limit) + (bare ? ", the default" : "") + ")");
    }
    String coupled =
        r.p().length() + r.n().length() > 0
            ? "; coupled " + Math.round(100 * r.share()) + " %, together " + Math.round(100 * r.togetherShare()) + " %"
            : "";
    return r.pair().name() + ": " + (r.how().isEmpty() ? "" : r.how() + "; ") + sides[0] + "; " + sides[1] + "; " + skew + coupled + pairLong(r, board);
  }

  /** How many times the way between its pads a pair's net is long before its line says so ({@link #pairLong}). */
  static final double PAIR_LONG = 3.0;

  /** mm: and by how much it is longer at least (a short pair that fans out of a chip is no detour). */
  static final double PAIR_LONG_MORE = 10.0;

  /**
   * The warning in a pair's line when it was laid a long way round: the longer of its two nets is {@link #PAIR_LONG}
   * times the shortest tree over that net's pads or more. Such a pair is in one piece, coupled and within its skew,
   * and nothing else says that it is several times the loss and the delay it need be. "" otherwise.
   */
  static String pairLong(Pairs.Report r, Board board) {
    if (!r.routed()) {
      return "";
    }
    double worst = 0.0;
    double is = 0.0;
    double need = 0.0;
    for (Pairs.Half h : new Pairs.Half[] {r.p(), r.n()}) {
      double tree = apart(board, h.net());
      if (tree > 1e-9 && h.length() - tree >= PAIR_LONG_MORE && h.length() / tree > worst) {
        worst = h.length() / tree;
        is = h.length();
        need = tree;
      }
    }
    return worst >= PAIR_LONG ? "; WARNING, a long way round: " + fixed(is, 1) + " mm between pads " + fixed(need, 1) + " mm apart, " + fixed(worst, 1) + " times" : "";
  }

  /** mm: the shortest tree over the middles of a net's pads (the vias and the islands of its pours are no pads). */
  static double apart(Board board, int net) {
    List<double[]> at = new ArrayList<>();
    for (Pad p : board.pads) {
      if (p.netId == net && !p.isVia && p.boneOf < 0 && !p.island) {
        at.add(p.centre());
      }
    }
    int k = at.size();
    if (k < 2) {
      return 0.0;
    }
    double[] far = new double[k];
    boolean[] in = new boolean[k];
    java.util.Arrays.fill(far, Double.POSITIVE_INFINITY);
    far[0] = 0.0;
    double sum = 0.0;
    for (int step = 0; step < k; step++) {
      int best = -1;
      for (int i = 0; i < k; i++) {
        if (!in[i] && (best < 0 || far[i] < far[best])) {
          best = i;
        }
      }
      in[best] = true;
      sum += far[best];
      for (int i = 0; i < k; i++) {
        if (!in[i]) {
          far[i] = Math.min(far[i], Math.hypot(at.get(i)[0] - at.get(best)[0], at.get(i)[1] - at.get(best)[1]));
        }
      }
    }
    return sum;
  }

  /**
   * What became of the balls of area arrays whose connections are open ({@code plan.Escape}): how
   * many have a trace out of their array to a via, and which have none and why.
   */
  public static List<String> escapeNotes(RoutingResult result) {
    List<String> out = new ArrayList<>();
    Map<Integer, Pad> pads = pads(result.board);
    if (!result.escapes.isEmpty()) {
      List<String> names = new ArrayList<>();
      for (to.etc.rr.plan.Escape.Made m : result.escapes) {
        names.add(end(pads, m.ball()));
      }
      int n = names.size();
      out.add(
          n
              + (n == 1 ? " ball of an open connection has" : " balls of open connections have")
              + " a trace out of the array to a via, to route on from by hand: "
              + String.join(", ", names));
    }
    Map<String, List<String>> byWhy = new LinkedHashMap<>();
    for (to.etc.rr.plan.Escape.Left l : result.stuck) {
      byWhy.computeIfAbsent(l.why(), k -> new ArrayList<>()).add(end(pads, l.ball()));
    }
    for (var e : byWhy.entrySet()) {
      int n = e.getValue().size();
      out.add(
          n
              + (n == 1 ? " ball of an open connection has" : " balls of open connections have")
              + " no trace out of the array ("
              + e.getKey()
              + "): "
              + String.join(", ", e.getValue()));
    }
    return out;
  }

  /** A connection's end by name: a dog-bone's via by its ball's. */
  /**
   * The pins an open connection leaves with nothing joined to them, in a line: the worst kind of open connection, for
   * such a pin floats, where another open connection only parts a net in two pieces that each still hold several
   * pins. A pin counts as joined when a routed connection of its net ends on it, when its copper touches another
   * pad of its net, or when the board's own kept traces lead from it to one; a net with a plane is left out (its
   * pads are joined through the plane, and those that are not have a line of their own).
   */
  public static List<String> aloneNotes(RoutingResult result) {
    Board board = result.board;
    Map<Integer, Pad> pads = pads(board);
    Map<Integer, List<Integer>> open = new TreeMap<>(); // net -> its open connections
    for (int wire : result.unrouted) {
      Connection c = result.connections.get(wire);
      if (c != null && !board.planeNets.contains(c.netId)) {
        open.computeIfAbsent(c.netId, k -> new ArrayList<>()).add(wire);
      }
    }
    java.util.Set<Integer> not = java.util.Set.copyOf(result.unrouted);
    List<String> nets = new ArrayList<>();
    int count = 0;
    for (var e : open.entrySet()) {
      int net = e.getKey();
      List<Obstacle> copper = new ArrayList<>();
      for (Obstacle o : board.obstacles) {
        if (o.wired && o.netId == net) {
          copper.add(o);
        }
      }
      // the pads of the net by the piece of copper each is on before the routing, then joined by what was routed
      Map<Integer, Integer> piece = new LinkedHashMap<>(to.etc.rr.plan.Context.keptGroups(board, net, copper));
      boolean known = true;
      for (Connection c : result.connections.values()) {
        if (c.netId != net) {
          continue;
        }
        if (!piece.containsKey(c.src) || !piece.containsKey(c.dst)) {
          known = false; // (an end that is no pad of the board's: nothing is said of this net)
          break;
        }
        if (!not.contains(c.wireId)) {
          int a = piece.get(c.src);
          int b = piece.get(c.dst);
          piece.replaceAll((k, v) -> v == Math.max(a, b) ? Math.min(a, b) : v);
        }
      }
      if (!known) {
        continue;
      }
      Map<Integer, Integer> pins = new java.util.HashMap<>(); // piece -> the pins on it (a zone's copper counts as many)
      for (var q : piece.entrySet()) {
        Pad p = pads.get(q.getKey());
        if (p != null && (p.island || !p.isVia || p.boneOf >= 0)) {
          pins.merge(q.getValue(), p.island ? 2 : 1, Integer::sum);
        }
      }
      List<String> alone = new ArrayList<>();
      for (int wire : e.getValue()) {
        Connection c = result.connections.get(wire);
        for (int end : new int[] {c.src, c.dst}) {
          String name = end(pads, end);
          if (pins.getOrDefault(piece.get(end), 0) == 1 && !alone.contains(name)) {
            alone.add(name);
          }
        }
      }
      if (!alone.isEmpty()) {
        count += alone.size();
        nets.add(board.netNames.getOrDefault(net, String.valueOf(net)) + ": " + String.join(", ", alone));
      }
    }
    if (count == 0) {
      return List.of();
    }
    return List.of(
        count
            + (count == 1 ? " pin of an open connection has" : " pins of open connections have")
            + " nothing joined to "
            + (count == 1 ? "it" : "them")
            + " (floating; look at these first): "
            + String.join("; ", nets));
  }

  static String end(Map<Integer, Pad> pads, int pad) {
    Pad p = pads.get(pad);
    if (p == null) {
      return "pad " + pad;
    }
    return p.boneOf >= 0 && pads.containsKey(p.boneOf) ? pads.get(p.boneOf).name : p.name;
  }

  static int run(Args args, PrintStream out, PrintStream err) throws IOException {
    return route(args, out, err).status();
  }

  /** What the command did: its exit status, the routing and the measure of the SES it wrote. */
  public record Outcome(int status, RoutingResult result, Check.Measured measured, String ses, Design design) {}

  /** The command, as {@link #main} runs it, with what it made. */
  public static Outcome route(Args args, PrintStream out, PrintStream err) throws IOException {
    return route(args, out, err, a -> {});
  }

  /**
   * {@link #route(Args, PrintStream, PrintStream)}, with {@code tune} given the router's arguments
   * before the routing starts (the bench: cost parameters set by name, every variant raced).
   */
  public static Outcome route(
      Args args, PrintStream out, PrintStream err, java.util.function.Consumer<Router.Args> tune)
      throws IOException {
    checkSwitches();
    out.println(Version.made());
    Accel.Status status = Accel.check();
    if (!status.warning().isEmpty()) {
      err.println(status.warning());
    } else {
      out.println(
          status.message()
              + (status.seconds() > 3 ? " [" + fixed(status.seconds(), 0) + " s to compile]" : ""));
    }
    out.flush();
    Prepared prepared = prepare(args, out);
    Design design = prepared.design();
    double wantClearance = prepared.wantClearance();
    double wantEdge = prepared.wantEdge();
    out.flush();
    ProgressEstimate.ProgressBar bar = args.quiet ? null : new ProgressEstimate.ProgressBar();
    Router.Args routerArgs =
        Router.args()
            .options(prepared.options())
            .seed(args.seed)
            .workers(args.workers)
            .events(bar != null ? bar::event : null);
    if (args.checkpoints != null || args.goOnFrom != null || args.pairsFrom != null) {
      java.nio.file.Path dir = args.checkpoints != null ? java.nio.file.Path.of(args.checkpoints) : null;
      routerArgs.checkpoints =
          new to.etc.rr.plan.Checkpoint.Run(
              dir,
              args.checkpointEvery,
              args.goOnFrom != null ? java.nio.file.Path.of(args.goOnFrom) : args.goOn ? dir : null,
              args.goOnFrom == null,
              settingsOf(args),
              boardOf(args));
      routerArgs.checkpoints.pairsFrom = args.pairsFrom != null ? java.nio.file.Path.of(args.pairsFrom) : null;
      routerArgs.checkpoints.keepRepair = args.checkpointKeepRepair;
      routerArgs.checkpoints.keepSettle = args.checkpointKeepSettle;
    }
    tune.accept(routerArgs);
    RoutingResult result;
    try {
      result = Router.routeBoard(design.board, routerArgs);
    } catch (to.etc.rr.board.BadInput e) {
      throw e;
    } catch (IllegalArgumentException e) { // (the input was read: from here on it is a fault, failed)
      throw new IllegalStateException(e.toString(), e);
    }
    if (bar != null) {
      bar.finish();
    }
    RoutingResult.Stats stats = result.stats;
    String output = args.output != null ? args.output : rsplitDot(args.dsn) + ".ses";
    Ses.writeSes(design, result, output, Ses.teardrops(design, args.sesTeardrops));
    List<String> perLayer = new ArrayList<>();
    for (var e : stats.wiresPerLayer.entrySet()) {
      perLayer.add(e.getKey() + ": " + e.getValue());
    }
    out.println(
        (result.stopped ? result.stoppedHead() : stats.routed + "/" + stats.connections + " connections routed")
            + " ("
            + String.join(", ", perLayer)
            + "; "
            + stats.vias
            + " vias), length ratio "
            + fixed(stats.lengthRatio, 3)
            + ", "
            + fixed(stats.timeTotal, 1)
            + "s -> "
            + output);
    for (String line : stats.dropped) {
      out.println("WARNING: " + line); // (a variant of the race that failed: a fault to report)
    }
    Map<Integer, String> names = design.netNames();
    Map<Integer, Pad> pads = pads(result.board);
    Map<Integer, Diagnosis.Open> whyOf = new LinkedHashMap<>();
    for (Diagnosis.Open o : result.why) {
      if (!o.planePad()) {
        whyOf.put(o.wire(), o);
      }
    }
    for (int wire : result.unrouted) {
      Connection conn = result.connections.get(wire);
      out.println(
          "  unrouted: net "
              // (a pair's lead is a net of the routed board only: "NAME (to a)")
              + names.getOrDefault(
                  conn.netId, result.board.netNames.getOrDefault(conn.netId, String.valueOf(conn.netId)))
              + ": "
              + end(pads, conn.src)
              + " -> "
              + end(pads, conn.dst)
              + (whyOf.containsKey(wire) ? ": " + whyNote(whyOf.get(wire), result.board) : ""));
    }
    for (String line : aloneNotes(result)) {
      out.println("  " + line);
    }
    for (String line : escapeNotes(result)) {
      out.println("  " + line);
    }
    if (stats.stubbed != 0) {
      out.println("  " + stats.stubbed + " pads joined to their net's plane by a via laid in the maps (-Dwe.planes.stubs)");
    }
    if (stats.fanout != 0) {
      out.println("  " + stats.fanout + " vias placed to join pads to their net's plane");
    }
    if (!stats.planeLeft.isEmpty()) {
      out.println("  " + planeLeftNote(stats.planeLeft, result.board));
    }
    for (Diagnosis.Open o : result.why) {
      if (o.planePad()) {
        out.println("  no plane: " + end(pads, o.src()) + ": " + whyNote(o, result.board));
      }
    }
    List<String> whys = whyNotes(result.why, result.board);
    if (!whys.isEmpty()) {
      out.println("  what is open, by the part in its way:");
      for (String line : whys) {
        out.println("    " + line);
      }
    }
    if (!stats.poured.isEmpty()) {
      out.println("  " + stats.poured);
    }
    if (!stats.powered.isEmpty()) {
      out.println("  " + stats.powered);
    }
    if (!stats.stitched.isEmpty()) {
      out.println("  " + stats.stitched);
    }
    if (!stats.mainVias.isEmpty()) {
      out.println("  when the board was finished: " + stats.mainVias);
    }
    if (!stats.viasShort.isEmpty()) {
      out.println("  WARNING: " + stats.viasShort + ":");
      for (RoutingResult.Remark r : stats.remarks) {
        if (r.topic().equals("viasShort")) {
          out.println("    " + r.title());
        }
      }
    }
    if (!stats.viasOnPads.isEmpty()) {
      out.println("  WARNING: " + stats.viasOnPads + ":");
      for (RoutingResult.Remark r : stats.remarks) {
        if (r.topic().equals("viaOnPad")) {
          out.println("    " + r.title());
        }
      }
    }
    if (!stats.paired.isEmpty()) {
      out.println("  " + stats.paired);
    }
    if (!stats.necked.isEmpty()) {
      out.println("  " + stats.necked);
    }
    if (!stats.branched.isEmpty()) {
      out.println("  " + stats.branched);
    }
    if (!stats.brokenOut.isEmpty()) {
      out.println("  " + stats.brokenOut);
    }
    if (!stats.dogboned.isEmpty()) {
      out.println("  " + stats.dogboned + "; " + stats.dogbones + " kept");
    }
    if (!stats.narrowed.isEmpty()) {
      out.println("  " + narrowedNote(stats.narrowed, names));
    }
    if (!stats.buriedPads.isEmpty()) {
      out.println("  " + unreachableNote(stats.buriedPads, result.board));
    }
    if (!result.pairs.isEmpty()) {
      out.println(to.etc.rr.plan.PairNets.ON ? "  differential pairs:" : "  differential pairs, each net routed by itself:");
      for (Pairs.Report r : result.pairs) {
        out.println("    " + pairNote(r, result.board));
      }
      List<to.etc.rr.plan.Splits.Crossed> crossed = splits(design, result);
      if (!crossed.isEmpty()) {
        out.println("  " + to.etc.rr.plan.Splits.heading(crossed) + ":");
        for (var c : crossed) {
          out.println("    " + to.etc.rr.plan.Splits.said(c, design.board));
        }
      }
    }
    List<to.etc.rr.plan.Thin.Run> thin = thin(design, result);
    if (!thin.isEmpty()) {
      out.println("  " + to.etc.rr.plan.Thin.heading() + ":");
      for (String line : to.etc.rr.plan.Thin.lines(thin, design.board)) {
        out.println("    " + line);
      }
    }
    if (!result.pairsShort.isEmpty()) {
      int n = result.pairsShort.size();
      out.println("WARNING: " + n + (n == 1 ? " pair is" : " pairs are") + " too short to need coupling, routed as two loose nets:");
      for (String line : result.pairsShort) {
        out.println("  " + line);
      }
    }
    if (!result.pairsFailed.isEmpty()) {
      int n = result.pairsFailed.size();
      out.println(
          result.stopped
              ? "STOPPED. " + result.stoppedWhy() + " Lay " + (n == 1 ? "this pair" : "these pairs") + " by hand"
                  + " (or change the placement), lock " + (n == 1 ? "it" : "them") + ", and route again; or route the whole board all the same,"
                  + " with a pair that cannot be laid as two loose traces: -Dwe.pairs.stop=false"
              : "FAILED: " + n + (n == 1 ? " pair is" : " pairs are") + " not as asked; the rest is routed:");
      for (String line : result.pairsFailed) {
        out.println("  " + line);
      }
    }
    if (!result.planes.isEmpty()) {
      int open = 0;
      for (var c : result.planes) {
        open += c.open();
      }
      out.println(
          "  the plane nets as the routing leaves them, by an estimate of the fill"
              + (open == 0 ? ": all joined" : ": " + open + (open == 1 ? " connection" : " connections") + " open"));
      for (String line : to.etc.rr.plan.Planes.said(result.planes, result.board)) {
        out.println("    " + line);
      }
    }
    Check.Measured m = Check.measure(design, output, wantClearance, wantEdge);
    out.println(
        "measured from "
            + Path.of(output).getFileName()
            + ": smallest gap trace-pad "
            + fixed(m.trackToPad, 4)
            + ", trace-trace "
            + fixed(m.trackToTrack, 4)
            + " (rule "
            + Num.g(m.requiredClearance)
            + "), trace-edge "
            + fixed(m.trackToEdge, 4)
            + " (rule "
            + Num.g(m.requiredEdge)
            + ")"
            + (m.trackToKeepout == Double.POSITIVE_INFINITY
                ? ""
                : ", trace-keepout " + fixed(m.trackToKeepout, 4) + " (not inside)")
            + " mm; "
            + m.crossings
            + " crossings; widths "
            + (m.wrongWidth.isEmpty() ? "as ruled" : "WRONG for " + String.join(", ", m.wrongWidth))
            + (m.viasInKeepout == 0 ? "" : "; " + m.viasInKeepout + " vias in an area that forbids vias")
            + (m.viaToVia >= m.requiredClearance - Check.TOLERANCE
                ? ""
                : "; vias of two nets " + fixed(m.viaToVia, 4) + " apart (rule " + Num.g(m.requiredClearance) + ")")
            + (m.holeToHole >= m.requiredHoles - Check.TOLERANCE
                ? ""
                : "; via holes "
                    + fixed(m.holeToHole, 4)
                    + " apart (rule "
                    + Num.g(m.requiredHoles)
                    + ")")
            + Check.viasSaid(m)
            + " -> "
            + (m.ok() ? "OK" : "VIOLATIONS")
            + Check.whereSaid(m));
    if (args.svg != null) {
      Svg.exportResult(result, Path.of(args.svg));
    }
    out.flush();
    int exit = Notes.exit(result, m); // (its meaning: Notes.exit)
    if (args.notes != null) {
      Notes.write(Path.of(args.notes), args.dsn, design, result, m, output, exit);
      page(out, Path.of(args.notes), output, result);
    } else if (!args.noNotes) {
      // (not asked for by name: a notes file that cannot be made does not take the session's result with it)
      String beside = notesBeside(output);
      try {
        Notes.write(Path.of(beside), args.dsn, design, result, m, output, exit);
        page(out, Path.of(beside), output, result);
      } catch (IOException | RuntimeException e) {
        out.println("WARNING: the notes could not be written to " + beside + ": " + e);
        out.flush();
      }
    }
    return new Outcome(exit, result, m, output, design);
  }

  /** The page with a picture of each pair not laid, beside the notes; a page that cannot be written costs no more than itself. */
  private static void page(PrintStream out, Path notes, String ses, RoutingResult result) {
    Path file = Notes.pageBeside(notes);
    try {
      if (Notes.writePage(file, ses, result)) {
        out.println("the pairs that were not laid, each with a picture of where its trouble is: " + file);
      }
    } catch (IOException e) {
      out.println("WARNING: the pictures of the pairs could not be written to " + file + ": " + e);
    }
    out.flush();
  }

  /** Where the notes on the session {@code ses} go when no place is named: its name with {@code .notes.json} for its extension. */
  public static String notesBeside(String ses) {
    return rsplitDot(ses) + ".notes.json";
  }

  /** The path without its extension. */
  static String rsplitDot(String path) {
    int dot = path.lastIndexOf('.');
    // (a dot in a directory's name, ../dir/board, is no extension's)
    return dot <= Math.max(path.lastIndexOf('/'), path.lastIndexOf(java.io.File.separatorChar)) ? path : path.substring(0, dot);
  }

  /** {@code os.path.splitext(path)[0]}. */
  static String rsplitExt(String path) {
    Path name = Path.of(path).getFileName();
    String base = name == null ? "" : name.toString();
    int dot = base.lastIndexOf('.');
    if (dot <= 0) {
      return path;
    }
    return path.substring(0, path.length() - (base.length() - dot));
  }
}
