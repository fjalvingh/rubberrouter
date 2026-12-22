import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import java.util.*;
public class Pitch {
  public static void main(String[] a) throws Exception {
    for (String f : a) {
      Board b = to.etc.rr.io.Dsn.readDsn(f).board;
      List<double[]> c = new ArrayList<>();
      for (Pad p : b.pads) if (!p.isVia) c.add(p.centre());
      double[] d = new double[c.size()];
      for (int i = 0; i < c.size(); i++) {
        double m = Double.MAX_VALUE;
        for (int j = 0; j < c.size(); j++) if (i != j) { double x = Math.hypot(c.get(i)[0]-c.get(j)[0], c.get(i)[1]-c.get(j)[1]); if (x > 0) m = Math.min(m, x); }
        d[i] = m;
      }
      Arrays.sort(d);
      var env = b.outline.getEnvelopeInternal();
      double diag = Math.hypot(env.getWidth(), env.getHeight());
      double med = d[d.length / 2];
      System.out.printf("%-28s pads %5d  pitch %.3f mm  board %6.1f x %6.1f (diag %6.1f)  170 pitches %6.1f mm = %.2f diag, 46 pitches %5.1f mm = %.2f diag%n",
          f.replaceAll(".*/", ""), c.size(), med, env.getWidth(), env.getHeight(), diag, 170 * med, 170 * med / diag, 46 * med, 46 * med / diag);
    }
  }
}
