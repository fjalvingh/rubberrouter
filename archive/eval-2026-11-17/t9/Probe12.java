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

/** Round a pad (by name) on its layers after variant 0's first drawing: each gate's room, load, and what a wire of the pad's net puts on it. */
public final class Probe12 {
  public static void main(String[] a) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(a[0], "--quiet")), new PrintStream(System.out));
    Board b = p.design().board;
    Options o = p.options();
    o.portfolio = 1;
    RoutingResult r = Router.routeBoard(b, Router.args().options(o).workers(1));
    double within = Double.parseDouble(a[2]);
    Pad pad = null;
    for (Pad q : r.board.pads) if (q.name.equals(a[1])) pad = q;
    double[] c = pad.centre();
    int net = pad.netId;
    var rules = r.board.rules;
    System.out.printf("pad %s net %s at (%.3f, %.3f) box %s; net width %.4f base %.4f%n", pad.name, r.board.netNames.get(net), c[0], c[1], pad.shape.getEnvelopeInternal(), rules.width(net), rules.baseWidth());
    for (Pad q : r.board.pads) if ("bridge".equals(q.name)) System.out.printf("bridge net %s box %s%n", r.board.netNames.get(q.netId), q.shape.getEnvelopeInternal());
    System.out.println("wires " + r.wireNet.size() + " open " + r.unrouted);
    for (Layer l : r.layers) {
      if (!pad.on(l.index) || !r.board.traces(l.index)) continue;
      PlanarMap m = l.pmap; TopoState st = l.state;
      System.out.println("layer " + l.index + " pitch " + m.pitch + " view " + (m.view != null));
      for (var pe : m.padEdges.entrySet()) {
        boolean near = false;
        StringBuilder es = new StringBuilder();
        for (int e : pe.getValue()) {
          int u = m.edgeV[2 * e], v = m.edgeV[2 * e + 1];
          if (Math.hypot((m.vx[u] + m.vx[v]) / 2 - c[0], (m.vy[u] + m.vy[v]) / 2 - c[1]) <= within) near = true;
          es.append('e').append(e).append(' ');
        }
        if (!near) continue;
        for (Pad q : r.board.pads) if (q.padId == pe.getKey()) System.out.printf("  pad %s (id %d) net %s via %b bone %d at (%.3f, %.3f) box %s edges %s%n", q.name, q.padId, r.board.netNames.get(q.netId), q.isVia, q.boneOf, q.centre()[0], q.centre()[1], q.shape.getEnvelopeInternal(), es);
      }
      for (int e = 0; e < m.numEdges; e++) {
        if (m.edgeKind[e] == PlanarMap.WALL_EDGE) continue;
        int u = m.edgeV[2 * e], v = m.edgeV[2 * e + 1];
        if (u < 0 || v < 0) continue;
        double mx = (m.vx[u] + m.vx[v]) / 2, my = (m.vy[u] + m.vy[v]) / 2;
        if (Math.hypot(mx - c[0], my - c[1]) > within) continue;
        StringBuilder ws = new StringBuilder();
        for (int x : st.gateOrder.get(e).toArray()) ws.append(r.board.netNames.get(r.wireNet.get(x))).append(' ');
        String place = "";
        if (m.view != null) {
          var pl = m.view.gate(new double[] {m.vx[u], m.vy[u]}, new double[] {m.vx[v], m.vy[v]}, m.layer);
          place = String.format(" base %.4f net up %.4f down %.4f scale %.3f", m.view.baseWidth(pl), m.view.width(net, pl, true), m.view.width(net, pl, false), m.view.scale(pl));
        }
        System.out.printf("  e%d kind %d (%.3f, %.3f) obs %d - (%.3f, %.3f) obs %d len %.4f cap %.3f load %.3f share %.3f%s | %s%n", e, m.edgeKind[e], m.vx[u], m.vy[u], m.vObs[u], m.vx[v], m.vy[v], m.vObs[v],
            Math.hypot(m.vx[u] - m.vx[v], m.vy[u] - m.vy[v]), st.cap[e], st.load[e], m.on(e, 1.0, net), place, ws);
      }
    }
  }
}
