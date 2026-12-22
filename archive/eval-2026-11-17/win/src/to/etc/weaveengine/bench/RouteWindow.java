package to.etc.weaveengine.bench;

import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.Polygon;
import to.etc.weaveengine.Router;
import to.etc.weaveengine.RoutingResult;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Obstacle;
import to.etc.weaveengine.board.Pad;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.geom.Geo;
import to.etc.weaveengine.io.Ses;

/**
 * Scratch: a window of a routed board. The nets with a pad in the window (x0 y0 x1 y1, DSN mm) are routed
 * again; every other net's copper in the given SES (its traces and vias) stays as fixed copper, so the window
 * keeps the density of the routed board. Plane nets keep their copper and are not routed (no fanout).
 * usage: RouteWindow OUT.ses ROUTED.ses x0 y0 x1 y1 board.dsn [options]
 */
public final class RouteWindow {
  static final Pattern VIA = Pattern.compile("_(\\d+(?:\\.\\d+)?):(\\d+(?:\\.\\d+)?)_um");

  public static void main(String[] argv) throws Exception {
    String out = argv[0];
    String routed = argv[1];
    double x0 = Double.parseDouble(argv[2]), y0 = Double.parseDouble(argv[3]), x1 = Double.parseDouble(argv[4]), y1 = Double.parseDouble(argv[5]);
    List<String> cli = new ArrayList<>(List.of(argv).subList(6, argv.length));
    cli.add("--quiet");
    Cli.Args args = Cli.parse(cli);
    Cli.Prepared p = Cli.prepare(args, new PrintStream(System.out));
    Board board = p.design().board;
    Map<String, Integer> netId = new HashMap<>();
    for (var e : board.netNames.entrySet()) {
      netId.put(e.getValue(), e.getKey());
    }
    // the nets to route: every pad of theirs in the window (-Dany=true: a pad in it); far pads and obstacles go
    double margin0 = Double.parseDouble(System.getProperty("margin", "8"));
    boolean any = Boolean.getBoolean("any");
    Set<Integer> in = new TreeSet<>(), out0 = new TreeSet<>();
    for (Pad q : board.pads) {
      double[] c = q.centre();
      if (q.netId >= 0 && !board.planeNets.contains(q.netId)) {
        (c[0] >= x0 && c[0] <= x1 && c[1] >= y0 && c[1] <= y1 ? in : out0).add(q.netId);
      }
    }
    Set<Integer> mine = new TreeSet<>(in);
    if (!any) {
      mine.removeAll(out0);
    }
    double fx0 = x0 - margin0, fy0 = y0 - margin0, fx1 = x1 + margin0, fy1 = y1 + margin0;
    if (!any) {
      int before = board.pads.size();
      board.pads.removeIf(q -> { double[] c = q.centre(); return c[0] < fx0 || c[0] > fx1 || c[1] < fy0 || c[1] > fy1; });
      board.obstacles.removeIf(o -> { var en = o.shape.getEnvelopeInternal(); return en.getMaxX() < fx0 || en.getMinX() > fx1 || en.getMaxY() < fy0 || en.getMinY() > fy1; });
      System.out.println("pads beyond the margin taken off: " + (before - board.pads.size()));
    }
    int kept = 0;
    for (Pad q : board.pads) {
      if (q.netId >= 0 && !board.planeNets.contains(q.netId)) {
        if (mine.contains(q.netId)) {
          kept++;
        } else {
          q.netId = -1;
        }
      }
    }
    // the others' copper
    String s = Files.readString(Path.of(routed));
    double scale = 1e-4;
    int wires = 0, vias = 0;
    int at = s.indexOf("(network_out");
    Matcher net = Pattern.compile("\\(net (?:\"([^\"]+)\"|([^\\s()]+))\\s").matcher(s);
    List<int[]> spans = new ArrayList<>();
    List<String> names = new ArrayList<>();
    while (net.find(at)) {
      String name = net.group(1) != null ? net.group(1) : net.group(2);
      names.add(name);
      spans.add(new int[] {net.start(), 0});
      at = net.end();
    }
    for (int i = 0; i < spans.size(); i++) {
      spans.get(i)[1] = i + 1 < spans.size() ? spans.get(i + 1)[0] : s.length();
    }
    double viaDefault = board.rules.viaDiameter(-1);
    double margin = Double.parseDouble(System.getProperty("margin", "8")); // mm round the window where others' copper is kept
    double mx0 = x0 - margin, my0 = y0 - margin, mx1 = x1 + margin, my1 = y1 + margin;
    for (int i = 0; i < spans.size(); i++) {
      Integer n = netId.get(names.get(i));
      if (n == null || mine.contains(n)) {
        continue;
      }
      String body = s.substring(spans.get(i)[0], spans.get(i)[1]);
      Matcher w = Pattern.compile("\\(wire \\(path (\\S+) (\\d+) ([-\\d\\s]+)\\)").matcher(body);
      while (w.find()) {
        int layer = board.layers.indexOf(w.group(1));
        if (layer < 0) {
          continue;
        }
        double half = Integer.parseInt(w.group(2)) * scale / 2.0;
        String[] c = w.group(3).trim().split("\\s+");
        List<double[]> line = new ArrayList<>();
        for (int k = 0; k + 1 < c.length; k += 2) {
          line.add(new double[] {Long.parseLong(c[k]) * scale, Long.parseLong(c[k + 1]) * scale});
        }
        boolean near = false;
        for (double[] q : line) {
          near |= q[0] >= mx0 && q[0] <= mx1 && q[1] >= my0 && q[1] <= my1;
        }
        if (!near) {
          continue;
        }
        add(board, Geo.stroke(line, half), n, Set.of(layer));
        wires++;
      }
      Matcher v = Pattern.compile("\\(via \"([^\"]+)\" (-?\\d+) (-?\\d+)").matcher(body);
      while (v.find()) {
        Matcher d = VIA.matcher(v.group(1));
        double dia = d.find() ? Double.parseDouble(d.group(1)) / 1000.0 : viaDefault;
        double cx = Long.parseLong(v.group(2)) * scale, cy = Long.parseLong(v.group(3)) * scale;
        if (cx < mx0 || cx > mx1 || cy < my0 || cy > my1) {
          continue;
        }
        Set<Integer> all = new HashSet<>();
        for (int k = 0; k < board.layers.size(); k++) {
          all.add(k);
        }
        add(board, Geo.stroke(List.of(new double[] {cx, cy}, new double[] {cx + 1e-4, cy}), dia / 2.0), n, all);
        vias++;
      }
    }
    System.out.println("window nets " + mine.size() + ", pads kept " + kept + ", fixed: " + wires + " traces and " + vias + " vias of other nets");
    p.options().fanout = false;
    RoutingResult r = Router.routeBoard(board, Router.args().options(p.options()).seed(args.seed).workers(args.workers));
    Ses.writeSes(p.design(), r, out, true);
    System.out.println(r.stats.routed + "/" + r.stats.connections + " routed, " + r.stats.timeTotal + " s");
    int sum = 0;
    for (Router.Raced x : r.stats.race) {
      sum += x.key().open();
      StringBuilder b = new StringBuilder("  variant " + x.variant() + ": open " + x.key().open() + ", violations " + x.key().violations());
      for (String st : x.stages()) {
        if (st.startsWith("negotiated") || st.startsWith("settled") || st.startsWith("drawn") || st.startsWith("finished")) {
          b.append(" | ").append(st);
        }
      }
      System.out.println(b);
    }
    System.out.println("variant sum " + sum);
    Map<Integer, Pad> pads = new HashMap<>();
    for (Pad q : r.board.pads) {
      pads.put(q.padId, q);
    }
    Map<Integer, to.etc.weaveengine.plan.Diagnosis.Open> whyOf = new HashMap<>();
    for (var o : r.why) {
      whyOf.put(o.wire(), o);
    }
    for (int w : r.unrouted) {
      var c = r.connections.get(w);
      System.out.println("  unrouted: " + board.netNames.get(c.netId) + ": " + name(pads, c.src) + " -> " + name(pads, c.dst)
          + (whyOf.containsKey(w) ? ": " + Cli.whyNote(whyOf.get(w), r.board) : ""));
    }
  }

  static String name(Map<Integer, Pad> pads, int id) {
    Pad q = pads.get(id);
    return q == null ? "pad " + id : q.boneOf >= 0 && pads.containsKey(q.boneOf) ? pads.get(q.boneOf).name : q.name;
  }

  static void add(Board board, Geometry g, int net, Set<Integer> layers) {
    for (Polygon poly : Geo.polygons(g)) {
      board.obstacles.add(new Obstacle(poly, net, layers));
    }
  }
}
