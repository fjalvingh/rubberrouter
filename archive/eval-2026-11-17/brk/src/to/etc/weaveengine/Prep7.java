package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.List;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Pad;
import to.etc.weaveengine.board.Rules;
import to.etc.weaveengine.cli.Cli;

/** Scratch: the rules at named pads. */
public final class Prep7 {
  public static void main(String[] argv) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(argv[0], "--quiet")), new PrintStream(new java.io.ByteArrayOutputStream()));
    Board board = Router.neck(p.design().board).board();
    Rules rules = board.rules;
    System.out.println("base width " + rules.baseWidth() + " trace " + rules.traceWidth + " min " + rules.minWidth + " clearance " + rules.clearance + " pitch " + rules.pitch());
    for (int k = 1; k < argv.length; k++) {
      for (Pad q : board.pads) {
        if (!q.name.equals(argv[k])) {
          continue;
        }
        double[] c = q.centre();
        var env = q.shape.getEnvelopeInternal();
        System.out.println(q.name + " net " + board.netNames.get(q.netId) + " at " + c[0] + "," + c[1] + " size " + env.getWidth() + " x " + env.getHeight() + " layers " + q.layers
            + " class width " + rules.width(q.netId) + " clearance " + rules.clearance(q.netId) + " extra " + rules.extra(q.netId));
        for (int layer = 0; layer < board.layers.size(); layer++) {
          long mask = rules.maskAt(c[0], c[1], layer);
          System.out.println("   layer " + board.layers.get(layer) + " mask " + Long.toBinaryString(mask) + " width " + rules.widthIn(q.netId, layer, mask) + " drawn " + rules.drawnIn(q.netId, layer, mask) + " least " + rules.leastIn(q.netId, layer, mask));
        }
        // nearest other pads on its layers
        for (Pad o : board.pads) {
          if (o != q && o.shape.distance(q.shape) < 0.6 && (o.layers == null || q.layers == null || !java.util.Collections.disjoint(o.layers, q.layers))) {
            System.out.println("   near: " + o.name + " net " + (o.netId < 0 ? "-" : board.netNames.get(o.netId)) + " gap " + o.shape.distance(q.shape));
          }
        }
      }
    }
  }
}
