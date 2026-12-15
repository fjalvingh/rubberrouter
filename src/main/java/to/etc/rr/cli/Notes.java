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
import to.etc.rr.Version;
import to.etc.rr.board.Pad;
import to.etc.rr.io.Check;
import to.etc.rr.io.Design;
import to.etc.rr.plan.Connection;
import to.etc.rr.plan.Diagnosis;
import to.etc.rr.plan.Pairs;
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
 *       fill);
 *   <li>{@code severity}: {@code error}, {@code warning} or {@code info};
 *   <li>{@code net}, {@code pads} (pad names as in the DSN, {@code REF-PIN}), {@code cause} (for an
 *       open connection: why, in one word), {@code at} ({@code layer}, {@code x}, {@code y} in mm in
 *       the DSN's frame, where a place is known);
 *   <li>{@code title} (one line) and {@code text} (the router's whole explanation).
 * </ul>
 */
public final class Notes {
  private Notes() {}

  /** Writes the notes on {@code result} to {@code file}. */
  static void write(
      Path file,
      Cli.Args args,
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
    out.put("dsn", args.dsn);
    out.put("ses", ses);
    RoutingResult.Stats stats = result.stats;
    Map<String, Object> summary = new LinkedHashMap<>();
    summary.put("routed", stats.routed);
    summary.put("connections", stats.connections);
    summary.put("vias", stats.vias);
    summary.put("seconds", stats.timeTotal);
    summary.put("exit", exit);
    summary.put("said", said(exit));
    out.put("summary", summary);
    out.put("notes", notes(design, result, m));
    Files.writeString(
        file,
        new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(out),
        StandardCharsets.UTF_8);
  }

  /** What the exit status says about the result. */
  static String said(int exit) {
    return switch (exit) {
      case 0 -> "Every connection routed, and the result measured clean.";
      case 1 -> "The result is clean, but some connections are open.";
      case 3 -> "The result breaks a design rule: check it before you keep it.";
      case 4 -> "A differential pair is not laid as asked.";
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
    for (int wire : result.unrouted) {
      Connection conn = result.connections.get(wire);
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
    for (Diagnosis.Open o : result.why) {
      if (o.planePad()) {
        String pad = Cli.end(pads, o.src());
        String net = names.getOrDefault(o.net(), String.valueOf(o.net()));
        out.add(
            note(
                "plane",
                "warning",
                net,
                List.of(pad),
                pad + ": not joined to the plane of " + net,
                Cli.whyNote(o, result.board)));
      }
    }
    for (int p : stats.planeLeft) {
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
    for (String line : result.pairsFailed) {
      out.add(note("pair", "error", "", List.of(), "A differential pair is not as asked", line));
    }
    for (Pairs.Report r : result.pairs) {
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

    // remarks
    if (!stats.narrowed.isEmpty()) {
      out.add(
          note("remark", "info", "", List.of(), "Nets routed narrower than their class", Cli.narrowedNote(stats.narrowed, names)));
    }
    for (String line : List.of(stats.poured, stats.powered, stats.stitched, stats.necked, stats.branched, stats.brokenOut)) {
      if (!line.isEmpty()) {
        out.add(note("remark", "info", "", List.of(), first(line), line));
      }
    }
    return out;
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
