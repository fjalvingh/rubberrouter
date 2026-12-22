package to.etc.rr.cli;

import java.io.OutputStream;
import java.io.PrintStream;
import java.util.*;
import org.locationtech.jts.geom.Geometry;
import to.etc.rr.board.Board;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pair;
import to.etc.rr.geom.Geo;

/**
 * PairBlock DSN [ARGS...] (scratch, 2026-12-10): what the kept (locked) traces of a board's pairs leave the
 * rest. For every other net with two pads or more (no plane net, no pair net) the straight lines of its
 * minimum spanning tree over its pads' centres; counted: the lines that cross a pair's kept copper on any
 * layer, and those that cross it on a layer both end pads of the line are on (there the connection needs a
 * via or a way round). Per pair: its copper's area over its width (a length), and which lines cross it.
 */
public final class PairBlock {
  public static void main(String[] argv) throws Exception {
    PrintStream quiet = new PrintStream(OutputStream.nullOutputStream());
    Board board = Cli.prepare(Cli.parse(List.of(argv)), quiet).design().board;
    Map<Integer, Pair> pairOf = new HashMap<>();
    for (Pair p : board.pairs) {
      pairOf.put(p.p(), p);
      pairOf.put(p.n(), p);
    }
    int layers = board.layers.size();
    // the pairs' kept copper by pair and layer
    Map<String, List<List<Geometry>>> copper = new TreeMap<>();
    Map<String, Double> area = new TreeMap<>();
    for (Obstacle o : board.obstacles) {
      Pair p = pairOf.get(o.netId);
      if (!o.wired || p == null) {
        continue;
      }
      List<List<Geometry>> by = copper.computeIfAbsent(p.name(), k -> {
        List<List<Geometry>> l = new ArrayList<>();
        for (int i = 0; i < layers; i++) l.add(new ArrayList<>());
        return l;
      });
      for (int l = 0; l < layers; l++) {
        if (o.on(l)) by.get(l).add(o.shape);
      }
      area.merge(p.name(), o.shape.getArea() / board.rules.drawn(o.netId), Double::sum);
    }
    Map<String, Geometry[]> united = new TreeMap<>();
    for (var e : copper.entrySet()) {
      Geometry[] g = new Geometry[layers];
      for (int l = 0; l < layers; l++) g[l] = e.getValue().get(l).isEmpty() ? null : Geo.union(e.getValue().get(l));
      united.put(e.getKey(), g);
    }
    // the other nets' lines
    Map<Integer, List<Pad>> byNet = new TreeMap<>();
    for (Pad q : board.pads) {
      if (q.netId >= 0 && !q.isVia && q.boneOf < 0 && !pairOf.containsKey(q.netId) && !board.planeNets.contains(q.netId)) {
        byNet.computeIfAbsent(q.netId, k -> new ArrayList<>()).add(q);
      }
    }
    int lines = 0, crossAny = 0, crossOwn = 0;
    Map<String, int[]> perPair = new TreeMap<>();
    Set<String> netsCrossing = new TreeSet<>();
    Map<String, Set<String>> crossedBy = new TreeMap<>();
    for (var e : byNet.entrySet()) {
      List<Pad> ps = e.getValue();
      if (ps.size() < 2) continue;
      // Prim over the centres
      int n = ps.size();
      boolean[] in = new boolean[n];
      double[] best = new double[n];
      int[] from = new int[n];
      Arrays.fill(best, Double.POSITIVE_INFINITY);
      best[0] = 0;
      for (int k = 0; k < n; k++) {
        int u = -1;
        for (int i = 0; i < n; i++) if (!in[i] && (u < 0 || best[i] < best[u])) u = i;
        in[u] = true;
        if (k > 0) {
          Pad a = ps.get(from[u]);
          Pad b = ps.get(u);
          lines++;
          Geometry line = Geo.line(a.centre(), b.centre());
          boolean any = false, own = false;
          for (var pe : united.entrySet()) {
            boolean hit = false, hitOwn = false;
            for (int l = 0; l < layers; l++) {
              Geometry g = pe.getValue()[l];
              if (g != null && g.intersects(line)) {
                hit = true;
                hitOwn |= a.on(l) && b.on(l);
              }
            }
            if (hit) {
              crossedBy.computeIfAbsent(board.netNames.getOrDefault(e.getKey(), "" + e.getKey()), x -> new TreeSet<>()).add(pe.getKey() + (hitOwn ? "" : "(other layer)"));
              int[] c = perPair.computeIfAbsent(pe.getKey(), x -> new int[2]);
              c[0]++;
              if (hitOwn) c[1]++;
            }
            any |= hit;
            own |= hitOwn;
          }
          if (any) {
            crossAny++;
            netsCrossing.add(board.netNames.getOrDefault(e.getKey(), "" + e.getKey()));
          }
          if (own) crossOwn++;
        }
        for (int i = 0; i < n; i++) {
          if (!in[i]) {
            double d = Geo.hypot(ps.get(i).centre()[0] - ps.get(u).centre()[0], ps.get(i).centre()[1] - ps.get(u).centre()[1]);
            if (d < best[i]) { best[i] = d; from[i] = u; }
          }
        }
      }
    }
    System.out.printf("lines %d, crossing a pair %d, crossing it on a layer both ends are on %d; pairs with kept copper %d%n", lines, crossAny, crossOwn, united.size());
    for (var e : area.entrySet()) {
      int[] c = perPair.getOrDefault(e.getKey(), new int[2]);
      System.out.printf("  %-28s length %7.1f mm (both nets)  crossed by %3d lines, %3d on a layer of both ends%n", e.getKey(), e.getValue(), c[0], c[1]);
    }
    System.out.println("nets crossing: " + String.join(" ", netsCrossing));
    for (var e : crossedBy.entrySet()) {
      System.out.println("  crosses: " + e.getKey() + " -> " + String.join(", ", e.getValue()));
    }
  }
}
