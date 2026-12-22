package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.List;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Pad;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.plan.Options;

/** The pads near a point and the end areas of the routed board (variant 0, run with -Dwe.stopAt=drawn). */
public final class Probe11 {
  public static void main(String[] a) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(a[0], "--quiet")), new PrintStream(System.out));
    Board b = p.design().board;
    Options o = p.options();
    o.portfolio = 1;
    RoutingResult r = Router.routeBoard(b, Router.args().options(o).workers(1));
    double x = Double.parseDouble(a[1]), y = Double.parseDouble(a[2]), within = Double.parseDouble(a[3]);
    for (Pad q : r.board.pads) {
      double[] c = q.centre();
      if (a.length > 4 ? q.name.startsWith(a[4]) : Math.hypot(c[0] - x, c[1] - y) <= within) {
        var env = q.shape.getEnvelopeInternal();
        System.out.printf("pad %s net %s at (%.3f, %.3f) size %.4f x %.4f via %b clearance %.3f%n", q.name, r.board.netNames.get(q.netId), c[0], c[1], env.getWidth(), env.getHeight(), q.isVia, q.clearance);
      }
    }
    System.out.println("rules: traceWidth " + r.board.rules.traceWidth + " minWidth " + r.board.rules.minWidth + " clearance " + r.board.rules.clearance + " widths " + new java.util.TreeSet<>(r.board.rules.netWidth.values()));
    var loc = r.board.rules.locals;
    System.out.println("locals: " + (loc == null ? "none" : loc.ends.size() + " end areas, " + loc.necks.size() + " necks"));
    if (loc != null) for (var e : loc.ends.entrySet()) System.out.println("   end " + e.getKey() + " -> width " + e.getValue().width() + " nets " + e.getValue().nets().stream().map(n -> r.board.netNames.get(n) + " (" + r.board.rules.width(n) + ")").toList());
  }
}
