package to.etc.weaveengine;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Pad;
import to.etc.weaveengine.board.Pour;
import to.etc.weaveengine.board.Rules;
import to.etc.weaveengine.geom.Geo;
import to.etc.weaveengine.plan.Options;

/** Scratch: a trace past a pad beside its straight line. */
public final class Detour {
  public static void main(String[] argv) {
    for (int mode = 0; mode < 4; mode++) {
      Board board = Board.rectangle(30, 20, new Rules(0.25, 0.2), List.of("F.Cu", "B.Cu"));
      Set<Integer> front = Set.of(0);
      board.pads.add(Pad.rect(0, 5, 10, 1.0, 1.4, mode == 3 ? 2 : 0, 0, "", front));
      board.pads.add(Pad.rect(1, 6.2, 2, 0.6, 0.6, 1, 0, "", front));
      board.pads.add(Pad.rect(2, 6.2, 18, 0.6, 0.6, 1, 0, "", front));
      if (mode <= 1) {
        board.planeNets = new java.util.LinkedHashSet<>(Set.of(0));
        board.pours = new ArrayList<>(List.of(new Pour(0, 1, Geo.box(5.5, 1, 29, 19))));
      }
      Options o = new Options();
      o.fanout = false;
      if (mode == 1) {
        o.portfolio = 1;
        o.smooth = false;
        o.teardrops = false;
      }
      RoutingResult r = Router.routeBoard(board, Router.args().options(o).workers(1));
      for (var e : r.polylines.entrySet()) {
        StringBuilder sb = new StringBuilder("mode " + mode + " wire " + e.getKey() + " layer " + r.wireLayer.get(e.getKey()) + ":");
        for (double[] q : e.getValue()) {
          sb.append(String.format(" (%.3f,%.3f)", q[0], q[1]));
        }
        System.out.println(sb);
      }
    }
  }
}
