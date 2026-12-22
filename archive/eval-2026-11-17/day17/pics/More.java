import java.util.*;
import org.locationtech.jts.geom.*;
import to.etc.rr.board.*;
import to.etc.rr.geom.Geo;
import to.etc.rr.io.*;
import to.etc.rr.realize.*;
public class More {
  static double d(double[] a, double[] b) { return Math.hypot(a[0]-b[0], a[1]-b[1]); }
  static double len(List<double[]> l) { double s = 0; for (int i = 1; i < l.size(); i++) s += d(l.get(i), l.get(i-1)); return s; }
  static double[] c(Check.Via v) { return new double[] {v.x(), v.y()}; }
  public static void main(String[] a) throws Exception {
    Board b = Dsn.readDsn(a[0]).board; Check.Session s = Check.readSession(a[1]); String part = a[2] + "-";
    Map<String,Integer> ids = new HashMap<>(); b.netNames.forEach((k, v) -> ids.put(v, k));
    int id = b.pads.stream().mapToInt(p -> p.padId).max().orElse(0) + 1;
    Board w = b.shallowCopy(); w.pads = new ArrayList<>(b.pads); for (var v : s.vias()) w.pads.add(Pad.circle(id++, v.x(), v.y(), v.diameter()/2, ids.get(v.net()), "", null, true));
    Set<Integer> paired = new HashSet<>(); for (Pair p : b.pairs) { paired.add(p.p()); paired.add(p.n()); }
    // vias in pads: whose
    Map<String,Integer> in = new TreeMap<>(); GeometryFactory F = new GeometryFactory();
    for (var v : s.vias()) for (Pad p : b.pads) if (p.layers != null && ids.get(v.net()) == p.netId) { double q = p.radius != null ? Math.max(0, d(p.centre(), c(v)) - p.radius) : p.shape.distance(F.createPoint(new Coordinate(v.x(), v.y()))); if (q < v.diameter()/2 - 1e-3) { Envelope e = p.shape.getEnvelopeInternal(); in.merge(String.format(Locale.ROOT, "%s pad %.1f x %.1f", p.name.replaceAll("[0-9].*", ""), Math.min(e.getWidth(), e.getHeight()), Math.max(e.getWidth(), e.getHeight())), 1, Integer::sum); } }
    System.out.println("vias on pads of their net: " + in);
    // balls with a big via on them: their own copper
    for (String n : List.of("H6", "M4", "Y20", "L11")) for (Pad p : b.pads) if (p.name.equals(part + n)) { StringBuilder t = new StringBuilder(); for (var x : s.wires()) if (x.net().equals(b.netNames.get(p.netId))) { var q = x.points(); if (d(q.get(0), p.centre()) < 1e-3 || d(q.get(q.size()-1), p.centre()) < 1e-3) t.append(String.format(Locale.ROOT, " %s (%.2f,%.2f)-(%.2f,%.2f)", x.layer(), q.get(0)[0], q.get(0)[1], q.get(q.size()-1)[0], q.get(q.size()-1)[1])); } System.out.println(p.name + " own copper:" + (t.length() == 0 ? " none" : t)); }
    // corners where two wires of one trace meet (no pad, no via)
    int joints = 0, sharp = 0; Map<String, List<double[][]>> ends = new TreeMap<>();
    for (var x : s.wires()) { var q = x.points(); if (len(q) < 0.45 && q.size() == 2) continue; for (int e = 0; e < 2; e++) { double[] p = e == 0 ? q.get(0) : q.get(q.size()-1), o = e == 0 ? q.get(1) : q.get(q.size()-2); ends.computeIfAbsent(x.net() + "|" + x.layer() + "|" + Math.round(p[0]*500) + "|" + Math.round(p[1]*500), k -> new ArrayList<>()).add(new double[][] {p, o}); } }
    Set<String> at = new HashSet<>(); for (Pad p : w.pads) at.add(Math.round(p.centre()[0]*500) + "|" + Math.round(p.centre()[1]*500));
    for (var e : ends.entrySet()) if (e.getValue().size() == 2) { String[] k = e.getKey().split("\\|"); if (at.contains(k[2] + "|" + k[3])) continue; joints++; double[][] m = e.getValue().get(0), n = e.getValue().get(1); double ux = m[0][0]-m[1][0], uy = m[0][1]-m[1][1], vx = n[1][0]-n[0][0], vy = n[1][1]-n[0][1]; double ang = Math.abs(Math.toDegrees(Math.atan2(ux*vy-uy*vx, ux*vx+uy*vy))); if (ang > 45) sharp++; }
    System.out.println("places where two wires of a trace meet: " + joints + ", turning over 45 degrees " + sharp);
    // dog-bones a trace could do without: the ball's layer reached directly from the via the trace comes down at
    Drc.Fixed fixed = Drc.fixed(w, 0); Map<Integer, List<double[]>> top = new LinkedHashMap<>(); Map<Integer,Integer> nets = new HashMap<>();
    for (int i = 0; i < s.wires().size(); i++) { var x = s.wires().get(i); if (x.layer().equals(b.layers.get(0))) { top.put(i, x.points()); nets.put(i, ids.get(x.net())); } }
    int hop = 0, can = 0; List<String> which = new ArrayList<>();
    for (Pad p : b.pads) if (p.name.startsWith(part) && !b.planeNets.contains(p.netId) && !paired.contains(p.netId)) {
      String net = b.netNames.get(p.netId);
      for (var v : s.vias()) if (v.net().equals(net) && d(c(v), p.centre()) < 0.9) for (var x : s.wires()) if (x.net().equals(net) && !x.layer().equals(b.layers.get(0))) { var q = x.points(); double[] far = d(q.get(0), c(v)) < 1e-3 ? q.get(q.size()-1) : d(q.get(q.size()-1), c(v)) < 1e-3 ? q.get(0) : null; if (far == null) continue;
        for (var v2 : s.vias()) if (v2 != v && v2.net().equals(net) && d(c(v2), far) < 1e-3 && len(q) < 8) { hop++; Map<Integer, List<double[]>> near = new LinkedHashMap<>(); top.forEach((k, l) -> { if (nets.get(k) != p.netId) near.put(k, l); }); nets.put(-1, p.netId); near.put(-1, List.of(p.centre(), far)); boolean ok = Drc.checkFor(w, near, nets, 0, Set.of(-1), fixed).isEmpty(); if (ok) can++; which.add(p.name + " " + net + String.format(Locale.ROOT, " %.1f mm %s", len(q), ok ? "STRAIGHT" : "")); } }
    }
    System.out.println("dog-bones whose trace comes up again within 8 mm: " + hop + ", straight on the ball's layer " + can + " " + which);
    // longer detours: straight pieces up to 25 mm, 0.5 mm steps, not the pairs
    for (int layer = 0; layer < b.layers.size(); layer++) { Map<Integer, List<double[]>> on = new LinkedHashMap<>(); Map<Integer,Integer> nn = new HashMap<>(); Map<Integer, Envelope> box = new HashMap<>();
      for (int i = 0; i < s.wires().size(); i++) { var x = s.wires().get(i); if (x.layer().equals(b.layers.get(layer))) { on.put(i, x.points()); nn.put(i, ids.get(x.net())); box.put(i, Geo.line(x.points()).getEnvelopeInternal()); } }
      if (on.isEmpty()) continue; Drc.Fixed fx = Drc.fixed(w, layer); int cnt = 0; double won = 0; List<String> l1 = new ArrayList<>();
      for (var e : on.entrySet()) { var l = e.getValue(); double L = len(l); if (L < 2 || paired.contains(nn.get(e.getKey()))) continue; List<Double> pos = new ArrayList<>(); double q = 0; pos.add(0.0); for (int i = 1; i < l.size(); i++) { q += d(l.get(i), l.get(i-1)); pos.add(q); }
        for (double f = 0; f < L - 1; ) { double best = 0, to = 0; double[] p = Peep.pt(l, pos, f); for (double t = Math.min(L, f + 25); t > f + 1; t -= 0.5) { double[] z = Peep.pt(l, pos, t); double save = t - f - d(p, z); if (save < 0.5 || save <= best) continue; Envelope bx = new Envelope(p[0], z[0], p[1], z[1]); bx.expandBy(3); Map<Integer, List<double[]>> near = new LinkedHashMap<>(); for (var o : on.entrySet()) if (!nn.get(o.getKey()).equals(nn.get(e.getKey())) && box.get(o.getKey()).intersects(bx)) near.put(o.getKey(), o.getValue()); near.put(e.getKey(), List.of(p, z)); if (Drc.checkFor(w, near, nn, layer, Set.of(e.getKey()), fx).isEmpty()) { best = save; to = t; } }
          if (best > 0) { cnt++; won += best; l1.add(String.format(Locale.ROOT, "%5.2f %s (%.1f, %.1f)", best, b.netNames.get(nn.get(e.getKey())), p[0], p[1])); f = to; } else f += 0.5; } }
      l1.sort(Comparator.reverseOrder()); System.out.printf(Locale.ROOT, "%s: detours of 0.5 mm and more a straight piece up to 25 mm would cut: %d, %.1f mm %s%n", b.layers.get(layer), cnt, won, l1.subList(0, Math.min(8, l1.size()))); }
  }
}
