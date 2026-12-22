import java.util.*;
import org.locationtech.jts.geom.*;
import to.etc.rr.board.*;
import to.etc.rr.io.*;
/** Trace ends on nothing of their net: Dang board.dsn routed.ses [list] */
public class Dang {
  static final GeometryFactory F = new GeometryFactory();
  public static void main(String[] a) throws Exception {
    Board b = Dsn.readDsn(a[0]).board;
    Check.Session s = Check.readSession(a[1]);
    List<String> names = b.layers;
    int n = 0; double total = 0; Map<String,Integer> by = new TreeMap<>();
    List<String> out = new ArrayList<>();
    for (int i = 0; i < s.wires().size(); i++) {
      Check.Wire w = s.wires().get(i);
      int layer = names.indexOf(w.layer());
      for (int e = 0; e < 2; e++) {
        List<double[]> p = w.points();
        double[] q = p.get(e == 0 ? 0 : p.size() - 1);
        Point pt = F.createPoint(new Coordinate(q[0], q[1]));
        boolean on = false;
        for (Check.Via v : s.vias()) if (v.net().equals(w.net()) && Math.hypot(v.x() - q[0], v.y() - q[1]) < v.diameter() / 2 + 1e-3) { on = true; break; }
        if (!on) for (Pad x : b.pads) if (w.net().equals(b.netNames.get(x.netId)) && (x.layers == null || x.layers.contains(layer)) && x.shape.distance(pt) < 1e-3) { on = true; break; }
        double near = 1e9;
        if (!on) for (int j = 0; j < s.wires().size(); j++) {
          Check.Wire o = s.wires().get(j);
          if (j == i || !o.net().equals(w.net()) || !o.layer().equals(w.layer())) continue;
          double dist = line(o).distance(pt);
          near = Math.min(near, dist);
          if (dist < o.width() / 2 + 1e-3) { on = true; break; }
        }
        if (on) continue;
        // how far back along the wire until something else of the net touches it
        double len = line(w).getLength();
        n++; total += len;
        by.merge(w.net(), 1, Integer::sum);
        out.add(String.format(Locale.ROOT, "%-28s %-6s end (%.3f, %.3f) wire %.3f wide, %.2f mm long, other end (%.3f, %.3f)", w.net(), w.layer(), q[0], q[1], w.width(), len, p.get(e == 0 ? p.size() - 1 : 0)[0], p.get(e == 0 ? p.size() - 1 : 0)[1]));
      }
    }
    System.out.printf("%s: %d loose ends on %d nets, their wires %.1f mm%n", a[1].replaceAll(".*/", ""), n, by.size(), total);
    if (a.length > 2) out.forEach(System.out::println);
  }
  static LineString line(Check.Wire w) { return F.createLineString(w.points().stream().map(p -> new Coordinate(p[0], p[1])).toArray(Coordinate[]::new)); }
}
