package to.etc.weaveengine.plan;

import java.util.*;
import to.etc.weaveengine.board.*;
import to.etc.weaveengine.cli.Cli;

/** ProbeMissing BOARD.dsn: the balls of each array that want a dog-bone and get none, and where the bones stand. */
public class ProbeMissing {
  public static void main(String[] a) throws Exception {
    var prep = Cli.prepare(Cli.parse(Arrays.asList(a)), new java.io.PrintStream(java.io.OutputStream.nullOutputStream()));
    Board board = prep.design().board;
    Map<Integer, String> names = prep.design().netNames();
    Dogbone.Result r = Dogbone.place(board, Dogbone.DEPTH);
    Set<Integer> boned = new HashSet<>();
    for (Dogbone.Bone b : r.bones()) boned.add(b.ball());
    Set<Integer> routed = board.nets().keySet();
    for (Dogbone.Field f : Dogbone.fields(board)) {
      int signal = 0, plane = 0, sigMiss = 0, planeMiss = 0;
      StringBuilder sb = new StringBuilder();
      for (int k = 0; k < f.balls().size(); k++) {
        Pad ball = f.balls().get(k);
        if (ball.netId < 0) continue;
        boolean pl = board.planeNets.contains(ball.netId);
        int ring = f.ring(k);
        boolean want = pl ? !Fanout.covered(board, ball) : routed.contains(ball.netId) && ring >= Dogbone.DEPTH;
        if (!want) continue;
        if (pl) plane++; else signal++;
        if (!boned.contains(ball.padId)) {
          if (pl) planeMiss++; else sigMiss++;
          int[] ij = f.lat().at()[k];
          sb.append(String.format("  %s net %s %s ring %d at (%d,%d) %.3f,%.3f%n", ball.name, names.get(ball.netId), pl ? "plane" : "signal", ring, ij[0] - f.imin(), ij[1] - f.jmin(), ball.centre()[0], ball.centre()[1]));
        }
      }
      System.out.println(f.comp().reference + ": signal balls wanting " + signal + " without " + sigMiss + "; plane balls wanting " + plane + " without " + planeMiss);
      System.out.print(sb);
    }
    for (Dogbone.Bone b : r.bones()) {
      double[] v = b.line().get(b.line().size() - 1);
      System.out.println("bone " + b.ball() + " net " + names.get(b.net()) + " via " + v[0] + " " + v[1]);
    }
  }
}
