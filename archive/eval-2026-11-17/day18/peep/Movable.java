package to.etc.rr.plan;
import java.util.*;
import org.locationtech.jts.geom.*;
import to.etc.rr.board.*;
import to.etc.rr.geom.Geo;
import to.etc.rr.io.*;
/** Vias overlapping a pad of their own net: whether a place off every pad, near by, is free with everything else as it is. */
public class Movable {
  static double d(double[] a, double[] b) { return Math.hypot(a[0]-b[0], a[1]-b[1]); }
  public static void main(String[] a) throws Exception {
    Design ds = to.etc.rr.cli.Cli.prepare(to.etc.rr.cli.Cli.parse(List.of(a[0], "-o", "/dev/null")), new java.io.PrintStream(java.io.OutputStream.nullOutputStream())).design(); Board b = to.etc.rr.Router.ends(to.etc.rr.Router.neck(ds.board).board()).board(); Rules rules = b.rules;
    Check.Session s = Check.readSession(a[1]); double most = a.length > 2 ? Double.parseDouble(a[2]) : 2.0;
    Map<String,Integer> id = new HashMap<>(); ds.netNames().forEach((k, v) -> id.put(v, k));
    int nl = b.layers.size(); Set<Integer> all = new HashSet<>(); for (int i = 0; i < nl; i++) all.add(i);
    Board w = b.shallowCopy(); w.pads = new ArrayList<>(b.pads); int next = 1 << 20; List<Pad> vias = new ArrayList<>();
    for (var v : s.vias()) { Pad p = Pad.circle(next++, v.x(), v.y(), v.diameter()/2, id.get(v.net()), "", all, true); vias.add(p); w.pads.add(p); }
    Room room = new Room(w);
    for (var t : s.wires()) room.addTrack(Geo.stroke(t.points(), t.width()/2), id.get(t.net()), b.layers.indexOf(t.layer()));
    room.measure(); double edge = rules.edgeClearanceOrDefault();
    Map<String,int[]> sum = new TreeMap<>(); List<Double> moved = new ArrayList<>(); int n = 0, ok = 0;
    for (Pad v : vias) {
      List<Pad> on = new ArrayList<>();
      for (Pad p : b.pads) if (p.layers != null && p.layers.size() < nl && p.netId == v.netId && p.shape.distance(v.shape) <= 0 && p.shape.distance(Geo.point(v.centre()[0], v.centre()[1])) < v.radius - 1e-3) on.add(p);
      if (on.isEmpty()) continue;
      n++; double[] c = v.centre(); int net = v.netId;
      // what the via joins: wires that reach it (from their far part), pads it touches
      record Arm(int layer, List<double[]> from, double width, String what) {}
      List<Arm> arms = new ArrayList<>(); Set<String> seen = new HashSet<>();
      for (Pad p : on) for (int l = 0; l < nl; l++) if (p.on(l)) arms.add(new Arm(l, List.of(p.centre()), 0, p.name));
      for (var t : s.wires()) {
        if (!t.net().equals(b.netNames.get(net))) continue; var q = new ArrayList<>(t.points());
        boolean f = d(q.get(0), c) < v.radius, e = d(q.get(q.size()-1), c) < v.radius; if (f == e) continue; if (e) Collections.reverse(q);
        double[] far = q.get(q.size()-1); boolean atPad = false; for (Pad p : on) if (p.on(b.layers.indexOf(t.layer())) && p.shape.distance(Geo.point(far[0], far[1])) < 0.01) atPad = true; if (atPad) continue;
        if (!seen.add(t.layer() + Math.round(far[0]*50) + "," + Math.round(far[1]*50))) continue;
        List<double[]> from = new ArrayList<>(); double run = 0; for (int i = 1; i < q.size() && run < 5; i++) { run += d(q.get(i), q.get(i-1)); from.add(q.get(i)); }
        arms.add(new Arm(b.layers.indexOf(t.layer()), from, t.width(), t.layer()));
      }
      List<Geometry> planes = new ArrayList<>(); for (Pour p : b.pours) if (p.net() == net && p.outline().contains(Geo.point(c[0], c[1]))) planes.add(p.outline());
      Geometry centres = Room.viaCentres(b, v.radius, edge); double[] best = null; double at = most; Map<String,Integer> why = new TreeMap<>();
      for (double r = 0.05; r <= most + 1e-9 && best == null; r += 0.05) for (int k = 0; k < 72 && best == null; k++) {
        double x = c[0] + r*Math.cos(k*Math.PI/36), y = c[1] + r*Math.sin(k*Math.PI/36); Point pt = Geo.point(x, y); Geometry disc = Pad.circlePolygon(x, y, v.radius);
        boolean good = centres.contains(pt); String no = good ? null : "edge";
        for (Pad p : b.pads) if (good && p.layers != null && p.layers.size() < nl && p.shape.getEnvelopeInternal().distance(disc.getEnvelopeInternal()) < 0.05 && p.netId == net && p.shape.distance(disc) < 0.05) { good = false; no = "own pad"; }
        if (good && !planes.isEmpty() && planes.stream().noneMatch(g -> g.contains(disc))) { good = false; no = "plane"; }
        for (int l = 0; l < nl && good; l++) for (var t : room.refusers(disc, net, l, room.keepOf(net), true)) if (t.shape() != v.shape) { good = false; no = "via has no room"; break; }
        for (Arm m : arms) { if (!good) break; boolean one = false;
          for (double[] q : m.from()) { if (d(q, new double[]{x, y}) < 1e-6) { one = true; break; } double half = m.width() > 0 ? m.width()/2 : rules.cappedIn(net, m.layer(), rules.maskAt(q[0], q[1], m.layer()), new org.locationtech.jts.algorithm.MinimumDiameter(on.get(0).shape).getLength())/2; if (room.clear(Geo.stroke(List.of(q, new double[]{x, y}), half), net, m.layer(), rules.clearance(net), false)) { one = true; break; } }
          if (!one) { good = false; no = "trace has no room"; } }
        if (good) { best = new double[]{x, y}; at = r; } else why.merge(no, 1, Integer::sum);
      }
      String kind = on.get(0).name.replaceAll("\\d.*", ""); int[] z = sum.computeIfAbsent(kind, q -> new int[2]); z[0]++;
      if (best != null) { ok++; z[1]++; moved.add(at); }
      System.out.printf(Locale.ROOT, "%-9s %-22s via %.2f at (%.2f, %.2f), %d arms, %s: %s%n", on.get(0).name, b.netNames.get(net), v.radius*2, c[0], c[1], arms.size(), planes.isEmpty() ? "no plane" : "plane", best != null ? String.format(Locale.ROOT, "moves %.2f to (%.2f, %.2f)", at, best[0], best[1]) : "no place " + why);
    }
    Collections.sort(moved); System.out.printf(Locale.ROOT, "%d vias on a pad of their net, %d can move", n, ok); if (!moved.isEmpty()) System.out.printf(Locale.ROOT, "; by %.2f in the middle, %.2f at most", moved.get(moved.size()/2), moved.get(moved.size()-1)); System.out.println();
    sum.forEach((k, z) -> System.out.println("  " + k + ": " + z[1] + " of " + z[0]));
  }
}
