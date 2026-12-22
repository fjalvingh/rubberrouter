package to.etc.rr.bench;

import java.io.OutputStream;
import java.io.PrintStream;
import java.util.*;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.cli.Cli;
import to.etc.rr.io.Check;
import to.etc.rr.io.Design;
import to.etc.rr.plan.Planes;

/** Scratch (T38): Planes.starved on a run's session, in SpokeCount's format. Args: board.dsn run.ses */
public final class StarvedList {
  public static void main(String[] a) throws Exception {
    Cli.Prepared prepared = Cli.prepare(Cli.parse(List.of(a[0])), new PrintStream(OutputStream.nullOutputStream()));
    Design design = prepared.design();
    Board given = design.board;
    Map<String, Integer> netOf = new HashMap<>();
    design.netNames().forEach((k, v) -> netOf.put(v, k));
    Check.Session ses = Check.readSession(a[1]);
    int id = 0;
    for (Pad p : given.pads) id = Math.max(id, p.padId + 1);
    Set<Integer> all = new HashSet<>();
    for (int l = 0; l < given.layers.size(); l++) all.add(l);
    Board work = given.shallowCopy();
    work.pads = new ArrayList<>(given.pads);
    for (Check.Via v : ses.vias()) work.pads.add(Pad.circle(id++, v.x(), v.y(), v.diameter() / 2.0, netOf.get(v.net()), "", all, true));
    Map<Integer, List<double[]>> lines = new LinkedHashMap<>();
    Map<Integer, Integer> nets = new LinkedHashMap<>(), on = new LinkedHashMap<>();
    Map<Integer, Double> caps = new LinkedHashMap<>();
    for (Check.Wire w : ses.wires()) {
      int k = lines.size();
      lines.put(k, w.points()); nets.put(k, netOf.get(w.net())); on.put(k, given.layers.indexOf(w.layer())); caps.put(k, w.width());
    }
    long t0 = System.nanoTime();
    List<Planes.Starved> st = Planes.starved(given, work, lines, nets, on, caps);
    System.err.printf("%d starved, %.1f s%n", st.size(), (System.nanoTime() - t0) / 1e9);
    for (Planes.Starved s : st) {
      double[] m = s.pad().centre();
      System.out.printf(Locale.ROOT, "%s\t%s\t%s\t%d\t%.3f\t%.3f\t-%n", s.pad().name, given.netNames.get(s.pad().netId), given.layers.get(s.layer()), s.spokes(), m[0], m[1]);
    }
  }
}
