import java.util.*;
import to.etc.rr.board.*;
import to.etc.rr.io.*;
/** Pads within R mm of x y pairs. */
public class At { public static void main(String[] a) throws Exception { Board b = Dsn.readDsn(a[0]).board; double r = Double.parseDouble(a[1]);
  for (int i = 2; i + 1 < a.length; i += 2) { double x = Double.parseDouble(a[i]), y = Double.parseDouble(a[i+1]); System.out.printf("at %.3f %.3f:", x, y); for (Pad p : b.pads) if (Math.hypot(p.centre()[0]-x, p.centre()[1]-y) < r) System.out.printf(Locale.ROOT, " %s(%s,%s,%.2f %.2f)", p.name, b.netNames.get(p.netId), p.layers, p.centre()[0], p.centre()[1]); System.out.println(); } } }
