package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.*;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Pad;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.plan.Layer;
import to.etc.weaveengine.topo.PlanarMap;
import to.etc.weaveengine.topo.TopoState;

/** ViaChannel BOARD.dsn [router args]: is there a gate, with room for a trace, between two dog-bone vias in neighbouring gaps? */
public final class ViaChannel {
  public static void main(String[] argv) throws Exception {
    List<String> a = new ArrayList<>(List.of(argv[0], "--quiet"));
    a.addAll(Arrays.asList(argv).subList(1, argv.length));
    Cli.Prepared p = Cli.prepare(Cli.parse(a), new PrintStream(java.io.OutputStream.nullOutputStream()));
    Board board = p.design().board;
    var o = p.options();
    if (o.sortPours && !board.pours.isEmpty()) board = to.etc.weaveengine.plan.Pours.sort(board).board();
    int n0 = board.pads.size();
    var boned = to.etc.weaveengine.plan.Dogbone.place(board, o.dogboneDepth);
    board = boned.board();
    List<double[]> vias = new ArrayList<>();
    for (var b : boned.bones()) vias.add(b.line().get(b.line().size() - 1));
    System.out.println("margin arg " + a + ": dog-bones " + vias.size() + ", clearance " + board.rules.baseClearance() + " pitch " + board.rules.pitch());
    final double P = Double.parseDouble(System.getProperty("pitch", "0.8"));
    List<Layer> layers = Router.layers(board, 8, PlanarMap::build);
    for (Layer layer : layers) {
      PlanarMap m = layer.pmap;
      TopoState st = new TopoState(m);
      int pairs = 0, withGate = 0, fits = 0; double least = 9, most = 0;
      for (int i = 0; i < vias.size(); i++) {
        for (int j = i + 1; j < vias.size(); j++) {
          double d = Math.hypot(vias.get(i)[0] - vias.get(j)[0], vias.get(i)[1] - vias.get(j)[1]);
          if (Math.abs(d - P) > 0.01) continue;
          pairs++;
          double mx = (vias.get(i)[0] + vias.get(j)[0]) / 2, my = (vias.get(i)[1] + vias.get(j)[1]) / 2;
          double best = -1;
          for (int e = 0; e < m.numEdges; e++) {
            if (m.edgeKind[e] != PlanarMap.GATE) continue;
            double ax = m.vx[m.edgeV[2 * e]], ay = m.vy[m.edgeV[2 * e]], bx = m.vx[m.edgeV[2 * e + 1]], by = m.vy[m.edgeV[2 * e + 1]];
            double[] vi = vias.get(i), vj = vias.get(j);
            boolean ends = (Math.hypot(ax - vi[0], ay - vi[1]) < 0.5625 * P && Math.hypot(bx - vj[0], by - vj[1]) < 0.5625 * P) || (Math.hypot(ax - vj[0], ay - vj[1]) < 0.5625 * P && Math.hypot(bx - vi[0], by - vi[1]) < 0.5625 * P);
            if (ends && Math.hypot((ax + bx) / 2 - mx, (ay + by) / 2 - my) < 0.125 * P && Math.hypot(ax - bx, ay - by) < 0.25 * P) best = best < 0 ? st.cap[e] : Math.min(best, st.cap[e]);
          }
          if (best >= 0) { withGate++; least = Math.min(least, best); most = Math.max(most, best); if (best >= 1.0 - 1e-9) fits++; }
        }
      }
      if (m.freeSpace != null && System.getProperty("one") != null) {
        int shown = 0;
        for (int i = 0; i < vias.size() && shown < 2; i++) {
          for (int j = i + 1; j < vias.size() && shown < 2; j++) {
            double d = Math.hypot(vias.get(i)[0] - vias.get(j)[0], vias.get(i)[1] - vias.get(j)[1]);
            if (Math.abs(d - P) > 0.01) continue;
            double mx = (vias.get(i)[0] + vias.get(j)[0]) / 2, my = (vias.get(i)[1] + vias.get(j)[1]) / 2;
            var pt = to.etc.weaveengine.geom.Geo.point(mx, my);
            StringBuilder sb = new StringBuilder();
            for (var en : m.freeSpace.obsGeom().entrySet()) {
              double dd = en.getValue().distance(pt);
              if (dd < 0.05) sb.append(" obs " + en.getKey() + " dist " + String.format(Locale.ROOT, "%.4f", dd) + " area " + String.format(Locale.ROOT, "%.3f", en.getValue().getArea()) + (en.getValue().contains(pt) ? " CONTAINS" : ""));
            }
            System.out.printf(Locale.ROOT, "    %s pair at %.3f,%.3f (vias %.3f,%.3f and %.3f,%.3f): in free space %b, to free boundary %.4f;%s%n", layer.name, mx, my, vias.get(i)[0], vias.get(i)[1], vias.get(j)[0], vias.get(j)[1], m.freeSpace.free().contains(pt), m.freeSpace.free().getBoundary().distance(pt), sb);
            shown++;
          }
        }
      }
      System.out.printf(Locale.ROOT, "  %s: pairs of neighbouring vias %d, with a gate between %d, of them room for a trace %d (capacity %.4f to %.4f)%n", layer.name, pairs, withGate, fits, least, most);
    }
  }
}
