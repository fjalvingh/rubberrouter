package to.etc.rr.bench;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.locationtech.jts.geom.Geometry;
import to.etc.rr.board.Board;
import to.etc.rr.board.Locals;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;
import to.etc.rr.cli.Cli;
import to.etc.rr.geom.Geo;
import to.etc.rr.io.Check;

/**
 * Scratch: LocalCheck DSN SES NETREGEX. Every segment of the session's wires of the nets matching
 * NETREGEX against the board's pads and the session's other wires on its layer, by the router's
 * local rules (Rules.pair at the segment's place). Prints each gap short of the rule.
 */
public final class LocalCheck {
  public static void main(String[] a) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(a[0])), new PrintStream(System.out));
    Board board = p.design().board;
    Rules rules = board.rules;
    Map<String, Integer> netId = new HashMap<>();
    for (var e : p.design().netNames().entrySet()) {
      netId.put(e.getValue(), e.getKey());
    }
    Map<String, Integer> layerIndex = new HashMap<>();
    for (int i = 0; i < board.layers.size(); i++) {
      layerIndex.put(board.layers.get(i), i);
    }
    Pattern want = Pattern.compile(a[2]);
    Check.Session s = Check.readSession(a[1]);
    record Seg(int net, String name, int layer, double w, double[] p, double[] q) {}
    List<Seg> segs = new ArrayList<>();
    for (Check.Wire w : s.wires()) {
      Integer n = netId.get(w.net());
      Integer l = layerIndex.get(w.layer());
      if (n == null || l == null) {
        continue;
      }
      List<double[]> pts = rules.local() ? rules.locals.split(w.points(), l) : w.points();
      for (int i = 0; i + 1 < pts.size(); i++) {
        segs.add(new Seg(n, w.net(), l, w.width(), pts.get(i), pts.get(i + 1)));
      }
    }
    System.out.println("margin " + rules.margin + ", segments " + segs.size());
    int bad = 0;
    for (Seg g : segs) {
      if (!want.matcher(g.name()).find()) {
        continue;
      }
      Geometry line = Geo.line(List.of(g.p(), g.q()));
      long mask = rules.maskAt((g.p()[0] + g.q()[0]) / 2, (g.p()[1] + g.q()[1]) / 2, g.layer());
      Locals.Side ts = Rules.track(g.net(), g.layer(), mask);
      double ruleW = rules.widthIn(g.net(), g.layer(), mask);
      for (Pad pad : board.pads) {
        if (!pad.on(g.layer()) || pad.netId == g.net()) {
          continue;
        }
        double d = line.distance(pad.shape) - g.w() / 2;
        if (d > 0.6) {
          continue;
        }
        Locals.Side ps = Rules.side(pad.netId, Locals.PAD, g.layer(), rules.maskOf(pad.shape, g.layer()));
        double need = Math.max(rules.pair(ts, ps), pad.clearance > 0 ? pad.clearance + rules.margin : 0.0) - rules.margin;
        if (d < need - 2e-3) {
          bad++;
          System.out.printf("%s L%d w%.3f (rule w %.3f) (%.3f,%.3f)-(%.3f,%.3f) mask %x: pad %s net %d gap %.4f need %.4f%n",
              g.name(), g.layer(), g.w(), ruleW, g.p()[0], g.p()[1], g.q()[0], g.q()[1], mask, pad.name, pad.netId, d, need);
        }
      }
      for (Seg o : segs) {
        if (o.layer() != g.layer() || o.net() == g.net()) {
          continue;
        }
        double d = line.distance(Geo.line(List.of(o.p(), o.q()))) - g.w() / 2 - o.w() / 2;
        if (d > 0.6) {
          continue;
        }
        long om = rules.maskAt((o.p()[0] + o.q()[0]) / 2, (o.p()[1] + o.q()[1]) / 2, o.layer());
        double need = rules.pair(ts, Rules.track(o.net(), o.layer(), om)) - rules.margin;
        if (d < need - 2e-3) {
          bad++;
          System.out.printf("%s L%d w%.3f (rule w %.3f) (%.3f,%.3f)-(%.3f,%.3f) mask %x: trace %s w%.3f mask %x gap %.4f need %.4f%n",
              g.name(), g.layer(), g.w(), ruleW, g.p()[0], g.p()[1], g.q()[0], g.q()[1], mask, o.name(), o.w(), om, d, need);
        }
      }
    }
    System.out.println("short: " + bad);
  }
}
