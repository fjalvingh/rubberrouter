package to.etc.rr.plan;

import java.lang.reflect.Method;
import java.util.List;
import org.locationtech.jts.geom.Geometry;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pour;

/** (scratch, T38) a pad's spoke candidates with and without a given angle */
public class CandTry {
  public static void main(String[] a) throws Exception {
    Board b = to.etc.rr.cli.Cli.prepare(to.etc.rr.cli.Cli.parse(List.of(a[0])), new java.io.PrintStream(java.io.OutputStream.nullOutputStream())).design().board;
    Method m = Planes.class.getDeclaredMethod("candidates", Pad.class, Pour.Fill.class);
    m.setAccessible(true);
    Pour.Fill how = b.pours.stream().map(p -> p.fill()).filter(f -> f != null).findFirst().orElseThrow();
    for (Pad p : b.pads) {
      if (!a[1].equals(p.name)) continue;
      System.out.println(p.name + " shape " + p.shape + " centre " + java.util.Arrays.toString(p.centre()) + " radius " + p.radius + " angle " + p.spokeAngle);
      for (double ang : new double[] {Double.NaN, 0.0}) {
        p.spokeAngle = ang;
        for (Geometry[] g : (List<Geometry[]>) m.invoke(null, p, how)) System.out.println("  " + ang + " " + g[0] + " end " + g[1]);
      }
    }
  }
}
