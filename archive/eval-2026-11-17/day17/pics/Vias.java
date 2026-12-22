import java.util.*;
import org.locationtech.jts.geom.*;
import to.etc.rr.board.*;
import to.etc.rr.io.*;
/** Vias whose copper or hole overlaps a pad, with the pad's net and the wires at the via. */
public class Vias {
  public static void main(String[] a) throws Exception {
    Board b = Dsn.readDsn(a[0]).board; Check.Session s = Check.readSession(a[1]); GeometryFactory F = new GeometryFactory();
    Map<String,Integer> sizes = new TreeMap<>(); int hole = 0, ring = 0; Map<String,Integer> kind = new TreeMap<>();
    for (var v : s.vias()) {
      sizes.merge(v.diameter() + "/" + v.drill(), 1, Integer::sum);
      Point c = F.createPoint(new Coordinate(v.x(), v.y()));
      for (Pad p : b.pads) {
        if (p.layers == null) continue;
        double d = p.shape.distance(c);
        if (p.radius != null) d = Math.max(0, Math.hypot(p.centre()[0] - v.x(), p.centre()[1] - v.y()) - p.radius);
        if (d < v.diameter() / 2 - 1e-3) {
          boolean inHole = d < v.drill() / 2 - 1e-3; if (inHole) hole++; else ring++;
          boolean u1 = p.name.startsWith(a[2] + "-"); String k = (u1 ? "ball" : "pad") + (inHole ? " hole" : " ring") + (b.planeNets.contains(p.netId) ? " plane" : " routed") + " " + v.diameter(); kind.merge(k, 1, Integer::sum);
          if (u1) { StringBuilder t = new StringBuilder(); for (var w : s.wires()) if (w.net().equals(v.net())) { var q = w.points(); if (Math.hypot(q.get(0)[0]-v.x(), q.get(0)[1]-v.y()) < 1e-3 || Math.hypot(q.get(q.size()-1)[0]-v.x(), q.get(q.size()-1)[1]-v.y()) < 1e-3) { double[] o = Math.hypot(q.get(0)[0]-v.x(), q.get(0)[1]-v.y()) < 1e-3 ? q.get(q.size()-1) : q.get(0); t.append(String.format(Locale.ROOT, " [%s %.3f to (%.3f, %.3f)]", w.layer(), w.width(), o[0], o[1])); } }
            System.out.printf(Locale.ROOT, "%s (%s) ball (%.2f, %.2f): via %s %.2f/%.2f at (%.3f, %.3f), centre %.3f from the pad%s%n", p.name, b.netNames.get(p.netId), p.centre()[0], p.centre()[1], v.net(), v.diameter(), v.drill(), v.x(), v.y(), d, t); }
        }
      }
    }
    System.out.println("via sizes " + sizes); System.out.println("overlaps " + kind);
  }
}
