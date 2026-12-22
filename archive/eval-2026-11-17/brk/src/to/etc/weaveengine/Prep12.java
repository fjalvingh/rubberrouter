package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.List;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.cli.Cli;

/** Scratch: the areas of the rules after the neck-down and the ends. */
public final class Prep12 {
  public static void main(String[] argv) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(argv[0], "--quiet")), new PrintStream(new java.io.ByteArrayOutputStream()));
    Board board = p.design().board;
    System.out.println("areas at first " + board.rules.locals.areas.size());
    Router.Necked n = Router.neck(board);
    System.out.println("after the neck " + n.board().rules.locals.areas.size() + ": " + n.said());
    Router.Necked e = Router.ends(n.board());
    System.out.println("after the ends " + e.board().rules.locals.areas.size() + ": " + e.said());
    for (var x : e.board().rules.locals.ends.entrySet()) {
      var a = e.board().rules.locals.areas.get(x.getKey());
      System.out.println("  " + a.name + " -> " + x.getValue().width() + " (class " + board.rules.width(x.getValue().nets().iterator().next()) + ") layers " + a.layers);
    }
  }
}
