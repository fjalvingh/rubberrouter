package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import org.locationtech.jts.geom.Geometry;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Pad;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.geom.Geo;
import to.etc.weaveengine.io.Check;

public final class Probe5 {
  public static void main(String[] a) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(a[0], "--quiet")), new PrintStream(System.out));
    Board b = p.design().board;
    Check.Session s = Check.readSession(a[1]);
    List<String> out = new ArrayList<>();
    for (Check.Wire w : s.wires()) {
      Geometry line = Geo.line(w.points());
      for (Pad q : b.pads) {
        String net = q.netId >= 0 ? b.netNames.getOrDefault(q.netId, "") : null;
        if (java.util.Objects.equals(net, w.net())) continue;
        if (q.layers != null && !q.layers.contains(b.layers.indexOf(w.layer()))) continue;
        Geometry g = q.radius != null && q.radius != 0.0 ? Geo.buffer(Geo.point(q.centre()[0], q.centre()[1]), q.radius, 32) : q.shape;
        double gap = line.distance(g) - w.width() / 2.0;
        if (gap < 0.19) {
          out.add(String.format("%.4f gap: wire of %s (width %.3f, %d points, from (%.3f, %.3f) to (%.3f, %.3f)) and pad %s of %s (own clearance %.3f, radius %s)", gap, w.net(), w.width(), w.points().size(), w.points().get(0)[0], w.points().get(0)[1], w.points().get(w.points().size() - 1)[0], w.points().get(w.points().size() - 1)[1], q.name, net, q.clearance, q.radius));
        }
      }
    }
    java.util.Collections.sort(out);
    for (String x : out.subList(0, Math.min(8, out.size()))) System.out.println(x);
    System.out.println(out.size() + " pairs under 0.19");
  }
}
