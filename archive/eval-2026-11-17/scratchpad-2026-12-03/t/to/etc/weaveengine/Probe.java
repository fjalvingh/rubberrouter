package to.etc.weaveengine;

import java.util.Set;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Pad;
import to.etc.weaveengine.plan.Options;

public final class Probe {
  public static void main(String[] a) {
    Board board = to.etc.weaveengine.plan.DogboneTest.bga(6, Set.of());
    Options both = new Options();
    both.breakoutBack = true;
    RoutingResult result = Router.routeBoard(board, Router.args().options(both));
    System.out.println("brokenOut: " + result.stats.brokenOut);
    System.out.println("dogboned: " + result.stats.dogboned);
    System.out.println("unrouted: " + result.unrouted + " violations " + result.violations.size());
    System.out.println("connections " + result.connections.size() + " polylines " + result.polylines.size());
    int shown = 0;
    for (var c : result.connections.values()) { if (shown++ < 6) System.out.println("  conn " + c.src + " -> " + c.dst + " layer " + c.layer); }
    int stub = 0, boned = 0, missing = 0;
    java.util.Set<Integer> ids = new java.util.HashSet<>();
    for (Pad p : result.board.pads) ids.add(p.padId);
    for (Pad p : result.board.pads) {
      if (p.stubEnd) stub++;
      if (p.boned >= 0) { boned++; if (!ids.contains(p.boned)) missing++; }
    }
    System.out.println("pads " + result.board.pads.size() + " stubEnd " + stub + " boned " + boned + " missing " + missing + " vias " + result.vias.size());
  }
}
