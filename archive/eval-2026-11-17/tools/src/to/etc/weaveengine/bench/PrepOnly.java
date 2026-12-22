package to.etc.weaveengine.bench;

import java.io.PrintStream;
import java.util.List;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Pour;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.plan.Fanout;

/** Scratch: what the board is after the command line's preparation. */
public final class PrepOnly {
  public static void main(String[] argv) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(argv)), new PrintStream(System.out));
    Board b = p.design().board;
    System.out.println("layers " + b.layers + ", plane nets " + b.planeNets.size() + ", routed nets " + b.nets().size() + ", lonely " + Fanout.lonely(b).size());
    for (Pour q : b.pours) {
      System.out.println("  pour of " + b.netNames.get(q.net()) + " on layer " + q.layer());
    }
  }
}
