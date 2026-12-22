package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.*;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.plan.Layer;
import to.etc.weaveengine.topo.PlanarMap;

/** DearLayers BOARD.dsn (with -Dwe.planes.dear=K): the layers the layer rule holds for, and the plane nets poured on each. */
public final class DearLayers {
  public static void main(String[] argv) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(argv[0], "--quiet")), new PrintStream(java.io.OutputStream.nullOutputStream()));
    Board given = p.design().board;
    Board board = p.options().sortPours && !given.pours.isEmpty() ? to.etc.weaveengine.plan.Pours.sort(given).board() : given;
    List<Layer> layers = Router.layers(board, 8, PlanarMap::build);
    Router.planeLayers(board, given, layers);
    StringBuilder s = new StringBuilder();
    for (Layer l : layers) {
      List<String> names = new ArrayList<>();
      for (int n : l.pmap.dearFree) names.add(given.netNames.get(n));
      s.append(l.name).append(board.traces(l.index) ? "" : " (power)").append(l.pmap.dear != 1.0 ? " DEAR " + names : "").append("; ");
    }
    System.out.println(s);
  }
}
