package to.etc.rr.plan;
import java.io.*; import java.util.*;
import org.locationtech.jts.geom.*;
import to.etc.rr.board.*; import to.etc.rr.cli.Cli; import to.etc.rr.geom.Geo; import to.etc.rr.io.Dsn;
/** What a stored laying of the pairs leaves the rest: the second stage as far as its first rounds. BOARD LAYING.cu ROUNDS,ROUNDS.. */
public class Score {
  static double t0; static String t() { double s = (System.nanoTime() - t0) / 1e9; return String.format(Locale.ROOT, "(%.0fs)", s); }
  public static void main(String[] a) throws Exception {
    t0 = System.nanoTime();
    var design = Cli.prepare(Cli.parse(List.of(a[0], "--quiet")), new PrintStream(OutputStream.nullOutputStream())).design();
    if (a[1].equals("names")) { var w = new StringBuilder(); design.board.netNames.forEach((k, v) -> w.append(k).append('\t').append(v).append('\n')); System.out.print(w); return; }
    Board b = design.board; Set<Integer> laid = new TreeSet<>();
    for (String line : java.nio.file.Files.readAllLines(java.nio.file.Path.of(a[1]))) {
      String[] q = line.split(" ");
      if (q[0].equals("L")) {
        int net = Integer.parseInt(q[2]); laid.add(net); double[] v = new double[5]; for (int i = 0; i < 5; i++) v[i] = Double.parseDouble(q[i + 3]);
        if (v[1] == v[3] && v[2] == v[4]) continue;
        for (Polygon g : Geo.polygons(Dsn.pathCopper(List.of(new double[] {v[1], v[2]}, new double[] {v[3], v[4]}), v[0], Pad.FLAT_ON_AXES))) {
          Obstacle o = new Obstacle(g, net, Set.of(Integer.parseInt(q[1]))); o.wired = true; b.obstacles.add(o); }
      } else if (q[0].equals("V")) {
        int net = Integer.parseInt(q[1]); double d = b.rules.viaDiameter(net), h = b.rules.viaDrill(net);
        for (Polygon g : Geo.polygons(Geo.point(Double.parseDouble(q[2]), Double.parseDouble(q[3])).buffer(d / 2.0, 16))) {
          Obstacle o = new Obstacle(g, net, null); o.wired = true; o.viaDiameter = d; o.viaDrill = h; o.clearance = b.rules.viaClearanceFor(d, h); b.obstacles.add(o); }
      }
    }
    Options opt = new Options(); opt.pairs = false; opt.portfolio = 1;
    b = Dogbone.place(b, opt.dogboneDepth).board();
    List<Diagnosis.Open> none = new ArrayList<>();
    b = Fanout.before(b, none).board();
    Context ctx = ContextTest.context(b, opt); ctx.seed += Integer.getInteger("score.seed", 0); // (as a raced variant has it: Router, "ctx.seed += index")
    StringBuilder out = new StringBuilder(new File(a[1]).getName().replace(".cu", ""));
    out.append(" conns ").append(ctx.conns.size()).append(" noplane ").append(none.size());
    Map<String, Integer> by = new TreeMap<>(); int narrow = 0; List<String> shut = new ArrayList<>();
    for (Diagnosis.Open o : Diagnosis.connections(ctx)) { by.merge(o.cause().toString(), 1, Integer::sum); if (o.cause() != Diagnosis.Cause.FITS) shut.add(b.netNames.get(o.net()).replaceAll(".*/", "")); }
    out.append(" alone ").append(by).append(t());
    if (a.length > 3) out.append(shut);
    var cands = Candidates.generateAll(ctx); var sel = Select.select(ctx, cands);
    Commit.commitAll(ctx, cands, sel);
    out.append(" commit open ").append(ctx.unrouted.size()).append(" over ").append(Ripup.overCount(ctx)).append(t());
    for (String r : a[2].split(",")) { Ripup.negotiate(ctx, Integer.parseInt(r));
      out.append(" neg+").append(r).append(" open ").append(ctx.unrouted.size()).append(" over ").append(Ripup.overCount(ctx)).append(" viol ").append(ctx.violations()).append(t()); }
    Ripup.settle(ctx, Set.of(), true);
    out.append(" settled ").append(ctx.unrouted.size()).append(t());
    out.append(" open:"); for (Object u : ctx.unrouted) { out.append(" ").append(u instanceof Integer k ? b.netNames.get(ctx.conns.get(k).netId).replaceAll(".*/", "") : u.toString()); }
    System.out.println(out);
  }
}
