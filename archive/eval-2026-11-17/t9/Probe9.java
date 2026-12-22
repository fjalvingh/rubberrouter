package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.List;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Pad;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.plan.Layer;
import to.etc.weaveengine.plan.Options;
import to.etc.weaveengine.topo.PlanarMap;
import to.etc.weaveengine.topo.TopoState;

/** One wire of the first drawing of variant 0: its pads, its drawn line, the gates it crosses in the map's order. */
public final class Probe9 {
  public static void main(String[] a) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(a[0], "--quiet")), new PrintStream(System.out));
    Board b = p.design().board;
    Options o = p.options();
    o.portfolio = 1;
    RoutingResult r = Router.routeBoard(b, Router.args().options(o).workers(1));
    for (int i = 1; i < a.length; i++) {
      int w = Integer.parseInt(a[i]);
      int[] ends = r.wirePads.get(w);
      System.out.println("wire " + w + " net " + r.board.netNames.get(r.wireNet.get(w)) + " layer " + r.wireLayer.get(w) + " pads " + (ends == null ? "?" : ends[0] + " -> " + ends[1]));
      if (ends != null) for (int e : ends) for (Pad q : r.board.pads) if (q.padId == e) System.out.printf("   pad %s centre (%.3f, %.3f) via %b box %s%n", q, q.centre()[0], q.centre()[1], q.isVia, q.shape.getEnvelopeInternal());
      StringBuilder s = new StringBuilder();
      for (double[] q : r.polylines.getOrDefault(w, List.of())) s.append(String.format("(%.3f, %.3f) ", q[0], q[1]));
      System.out.println("   drawn: " + s);
      Layer l = r.layers.get(r.wireLayer.get(w));
      PlanarMap m = l.pmap; TopoState st = l.state;
      for (to.etc.weaveengine.topo.Step sp : st.wirePath.getOrDefault(w, List.of())) {
        int e = sp.edge();
        int u = m.edgeV[2 * e], v = m.edgeV[2 * e + 1];
        StringBuilder ws = new StringBuilder();
        for (int x : st.gateOrder.get(e).toArray()) ws.append(x).append(' ');
        int cv = sp.tri() < 0 ? -1 : m.triV[3 * sp.tri() + sp.corner()];
        System.out.printf("   step e%d (%.3f, %.3f) obs %d - (%.3f, %.3f) obs %d kind %d slot %d order %s| corner %s%n", e, m.vx[u], m.vy[u], m.vObs[u], m.vx[v], m.vy[v], m.vObs[v], m.edgeKind[e], sp.slot(), ws, cv < 0 ? "-" : String.format("(%.3f, %.3f) obs %d", m.vx[cv], m.vy[cv], m.vObs[cv]));
      }
    }
    for (Pad q : r.board.pads) if (q.name.startsWith("SJ5") || q.name.startsWith(a.length > 0 ? System.getProperty("probe.part", "SJ5") : "SJ5")) System.out.printf("pad %s centre (%.3f, %.3f) box %s%n", q, q.centre()[0], q.centre()[1], q.shape.getEnvelopeInternal());
  }
}
