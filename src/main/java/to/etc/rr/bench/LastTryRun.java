package to.etc.rr.bench;

import java.io.OutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import to.etc.rr.LastTry;
import to.etc.rr.Router;
import to.etc.rr.board.Board;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.cli.Cli;
import to.etc.rr.geom.Geo;
import to.etc.rr.io.Check;
import to.etc.rr.io.Design;
import to.etc.rr.io.Ses;
import to.etc.rr.plan.Context;

/**
 * The last try ({@link LastTry}) on a board already routed, to try it without routing: {@code
 * LastTryRun board.dsn run.ses out.ses}. Every net the session leaves in more than one piece is
 * asked for, but the plane nets and the pairs. The new traces are not tidied and have no teardrops.
 */
public final class LastTryRun {
  private LastTryRun() {}

  public static void main(String[] a) throws Exception {
    Design design = Cli.prepare(Cli.parse(List.of(a[0], "--quiet")), new PrintStream(OutputStream.nullOutputStream())).design();
    Board board = Router.ends(Router.neck(design.board).board()).board();
    Map<String, Integer> netOf = new HashMap<>();
    design.netNames().forEach((k, v) -> netOf.put(v, k));
    Check.Session ses = Check.readSession(a[1]);
    Map<Integer, List<double[]>> lines = new LinkedHashMap<>();
    Map<Integer, Integer> nets = new LinkedHashMap<>();
    Map<Integer, Integer> layers = new LinkedHashMap<>();
    Map<Integer, Double> widths = new LinkedHashMap<>();
    for (Check.Wire w : ses.wires()) {
      List<double[]> line = new ArrayList<>();
      for (double[] p : w.points()) {
        if (line.isEmpty() || Geo.hypot(p[0] - line.get(line.size() - 1)[0], p[1] - line.get(line.size() - 1)[1]) > 1e-6) {
          line.add(p);
        }
      }
      if (line.size() < 2) {
        continue;
      }
      int k = lines.size();
      lines.put(k, line);
      nets.put(k, netOf.get(w.net()));
      layers.put(k, board.layers.indexOf(w.layer()));
      widths.put(k, w.width());
    }
    int id = 0;
    for (Pad p : board.pads) {
      id = Math.max(id, p.padId + 1);
    }
    List<Pad> vias = new ArrayList<>();
    for (Check.Via v : ses.vias()) {
      Pad p = Pad.circle(id++, v.x(), v.y(), v.diameter() / 2.0, netOf.get(v.net()), "", null, true);
      if (Math.abs(v.drill() - board.rules.viaDrill(p.netId)) > 1e-6) { // (its class's own: not said, or it is written as the default via)
        p.drill = v.drill();
      }
      p.clearance = board.rules.viaClearance(p);
      vias.add(p);
    }
    LastTry.Drawn was = new LastTry.Drawn(board, lines, nets, layers, Map.of(), widths, Map.of(), vias, Map.of());
    Set<Integer> not = new HashSet<>(board.planeNets);
    board.pairs.forEach(p -> not.addAll(List.of(p.p(), p.n())));
    List<LastTry.Open> open = new ArrayList<>();
    Map<Integer, List<Obstacle>> copper = new HashMap<>();
    LastTry.copper(was).forEach(o -> copper.computeIfAbsent(o.netId, k -> new ArrayList<>()).add(o));
    for (int net : new TreeSet<>(board.nets().keySet())) {
      if (not.contains(net)) {
        continue;
      }
      List<Obstacle> of = copper.getOrDefault(net, new ArrayList<>());
      design.board.obstacles.stream().filter(o -> o.wired && o.netId == net).forEach(of::add);
      Map<Integer, Integer> first = new LinkedHashMap<>(); // (a piece -> its first pad)
      Context.keptGroups(design.board, net, of).forEach((p, g) -> first.putIfAbsent(g, p));
      Integer from = null;
      for (int p : first.values()) {
        if (from != null) {
          open.add(new LastTry.Open(net, from, p));
        }
        from = p;
      }
    }
    long t0 = System.nanoTime();
    LastTry.Added got = LastTry.add(design.board, was, open, lines.size(), Router.args());
    System.out.printf(java.util.Locale.ROOT, "%d open, %d laid", open.size(), got == null ? 0 : got.closed().size());
    if (got != null) {
      got.closed().forEach(i -> System.out.print(" " + board.netNames.get(open.get(i).net())));
    }
    System.out.printf(java.util.Locale.ROOT, "; %.1f s%n", (System.nanoTime() - t0) / 1e9);
    Ses.writeSes(design, got == null ? was : LastTry.drawn(was, got), a[2]);
  }
}
