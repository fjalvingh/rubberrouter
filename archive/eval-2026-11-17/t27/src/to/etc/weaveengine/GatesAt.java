package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.*;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.plan.Layer;
import to.etc.weaveengine.realize.Relax;
import to.etc.weaveengine.topo.PlanarMap;
import to.etc.weaveengine.topo.Site;
import to.etc.weaveengine.topo.Sites;

/**
 * GatesAt BOARD.dsn LAYER X1 Y1 X2 Y2 [VIAX VIAY VIANET]: the gates of the layer's map that the straight line from
 * (X1,Y1) to (X2,Y2) crosses, with their width and capacity; with a via of net VIANET put at (VIAX,VIAY) first.
 */
public final class GatesAt {
  public static void main(String[] a) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(a[0], "--quiet")), new PrintStream(java.io.OutputStream.nullOutputStream()));
    Board board0 = p.design().board;
    final Board board = p.options().sortPours && !board0.pours.isEmpty() ? to.etc.weaveengine.plan.Pours.sort(board0).board() : board0;
    List<Layer> layers = Router.layers(board, 8, PlanarMap::build);
    Layer layer = layers.get(Integer.parseInt(a[1]));
    PlanarMap m = layer.pmap;
    double x1 = Double.parseDouble(a[2]), y1 = Double.parseDouble(a[3]), x2 = Double.parseDouble(a[4]), y2 = Double.parseDouble(a[5]);
    for (int pass = 0; pass < (a.length > 8 ? 2 : 1); pass++) {
      if (pass == 1) {
        double vx = Double.parseDouble(a[6]), vy = Double.parseDouble(a[7]); int net = Integer.parseInt(a[8]);
        int tri = -1;
        for (int t = 0; t < m.numTriangles; t++) if (Relax.inTriangle(m, t, vx, vy, 1e-9)) { tri = t; break; }
        Site site = Sites.create(m, layer.state, tri, new double[] {vx, vy});
        Sites.setNet(m, layer.state, site, net, Sites.keepOff(board.rules, net));
        int flips = Sites.legalise(m, layer.state, site);
        System.out.println("-- with a via of net " + net + " at " + vx + "," + vy + " (keep-off " + String.format("%.4f", site.keep) + ", " + flips + " flips, " + site.spokes.size() + " spokes)");
      } else System.out.println("-- the map as built, pitch " + m.pitch);
      for (int e = 0; e < m.numEdges; e++) {
        int u = m.edgeV[2 * e], v = m.edgeV[2 * e + 1];
        if (Math.abs(m.vx[u]) > 1e6 || Math.abs(m.vx[v]) > 1e6) continue;
        if (!cross(x1, y1, x2, y2, m.vx[u], m.vy[u], m.vx[v], m.vy[v])) continue;
        System.out.printf("   edge %d kind %d: (%.3f,%.3f)%s - (%.3f,%.3f)%s length %.3f width %.3f capacity %.3f%n", e, m.edgeKind[e],
            m.vx[u], m.vy[u], m.siteOfVertex.containsKey(u) ? "[via]" : "", m.vx[v], m.vy[v], m.siteOfVertex.containsKey(v) ? "[via]" : "",
            m.edgeLen[e], m.edgeWidth[e], m.edgeKind[e] == PlanarMap.GATE ? Sites.capacityOf(m, e) : 0.0);
      }
    }
  }

  static boolean cross(double ax, double ay, double bx, double by, double cx, double cy, double dx, double dy) {
    double d1 = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax), d2 = (bx - ax) * (dy - ay) - (by - ay) * (dx - ax);
    double d3 = (dx - cx) * (ay - cy) - (dy - cy) * (ax - cx), d4 = (dx - cx) * (by - cy) - (dy - cy) * (bx - cx);
    return d1 * d2 < 0 && d3 * d4 < 0;
  }
}
