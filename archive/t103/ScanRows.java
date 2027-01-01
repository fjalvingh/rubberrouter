package to.etc.rr.plan;
import java.io.*; import java.util.*;
import to.etc.rr.board.*; import to.etc.rr.cli.Cli;
/** The parts of a board that are several two-row connectors in one footprint, and whether a pair ends there. */
public class ScanRows {
  public static void main(String[] a) throws Exception {
    for (String f : a) {
      Board b;
      try { b = Cli.prepare(Cli.parse(List.of(f, "--quiet")), new PrintStream(OutputStream.nullOutputStream())).design().board; }
      catch (Throwable t) { System.out.println(f + ": not read: " + t); continue; }
      StringBuilder s = new StringBuilder(new File(f).getName() + ": " + b.pairs.size() + " pairs;");
      for (Component c : b.components) {
        Set<Integer> ids = new HashSet<>(c.pads); List<Pad> pads = new ArrayList<>(); int inPair = 0;
        for (Pad q : b.pads) if (ids.contains(q.padId) && !q.isVia && q.boneOf < 0) { pads.add(q); final int n = q.netId; if (b.pairs.stream().anyMatch(p -> p.p() == n || p.n() == n)) inPair++; }
        List<PadRows.Row> r = PadRows.twoByTwo(pads); if (r != null && r.size() > 2) s.append(" ").append(c.reference).append(" ").append(r.size()).append(" rows, ").append(inPair).append(" pads of pairs;");
        if ((r != null && r.size() == 2) != (PadRows.rows(pads) != null)) s.append(" DIFFERS AT TWO ROWS ").append(c.reference);
      }
      System.out.println(s);
    }
  }
}
