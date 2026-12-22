import to.etc.rr.io.Dsn;
import to.etc.rr.io.Design;
import to.etc.rr.board.Pad;
/** PadsNear DSN X Y R: the pads within R mm of (X, Y): name, net, layers, WKT (scratch, 2026-12-16). */
public class PadsNear {
  public static void main(String[] a) throws Exception {
    Design d = Dsn.readDsn(a[0]);
    double x = Double.parseDouble(a[1]), y = Double.parseDouble(a[2]), r = Double.parseDouble(a[3]);
    var b = d.board;
    System.out.println("layers " + b.layers);
    for (Pad p : b.pads) {
      double[] c = p.centre();
      if (Math.abs(c[0] - x) < r && Math.abs(c[1] - y) < r) {
        System.out.println("PAD\t" + p.name + "\t" + b.netNames.getOrDefault(p.netId, "-") + "\t" + p.layers + "\t" + p.shape.toText());
      }
    }
  }
}
