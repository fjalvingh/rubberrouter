package to.etc.weaveengine;

import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Pad;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.plan.Layer;
import to.etc.weaveengine.topo.PlanarMap;

/**
 * Scratch: lays a board's original routing (tracks.py's csv) on the router's empty maps and measures, gate by
 * gate, the load it puts there (each trace (width + clearance) / pitch, as Context's weight) against the gate's
 * capacity. usage: CapCheck BOARD.dsn TRACKS.csv OUT.tsv
 */
public final class CapCheck {
  static List<Pad> added = List.of();
  static List<String> viaNet = new ArrayList<>();
  static int[] addedFrom = {0, 0};

  record Seg(String net, double w, double x1, double y1, double x2, double y2) {}

  static List<String> args(String[] argv) {
    List<String> out = new ArrayList<>(List.of(argv[0], "--quiet"));
    for (int i = 3; i < argv.length; i++) out.add(argv[i]);
    return out;
  }

  public static void main(String[] argv) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(args(argv)), new PrintStream(System.out));
    Board board = p.design().board;
    if (Boolean.getBoolean("pre")) { // (-Dpre=true: with the router's own copper laid before routing, as Router does)
      var o = p.options();
      if (o.sortPours && !board.pours.isEmpty()) {
        board = to.etc.weaveengine.plan.Pours.sort(board).board();
      }
      int depth = o.dogbone && o.vias ? o.dogboneDepth : Integer.MAX_VALUE;
      int n0 = board.pads.size();
      if (o.breakout) {
        board = to.etc.weaveengine.plan.Breakout.place(board, depth).board();
      }
      int n1 = board.pads.size();
      if (o.dogbone && o.vias) {
        board = to.etc.weaveengine.plan.Dogbone.place(board, o.dogboneDepth).board();
      }
      int n2 = board.pads.size();
      if (o.fanout && o.fanoutFirst && !board.pours.isEmpty()) {
        board = to.etc.weaveengine.plan.Fanout.before(board).board();
      }
      added = new ArrayList<>(board.pads.subList(n0, board.pads.size()));
      addedFrom = new int[] {n1 - n0, n2 - n0};
      System.out.println("laid before routing: pads " + n0 + " -> ways out " + n1 + " -> dog-bones " + n2 + " -> plane vias " + board.pads.size() + ", obstacles " + board.obstacles.size());
    }
    Map<String, List<Seg>> byLayer = new HashMap<>();
    List<double[]> vias = new ArrayList<>();
    for (String line : Files.readAllLines(Path.of(argv[1]))) {
      String[] f = line.split(",", -1);
      if (f[0].equals("seg")) {
        byLayer.computeIfAbsent(f[7], k -> new ArrayList<>()).add(new Seg(f[1], d(f[2]), d(f[3]), d(f[4]), d(f[5]), d(f[6])));
      } else if (f[0].equals("via")) {
        vias.add(new double[] {d(f[3]), d(f[4]), d(f[2])}); viaNet.add(f[1]);
      } else if (f[0].equals("pad")) {
        for (Pad q : board.pads) {
          if (q.name.equals(f[1])) {
            double[] c = q.centre();
            System.out.printf(Locale.ROOT, "pad %s: original (%.4f, %.4f), board (%.4f, %.4f)%n", f[1], d(f[2]), d(f[3]), c[0], c[1]);
          }
        }
      }
    }
    double pitch = board.rules.pitch();
    double clr = board.rules.baseClearance();
    System.out.printf(Locale.ROOT, "pitch %.4f, base width %.4f, clearance %.4f%n", pitch, board.rules.baseWidth(), clr);
    List<Layer> layers = Router.layers(board, 8, PlanarMap::build);
    Map<String, Integer> netId = new HashMap<>();
    for (var e : board.netNames.entrySet()) {
      netId.put(e.getValue(), e.getKey());
    }
    PrintStream out = new PrintStream(argv[2]);
    out.println("layer\tgate\tx\ty\tlen\twidth\tcap\tload\ttraces\tnets\tendnets");
    for (Layer layer : layers) {
      PlanarMap m = layer.pmap;
      List<Seg> segs = byLayer.getOrDefault(layer.name, List.of());
      // a grid over the gates
      double cell = 1.0;
      Map<Long, List<Integer>> grid = new HashMap<>();
      for (int e = 0; e < m.numEdges; e++) {
        if (m.edgeKind[e] != PlanarMap.GATE) {
          continue;
        }
        double ax = m.vx[m.edgeV[2 * e]], ay = m.vy[m.edgeV[2 * e]], bx = m.vx[m.edgeV[2 * e + 1]], by = m.vy[m.edgeV[2 * e + 1]];
        for (long i = (long) Math.floor(Math.min(ax, bx) / cell); i <= (long) Math.floor(Math.max(ax, bx) / cell); i++) {
          for (long j = (long) Math.floor(Math.min(ay, by) / cell); j <= (long) Math.floor(Math.max(ay, by) / cell); j++) {
            grid.computeIfAbsent(i * 1_000_003L + j, k -> new ArrayList<>()).add(e);
          }
        }
      }
      double[] load = new double[m.numEdges];
      List<Set<String>> nets = new ArrayList<>();
      int[] traces = new int[m.numEdges];
      Map<Integer, Set<String>> seen = new HashMap<>(); // gate -> net@point, so a joint on a gate counts once
      for (int e = 0; e < m.numEdges; e++) {
        nets.add(null);
      }
      for (Seg s : segs) {
        Set<Integer> cand = new HashSet<>();
        for (long i = (long) Math.floor(Math.min(s.x1, s.x2) / cell); i <= (long) Math.floor(Math.max(s.x1, s.x2) / cell); i++) {
          for (long j = (long) Math.floor(Math.min(s.y1, s.y2) / cell); j <= (long) Math.floor(Math.max(s.y1, s.y2) / cell); j++) {
            cand.addAll(grid.getOrDefault(i * 1_000_003L + j, List.of()));
          }
        }
        for (int e : cand) {
          double ax = m.vx[m.edgeV[2 * e]], ay = m.vy[m.edgeV[2 * e]], bx = m.vx[m.edgeV[2 * e + 1]], by = m.vy[m.edgeV[2 * e + 1]];
          double[] x = cross(s.x1, s.y1, s.x2, s.y2, ax, ay, bx, by);
          if (x == null) {
            continue;
          }
          String key = s.net + "@" + Math.round(x[0] * 200) + "," + Math.round(x[1] * 200);
          if (!seen.computeIfAbsent(e, k -> new HashSet<>()).add(key)) {
            continue;
          }
          load[e] += (s.w + clr) / pitch;
          traces[e]++;
          if (nets.get(e) == null) {
            nets.set(e, new TreeSet<>());
          }
          nets.get(e).add(s.net);
        }
      }
      int crossed = 0, over = 0;
      double excess = 0;
      for (int e = 0; e < m.numEdges; e++) {
        if (traces[e] == 0) {
          continue;
        }
        crossed++;
        double cap = layer.state.cap[e];
        if (load[e] > cap + 1e-6) {
          over++;
          excess += load[e] - cap;
        }
        int ua = m.edgeV[2 * e], ub = m.edgeV[2 * e + 1];
        double ax = m.vx[ua], ay = m.vy[ua], bx = m.vx[ub], by = m.vy[ub];
        out.printf(Locale.ROOT, "%s\t%d\t%.3f\t%.3f\t%.4f\t%.4f\t%.3f\t%.3f\t%d\t%s\t%s%n", layer.name, e, (ax + bx) / 2, (ay + by) / 2,
            Math.hypot(ax - bx, ay - by), m.edgeWidth[e], cap, load[e], traces[e], String.join(" ", nets.get(e)), "");
      }
      System.out.printf(Locale.ROOT, "%s: %d segments, %d gates crossed, %d over capacity (%.1f %%), excess %.1f wires%n",
          layer.name, segs.size(), crossed, over, crossed == 0 ? 0 : 100.0 * over / crossed, excess);
    }
    out.close();
    if (!added.isEmpty()) {
      var gf = new org.locationtech.jts.geom.GeometryFactory();
      Map<Integer, org.locationtech.jts.index.strtree.STRtree> trees = new HashMap<>();
      for (int li = 0; li < board.layers.size(); li++) {
        var t = new org.locationtech.jts.index.strtree.STRtree();
        for (Seg g : byLayer.getOrDefault(board.layers.get(li), List.of())) {
          var ls = gf.createLineString(new org.locationtech.jts.geom.Coordinate[] {new org.locationtech.jts.geom.Coordinate(g.x1, g.y1), new org.locationtech.jts.geom.Coordinate(g.x2, g.y2)});
          t.insert(ls.getEnvelopeInternal(), new Object[] {g, ls});
        }
        trees.put(li, t);
      }
      String[] kind = {"way out", "dog-bone", "plane via"};
      int[] hit = new int[3], all = new int[3];
      Map<String, Integer> hitNets = new TreeMap<>();
      for (int i = 0; i < added.size(); i++) {
        Pad q = added.get(i);
        int k = i < addedFrom[0] ? 0 : i < addedFrom[1] ? 1 : 2;
        all[k]++;
        String own = board.netNames.get(q.netId);
        boolean h = false;
        for (int li : q.layers == null ? trees.keySet() : q.layers) {
          var t = trees.get(li);
          if (t == null) continue;
          var env = new org.locationtech.jts.geom.Envelope(q.shape.getEnvelopeInternal());
          env.expandBy(1.0);
          for (Object o : t.query(env)) {
            Seg g = (Seg) ((Object[]) o)[0];
            if (g.net.equals(own)) continue;
            double gap = q.shape.distance((org.locationtech.jts.geom.Geometry) ((Object[]) o)[1]) - g.w / 2.0;
            if (gap < clr - 1e-3) {
              h = true;
              hitNets.merge(g.net, 1, Integer::sum);
            }
          }
        }
        if (h) hit[k]++;
      }
      int[] agree = new int[3];
      for (int i = 0; i < added.size(); i++) {
        Pad q = added.get(i);
        int k = i < addedFrom[0] ? 0 : i < addedFrom[1] ? 1 : 2;
        if (!q.isVia) continue;
        double[] c = q.centre();
        String own = board.netNames.get(q.netId);
        for (int j = 0; j < vias.size(); j++) {
          if (viaNet.get(j).equals(own) && Math.hypot(vias.get(j)[0] - c[0], vias.get(j)[1] - c[1]) < 0.5) { agree[k]++; break; }
        }
      }
      for (int k = 0; k < 3; k++) {
        System.out.printf(Locale.ROOT, "%s: %d of ours within 0.5 mm of a designer's via of its net%n", kind[k], agree[k]);
      }
      for (int k = 0; k < 3; k++) {
        System.out.printf(Locale.ROOT, "%s: %d laid, %d on a designer's trace of another net (%.1f %%)%n", kind[k], all[k], hit[k], all[k] == 0 ? 0 : 100.0 * hit[k] / all[k]);
      }
    }
  }

  static double d(String s) {
    return s.isEmpty() ? 0 : Double.parseDouble(s);
  }

  /** Where segment p1p2 crosses segment ab (proper or touching), or null. */
  static double[] cross(double x1, double y1, double x2, double y2, double ax, double ay, double bx, double by) {
    double rx = x2 - x1, ry = y2 - y1, sx = bx - ax, sy = by - ay;
    double den = rx * sy - ry * sx;
    if (Math.abs(den) < 1e-12) {
      return null;
    }
    double t = ((ax - x1) * sy - (ay - y1) * sx) / den;
    double u = ((ax - x1) * ry - (ay - y1) * rx) / den;
    if (t < 0 || t > 1 || u < 0 || u > 1) {
      return null;
    }
    return new double[] {x1 + t * rx, y1 + t * ry};
  }
}
