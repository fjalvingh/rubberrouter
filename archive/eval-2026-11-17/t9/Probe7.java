package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.plan.Layer;
import to.etc.weaveengine.plan.Options;
import to.etc.weaveengine.topo.PlanarMap;
import to.etc.weaveengine.topo.Site;
import to.etc.weaveengine.topo.TopoState;

public final class Probe7 {
  public static void main(String[] a) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(a[0], "--quiet")), new PrintStream(System.out));
    Board b = p.design().board;
    Options o = p.options();
    o.portfolio = 1;
    RoutingResult r = Router.routeBoard(b, Router.args().options(o).workers(1));
    System.out.println("unrouted " + r.unrouted + " violations " + r.violations.size());
    for (var e : r.wireNet.entrySet()) { if (r.board.netNames.getOrDefault(e.getValue(), "").contains("L1-Pad1")) System.out.println("wire " + e.getKey() + " is of L1's net, layer " + r.wireLayer.get(e.getKey())); }
    for (var v : r.violations) System.out.println("violation " + v.kind + " at (" + String.format("%.3f, %.3f", v.at[0], v.at[1]) + ") wires " + java.util.Arrays.toString(v.wires) + String.format(" distance %.4f required %.4f", v.distance, v.required));
    for (Layer l : r.layers) {
      PlanarMap m = l.pmap;
      TopoState s = l.state;
      if (l.index == 0) { for (int e = 0; e < m.numEdges; e++) { if (s.gateOrder.get(e).contains(13)) { int u = m.edgeV[2*e], v2 = m.edgeV[2*e+1]; System.out.printf("  wire 13 crosses e%d (%.3f, %.3f)-(%.3f, %.3f) kind %d width %.4f cap %.3f load %.3f%n", e, m.vx[u], m.vy[u], m.vx[v2], m.vy[v2], m.edgeKind[e], m.edgeWidth[e], s.cap[e], s.load[e]); } } }
      Set<Site> seen = new LinkedHashSet<>(m.siteOfVertex.values());
      for (Site site : seen) {
        if (!site.active()) continue;
        int sv = -1; for (int vv : m.siteOfVertex.keySet()) { if (m.siteOfVertex.get(vv) == site) { sv = vv; break; } }
        if (l.index != 0) continue;
        System.out.printf("layer %d site net %s keep %.4f spokes %d at (%.3f, %.3f)%n", l.index, r.board.netNames.getOrDefault(site.net, "" + site.net), site.keep, site.spokes.size(), m.vx[sv], m.vy[sv]);
        for (int e : site.spokes) {
          int u = m.edgeV[2 * e], v = m.edgeV[2 * e + 1];
          int other = site.hasVertex(u) ? v : u;
          StringBuilder ws = new StringBuilder();
          for (int w : s.gateOrder.get(e).toArray()) ws.append(w).append(':').append(String.format("%.2f", s.weight.getOrDefault(w, 1.0))).append(' ');
          System.out.printf("   spoke e%d to vertex (%.3f, %.3f) obs %d: len %.4f width %.4f cap %.3f load %.3f wires %s%n", e, m.vx[other], m.vy[other], m.vObs[other], m.edgeLen[e], m.edgeWidth[e], s.cap[e], s.load[e], ws);
        }
      }
    }
  }
}
