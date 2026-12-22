import java.util.*;
import to.etc.rr.board.*;
import to.etc.rr.io.*;
public class Corner {
  static double d(double[] a, double[] b) { return Math.hypot(a[0]-b[0], a[1]-b[1]); }
  public static void main(String[] a) throws Exception {
    Board b = Dsn.readDsn(a[0]).board; Check.Session s = Check.readSession(a[1]);
    // teardrop lines: many short two-point wires from one point; a trace end has at most a few
    Map<String,Integer> from = new HashMap<>(); for (var x : s.wires()) if (x.points().size() == 2) from.merge(x.net()+x.layer()+Arrays.toString(x.points().get(0)), 1, Integer::sum);
    List<Check.Wire> w = new ArrayList<>(); for (var x : s.wires()) if (!(x.points().size() == 2 && from.get(x.net()+x.layer()+Arrays.toString(x.points().get(0))) >= 2 && d(x.points().get(0), x.points().get(1)) < 2.0)) w.add(x);
    Map<String, TreeMap<String,double[][]>> ends = new TreeMap<>();
    for (var x : w) { var q = x.points(); for (int e = 0; e < 2; e++) { int i = e == 0 ? 0 : q.size()-1, st = e == 0 ? 1 : -1, k = i + st; while (k > 0 && k < q.size()-1 && d(q.get(k), q.get(i)) < 0.1) k += st; double[] p = q.get(i), o = q.get(k); ends.computeIfAbsent(x.net()+"|"+x.layer()+"|"+Math.round(p[0]*200)+"|"+Math.round(p[1]*200), z -> new TreeMap<>()).put(Math.round(Math.toDegrees(Math.atan2(o[1]-p[1], o[0]-p[0]))/3)+"", new double[][] {p, o}); } }
    int n = 0, sharp = 0, very = 0; Map<String,Integer> where = new TreeMap<>(); List<String> l = new ArrayList<>();
    for (var e : ends.entrySet()) { if (e.getValue().size() != 2) continue; var it = e.getValue().values().iterator(); double[][] m = it.next(), k = it.next(); double[] p = m[0]; boolean on = false; for (Pad q : b.pads) if (d(q.centre(), p) < 0.02) on = true; for (var v : s.vias()) if (Math.hypot(v.x()-p[0], v.y()-p[1]) < 0.02) on = true; if (on) continue; n++; double ux=p[0]-m[1][0],uy=p[1]-m[1][1],vx=k[1][0]-p[0],vy=k[1][1]-p[1]; double g = Math.abs(Math.toDegrees(Math.atan2(ux*vy-uy*vx, ux*vx+uy*vy))); if (g > 45) { sharp++; boolean u1 = Math.abs(p[0]-150) < 13 && Math.abs(p[1]+148) < 13; where.merge(u1 ? "at the BGA" : "elsewhere", 1, Integer::sum); l.add(String.format(Locale.ROOT, "%.0f %s (%.2f, %.2f)", g, e.getKey().split("\\|")[0], p[0], p[1])); } if (g > 80) very++; }
    System.out.println("two pieces of a trace meet, no pad or via: " + n + "; over 45 degrees " + sharp + ", over 80 " + very + " " + where + " " + l.subList(0, Math.min(14, l.size())));
    int bare = 0, oneEnd = 0; for (var v : s.vias()) if (v.net().startsWith("unconnected")) bare++; for (var x : s.wires()) if (x.net().startsWith("unconnected")) oneEnd++; System.out.println("vias on nets with no connection: " + bare + ", traces " + oneEnd);
  }
}
