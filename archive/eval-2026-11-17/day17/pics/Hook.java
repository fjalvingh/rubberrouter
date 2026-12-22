import java.util.*;
import to.etc.rr.board.*;
import to.etc.rr.io.*;
/** Leftovers round balls: loose ways out, vias joined on one layer only, and turns back where a way out ends. */
public class Hook {
  static double d(double[] a, double[] b) { return Math.hypot(a[0] - b[0], a[1] - b[1]); }
  static List<double[]> rev(List<double[]> l) { var r = new ArrayList<>(l); Collections.reverse(r); return r; }
  public static void main(String[] a) throws Exception {
    Board b = Dsn.readDsn(a[0]).board; Check.Session s = Check.readSession(a[1]); boolean list = a.length > 2;
    Set<String> plane = new HashSet<>(); for (int n : b.planeNets) plane.add(b.netNames.get(n));
    int oneLayer = 0; List<String> out = new ArrayList<>();
    for (var v : s.vias()) {
      if (plane.contains(v.net())) continue;
      Set<String> on = new TreeSet<>(); int wires = 0;
      double[] q = {v.x(), v.y()};
      for (var w : s.wires()) if (w.net().equals(v.net())) {
        var p = w.points();
        if (p.size() == 2 && d(p.get(0), p.get(1)) < 1.2 && false) continue;
        if (d(p.get(0), q) < 1e-3 || d(p.get(p.size() - 1), q) < 1e-3) { on.add(w.layer()); wires++; }
      }
      for (Pad p : b.pads) if (v.net().equals(b.netNames.get(p.netId)) && p.shape.contains(new org.locationtech.jts.geom.GeometryFactory().createPoint(new org.locationtech.jts.geom.Coordinate(v.x(), v.y())))) { if (p.layers == null) on.add("all"); else for (int l : p.layers) on.add(b.layers.get(l)); }
      if (on.size() < 2) { oneLayer++; out.add(String.format(Locale.ROOT, "  via on one layer %-24s (%.3f, %.3f) %s, %d wires", v.net(), v.x(), v.y(), on, wires)); }
    }
    int joints = 0, back = 0; double saved = 0;
    for (var w : s.wires()) {
      var p0 = w.points();
      for (int e = 0; e < 2; e++) {
        var p = e == 0 ? p0 : rev(p0);
        double[] ball = p.get(0), end = p.get(p.size() - 1);
        double len = 0; for (int i = 1; i < p.size(); i++) len += d(p.get(i), p.get(i - 1));
        if (len > 4) continue;
        Pad at = null;
        for (Pad x : b.pads) if (w.net().equals(b.netNames.get(x.netId)) && x.layers != null && d(x.centre(), ball) < 1e-3) { at = x; break; }
        if (at == null) continue;
        boolean via = false; for (var v : s.vias()) if (v.net().equals(w.net()) && d(new double[] {v.x(), v.y()}, end) < 1e-3) via = true;
        if (via) continue;
        for (var o : s.wires()) {
          if (o == w || !o.net().equals(w.net()) || !o.layer().equals(w.layer())) continue;
          var q = o.points(); if (d(q.get(q.size() - 1), end) < 1e-3) q = rev(q); else if (d(q.get(0), end) >= 1e-3) continue;
          joints++;
          // path from the ball through the joint, 2 mm on; against the straight line
          double go = 0; double[] far = end; int i = 1;
          while (i < q.size() && go < 2) { double l = d(q.get(i), q.get(i - 1)); if (go + l > 2) { double t = (2 - go) / l; far = new double[] {q.get(i-1)[0] + t * (q.get(i)[0] - q.get(i-1)[0]), q.get(i-1)[1] + t * (q.get(i)[1] - q.get(i-1)[1])}; go = 2; } else { go += l; far = q.get(i); } i++; }
          // the direction of the way out's last piece against that of the next 0.4 mm
          double[] u = p.get(p.size() - 2); double g = 0; double[] n = end; i = 1;
          while (i < q.size() && g < 0.3) { g += d(q.get(i), q.get(i - 1)); n = q.get(i); i++; }
          double ang = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, ((end[0]-u[0])*(n[0]-end[0]) + (end[1]-u[1])*(n[1]-end[1])) / Math.max(1e-12, d(end,u) * d(n,end))))));
          if (ang > 60) { back++; saved += len + go - d(ball, far); out.add(String.format(Locale.ROOT, "  turn of %3.0f at %-9s %-24s %s way out %.2f mm ends (%.3f, %.3f); ball to 2 mm on: %.2f mm, straight %.2f", ang, at.name, w.net(), w.layer(), len, end[0], end[1], len + go, d(ball, far))); }
          break;
        }
      }
    }
    System.out.printf(Locale.ROOT, "%s: signal vias joined on one layer %d of %d; ways out joined at their end %d, turning over 60 degrees there %d (%.1f mm over straight)%n", a[1].replaceAll(".*/", ""), oneLayer, s.vias().size(), joints, back, saved);
    if (list) out.forEach(System.out::println);
  }
}
