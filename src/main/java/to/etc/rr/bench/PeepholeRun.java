package to.etc.rr.bench;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.index.strtree.STRtree;
import to.etc.rr.Router;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pair;
import to.etc.rr.cli.Cli;
import to.etc.rr.geom.Geo;
import to.etc.rr.io.Check;
import to.etc.rr.io.Design;
import to.etc.rr.io.Ses;
import to.etc.rr.plan.Options;
import to.etc.rr.plan.Planes;
import to.etc.rr.realize.Peephole;
import to.etc.rr.realize.Teardrop;

/**
 * The peephole pass on a board already routed, to try it without routing:
 * {@code PeepholeRun board.dsn run.json run.ses out.ses}, the JSON and the session of one
 * {@link DumpRoute}. The traces and vias are taken from the JSON (the session has the teardrops as
 * traces among them), their widths from the session; the teardrops are made again.
 */
public final class PeepholeRun {
  private PeepholeRun() {}

  private record Out(
      Board board, Map<Integer, List<double[]>> polylines, Map<Integer, Integer> wireNet, Map<Integer, Integer> wireLayer,
      Map<Integer, Double> wireWidth, Map<Integer, Double> wireCap, List<Pad> vias, Map<Integer, List<List<double[]>>> teardrops) implements Ses.Routed {}

  public static void main(String[] a) throws Exception {
    JsonObject j = JsonParser.parseString(Files.readString(Path.of(a[1]))).getAsJsonObject();
    List<String> args = new ArrayList<>(); // (as the run had them: its rules are the project's beside the board)
    for (JsonElement e : j.getAsJsonArray("argv")) {
      args.add(e.getAsString());
    }
    args.set(0, a[0]);
    Cli.Prepared prepared = Cli.prepare(Cli.parse(args), new PrintStream(OutputStream.nullOutputStream()));
    Design design = prepared.design();
    Board board = Router.neck(design.board).board();
    board = Router.ends(board).board();
    Map<String, Integer> netOf = new HashMap<>();
    design.netNames().forEach((k, v) -> netOf.put(v, k));
    Check.Session ses = Check.readSession(a[2]);

    Map<Long, STRtree> drawn = new HashMap<>();
    record Wide(LineString line, double width) {}
    for (Check.Wire w : ses.wires()) {
      LineString l = Geo.line(w.points());
      drawn.computeIfAbsent(key(netOf.get(w.net()), board.layers.indexOf(w.layer())), k -> new STRtree()).insert(l.getEnvelopeInternal(), new Wide(l, w.width()));
    }
    Map<Integer, Integer> net = ints(j.getAsJsonArray("wire_net"));
    Map<Integer, Integer> layer = ints(j.getAsJsonArray("wire_layer"));
    List<Peephole.Trace> traces = new ArrayList<>();
    int other = 0;
    int capped = 0;
    for (JsonElement e : j.getAsJsonArray("lines")) {
      int w = e.getAsJsonArray().get(0).getAsInt();
      List<double[]> pts = new ArrayList<>();
      for (JsonElement p : e.getAsJsonArray().get(1).getAsJsonArray()) {
        pts.add(new double[] {p.getAsJsonArray().get(0).getAsDouble(), p.getAsJsonArray().get(1).getAsDouble()});
      }
      int n = net.get(w);
      int at = layer.get(w);
      pts = board.rules.split(Map.of(0, pts), at).get(0); // (a piece for each width its net has there)
      double[] widths = new double[Math.max(0, pts.size() - 1)];
      boolean own = false;
      for (int i = 0; i + 1 < pts.size(); i++) {
        double x = (pts.get(i)[0] + pts.get(i + 1)[0]) / 2.0;
        double y = (pts.get(i)[1] + pts.get(i + 1)[1]) / 2.0;
        double ruled = board.rules.drawnIn(n, at, board.rules.maskAt(x, y, at));
        widths[i] = ruled;
        Point c = Geo.point(x, y);
        var box = c.getEnvelopeInternal();
        box.expandBy(0.01);
        double best = 0.005;
        double got = ruled;
        for (Object o : drawn.getOrDefault(key(n, at), new STRtree()).query(box)) {
          Wide d = (Wide) o;
          double q = d.line().distance(c);
          if (q < best - 1e-6 || (q < best + 1e-6 && Math.abs(d.width() - ruled) < 1e-4)) {
            best = q;
            got = d.width();
          }
        }
        if (Math.abs(got - ruled) > 1.5e-4) {
          widths[i] = got;
          own = true;
        }
      }
      other += own ? 1 : 0;
      double cap = cap(board, n, at, pts, widths, own);
      capped += own && cap > 0.0 ? 1 : 0;
      traces.add(new Peephole.Trace(n, at, pts, cap > 0.0 ? cap : Double.POSITIVE_INFINITY, own && cap == 0.0 ? widths : null));
    }
    int id = 0;
    for (Pad p : board.pads) {
      id = Math.max(id, p.padId + 1);
    }
    List<Pad> vias = new ArrayList<>();
    Set<Integer> all = new HashSet<>();
    for (int l = 0; l < board.layers.size(); l++) {
      all.add(l);
    }
    for (Check.Via v : ses.vias()) {
      Pad p = Pad.circle(id++, v.x(), v.y(), v.diameter() / 2.0, netOf.get(v.net()), "", all, true);
      if (Math.abs(v.diameter() - board.rules.viaDiameter(p.netId)) > 1e-6) {
        p.drill = v.drill();
      }
      p.clearance = board.rules.viaClearance(p); // (what its hole asks beyond its ring, as the router's own have it)
      vias.add(p);
    }
    Set<Integer> pairs = new HashSet<>();
    for (Pair p : board.pairs) {
      pairs.add(p.p());
      pairs.add(p.n());
    }
    System.out.println(traces.size() + " traces (" + other + " with a width of their own, " + capped + " of them capped), " + vias.size() + " vias");
    long t0 = System.nanoTime();
    Peephole.Result r = Peephole.tidy(design.board, board, traces, vias, pairs);
    r.said().forEach(s -> System.out.println("  " + s));
    System.out.printf("  %.1f s%n", (System.nanoTime() - t0) / 1e9);
    System.out.println("  " + r.onPads().size() + " vias left on a pad of their net");
    for (Peephole.OnPad o : r.onPads()) {
      System.out.printf(
          java.util.Locale.ROOT, "    %s: a via on %s at (%.2f, %.2f)%s%n", board.netNames.getOrDefault(o.via().netId, "net " + o.via().netId), o.pad().name,
          o.via().centre()[0], o.via().centre()[1], o.why().isEmpty() ? "" : " (" + o.why() + ")");
    }

    Board with = board.shallowCopy();
    with.pads = new ArrayList<>(board.pads);
    with.pads.addAll(r.vias());
    Map<Integer, List<double[]>> lines = new LinkedHashMap<>();
    Map<Integer, Integer> nets = new LinkedHashMap<>();
    Map<Integer, Integer> on = new LinkedHashMap<>();
    Map<Integer, Double> width = new LinkedHashMap<>();
    Map<Integer, Double> caps = new LinkedHashMap<>();
    Map<Integer, int[]> ends = new LinkedHashMap<>();
    for (int i = 0; i < r.traces().size(); i++) {
      Peephole.Trace t = r.traces().get(i);
      if (pairs.contains(t.net())) {
        continue; // (as the session had them, below)
      }
      if (t.widths() == null) {
        int w = lines.size();
        lines.put(w, t.points());
        nets.put(w, t.net());
        on.put(w, t.layer());
        if (t.cap() < Double.POSITIVE_INFINITY) {
          caps.put(w, t.cap());
        }
        // (the router makes the teardrops before it adds the stubs of dog-bones and plane vias)
        ends.put(w, t.cap() < Double.POSITIVE_INFINITY || to.etc.rr.PeepholePass.stub(t, r.ends().get(i), with) ? new int[] {-1, -1} : r.ends().get(i));
        continue;
      }
      for (int from = 0; from < t.widths().length; ) { // (a wire for each stretch of one width)
        int to = from + 1;
        while (to < t.widths().length && Math.abs(t.widths()[to] - t.widths()[from]) < 1e-9) {
          to++;
        }
        int w = lines.size();
        lines.put(w, t.points().subList(from, to + 1));
        nets.put(w, t.net());
        on.put(w, t.layer());
        width.put(w, t.widths()[from]);
        from = to;
      }
    }
    Set<Integer> asWere = new HashSet<>();
    for (Check.Wire w : ses.wires()) {
      int n = netOf.get(w.net());
      if (pairs.contains(n)) {
        int at = lines.size();
        lines.put(at, w.points());
        nets.put(at, n);
        on.put(at, board.layers.indexOf(w.layer()));
        width.put(at, w.width());
        asWere.add(at);
      }
    }
    Options o = new Options();
    Map<Integer, List<List<double[]>>> drops = new LinkedHashMap<>();
    for (int l = 0; l < board.layers.size(); l++) {
      Map<Integer, List<double[]>> here = new LinkedHashMap<>();
      for (var e : lines.entrySet()) {
        if (on.get(e.getKey()) == l) { // (the pairs' too: teardrops keep clear of them)
          here.put(e.getKey(), e.getValue());
        }
      }
      Map<Integer, int[]> at = new LinkedHashMap<>();
      for (int w : here.keySet()) {
        at.put(w, ends.getOrDefault(w, new int[] {-1, -1}));
      }
      if (!here.isEmpty()) {
        drops.putAll(Teardrop.teardrops(with, here, nets, at, l, o.teardropMaxLength, o.teardropMaxWidth, o.teardropBreathing, Map.of()));
      }
    }
    System.out.println("  " + drops.values().stream().mapToInt(List::size).sum() + " teardrops");
    Ses.writeSes(design, new Out(with, lines, nets, on, width, caps, r.vias(), drops), a[3]);
    Map<Integer, List<double[]>> was = new LinkedHashMap<>();
    Map<Integer, Integer> wasNet = new LinkedHashMap<>();
    Map<Integer, Integer> wasOn = new LinkedHashMap<>();
    Map<Integer, Double> wasCap = new LinkedHashMap<>();
    for (Peephole.Trace t : traces) {
      int w = was.size();
      was.put(w, t.points());
      wasNet.put(w, t.net());
      wasOn.put(w, t.layer());
      wasCap.put(w, t.cap());
    }
    Board first = board.shallowCopy();
    first.pads = new ArrayList<>(board.pads);
    first.pads.addAll(vias);
    Set<Integer> poured = new HashSet<>();
    for (to.etc.rr.board.Pour p : design.board.pours) {
      poured.add(p.net());
    }
    planes("before", design.board, first, was, wasNet, wasOn, wasCap, poured);
    planes("after ", design.board, with, lines, nets, on, caps, poured);
    System.out.println("before: " + measured(prepared, a[2]));
    System.out.println("after:  " + measured(prepared, a[3]));
  }

  /** The width the trace is held to where its net's is more ({@code Rules.cappedIn}); infinite: none, 0: no one such width. */
  private static double cap(Board board, int net, int layer, List<double[]> pts, double[] widths, boolean own) {
    if (!own) {
      return Double.POSITIVE_INFINITY;
    }
    double cap = Double.POSITIVE_INFINITY;
    for (int i = 0; i < widths.length; i++) { // (the width where its net's would be more)
      double x = (pts.get(i)[0] + pts.get(i + 1)[0]) / 2.0;
      double y = (pts.get(i)[1] + pts.get(i + 1)[1]) / 2.0;
      if (widths[i] < board.rules.drawnIn(net, layer, board.rules.maskAt(x, y, layer)) - 1.5e-4) {
        cap = Math.min(cap, widths[i]);
      }
    }
    for (int i = 0; i < widths.length; i++) {
      double x = (pts.get(i)[0] + pts.get(i + 1)[0]) / 2.0;
      double y = (pts.get(i)[1] + pts.get(i + 1)[1]) / 2.0;
      if (Math.abs(board.rules.cappedIn(net, layer, board.rules.maskAt(x, y, layer), cap) - widths[i]) > 1.5e-4) {
        return 0.0;
      }
    }
    return cap;
  }

  private static void planes(
      String when, Board given, Board work, Map<Integer, List<double[]>> lines, Map<Integer, Integer> nets, Map<Integer, Integer> on, Map<Integer, Double> caps, Set<Integer> poured) {
    long t0 = System.nanoTime();
    StringBuilder open = new StringBuilder();
    for (Planes.Count c : Planes.count(given, work, lines, nets, on, caps, poured)) {
      if (c.open() > 0) {
        open.append(" ").append(c.name()).append(" ").append(c.open());
      }
    }
    System.out.printf(java.util.Locale.ROOT, "planes %s: open%s (%.1f s)%n", when, open.isEmpty() ? " none" : open, (System.nanoTime() - t0) / 1e9);
  }

  private static String measured(Cli.Prepared p, String path) throws Exception {
    Check.Measured m = Check.measure(p.design(), path, p.wantClearance(), p.wantEdge());
    return String.format(
        java.util.Locale.ROOT, "trace-pad %.4f, trace-trace %.4f (rule %s), trace-edge %.4f, via-via %.4f, %d crossings, %d traces, %d vias, widths %s%s",
        m.trackToPad, m.trackToTrack, m.requiredClearance, m.trackToEdge, m.viaToVia, m.crossings, m.traces, m.vias,
        m.wrongWidth.isEmpty() ? "as ruled" : "wrong for " + m.wrongWidth, m.ok() ? " -> OK" : " -> NOT OK");
  }

  private static long key(int net, int layer) {
    return ((long) net << 8) | layer;
  }

  private static Map<Integer, Integer> ints(JsonArray a) {
    Map<Integer, Integer> out = new HashMap<>();
    for (JsonElement e : a) {
      out.put(e.getAsJsonArray().get(0).getAsInt(), e.getAsJsonArray().get(1).getAsInt());
    }
    return out;
  }
}
