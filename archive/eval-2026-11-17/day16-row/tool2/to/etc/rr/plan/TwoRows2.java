package to.etc.rr.plan;

import java.util.*;
import to.etc.rr.board.*;
import to.etc.rr.io.Dsn;

/** TwoRows2 DSN...: the parts whose pads RowEnds takes for two rows, and the pairs with pads in them (scratch, 2026-12-16). */
public class TwoRows2 {
  public static void main(String[] a) throws Exception {
    for (String f : a) {
      Board b = Dsn.readDsn(f).board;
      Map<String, List<Pad>> byPart = new TreeMap<>();
      for (Pad q : b.pads) {
        int dash = q.name.lastIndexOf('-');
        if (q.isVia || q.boneOf >= 0 || dash <= 0) continue;
        byPart.computeIfAbsent(q.name.substring(0, dash), k -> new ArrayList<>()).add(q);
      }
      for (var e : byPart.entrySet()) {
        List<PadRows.Row> rows = PadRows.rows(e.getValue());
        if (rows == null) continue;
        Set<String> ps = new TreeSet<>();
        for (Pair p : b.pairs) for (Pad q : e.getValue()) if (q.netId == p.p() || q.netId == p.n()) ps.add(p.name());
        if (!ps.isEmpty()) System.out.println(f.replaceAll(".*/", "") + " " + e.getKey() + " rows " + rows.get(0).pads().size() + "+" + rows.get(1).pads().size() + " layer " + rows.get(0).layer() + ": " + ps);
      }
    }
  }
}
