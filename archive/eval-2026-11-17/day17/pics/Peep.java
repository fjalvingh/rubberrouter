import java.util.*;
import org.locationtech.jts.geom.*;
import to.etc.rr.board.*;
import to.etc.rr.geom.Geo;
import to.etc.rr.io.*;
import to.etc.rr.realize.*;
/** How much straight pieces and rounder corners could still win on a finished session: an estimate, changes nothing. */
public class Peep {
  static double d(double[] a, double[] b) { return Math.hypot(a[0]-b[0], a[1]-b[1]); }
  public static void main(String[] a) throws Exception {
    Board b = Dsn.readDsn(a[0]).board; Check.Session s = Check.readSession(a[1]); Rules r = b.rules;
    Map<String,Integer> ids = new HashMap<>(); b.netNames.forEach((k, v) -> ids.put(v, k));
    int id = b.pads.stream().mapToInt(p -> p.padId).max().orElse(0) + 1;
    Board w = b.shallowCopy(); w.pads = new ArrayList<>(b.pads);
    for (var v : s.vias()) w.pads.add(Pad.circle(id++, v.x(), v.y(), v.diameter() / 2, ids.get(v.net()), "", null, true));
    Set<Integer> paired = new HashSet<>(); for (Pair p : b.pairs) { paired.add(p.p()); paired.add(p.n()); }
    for (int layer = 0; layer < b.layers.size(); layer++) {
      Map<Integer, List<double[]>> lines = new LinkedHashMap<>(); Map<Integer,Integer> nets = new HashMap<>();
      for (int i = 0; i < s.wires().size(); i++) { var x = s.wires().get(i); if (x.layer().equals(b.layers.get(layer))) { lines.put(i, x.points()); nets.put(i, ids.get(x.net())); } }
      if (lines.isEmpty()) continue;
      Drc.Fixed fixed = Drc.fixed(w, layer);
      // wires that go on in one other wire (no pad, no via there) are one trace
      int sharp = 0, joint = 0, sharp90 = 0, cut = 0, big = 0; double won = 0, total = 0; List<String> worst = new ArrayList<>(); Map<Integer, Envelope> box = new HashMap<>();
      lines.forEach((k, l) -> box.put(k, Geo.line(l).getEnvelopeInternal()));
      for (var e : lines.entrySet()) {
        List<double[]> l = e.getValue(); double len = 0; for (int i = 1; i < l.size(); i++) len += d(l.get(i), l.get(i-1));
        total += len;
        if (l.size() < 3) continue;
        for (int i = 1; i + 1 < l.size(); i++) {
          double x = turn(l.get(i-1), l.get(i), l.get(i+1));
          if (d(l.get(i-1), l.get(i)) > 0.15 && d(l.get(i), l.get(i+1)) > 0.15) { if (x > 45) sharp++; if (x > 80) sharp90++; }
        }
        if (paired.contains(nets.get(e.getKey()))) continue;
        // the straight pieces, windows of 4 mm, greedy
        List<Double> at = new ArrayList<>(); double q = 0; at.add(0.0); for (int i = 1; i < l.size(); i++) { q += d(l.get(i), l.get(i-1)); at.add(q); }
        double step = 0.25, from = 0, own = 0; Map<Integer, List<double[]>> near = new LinkedHashMap<>();
        while (from < len - 0.3) {
          double best = 0, end = 0; double[] p = pt(l, at, from);
          for (double t = Math.min(len, from + 4); t > from + 0.3; t -= step) {
            double[] z = pt(l, at, t); double save = t - from - d(p, z);
            if (save < 0.05 || save <= best) continue;
            Envelope bx = new Envelope(p[0], z[0], p[1], z[1]); bx.expandBy(3); near.clear();
            for (var o : lines.entrySet()) if (!nets.get(o.getKey()).equals(nets.get(e.getKey())) && box.get(o.getKey()).intersects(bx)) near.put(o.getKey(), o.getValue());
            near.put(e.getKey(), List.of(p, z));
            if (Drc.checkFor(w, near, nets, layer, Set.of(e.getKey()), fixed).isEmpty()) { best = save; end = t; }
          }
          if (best > 0) { own += best; cut++; from = end; if (best > 0.3) { big++; worst.add(String.format(Locale.ROOT, "%.2f mm %s at (%.2f, %.2f)", best, b.netNames.get(nets.get(e.getKey())), p[0], p[1])); } } else from += step;
        }
        won += own;
      }
      System.out.printf(Locale.ROOT, "%s: %d wires, %.0f mm; corners over 45 degrees %d, over 80 %d; straight pieces possible %d (%.0f mm, %d over 0.3 mm)%n", b.layers.get(layer), lines.size(), total, sharp, sharp90, cut, won, big);
      worst.sort(Comparator.reverseOrder()); worst.stream().limit(12).forEach(x -> System.out.println("    " + x));
    }
  }
  static double turn(double[] a, double[] b, double[] c) { double ux=b[0]-a[0],uy=b[1]-a[1],vx=c[0]-b[0],vy=c[1]-b[1]; return Math.abs(Math.toDegrees(Math.atan2(ux*vy-uy*vx, ux*vx+uy*vy))); }
  static double[] pt(List<double[]> l, List<Double> at, double s) { int i = 1; while (i < l.size() - 1 && at.get(i) < s) i++; double g = at.get(i) - at.get(i-1), f = g < 1e-12 ? 0 : Math.max(0, Math.min(1, (s - at.get(i-1)) / g)); return new double[] {l.get(i-1)[0] + f*(l.get(i)[0]-l.get(i-1)[0]), l.get(i-1)[1] + f*(l.get(i)[1]-l.get(i-1)[1])}; }
}
