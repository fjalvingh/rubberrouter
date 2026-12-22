package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.List;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Locals;
import to.etc.weaveengine.board.Pad;
import to.etc.weaveengine.board.Rules;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.geom.Inflate;
import to.etc.weaveengine.plan.Breakout;
import to.etc.weaveengine.plan.Dogbone;

/** Scratch: how the dog-bone vias of named balls are inflated. */
public final class Prep8 {
  public static void main(String[] argv) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(argv[0], "--quiet")), new PrintStream(new java.io.ByteArrayOutputStream()));
    Board board = Router.neck(p.design().board).board();
    board = Breakout.place(board, 3).board();
    board = Dogbone.place(board, 3).board();
    Rules rules = board.rules;
    Locals.View view = rules.view(board.nets().keySet());
    System.out.println("viaClearance " + rules.viaClearance + " viaDiameter " + rules.viaDiameter + " margin " + rules.margin + " baseClearance " + rules.baseClearance() + " inflation " + rules.inflation());
    java.util.Map<Integer, Pad> byId = new java.util.HashMap<>();
    for (Pad q : board.pads) {
      byId.put(q.padId, q);
    }
    for (int k = 1; k < argv.length; k++) {
      for (Pad q : board.pads) {
        if (q.boneOf < 0 || !byId.get(q.boneOf).name.equals(argv[k])) {
          continue;
        }
        var env = q.shape.getEnvelopeInternal();
        System.out.println(argv[k] + ": pad " + q.name + " via " + q.isVia + " net " + board.netNames.get(q.netId) + " clearance(own) " + q.clearance + " size " + env.getWidth() + " layers " + q.layers + " class clearance " + rules.clearance(q.netId));
        for (int layer : new int[] {0, 3}) {
          if (q.layers != null && !q.layers.contains(layer)) {
            continue;
          }
          for (var part : rules.locals.parts(q.shape, layer)) {
            Locals.Place place = part.getValue();
            System.out.println("   layer " + layer + " ask " + view.ask(q.netId, q.isVia ? Locals.VIA : Locals.PAD, place) + " baseWidthNear " + view.baseWidthNear(place) + " apart " + rules.apart(q.netId, q.clearance));
          }
          var g = Inflate.here(view, rules, q.shape, q.netId, q.isVia ? Locals.VIA : Locals.PAD, q.clearance, layer);
          System.out.println("   inflated width " + g.getEnvelopeInternal().getWidth());
        }
      }
    }
  }
}
