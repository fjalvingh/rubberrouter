package to.etc.rr.plan;

import java.util.*;
import org.locationtech.jts.geom.*;
import to.etc.rr.Router;
import to.etc.rr.board.*;
import to.etc.rr.geom.Geo;
import to.etc.rr.io.Dsn;

/**
 * OffCentre DSN...: the balls that want a dog-bone and get none, and the places off the middle of their
 * gaps where one would stand: with nothing of the others' there, and beside the others' dog-bones (scratch, 2026-12-17).
 */
public class OffCentre {
  public static void main(String[] a) throws Exception {
    for (String f : a) look(f);
  }

  static void look(String file) throws Exception {
    Board b = Dsn.readDsn(file).board;
    b = Router.neck(b).board();
    b = Router.ends(b).board();
    Board before = Breakout.place(b, Dogbone.DEPTH).board();
    Dogbone.Result r = Dogbone.place(before, Dogbone.DEPTH);
    System.out.println("## " + file.replaceAll(".*/", "") + ": " + r.said());
    Set<Integer> got = new HashSet<>();
    for (Dogbone.Bone x : r.bones()) got.add(x.ball());
    Set<Integer> routed = before.nets().keySet();
    Room bare = room(before, routed), full = room(r.board(), routed);
    Rules rules = before.rules;
    double rad = rules.viaDiameter / 2.0;
    Geometry in = Room.viaCentres(before, rad, rules.edgeClearanceOrDefault());
    for (Dogbone.Field f : Dogbone.fields(before)) {
      int none = 0, bareN = 0, fullN = 0;
      StringBuilder s = new StringBuilder();
      for (int k = 0; k < f.balls().size(); k++) {
        Pad ball = f.balls().get(k);
        boolean plane = before.planeNets.contains(ball.netId);
        if (ball.netId < 0 || got.contains(ball.padId)) continue;
        if (plane ? Fanout.covered(before, ball) || before.pours.stream().noneMatch(p -> p.net() == ball.netId) : !routed.contains(ball.netId) || f.ring(k) < Dogbone.DEPTH) continue;
        none++;
        int i = f.lat().at()[k][0], j = f.lat().at()[k][1];
        double[][] best = new double[2][];
        int[] gaps = new int[2];
        for (int si = -1; si <= 1; si += 2) for (int sj = -1; sj <= 1; sj += 2) {
          double[] c = f.lat().point(i + si / 2.0, j + sj / 2.0);
          boolean[] any = new boolean[2];
          for (int u = -15; u <= 15; u++) for (int v = -15; v <= 15; v++) {
            double[] at = {c[0] + 0.02 * u, c[1] + 0.02 * v};
            if (Math.hypot(0.02 * u, 0.02 * v) > 0.3 * f.lat().pitch() + 1e-9) continue;
            Point pt = Geo.point(at[0], at[1]);
            if (!in.contains(pt)) continue;
            if (plane && before.pours.stream().noneMatch(p -> p.net() == ball.netId && !ball.on(p.layer()) && p.outline().contains(pt))) continue;
            for (int q = 0; q < 2; q++) {
              double off = Math.hypot(0.02 * u, 0.02 * v);
              if (q == 1 && !any[0]) continue;
              if (!fits(q == 0 ? bare : full, rules, ball, f.layer(), at, rad, before.layers.size())) continue;
              any[q] = true;
              if (best[q] == null || off < best[q][2] - 1e-9) best[q] = new double[] {at[0], at[1], off};
            }
          }
          for (int q = 0; q < 2; q++) if (any[q]) gaps[q]++;
        }
        if (best[0] != null) bareN++;
        if (best[1] != null) fullN++;
        s.append(String.format(Locale.ROOT, "%n  %s ring %d %s%s: on the board %s; beside the others' %s", ball.name, f.ring(k), before.netNames.get(ball.netId), plane ? " (plane)" : "", said(best[0], gaps[0]), said(best[1], gaps[1])));
      }
      if (none > 0) System.out.println(" " + f.comp().reference + " pitch " + String.format(Locale.ROOT, "%.2f", f.lat().pitch()) + ": " + none + " without; a place off the middle: " + bareN + " on the board, " + fullN + " beside the others'" + s);
    }
  }

  static String said(double[] b, int gaps) {
    return b == null ? "none" : String.format(Locale.ROOT, "%d gaps, nearest (%.2f, %.2f) %.3f off", gaps, b[0], b[1], b[2]);
  }

  static Room room(Board b, Set<Integer> routed) {
    Room r = new Room(b);
    r.measure();
    for (int net : routed) r.widest = Math.max(r.widest, r.keepOf(net));
    return r;
  }

  static boolean fits(Room room, Rules rules, Pad ball, int layer, double[] at, double rad, int nl) {
    int net = ball.netId;
    Geometry disc = Pad.circlePolygon(at[0], at[1], rad);
    double keep = rules.apart(net, rules.viaClearance);
    for (int i = 0; i < nl; i++) if (!room.clear(disc, net, i, keep, true)) return false;
    double[] from = ball.centre();
    double half = (rules.local() ? rules.drawnIn(net, layer, rules.maskAt(from[0], from[1], layer)) : rules.drawn(net)) / 2.0;
    return room.clear(Room.stub(rules, rules.local(), net, layer, List.of(from, at), half), net, layer, rules.clearance(net), false);
  }
}
