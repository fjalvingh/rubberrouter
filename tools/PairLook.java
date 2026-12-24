import java.io.*; import java.nio.file.*; import java.util.*; import to.etc.rr.board.Pair; import to.etc.rr.io.KicadParts; import to.etc.rr.io.KicadParts.*;
/**
 * How the differential pairs of a board lie, from its placement alone: the ends of each pair (a part with both nets, or two
 * equal parts with one each), the links between them, whether P and N cross there, how far twin parts are apart.
 *
 * java -cp JAR tools/PairLook.java BOARD.kicad_pcb [NETS.txt [x]]    NETS.txt: written, the pairs' nets for bench.RouteSome; x: each pair too
 */
public class PairLook {
  record End(String ref, PadAt p, PadAt n, double apart) {}
  public static void main(String[] a) throws Exception {
    KicadParts b = KicadParts.read(Path.of(a[0])); Map<Integer, String> names = new LinkedHashMap<>(); Map<String, List<Object[]>> on = new LinkedHashMap<>();
    for (Part p : b.parts) for (PadAt q : p.at()) if (!q.net().isEmpty()) on.computeIfAbsent(q.net(), k -> new ArrayList<>()).add(new Object[] {p, q});
    for (String n : on.keySet()) names.put(names.size(), n);
    PrintWriter w = a.length > 1 ? new PrintWriter(a[1]) : null; int cross = 0, links = 0, twins = 0; double far = 0, len = 0, skew = 0; StringBuilder s = new StringBuilder();
    for (Pair k : Pair.named(names)) {
      List<Object[]> P = on.get(names.get(k.p())), N = on.get(names.get(k.n())); if (P.size() < 2 || N.size() < 2 || b.power.contains(names.get(k.p()))) continue;
      if (w != null) { w.println(names.get(k.p())); w.println(names.get(k.n())); }
      List<End> ends = new ArrayList<>(); List<Object[]> lp = new ArrayList<>(P), ln = new ArrayList<>(N);
      for (Object[] x : P) { Object[] m = ln.stream().filter(y -> y[0] == x[0]).min(Comparator.comparingDouble(y -> d(x, y))).orElse(null); if (m != null) { ends.add(new End(((Part) x[0]).reference(), (PadAt) x[1], (PadAt) m[1], 0)); lp.remove(x); ln.remove(m); } }
      for (Object[] x : new ArrayList<>(lp)) { Part px = (Part) x[0]; Object[] m = ln.stream().filter(y -> ((Part) y[0]).footprint().equals(px.footprint()) && ((Part) y[0]).value().equals(px.value())).min(Comparator.comparingDouble(y -> d(x, y))).orElse(null);
        if (m != null) { double d = d(x, m); ends.add(new End(px.reference() + "+" + ((Part) m[0]).reference(), (PadAt) x[1], (PadAt) m[1], d)); twins++; far += d; lp.remove(x); ln.remove(m); } }
      // the ends joined by the shortest tree
      Set<Integer> in = new HashSet<>(Set.of(0)); s.append("  " + k.name() + ":"); for (End e : ends) s.append(" " + e.ref + (e.apart > 0 ? String.format("(%.1f)", e.apart) : ""));
      while (in.size() < ends.size()) { int bi = -1, bj = -1; double bd = 1e9; for (int i : in) for (int j = 0; j < ends.size(); j++) if (!in.contains(j)) { double d = l(ends.get(i).p, ends.get(j).p) + l(ends.get(i).n, ends.get(j).n); if (d < bd) { bd = d; bi = i; bj = j; } }
        End e = ends.get(bi), f = ends.get(bj); in.add(bj); links++; len += bd / 2; double dl = Math.abs(l(e.p, f.p) - l(e.n, f.n)); skew += dl; boolean c = x(e.p, f.p, e.n, f.n); if (c) cross++; s.append(String.format(" | %s-%s %.1f mm, differ %.1f%s", e.ref, f.ref, bd / 2, dl, c ? " CROSS" : "")); }
      if (!lp.isEmpty() || !ln.isEmpty()) s.append(" | alone:"); for (Object[] x : lp) s.append(" " + ((Part) x[0]).reference()); for (Object[] x : ln) s.append(" " + ((Part) x[0]).reference()); s.append("\n"); }
    if (w != null) w.close();
    System.out.printf("%d links %.0f mm, %d cross, lengths differ %.0f mm in all; %d twins %.1f mm apart on average%n", links, len, cross, skew, twins, twins == 0 ? 0 : far / twins); if (a.length > 2) System.out.print(s); }
  static double d(Object[] x, Object[] y) { return l((PadAt) x[1], (PadAt) y[1]); } static double l(PadAt a, PadAt b) { return Math.hypot(a.x() - b.x(), a.y() - b.y()); }
  static double o(PadAt a, PadAt b, PadAt c) { return (b.x() - a.x()) * (c.y() - a.y()) - (b.y() - a.y()) * (c.x() - a.x()); }
  static boolean x(PadAt a, PadAt b, PadAt c, PadAt d) { return o(a, b, c) * o(a, b, d) < 0 && o(c, d, a) * o(c, d, b) < 0; } }
