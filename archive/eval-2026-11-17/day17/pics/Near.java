import java.util.*;
import to.etc.rr.board.*;
import to.etc.rr.io.*;
public class Near {
  public static void main(String[] a) throws Exception {
    Board b = Dsn.readDsn(a[0]).board; Check.Session s = Check.readSession(a[1]);
    for (int i = 2; i < a.length; i++) {
      System.out.println("== " + a[i]);
      for (Pad p : b.pads) if (a[i].equals(b.netNames.get(p.netId))) System.out.printf(Locale.ROOT, "  pad %s (%.3f, %.3f) %s%n", p.name, p.centre()[0], p.centre()[1], p.layers);
      for (var w : s.wires()) if (w.net().equals(a[i])) { StringBuilder t = new StringBuilder(); var ps = w.points(); for (int k = 0; k < ps.size(); k++) if (ps.size() < 14 || k < 6 || k > ps.size() - 7) t.append(String.format(Locale.ROOT, " (%.3f,%.3f)", ps.get(k)[0], ps.get(k)[1])); else if (k == 6) t.append(" ..."); System.out.printf(Locale.ROOT, "  %s %.3f:%s%n", w.layer(), w.width(), t); }
      for (var v : s.vias()) if (v.net().equals(a[i])) System.out.printf(Locale.ROOT, "  via (%.3f, %.3f)%n", v.x(), v.y());
    }
  }
}
