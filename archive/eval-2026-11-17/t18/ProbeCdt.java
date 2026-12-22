package to.etc.weaveengine.geom;

import java.io.PrintStream;
import java.util.List;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.cli.Cli;

/** ProbeCdt DSN: per trace layer, whether the constrained triangulation of the grown copper ends; if not, the first ring with which it does not. */
public final class ProbeCdt {
  static boolean ok(Triangulate.Pslg p) throws Exception {
    boolean[] r = new boolean[1];
    Thread t = new Thread(null, () -> {
      try { Triangulate.cdt(p); r[0] = true; } catch (StackOverflowError e) { r[0] = false; } catch (RuntimeException e) { System.out.println("  other: " + e); r[0] = true; }
    }, "cdt", 64L << 20);
    t.start(); t.join();
    return r[0];
  }
  public static void main(String[] a) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(a[0], "--quiet")), new PrintStream(System.out));
    Board b = p.design().board;
    for (int layer = 0; layer < b.layers.size(); layer++) {
      if (!b.traces(layer)) continue;
      FreeSpace fs = Inflate.preprocess(b, layer);
      Triangulate.Pslg g = Triangulate.collectPslg(fs);
      List<int[]> rings = g.ringIds();
      boolean all = ok(g);
      System.out.println("layer " + layer + " verts " + g.verts().length + " rings " + rings.size() + " ends " + all);
      if (all) continue;
      int lo = 0, hi = rings.size(); // ok with lo rings, not with hi
      while (hi - lo > 1) {
        int mid = (lo + hi) / 2;
        if (ok(new Triangulate.Pslg(g.verts(), g.vObs(), g.segs(), g.vNbr(), rings.subList(0, mid)))) lo = mid; else hi = mid;
      }
      int[] ids = rings.get(hi - 1);
      System.out.println("  first failing prefix " + hi + ": ring " + (hi - 1) + " of " + ids.length + " vertices, obstacle " + g.vObs()[ids[0]]
          + "; alone ends " + ok(new Triangulate.Pslg(g.verts(), g.vObs(), g.segs(), g.vNbr(), List.of(ids))));
      for (int i = 0; i < ids.length && i < 40; i++) {
        double[] v = g.verts()[ids[i]], w = g.verts()[ids[(i + 1) % ids.length]];
        System.out.printf("    %d (%.9f, %.9f) next %.9f%n", ids[i], v[0], v[1], Math.hypot(w[0] - v[0], w[1] - v[1]));
      }
      // the nearest pair of vertices on the layer
      double best = 1e9; int bi = -1, bj = -1;
      double[][] vs = g.verts();
      Integer[] ord = new Integer[vs.length];
      for (int i = 0; i < ord.length; i++) ord[i] = i;
      java.util.Arrays.sort(ord, (x, y) -> Double.compare(vs[x][0], vs[y][0]));
      for (int i = 0; i < ord.length; i++) for (int j = i + 1; j < ord.length && vs[ord[j]][0] - vs[ord[i]][0] < best; j++) {
        double d = Math.hypot(vs[ord[j]][0] - vs[ord[i]][0], vs[ord[j]][1] - vs[ord[i]][1]);
        if (d < best) { best = d; bi = ord[i]; bj = ord[j]; }
      }
      System.out.printf("  nearest two vertices %.3e apart: %d (%.9f, %.9f) and %d (%.9f, %.9f)%n", best, bi, vs[bi][0], vs[bi][1], bj, vs[bj][0], vs[bj][1]);
    }
  }
}
