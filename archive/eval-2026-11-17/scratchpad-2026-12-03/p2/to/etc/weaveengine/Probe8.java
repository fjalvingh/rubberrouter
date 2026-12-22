package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.List;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.plan.Options;

/** The violations of the first drawing of variant 0 (run with -Dwe.stopAt=drawn), each with its nets. */
public final class Probe8 {
  public static void main(String[] a) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(a[0], "--quiet")), new PrintStream(System.out));
    Board b = p.design().board;
    Options o = p.options();
    o.portfolio = 1;
    RoutingResult r = Router.routeBoard(b, Router.args().options(o).workers(1));
    System.out.println("unrouted " + r.unrouted.size() + " violations " + r.violations.size());
    for (var v : r.violations) {
      StringBuilder w = new StringBuilder();
      for (int x : v.wires) {
        Integer net = r.wireNet.get(x);
        w.append(x).append('=').append(net == null ? "?" : r.board.netNames.getOrDefault(net, "" + net)).append(" w").append(net == null ? "?" : String.format("%.3f", r.board.rules.width(net))).append("  ");
      }
      System.out.printf("  %s L%d at (%.3f, %.3f) distance %.4f required %.4f | %s| %s%n", v.kind, v.layer, v.at[0], v.at[1], v.distance, v.required, w, v.pad == null ? "" : "pad " + v.pad);
    }
  }
}
