package to.etc.weaveengine.plan;

import java.util.*;
import to.etc.weaveengine.Router;
import to.etc.weaveengine.board.*;
import to.etc.weaveengine.cli.Cli;

/** ProbeBones BOARD.dsn [args]: what the dog-bone step sees on a board. */
public class ProbeBones {
  public static void main(String[] a) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(Arrays.asList(a)), System.out);
    Board board = p.design().board;
    System.out.println("via " + board.rules.viaDiameter + " planeNets " + board.planeNets.size() + " pours " + board.pours.size() + " routed nets " + board.nets().size());
    Map<Integer, Pad> byId = new HashMap<>();
    for (Pad q : board.pads) byId.put(q.padId, q);
    for (Component comp : board.components) {
      if (comp.pads.size() < 100) continue;
      List<Pad> balls = new ArrayList<>();
      int vias = 0, multi = 0, nul = 0;
      for (int id : comp.pads) {
        Pad q = byId.get(id);
        if (q == null) { nul++; continue; }
        if (q.isVia) vias++;
        if (q.layers == null || q.layers.size() != 1) multi++;
        if (!q.isVia && q.layers != null && q.layers.size() == 1) balls.add(q);
      }
      System.out.println(comp + " pads " + comp.pads.size() + " balls " + balls.size() + " null " + nul + " multi " + multi + " array " + (balls.size() >= 16 && Router.array(balls)) + " lattice " + (Dogbone.lattice(balls) != null));
    }
    System.out.println("fields " + Dogbone.fields(board).size());
    Dogbone.Result r = Dogbone.place(board, Dogbone.DEPTH);
    System.out.println("bones " + r.bones().size() + " said: " + r.said());
  }
}
