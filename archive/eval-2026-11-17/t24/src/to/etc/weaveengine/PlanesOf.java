package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.*;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Pad;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.io.Check;
import to.etc.weaveengine.plan.Planes;

/** PlanesOf BOARD.dsn SESSION.ses [router args]: the plane nets' groups of a routed session, as plan.Planes counts them. */
public final class PlanesOf {
  public static void main(String[] argv) throws Exception {
    List<String> a = new ArrayList<>(List.of(argv[0], "--quiet"));
    a.addAll(Arrays.asList(argv).subList(2, argv.length));
    Cli.Prepared p = Cli.prepare(Cli.parse(a), new PrintStream(java.io.OutputStream.nullOutputStream()));
    Board given = p.design().board;
    Board sorted = p.options().sortPours && !given.pours.isEmpty() ? to.etc.weaveengine.plan.Pours.sort(given).board() : given;
    Check.Session s = Check.readSession(argv[1]);
    Map<String, Integer> netId = new HashMap<>();
    for (var e : given.netNames.entrySet()) netId.put(e.getValue(), e.getKey());
    Board work = sorted.shallowCopy();
    work.pads = new ArrayList<>(sorted.pads);
    int next = 0;
    for (Pad q : sorted.pads) next = Math.max(next, q.padId + 1);
    for (Check.Via v : s.vias()) {
      work.pads.add(Pad.circle(next++, v.x(), v.y(), v.diameterOr(given.rules) / 2.0, netId.getOrDefault(v.net(), -1), "via", null, true));
    }
    Map<Integer, List<double[]>> lines = new LinkedHashMap<>();
    Map<Integer, Integer> wireNet = new LinkedHashMap<>(), wireLayer = new LinkedHashMap<>();
    Map<Integer, Double> cap = new LinkedHashMap<>();
    int w = 0;
    for (Check.Wire x : s.wires()) {
      lines.put(w, x.points());
      wireNet.put(w, netId.getOrDefault(x.net(), -1));
      wireLayer.put(w, given.layers.indexOf(x.layer()));
      cap.put(w, x.width());
      w++;
    }
    long t0 = System.nanoTime();
    List<Planes.Count> counts = Planes.count(given, work, lines, wireNet, wireLayer, cap);
    int open = 0;
    for (Planes.Count c : counts) open += c.open();
    System.out.println(open + " open by the estimate of the fill (" + (System.nanoTime() - t0) / 1000000 + " ms)");
    for (String line : Planes.said(counts, given)) System.out.println("  " + line);
  }
}
