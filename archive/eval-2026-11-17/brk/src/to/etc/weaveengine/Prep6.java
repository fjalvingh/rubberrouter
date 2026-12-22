package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Pad;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.plan.Breakout;
import to.etc.weaveengine.plan.Dogbone;
import to.etc.weaveengine.plan.Fanout;

/** Scratch: the board's preparation with and without the ways out laid first. */
public final class Prep6 {
  public static void main(String[] argv) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(argv[0], "--quiet")), new PrintStream(new java.io.ByteArrayOutputStream()));
    Board necked = Router.neck(p.design().board).board();
    java.util.Set<Integer> base = null;
    for (boolean first : new boolean[] {false, true}) {
      Board board = necked;
      String out = "";
      List<String> got = new ArrayList<>();
      if (first) {
        Dogbone.Result b = Breakout.place(board, 3);
        board = b.board();
        out = b.said();
        Map<Integer, Pad> byId = new HashMap<>();
        for (Pad q : board.pads) {
          byId.put(q.padId, q);
        }
        for (Dogbone.Bone bone : b.bones()) {
          double[] e = bone.line().get(bone.line().size() - 1);
          got.add(byId.get(bone.ball()).name + "@" + Math.round(e[0] * 100) / 100.0 + "," + Math.round(e[1] * 100) / 100.0);
        }
      }
      Dogbone.Result d = Dogbone.place(board, 3);
      List<to.etc.weaveengine.plan.Diagnosis.Open> why = new ArrayList<>();
      Dogbone.Result f = Fanout.before(d.board(), why);
      int vias = 0;
      for (Pad q : f.board().pads) {
        vias += q.isVia && q.fanout ? 1 : 0;
      }
      System.out.println((first ? "ways out first" : "none") + ": [" + out + "] [" + d.said() + "] plane stubs " + f.bones().size()
          + ", plane vias " + vias + ", plane pads with no place " + why.size());
      System.out.println("  " + got);
      java.util.Set<Integer> has = new java.util.HashSet<>();
      for (Dogbone.Bone bone : d.bones()) {
        has.add(bone.ball());
      }
      if (!first) {
        base = has;
        // the other order: dog-bones first, then the ways out
        Dogbone.Result b2 = Breakout.place(d.board(), 3);
        System.out.println("  dog-bones first, then: [" + b2.said() + "]");
      } else {
        List<String> lost = new ArrayList<>();
        for (Pad q : necked.pads) {
          if (base.contains(q.padId) && !has.contains(q.padId)) {
            lost.add(q.name + "(" + necked.netNames.get(q.netId) + ")");
          }
        }
        System.out.println("  balls that lost their dog-bone: " + lost);
      }
    }
  }
}
