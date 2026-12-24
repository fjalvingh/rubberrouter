package to.etc.rr.plan;
import java.io.*; import java.util.*;
import org.locationtech.jts.geom.*;
import to.etc.rr.board.*; import to.etc.rr.cli.Cli; import to.etc.rr.geom.Geo; import to.etc.rr.io.Dsn;
/** A finished routing held as fixed copper: does an open connection go in with more tries for its via? BOARD COPPER THINNER OUT: fills and draws */
public class Fill {
  static int root(Context c, int w) { Connection x = c.conns.get(w); return x != null && x.parent != null ? root(c, x.parent) : w; }
  public static void main(String[] a) throws Exception {
    double t0 = System.nanoTime(), thin = Double.parseDouble(a[2]);
    Board b = Cli.prepare(Cli.parse(List.of(a[0], "--quiet")), new PrintStream(OutputStream.nullOutputStream())).design().board;
    for (String line : java.nio.file.Files.readAllLines(java.nio.file.Path.of(a[1]))) {
      String[] q = line.split(" ");
      if (q[0].equals("L")) {
        int net = Integer.parseInt(q[2]); List<double[]> p = new ArrayList<>();
        for (int i = 4; i + 1 < q.length; i += 2) { double[] c = {Double.parseDouble(q[i]), Double.parseDouble(q[i + 1])}; if (p.isEmpty() || Geo.hypot(c[0] - p.get(p.size() - 1)[0], c[1] - p.get(p.size() - 1)[1]) > 1e-6) p.add(c); }
        if (p.size() < 2) continue;
        for (Polygon g : Geo.polygons(Dsn.pathCopper(p, Double.parseDouble(q[3]) - thin, Pad.FLAT_ON_AXES))) { Obstacle o = new Obstacle(g, net, Set.of(Integer.parseInt(q[1]))); o.wired = true; b.obstacles.add(o); }
      } else if (q[0].equals("V")) {
        int net = Integer.parseInt(q[1]); double d = b.rules.viaDiameter(net), h = b.rules.viaDrill(net);
        for (Polygon g : Geo.polygons(Geo.point(Double.parseDouble(q[2]), Double.parseDouble(q[3])).buffer((d / 2.0 - thin) / Math.cos(Math.PI / 32.0), 8))) { Obstacle o = new Obstacle(g, net, null); o.wired = true; o.viaDiameter = d; o.viaDrill = h; o.clearance = b.rules.viaClearanceFor(d, h); b.obstacles.add(o); }
      }
    }
    Options opt = new Options(); opt.pairs = false;
    Context ctx = ContextTest.context(b, opt);
    System.out.println("## " + new File(a[1]).getName() + " open " + ctx.unrouted.size() + " " + Math.round((System.nanoTime() - t0) / 1e9) + " s");
    int n0 = ctx.unrouted.size();
    int n = Ripup.fill(ctx);
    var r = to.etc.rr.Router.realize(ctx);
    Set<Integer> bad = new TreeSet<>();
    for (var v : r.violations()) { System.out.println("violation " + v.kind + " " + v.distance + " asked " + v.required); for (int w : v.wires) bad.add(root(ctx, w)); }
    List<String> out = new ArrayList<>(); Set<Integer> pads = new HashSet<>();
    for (var e : r.polylines().entrySet()) {
      Connection c = ctx.conns.get(e.getKey());
      if (bad.contains(root(ctx, e.getKey()))) continue;
      StringBuilder s = new StringBuilder("L " + c.layer + " " + c.netId + " " + b.rules.drawn(c.netId) / 2.0);
      for (double[] p : e.getValue()) s.append(" " + p[0] + " " + p[1]);
      out.add(s.toString()); pads.add(c.src); pads.add(c.dst);
    }
    for (Pad p : ctx.boardWithVias().pads) if (p.isVia && pads.contains(p.padId)) { var c = ctx.padCentre(p.padId); out.add("V " + p.netId + " " + c[0] + " " + c[1] + " " + b.rules.viaDiameter(p.netId) + " " + b.rules.viaDrill(p.netId)); }
    java.nio.file.Files.write(java.nio.file.Path.of(a[3]), out);
    for (int w : new TreeSet<>(ctx.conns.keySet())) { Connection c = ctx.conns.get(w); if (c.parent == null && !ctx.unrouted.contains(w)) System.out.println("placed " + b.netNames.get(c.netId) + (bad.contains(w) ? " (left out: breaks a rule)" : "")); }
    System.out.println("open " + n0 + " placed " + n + " lines " + out.size());
  }
}
