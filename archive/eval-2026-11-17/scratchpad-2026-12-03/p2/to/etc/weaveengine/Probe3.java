package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.List;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Locals;
import to.etc.weaveengine.cli.Cli;

public final class Probe3 {
  public static void main(String[] a) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(a[0], "--quiet")), new PrintStream(System.out));
    Board b = Router.ends(Router.neck(p.design().board).board()).board();
    Locals l = b.rules.locals;
    if (l == null) { System.out.println("no locals"); return; }
    for (int i = 0; i < l.areas.size(); i++) {
      var ar = l.areas.get(i);
      var env = ar.shape.getEnvelopeInternal();
      System.out.printf("area %d %s: x %.2f..%.2f y %.2f..%.2f layers %s end %s neck %s%n", i, ar.name, env.getMinX(), env.getMaxX(), env.getMinY(), env.getMaxY(), ar.layers, l.ends.get(i), l.necks.get(i));
    }
  }
}
