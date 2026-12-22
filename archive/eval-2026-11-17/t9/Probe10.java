package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.List;
import java.util.Map;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.plan.Layer;
import to.etc.weaveengine.plan.Options;
import to.etc.weaveengine.realize.Relax;

/** One wire of variant 0 after the first drawing: the plain pull of its layer's state, without the drawing's repair. */
public final class Probe10 {
  public static void main(String[] a) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(a[0], "--quiet")), new PrintStream(System.out));
    Board b = p.design().board;
    Options o = p.options();
    o.portfolio = 1;
    RoutingResult r = Router.routeBoard(b, Router.args().options(o).workers(1));
    int w = Integer.parseInt(a[1]);
    Layer l = r.layers.get(r.wireLayer.get(w));
    Map<Integer, List<double[]>> pulled = Relax.relax(l.state, r.board);
    StringBuilder s = new StringBuilder();
    for (double[] q : pulled.getOrDefault(w, List.of())) s.append(String.format("(%.3f, %.3f)%n", q[0], q[1]));
    System.out.println("plain pull of wire " + w + ", " + pulled.getOrDefault(w, List.of()).size() + " points (the result's line has " + r.polylines.get(w).size() + "):\n" + s);
  }
}
