package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.List;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Pad;
import to.etc.weaveengine.board.Pour;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.geom.Geo;
import to.etc.weaveengine.plan.Dogbone;
import to.etc.weaveengine.plan.Fanout;

/** Scratch: the plane pads with no place on the empty board, and how far their net's planes are. */
public final class Left5 {
  public static void main(String[] argv) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(argv[0], "--quiet")), new PrintStream(new java.io.ByteArrayOutputStream()));
    Board board = Fanout.before(Dogbone.place(Router.neck(p.design().board).board(), 3).board()).board();
    double r = board.rules.viaDiameter / 2.0;
    for (Pad q : Fanout.lonely(board)) {
      double[] c = q.centre();
      StringBuilder sb = new StringBuilder(String.format("%-10s %-14s at (%.2f, %.2f) layers %s width %.2f clearance %.2f:", q.name,
          board.netNames.get(q.netId), c[0], -c[1], q.layers, board.rules.width(q.netId), board.rules.clearance(q.netId)));
      for (Pour pour : board.pours) {
        if (pour.net() == q.netId) {
          double d = q.shape.distance(pour.outline());
          var inner = Geo.buffer(pour.outline(), -r);
          double dv = inner.isEmpty() ? Double.NaN : q.shape.distance(inner) - r;
          sb.append(String.format(" [%s%s: outline %.2f, via gap %.2f]", board.layers.get(pour.layer()), q.on(pour.layer()) ? " (own)" : "", d, dv));
        }
      }
      System.out.println(sb);
    }
  }
}
