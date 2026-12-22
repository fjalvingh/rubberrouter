package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.*;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.plan.Layer;
import to.etc.weaveengine.topo.PlanarMap;

/** Gates BOARD.dsn [router args]: every gate of every layer's map: layer, middle (um), kind, capacity. */
public final class Gates {
  public static void main(String[] argv) throws Exception {
    List<String> a = new ArrayList<>(List.of(argv[0], "--quiet"));
    a.addAll(Arrays.asList(argv).subList(1, argv.length));
    Cli.Prepared p = Cli.prepare(Cli.parse(a), new PrintStream(java.io.OutputStream.nullOutputStream()));
    Board board = p.design().board;
    var o = p.options();
    if (o.sortPours && !board.pours.isEmpty()) board = to.etc.weaveengine.plan.Pours.sort(board).board();
    List<Layer> layers = Router.layers(board, 8, PlanarMap::build);
    for (Layer layer : layers) {
      PlanarMap m = layer.pmap;
      for (int e = 0; e < m.numEdges; e++) {
        if (m.edgeT[2 * e + 1] < 0) continue;
        double cap = m.edgeKind[e] == PlanarMap.GATE ? m.capacity(e, m.edgeWidth[e]) : 0.0;
        System.out.printf("%d %d %d %d %.4f %.5f%n", layer.index, Math.round(m.edgeMid[2 * e] * 1000), Math.round(m.edgeMid[2 * e + 1] * 1000), m.edgeKind[e], cap, m.edgeWidth[e]);
      }
    }
  }
}
