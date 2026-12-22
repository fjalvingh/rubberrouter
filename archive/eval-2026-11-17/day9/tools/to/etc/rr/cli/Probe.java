package to.etc.rr.cli;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import org.locationtech.jts.geom.LineString;
import to.etc.rr.board.Locals;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;
import to.etc.rr.io.Check;

/** Probe DSN SES X Y R: the session's segments within R of (X, Y), with what the rules give each pair of two nets. Scratch, 2026-12-09. */
public final class Probe {
  public static void main(String[] argv) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(argv[0])), new PrintStream(new ByteArrayOutputStream()));
    Rules rules = p.design().board.rules;
    double x = Double.parseDouble(argv[2]), y = Double.parseDouble(argv[3]), rad = Double.parseDouble(argv[4]);
    Check.Session s = Check.readSession(argv[1]);
    record Seg(String net, String layer, double width, LineString line, long[] mask, Locals.Side side) {}
    List<Seg> near = new ArrayList<>();
    for (Check.Wire w : s.wires()) {
      int layer = p.design().board.layers.indexOf(w.layer());
      for (int i = 0; i + 1 < w.points().size(); i++) {
        LineString l = Geo.line(w.points().get(i), w.points().get(i + 1));
        if (l.getLength() > 0 && l.distance(Geo.point(x, y)) < rad) {
          long[] m = rules.maskOf(l, layer);
          near.add(new Seg(w.net(), w.layer(), w.width(), l, m, Rules.side(p.design().netIds.getOrDefault(w.net(), -1), Locals.TRACK, layer, m)));
        }
      }
    }
    System.out.println("areas: " + (rules.local() ? rules.locals.areas.size() + " areas" : "none") + " cl " + rules.clearance + " margin " + rules.margin);
    for (Seg a : near) {
      System.out.printf("%s %s w %.4f %s touches %s holds %s class clearance %.4f%n", a.net(), a.layer(), a.width(), a.line(), Long.toBinaryString(a.mask()[0]), Long.toBinaryString(a.mask()[1]),
          rules.netClearance.getOrDefault(p.design().netIds.getOrDefault(a.net(), -1), Double.NaN));
    }
    for (int i = 0; i < near.size(); i++) {
      for (int j = i + 1; j < near.size(); j++) {
        Seg a = near.get(i), b = near.get(j);
        if (!a.net().equals(b.net()) && a.layer().equals(b.layer())) {
          double gap = a.line().distance(b.line()) - (a.width() + b.width()) / 2.0;
          double pair = rules.pair(a.side(), b.side()) - rules.margin;
          if (gap < pair + 0.05) {
            System.out.printf("  %s / %s: copper gap %.4f, the rules ask %.4f%n", a.net(), b.net(), gap, pair);
          }
        }
      }
    }
  }
}
