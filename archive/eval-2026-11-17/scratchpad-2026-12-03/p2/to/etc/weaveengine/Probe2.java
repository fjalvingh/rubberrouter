package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.List;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.cli.Cli;

public final class Probe2 {
  public static void main(String[] a) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(a[0], "--quiet")), new PrintStream(System.out));
    Board b = p.design().board;
    System.out.println("minWidth " + b.rules.minWidth + " locals " + (b.rules.locals == null ? "null" : "set, courtyards " + b.rules.locals.courtyards.size()));
    Router.Necked n = Router.neck(b);
    System.out.println("neck said: [" + n.said() + "]");
    Router.Necked e = Router.ends(n.board());
    System.out.println("ends said: [" + e.said() + "]");
  }
}
