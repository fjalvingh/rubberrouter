import to.etc.rr.io.Dsn;
import to.etc.rr.board.Pad;
import java.util.*;
/** Pitch DSN: the median distance from each pad's centre to the nearest other's (scratch, 2026-12-16). */
public class Pitch {
  public static void main(String[] a) throws Exception {
    var b = Dsn.readDsn(a[0]).board;
    List<double[]> c = new ArrayList<>();
    for (Pad p : b.pads) c.add(p.centre());
    double[] d = new double[c.size()];
    for (int i = 0; i < c.size(); i++) { double m = 1e9; for (int j = 0; j < c.size(); j++) if (i != j) m = Math.min(m, Math.hypot(c.get(i)[0]-c.get(j)[0], c.get(i)[1]-c.get(j)[1])); d[i] = m; }
    Arrays.sort(d); System.out.println(c.size() + " pads, median nearest " + d[d.length/2]);
  }
}
