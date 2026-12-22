package to.etc.rr.bench;

import java.io.PrintStream;
import java.util.List;
import to.etc.rr.board.Board;
import to.etc.rr.board.Locals;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;
import to.etc.rr.cli.Cli;

/** Scratch: RuleProbe DSN X Y LAYER PAD NET: what the rules ask between a trace of NET at (X,Y) and PAD, each way the router asks. */
public final class RuleProbe {
  public static void main(String[] a) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(a[0])), new PrintStream(System.out));
    Board board = p.design().board;
    Rules r = board.rules;
    double x = Double.parseDouble(a[1]);
    double y = Double.parseDouble(a[2]);
    int layer = Integer.parseInt(a[3]);
    Pad pad = board.pads.stream().filter(q -> q.name.equals(a[4])).findFirst().orElseThrow();
    int net = p.design().netNames().entrySet().stream().filter(e -> e.getValue().equals(a[5])).findFirst().orElseThrow().getKey();
    Locals l = r.locals;
    Locals.View v = r.view(board.routedNets());
    Locals.Place tp = l.placeAt(x, y, layer);
    Locals.Place pp = l.placeOf(pad.shape, layer);
    System.out.println("pad " + pad.name + " net " + pad.netId + " class " + l.classOf(pad.netId) + " own clearance " + pad.clearance + "; net " + net + " class " + l.classOf(net));
    System.out.println("trace place " + tp + "; pad place " + pp);
    for (int i = 0; i < l.areas.size(); i++) {
      if (((tp.ownMaybe() | pp.ownMaybe() | pp.nearMaybe()) & (1L << i)) != 0) {
        System.out.println("  area " + i + " " + l.areas.get(i).name);
      }
    }
    System.out.println("pair(track, pad) " + r.pair(Rules.track(net, layer, tp.ownIn()), Rules.side(pad.netId, Locals.PAD, layer, r.maskOf(pad.shape, layer))));
    System.out.println("ask(pad) " + v.ask(pad.netId, Locals.PAD, pp) + " owed(pad) " + v.owed(pad.netId, Locals.PAD, pp));
    System.out.println("ask(track) " + v.ask(net, Locals.TRACK, tp) + " baseClearance(track place) " + v.baseClearance(tp) + " width " + v.width(net, tp, true) + " base width " + v.baseWidth(tp));
    System.out.println("margin " + r.margin);
  }
}
