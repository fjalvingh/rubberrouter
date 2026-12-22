package to.etc.rr.plan;
import to.etc.rr.board.*; import to.etc.rr.io.Dsn; import java.util.*;
public class T25Why { public static void main(String[] a) throws Exception {
  Board b = Dsn.readDsn(a[0]).board;
  Set<Integer> want = Set.of(228, 428, 448, 652, 654, 1323, 1366, 1367, 1381, 1383);
  Set<Integer> lonely = new HashSet<>(); for (Pad p : Fanout.lonely(b)) lonely.add(p.padId);
  for (Pad p : b.pads) if (want.contains(p.padId)) System.out.println("pad " + p.padId + " covered " + Fanout.covered(b, p) + " lonely " + lonely.contains(p.padId));
  for (Pour pr : b.pours) if (b.netNames.get(pr.net()).equals("GND")) System.out.println("GND pour on layer " + b.layers.get(pr.layer()) + " " + pr.outline().getEnvelopeInternal());
}}
