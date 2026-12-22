package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Pad;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.plan.Context;
import to.etc.weaveengine.plan.Dogbone;
import to.etc.weaveengine.plan.Fanout;
import to.etc.weaveengine.plan.Layer;
import to.etc.weaveengine.topo.PlanarMap;

/** Scratch: the board's preparation with and without the plane vias first: buried pads, narrowed nets. */
public final class Prep5 {
  public static void main(String[] argv) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(argv[0], "--quiet")), new PrintStream(new java.io.ByteArrayOutputStream()));
    Board base = Dogbone.place(Router.neck(p.design().board).board(), 3).board();
    for (boolean first : new boolean[] {false, true}) {
      long t0 = System.nanoTime();
      Board board = base;
      int stubs = 0;
      int vias = 0;
      if (first) {
        Dogbone.Result r = Fanout.before(board);
        board = r.board();
        stubs = r.bones().size();
        for (Pad q : board.pads) {
          vias += q.isVia && q.fanout ? 1 : 0;
        }
      }
      double tf = (System.nanoTime() - t0) / 1e9;
      List<Layer> layers = Router.layers(board, 4, PlanarMap::build);
      Context.Decomposed d = Context.decompose(board, layers);
      Map<Integer, Pad> byId = new HashMap<>();
      for (Pad q : board.pads) {
        byId.put(q.padId, q);
      }
      List<String> names = new ArrayList<>();
      for (int id : d.buried()) {
        names.add(byId.get(id).name + "(" + board.netNames.get(byId.get(id).netId) + ")");
      }
      Router.Reached r = Router.reach(board, layers, d.buried(), 4, PlanarMap::build);
      List<String> narrowed = new ArrayList<>();
      for (var e : r.narrowed().entrySet()) {
        narrowed.add(board.netNames.get(e.getKey()) + " " + e.getValue());
      }
      Context.Decomposed d2 = r.narrowed().isEmpty() ? d : Context.decompose(r.board(), r.layers());
      System.out.println((first ? "vias first" : "vias last") + ": stubs " + stubs + ", vias " + vias + " (" + tf + " s), lonely left "
          + Fanout.lonely(board).size() + ", pairs " + d.pairs().size() + ", buried " + names + ", narrowed " + narrowed
          + ", after reach: pairs " + d2.pairs().size() + ", buried " + d2.buried().size()
          + ", pitch " + r.board().rules.pitch() + " (" + (System.nanoTime() - t0) / 1e9 + " s)");
    }
  }
}
