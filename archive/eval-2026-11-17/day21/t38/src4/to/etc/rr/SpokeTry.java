package to.etc.rr;

import java.io.OutputStream;
import java.io.PrintStream;
import java.util.*;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.cli.Cli;
import to.etc.rr.io.Check;
import to.etc.rr.io.Design;
import to.etc.rr.plan.Planes;

/** Scratch (T38): SpokeTraces' placing on a finished run's session; writes spokeadd.py's JSON. Args: board.dsn run.ses out.json */
public final class SpokeTry {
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
    for (Check.Via v : ses.vias()) {
      Pad p = Pad.circle(id++, v.x(), v.y(), v.diameter() / 2.0, netOf.get(v.net()), "", all, true);
      if (Math.abs(v.diameter() - given.rules.viaDiameter(p.netId)) > 1e-6) p.drill = v.drill();
      p.clearance = Math.max(p.clearance, given.rules.viaClearance(p)); // (as the pass: the hole clearance)
      work.pads.add(p);
    }
    Map<Integer, List<double[]>> lines = new LinkedHashMap<>();
    Map<Integer, Integer> nets = new LinkedHashMap<>(), on = new LinkedHashMap<>();
    Map<Integer, Double> caps = new LinkedHashMap<>();
    for (Check.Wire w : ses.wires()) {
      int k = lines.size();
      lines.put(k, w.points()); nets.put(k, netOf.get(w.net())); on.put(k, given.layers.indexOf(w.layer()));
      if (w.width() < given.rules.width(netOf.get(w.net())) - 1e-6) caps.put(k, w.width());
    }
    long t0 = System.nanoTime();
    List<Planes.Starved> st = Planes.starved(given, work, lines, nets, on, caps);
    List<SpokeTraces.Laid> laid = SpokeTraces.lay(work, st, lines, nets, on);
    Set<Integer> pads = new HashSet<>();
    for (SpokeTraces.Laid l : laid) pads.add(l.pad().padId);
    System.err.printf("%d starved, %d traces at %d pads, %.1f s%n", st.size(), laid.size(), pads.size(), (System.nanoTime() - t0) / 1e9);
    StringBuilder j = new StringBuilder("[\n");
    for (SpokeTraces.Laid l : laid) {
      double[] s = l.line().get(0), e = l.line().get(1);
      double ang = Math.toDegrees(Math.atan2(-(e[1] - s[1]), e[0] - s[0]));
      j.append(String.format(Locale.ROOT, "%s{\"ref\": \"%s\", \"pad\": \"%s/%d\", \"layer\": \"%s\", \"net\": \"%s\", \"x\": %.4f, \"y\": %.4f, \"angle\": %.3f, \"reach\": %.4f, \"width\": %.4f}%n",
          j.length() > 2 ? "," : "", l.pad().name, l.pad().name, l.layer(), given.layers.get(l.layer()), given.netNames.get(l.pad().netId), s[0], -s[1], ang,
          Math.hypot(e[0] - s[0], e[1] - s[1]), given.rules.drawn(l.pad().netId)));
    }
    j.append("]\n");
    java.nio.file.Files.writeString(java.nio.file.Path.of(a[2]), j.toString());
  }
}
