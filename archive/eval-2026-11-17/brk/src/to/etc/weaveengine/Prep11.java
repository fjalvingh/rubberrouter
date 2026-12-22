package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Pad;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.plan.Breakout;
import to.etc.weaveengine.plan.Dogbone;
import to.etc.weaveengine.plan.Fanout;

/** Scratch: the preparation with and without the ways out on the far layer. */
public final class Prep11 {
  public static void main(String[] argv) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(argv[0], "--quiet")), new PrintStream(new java.io.ByteArrayOutputStream()));
    Board board = Router.ends(Router.neck(p.design().board).board()).board();
    board = Breakout.place(board, 3).board();
    Dogbone.Result d = Dogbone.place(board, 3);
    for (boolean back : new boolean[] {false, true}) {
      Board b = d.board();
      String said = "";
      if (back) {
        Dogbone.Result r = Breakout.back(b);
        b = r.board();
        said = r.said();
        java.util.Map<Integer, Integer> sides = new java.util.TreeMap<>();
        double longest = 0;
        for (Dogbone.Bone bone : r.bones()) {
          double[] a = bone.line().get(0);
          double[] e = bone.line().get(bone.line().size() - 1);
          longest = Math.max(longest, Math.hypot(a[0] - e[0], a[1] - e[1]));
        }
        System.out.println("  longest " + longest);
      }
      List<to.etc.weaveengine.plan.Diagnosis.Open> why = new ArrayList<>();
      Dogbone.Result f = Fanout.before(b, why);
      int vias = 0;
      for (Pad q : f.board().pads) {
        vias += q.isVia && q.fanout ? 1 : 0;
      }
      System.out.println((back ? "with" : "without") + ": [" + said + "] [" + d.said() + "] plane stubs " + f.bones().size() + ", plane vias " + vias + ", plane pads with no place " + why.size());
    }
  }
}
