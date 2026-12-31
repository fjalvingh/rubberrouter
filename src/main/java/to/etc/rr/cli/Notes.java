package to.etc.rr.cli;

import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import to.etc.rr.Router;
import to.etc.rr.Version;
import to.etc.rr.util.Num;
import to.etc.rr.board.Pad;
import to.etc.rr.io.Check;
import to.etc.rr.io.Design;
import to.etc.rr.plan.Connection;
import to.etc.rr.plan.Diagnosis;
import to.etc.rr.plan.Pairs;
import to.etc.rr.PairTrouble;
import to.etc.rr.plan.Planes;
import to.etc.rr.RoutingResult;

/**
 * The notes on a routing as JSON ({@code --notes FILE}): what the report the router prints says
 * about the result, one note each, with the pads and the place it is about, for a program to show
 * beside the board (the KiCad plugin's window of notes).
 *
 * <p>The file: {@code format} (1), {@code router} (its version), {@code made} (when), {@code
 * dsn}, {@code ses}, {@code summary} (routed, connections, vias, the exit status and what it means)
 * and {@code notes}, a list of objects:
 *
 * <ul>
 *   <li>{@code id}: the same note gets the same id from one routing to the next (kind, net, pads),
 *       so that what was marked done can be told apart;
 *   <li>{@code kind}: {@code rule} (the result breaks a design rule), {@code open} (a connection
 *       left open), {@code hand} (a ball given a trace out to a via, or none, to finish by hand),
 *       {@code plane} (a pad its plane does not reach, a plane net in pieces), {@code pair} (a
 *       differential pair not as asked, or how one came out), {@code remark} (what the router did
 *       that a designer should know: a net routed narrower than its class, a pour left to the
 *       fill; a net drawn narrower next to the pads it ends on, one note a net with its pads);
 *   <li>{@code severity}: {@code error}, {@code warning} or {@code info};
 *   <li>{@code net}, {@code pads} (pad names as in the DSN, {@code REF-PIN}), {@code parts} (part
 *       references, for a remark on a part), {@code cause} (for an
 *       open connection: why, in one word), {@code at} ({@code layer}, {@code x}, {@code y} in mm in
 *       the DSN's frame, where a place is known);
 *   <li>{@code title} (one line) and {@code text} (the router's whole explanation);
 *   <li>{@code picture}: for a differential pair not laid, where its trouble is, as the text of an SVG (its words drawn as
 *       outlines, for a reader of SVG that knows no text). Without it there is nothing to draw.
 * </ul>
 */
public final class Notes {
  private Notes() {}

  /** Exit status: a file could not be read or written, or the board cannot be routed as it is. */
  public static final int INPUT = 6;

  /** Exit status: the router ran out of memory. */
  public static final int MEMORY = 7;

  /** Exit status: the router failed, a fault of its own. */
  public static final int FAULT = 8;

  /**
   * The router's exit status for a result: 3 the SES breaks a rule (not to be used as it is),
   * whatever is routed; 4 clean, but a differential pair is not laid as asked (the run stopped after
   * the pairs, or routed it as two loose nets); 5 clean, but a routing variant failed and was left
   * out (a fault of the router: the result is good, though perhaps not the one it would have been);
   * 1 clean, but something is open or a pad cannot be reached; 0 everything routed and clean. (2 is a
   * wrong command; {@link #INPUT}, {@link #MEMORY} and {@link #FAULT}: there is no result.)
   */
  public static int exit(RoutingResult result, Check.Measured m) {
    return !m.ok()
        ? 3
        : !result.pairsFailed.isEmpty()
            ? 4
            : !result.stats.dropped.isEmpty()
            ? 5
            : result.unrouted.isEmpty() && result.stats.buriedPads.isEmpty() ? 0 : 1;
  }

  /**
   * Writes the notes on {@code result}, routed from the board {@code dsn} and written to {@code
   * ses}, to {@code file} (by the command line's {@code --notes} and by the window's, when it
   * brings the routing back).
   */
  public static void write(
      Path file,
      String dsn,
      Design design,
      RoutingResult result,
      Check.Measured m,
      String ses,
      int exit)
      throws IOException {
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("format", 1);
    out.put("router", "RubberRouter " + Version.VERSION);
    out.put("made", OffsetDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
    out.put("dsn", dsn);
    out.put("ses", ses);
    RoutingResult.Stats stats = result.stats;
    Map<String, Object> summary = new LinkedHashMap<>();
    summary.put("routed", stats.routed);
    summary.put("connections", stats.connections);
    summary.put("vias", stats.vias);
    summary.put("seconds", stats.timeTotal);
    summary.put("exit", exit);
    summary.put("said", said(exit, result));
    if (result.stopped) { // (the connections counted are then those of the pairs and the planes only: not to be shown)
      summary.put("stopped", true);
      summary.put("pairs_laid", result.pairsLaid);
      summary.put("pairs", result.pairsAsked);
    }
    out.put("summary", summary);
    out.put("notes", notes(design, result, m));
    Files.writeString(
        file,
        new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(out),
        StandardCharsets.UTF_8);
  }

  /** Where the page of pictures goes: beside the notes, {@code .pairs.html} for their {@code .notes.json} (or other extension). */
  public static Path pageBeside(Path notes) {
    String name = notes.getFileName().toString();
    String stem = name.endsWith(".notes.json") ? name.substring(0, name.length() - ".notes.json".length()) : Cli.rsplitDot(name);
    return notes.resolveSibling(stem + ".pairs.html");
  }

  /**
   * Writes the page that shows each pair not laid, with its picture (T102), for one who has no window of notes. Without such a pair no
   * page is made; one that an earlier run left is written over, so that it does not speak of a routing that is gone. Returns whether
   * there is something to look at.
   */
  static boolean writePage(Path file, String ses, RoutingResult result) throws IOException {
    boolean any = result.pairTroubles.stream().anyMatch(t -> t.picture() != null);
    if (!any && !Files.exists(file)) {
      return false;
    }
    StringBuilder b = new StringBuilder();
    b.append("<!DOCTYPE html>\n<html lang=\"en\"><head><meta charset=\"utf-8\"><title>Pairs not laid</title>\n<style>")
        .append("body{background:#14181a;color:#e8e4da;font-family:sans-serif;max-width:1180px;margin:2em auto;padding:0 1em;line-height:1.45}")
        .append("svg{width:100%;height:auto}h2{margin-top:2.5em}</style></head><body>\n<h1>Differential pairs not laid</h1>\n<p>")
        .append(html(Path.of(ses).getFileName().toString())).append(", ").append(html(OffsetDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))))
        .append(any ? ". Left the whole way of each pair, right the place of its trouble." : ". Every pair was laid.").append("</p>\n");
    for (PairTrouble t : result.pairTroubles) {
      b.append("<h2>").append(html(t.pair().name())).append("</h2>\n<p>").append(html(sentence(t.said()))).append("</p>\n<p><b>")
          .append(html(t.advice())).append("</b></p>\n").append(t.picture() == null ? "" : t.picture());
    }
    Files.writeString(file, b.append("</body></html>\n").toString(), StandardCharsets.UTF_8);
    return any;
  }

  private static String html(String s) {
    return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
  }

  /** What the exit status says about the result. */
  static String said(int exit, RoutingResult result) {
    if (result.stopped) {
      return result.stoppedWhy() + (exit == 3 ? " What was laid breaks a design rule: check it before you keep it." : "");
    }
    return switch (exit) {
      case 0 -> "Every connection routed, and the result measured clean.";
      case 1 -> "The result is clean, but some connections are open.";
      case 3 -> "The result breaks a design rule: check it before you keep it.";
      case 4 -> {
        int n = result.pairsFailed.size();
        yield (n == 1 ? "One differential pair is" : n + " differential pairs are") + " not laid as a pair, but as two loose traces"
            + (n == 1 ? "" : " each") + ". The rest of the board is routed.";
      }
      case 5 -> "The result is clean, but a routing variant failed and was left out: a fault to report.";
      default -> "The router ended with status " + exit + ".";
    };
  }

  static List<Map<String, Object>> notes(Design design, RoutingResult result, Check.Measured m) {
    List<Map<String, Object>> out = new ArrayList<>();
    Map<Integer, Pad> pads = new LinkedHashMap<>();
    for (Pad p : result.board.pads) {
      pads.put(p.padId, p);
    }
    Map<Integer, String> names = design.netNames();
    RoutingResult.Stats stats = result.stats;

    // the result breaks a rule
    if (!m.ok()) {
      String where = Check.whereSaid(m).trim();
      out.add(
          note(
              "rule",
              "error",
              "",
              List.of(),
              "The result breaks a design rule",
              "Measured from the session: the smallest gaps are trace-pad "
                  + Cli.fixed(m.trackToPad, 4)
                  + ", trace-trace "
                  + Cli.fixed(m.trackToTrack, 4)
                  + " mm against a clearance of "
                  + Cli.fixed(m.requiredClearance, 4)
                  + " mm"
                  + (m.wrongWidth.isEmpty() ? "" : "; widths wrong for " + String.join(", ", m.wrongWidth))
                  + (where.isEmpty() ? "" : ". Where: " + where)
                  + ". Run KiCad's design rule check."));
    }
    for (String line : stats.dropped) { // (a variant of the race that failed)
      out.add(note("rule", "warning", "", List.of(), "A routing variant failed", line));
    }

    // open connections
    Map<Integer, Diagnosis.Open> whyOf = new LinkedHashMap<>();
    for (Diagnosis.Open o : result.why) {
      if (!o.planePad()) {
        whyOf.put(o.wire(), o);
      }
    }
    Set<String> pairNets = new java.util.HashSet<>(); // (of a pair not laid: its own note, below, says where and why)
    for (PairTrouble t : result.pairTroubles) {
      if (!t.net().isEmpty()) {
        pairNets.add(t.net());
      }
    }
    for (int wire : result.stopped ? List.<Integer>of() : result.unrouted) { // (stopped: those of the pairs' own helper nets and the planes)
      Connection conn = result.connections.get(wire);
      if (pairNets.contains(result.board.netNames.getOrDefault(conn.netId, ""))) {
        continue;
      }
      String net =
          names.getOrDefault(conn.netId, result.board.netNames.getOrDefault(conn.netId, String.valueOf(conn.netId)));
      String a = Cli.end(pads, conn.src);
      String b = Cli.end(pads, conn.dst);
      Diagnosis.Open o = whyOf.get(wire);
      Map<String, Object> n =
          note(
              "open",
              "warning",
              net,
              List.of(a, b),
              net + ": " + a + " to " + b,
              o == null ? "Left open." : Cli.whyNote(o, result.board));
      if (o != null) {
        n.put("cause", o.cause().name().toLowerCase(java.util.Locale.ROOT));
        if (o.layer() >= 0) { // (a place only where its trace broke a rule)
          at(n, result, o.layer(), o.x(), o.y());
        }
      }
      out.add(n);
    }

    // left to finish by hand at a ball-grid part
    for (to.etc.rr.plan.Escape.Made e : result.escapes) {
      String ball = Cli.end(pads, e.ball());
      String net = names.getOrDefault(e.net(), String.valueOf(e.net()));
      Map<String, Object> n =
          note(
              "hand",
              "info",
              net,
              List.of(ball),
              ball + ": a trace out of the array to a via",
              "Ball "
                  + ball
                  + " of an open connection has a trace out of the array to a via at ("
                  + Cli.fixed(e.at()[0], 3)
                  + ", "
                  + Cli.fixed(-e.at()[1], 3)
                  + "): route on from there by hand.");
      at(n, result, -1, e.at()[0], e.at()[1]);
      out.add(n);
    }
    for (to.etc.rr.plan.Escape.Left e : result.stuck) {
      String ball = Cli.end(pads, e.ball());
      String net = names.getOrDefault(e.net(), String.valueOf(e.net()));
      out.add(
          note(
              "hand",
              "warning",
              net,
              List.of(ball),
              ball + ": no trace out of the array",
              "Ball " + ball + " of an open connection has no trace out of the array: " + e.why() + "."));
    }

    // planes
    Set<Integer> planeNoted = new java.util.HashSet<>(); // (a pad with a note on why: not noted again below)
    for (Diagnosis.Open o : result.why) {
      if (o.planePad()) {
        planeNoted.add(o.src());
        Pad q = pads.get(o.src());
        if (q != null && q.boneOf >= 0) {
          planeNoted.add(q.boneOf);
        }
        String pad = Cli.end(pads, o.src());
        String net = names.getOrDefault(o.net(), String.valueOf(o.net()));
        Map<String, Object> n =
            note(
                "plane",
                "warning",
                net,
                List.of(pad),
                pad + ": not joined to the plane of " + net,
                sentence(Cli.whyNote(o, result.board)) + " Join it in KiCad.");
        if (q != null) { // (its place too: a pad the router made, a plane's bridge, is not on the board by name)
          double[] c = q.centre();
          at(n, result, -1, c[0], c[1]);
        }
        out.add(n);
      }
    }
    for (int p : stats.planeLeft) {
      if (planeNoted.contains(p)) {
        continue;
      }
      Pad pad = pads.get(p);
      String net = names.getOrDefault(pad.netId, String.valueOf(pad.netId));
      out.add(
          note(
              "plane",
              "warning",
              net,
              List.of(pad.name),
              pad.name + ": not reached by its plane",
              "Pad "
                  + pad.name
                  + " of "
                  + net
                  + " is not reached by its plane and has no room beside it for a via: join it in KiCad."));
    }
    for (Planes.Count c : result.planes) {
      if (c.open() > 0) {
        for (String line : Planes.said(List.of(c), result.board)) {
          out.add(note("plane", "warning", c.name(), List.of(), c.name() + ": the plane is in pieces", line));
        }
      }
    }
    if (!stats.buriedPads.isEmpty()) {
      List<String> buried = new ArrayList<>();
      for (int p : stats.buriedPads) {
        buried.add(pads.get(p).name);
      }
      out.add(
          note(
              "open",
              "warning",
              "",
              buried,
              stats.buriedPads.size() + " pads no trace can reach",
              Cli.unreachableNote(stats.buriedPads, result.board)));
    }

    // differential pairs
    Set<String> told = new java.util.HashSet<>(); // (the pairs whose own note says it all)
    for (PairTrouble t : result.pairTroubles) {
      Map<String, Object> n =
          note(
              "pair",
              "error",
              names.getOrDefault(t.pair().p(), ""),
              t.pads(),
              t.pair().name() + ": not laid as a pair",
              sentence(t.said()) + " " + t.advice());
      at(n, result, t.layer(), t.x(), t.y());
      if (t.picture() != null) {
        n.put("picture", t.picture());
      }
      out.add(n);
      told.add(t.pair().name());
    }
    if (result.pairTroubles.isEmpty()) {
      for (String line : result.pairsFailed) {
        out.add(note("pair", "error", "", List.of(), "A differential pair is not as asked", line));
      }
    }
    for (String line : result.pairsShort) {
      out.add(note("pair", "warning", "", List.of(), "A differential pair too short to need coupling, routed as two nets", line));
    }
    for (Pairs.Report r : result.pairs) {
      if (told.contains(r.pair().name())) {
        continue;
      }
      boolean fine = r.routed() && !r.over();
      out.add(
          note(
              "pair",
              fine ? "info" : "warning",
              r.pair().name(),
              List.of(),
              r.pair().name() + (fine ? ": routed as a pair" : ": not as asked"),
              Cli.pairNote(r, result.board)));
    }
    for (var c : Cli.splits(design, result)) {
      out.add(
          note(
              "pair",
              "warning",
              c.pair().name(),
              List.of(),
              c.pair().name() + ": over the edge of a plane",
              to.etc.rr.plan.Splits.said(c, result.board) + ". There its return current has no straight way: keep the pair on a layer beside"
                  + " an unbroken plane (a custom rule, disallow track), or move the split"));
    }

    // traces narrower than their net's class, one note a net with every run
    for (List<to.etc.rr.plan.Thin.Run> runs : to.etc.rr.plan.Thin.byNet(Cli.thin(design, result)).values()) {
      String net = result.board.netNames.getOrDefault(runs.get(0).net(), String.valueOf(runs.get(0).net()));
      Map<String, Object> n =
          note(
              "remark",
              "warning",
              net,
              List.of(),
              net + ": narrower than its class at " + runs.size() + (runs.size() == 1 ? " place" : " places"),
              to.etc.rr.plan.Thin.line(runs, design.board, Integer.MAX_VALUE) + ". Widen what carries much, or give it a pour");
      n.put("id", "remark:thin:" + net + "::");
      out.add(n);
    }

    // remarks: each on one net, part or place, so that the window can go to it
    for (var e : new java.util.TreeMap<>(stats.narrowed).entrySet()) {
      String net = names.getOrDefault(e.getKey(), result.board.netNames.getOrDefault(e.getKey(), String.valueOf(e.getKey())));
      double cls = result.board.rules.width(e.getKey());
      Map<String, Object> n =
          note(
              "remark",
              "info",
              net,
              List.of(),
              net + ": routed " + Num.g(e.getValue()) + " mm wide",
              net
                  + " is routed "
                  + Num.g(e.getValue())
                  + " mm wide"
                  + (cls > e.getValue() ? " where its class asks " + Num.g(cls) + " mm" : "")
                  + ", all of it, to reach fine-pitch pads it could not reach at its class's width. Check that it carries"
                  + " the current it needs");
      n.put("id", "remark:narrowed:" + net + "::");
      out.add(n);
    }
    Set<String> detailed = new java.util.HashSet<>(); // (the lines whose remarks are given one by one)
    for (RoutingResult.Remark r : stats.remarks) {
      detailed.add(r.topic());
      List<String> at = new ArrayList<>();
      for (int id : r.pads()) {
        Pad p = pads.get(id);
        if (p != null) {
          at.add(p.name);
        }
      }
      Map<String, Object> n = note("remark", r.severity(), r.net(), at, r.title(), r.text());
      // (the id from what it is about, and the line it details: a net can have a remark of each)
      n.put("id", "remark:" + r.topic() + ":" + r.net() + ":" + String.join(",", at) + ":" + String.join(",", r.parts()));
      if (!r.parts().isEmpty()) {
        n.put("parts", r.parts());
      }
      at(n, result, -1, r.x(), r.y());
      out.add(n);
    }
    // (the nets drawn narrower at their ends: a note each, with the net and its pads, in place of the
    // count in the necked line)
    String necked = stats.necked;
    if (!stats.endsNarrowed.isEmpty() || detailed.contains("necked")) {
      List<String> kept = new ArrayList<>();
      for (String clause : necked.split("; ")) {
        boolean ends = clause.endsWith(Router.ENDS_SAID) && !stats.endsNarrowed.isEmpty();
        boolean parts = clause.startsWith("traces necked down inside ") && detailed.contains("necked");
        if (!ends && !parts) {
          kept.add(clause);
        }
      }
      necked = String.join("; ", kept);
      // (one note a net: the places it is narrowed at, its two ends say, together, at the narrowest)
      Map<Integer, Router.EndNarrowed> byNet = new LinkedHashMap<>();
      for (Router.EndNarrowed e : stats.endsNarrowed) {
        Router.EndNarrowed had = byNet.get(e.net());
        if (had == null) {
          byNet.put(e.net(), e);
        } else {
          List<Integer> all = new ArrayList<>(had.pads());
          all.addAll(e.pads());
          byNet.put(e.net(), new Router.EndNarrowed(e.net(), e.width(), Math.min(had.to(), e.to()), all));
        }
      }
      for (Router.EndNarrowed e : byNet.values()) {
        out.add(endNote(e, names.getOrDefault(e.net(), result.board.netNames.getOrDefault(e.net(), String.valueOf(e.net()))), pads));
      }
    }
    Map<String, String> lines = new LinkedHashMap<>();
    lines.put("poured", stats.poured);
    lines.put("powered", stats.powered);
    lines.put("stitched", stats.stitched);
    lines.put("mainVias", stats.mainVias);
    lines.put("viasShort", stats.viasShort);
    lines.put("viaOnPad", stats.viasOnPads);
    lines.put("", necked);
    lines.put("branched", stats.branched);
    lines.put("brokenOut", stats.brokenOut);
    for (var e : lines.entrySet()) {
      String line = e.getValue();
      if (!line.isEmpty() && !detailed.contains(e.getKey())) {
        out.add(note("remark", "info", "", List.of(), first(line), line));
      }
    }
    // what the files beside the board ask that the routing did without: a file that could not be read,
    // a custom rule not kept to
    for (String problem : new java.util.LinkedHashSet<>(design.kicadProblems)) {
      Map<String, Object> n = note("remark", "warning", "", List.of(), first(problem), problem);
      n.put("id", "remark:files:" + problem);
      out.add(n);
    }
    // (an id once only: a second note with the same, two of the router's own pads of one name say, numbered)
    Map<String, Integer> seen = new java.util.HashMap<>();
    if (result.stopped) {
      // The planes were tied for the pairs to leave room for them, and are not in the result: what became of them is no news.
      out.removeIf(
          n -> "plane".equals(n.get("kind"))
              || "remark".equals(n.get("kind")) && "info".equals(n.get("severity")) && !String.valueOf(n.get("title")).contains("(pair)"));
    }
    for (Map<String, Object> n : out) {
      String id = (String) n.get("id");
      int k = seen.merge(id, 1, Integer::sum);
      if (k > 1) {
        n.put("id", id + "#" + k);
      }
    }
    return out;
  }

  /** The note on a net drawn narrower near the pads it ends on ({@link Router#ends}). */
  static Map<String, Object> endNote(Router.EndNarrowed e, String net, Map<Integer, Pad> pads) {
    List<String> at = new ArrayList<>();
    for (int id : e.pads()) {
      Pad p = pads.get(id);
      if (p != null) {
        at.add(p.name);
      }
    }
    at.sort(null);
    String where = at.size() == 1 ? "pad " + at.get(0) : "pads " + String.join(", ", at);
    Map<String, Object> n =
        note(
            "remark",
            "info",
            net,
            at,
            net + ": " + Num.g(e.to()) + " mm wide at " + where,
            net
                + "'s class asks for "
                + Num.g(e.width())
                + " mm traces, wider than "
                + (at.size() == 1 ? "pad " + at.get(0) + " or the room beside it" : "pads " + String.join(", ", at) + " or the room beside them")
                + ". Next to "
                + (at.size() == 1 ? "that pad" : "those pads")
                + " the trace is drawn "
                + Num.g(e.to())
                + " mm wide (at most) so that it can leave "
                + (at.size() == 1 ? "it" : "them")
                + "; elsewhere it has its full width. Check that the narrow stretch carries the current the net needs");
    n.put("id", "remark:ends:" + net + ":" + String.join(",", at) + ":");
    return n;
  }

  /** A note; its id from its kind, net and pads (and the title where those say nothing). */
  static Map<String, Object> note(String kind, String severity, String net, List<String> pads, String title, String text) {
    Map<String, Object> n = new LinkedHashMap<>();
    n.put(
        "id",
        kind + ":" + net + ":" + String.join(",", pads) + (net.isEmpty() && pads.isEmpty() ? ":" + title : ""));
    n.put("kind", kind);
    n.put("severity", severity);
    n.put("net", net);
    n.put("pads", pads);
    n.put("title", title);
    n.put("text", sentence(text));
    return n;
  }

  /** {@code text} as a sentence: a capital first, a full stop last. */
  static String sentence(String text) {
    String t = text.trim();
    if (t.isEmpty()) {
      return t;
    }
    t = Character.toUpperCase(t.charAt(0)) + t.substring(1);
    return t.endsWith(".") ? t : t + ".";
  }

  /** The place of a note, in mm in the DSN's frame; a layer below 0: none named. */
  static void at(Map<String, Object> n, RoutingResult result, int layer, double x, double y) {
    if (Double.isNaN(x) || Double.isNaN(y)) {
      return;
    }
    Map<String, Object> at = new LinkedHashMap<>();
    if (layer >= 0 && layer < result.board.layers.size()) {
      at.put("layer", result.board.layers.get(layer));
    }
    at.put("x", x);
    at.put("y", y);
    n.put("at", at);
  }

  /** The first clause of a remark, as its title. */
  static String first(String line) {
    int cut = line.length();
    for (String stop : List.of(":", "(", ";")) {
      int i = line.indexOf(stop);
      if (i > 0 && i < cut) {
        cut = i;
      }
    }
    String t = line.substring(0, cut).trim();
    return t.isEmpty() ? line : Character.toUpperCase(t.charAt(0)) + t.substring(1);
  }
}
