package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.List;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Pad;
import to.etc.weaveengine.cli.Cli;

/** Scratch: the pads of named parts. */
public final class Prep10 {
  public static void main(String[] argv) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(argv[0], "--quiet")), new PrintStream(new java.io.ByteArrayOutputStream()));
    Board board = p.design().board;
    for (int k = 1; k < argv.length; k++) {
      for (Pad q : board.pads) {
        if (q.name.startsWith(argv[k] + "-")) {
          double[] c = q.centre();
          var env = q.shape.getEnvelopeInternal();
          System.out.println(String.format("%-10s %-22s (%.3f %.3f) %.2f x %.2f layers %s", q.name, q.netId < 0 ? "-" : board.netNames.get(q.netId), c[0], c[1], env.getWidth(), env.getHeight(), q.layers));
        }
      }
    }
  }
}
