package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Pad;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.plan.Context;
import to.etc.weaveengine.plan.Layer;

public final class Probe6 {
  public static void main(String[] a) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(a[0], "--quiet")), new PrintStream(System.out));
    Board b = Router.ends(Router.neck(p.design().board).board()).board();
    List<Layer> layers = Router.layers(b, 2, to.etc.weaveengine.topo.PlanarMap::build);
    Context.Decomposed d = Context.decompose(b, layers);
    System.out.println("buried " + d.buried() + " pairs " + d.pairs().size());
    Router.NeckedShut n = Router.neckShut(b, layers, d.buried(), 2, to.etc.weaveengine.topo.PlanarMap::build);
    System.out.println("said [" + n.said() + "] shutParts " + n.board().shutParts);
    Context.Decomposed d2 = Context.decompose(n.board(), n.layers());
    Map<Integer, Pad> byId = new HashMap<>();
    for (Pad q : n.board().pads) byId.put(q.padId, q);
    for (Context.NetPair np : d2.pairs()) {
      System.out.println("  " + n.board().netNames.get(np.net()) + ": " + byId.get(np.a()).name + " -> " + byId.get(np.b()).name);
    }
    System.out.println("buried after " + d2.buried());
  }
}
