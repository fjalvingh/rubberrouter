package to.etc.rr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import to.etc.rr.board.Board;
import to.etc.rr.io.Dsn;

/**
 * T112: a thin trace beside a wide one that is narrow round the small pad it ends on keeps the wide trace's spacing
 * from where that is wide again.
 */
class WideNeighbourTest {
  @TempDir Path tmp;

  /**
   * As at the mainboard's C54-1: W (2 mm) ends on a pad of 0.96 mm and runs 19 mm straight to a corner; T (0.2 mm) passes
   * the pad's side and runs beside W to the same corner, where it lies outside W. Between the two corners T was a
   * straight line, 0.8 mm from W's middle where W becomes wide, for the 1.3 that is asked.
   */
  @Test
  void aThinTraceKeepsOffWhereItsWideNeighbourLeavesItsNarrowEnd() throws Exception {
    Files.writeString(tmp.resolve("w.dsn"), """
        (pcb w
          (parser (host_cad weaveengine)) (resolution um 10) (unit um)
          (structure (layer F.Cu (type signal))
            (boundary (path pcb 0 0 0 20000 0 20000 -32000 0 -32000 0 0))
            (keepout "" (polygon F.Cu 0 0 -2000 8000 -2000 8000 -24000 0 -24000))
            (keepout "" (polygon F.Cu 0 7900 -4300 9300 -4300 9300 -5700 7900 -5700))
            (rule (width 200) (clearance 200)))
          (placement
            (component S (place P1 10000 -5000 front 0))
            (component L (place PW 3000 -28000 front 0))
            (component D (place T1 11000 -3000 front 0) (place T2 3000 -30500 front 0)))
          (library
            (image S (pin SQ 1 0 0)) (image L (pin LQ 1 0 0)) (image D (pin DQ 1 0 0))
            (padstack SQ (shape (polygon F.Cu 0 -480 -480 480 -480 480 480 -480 480 -480 -480)) (attach off))
            (padstack LQ (shape (polygon F.Cu 0 -1000 -1000 1000 -1000 1000 1000 -1000 1000 -1000 -1000)) (attach off))
            (padstack DQ (shape (polygon F.Cu 0 -200 -200 200 -200 200 200 -200 200 -200 -200)) (attach off)))
          (network
            (net W (pins P1-1 PW-1)) (net T (pins T1-1 T2-1))
            (class kicad_default T (rule (width 200) (clearance 200)))
            (class wide W (rule (width 2000) (clearance 200))))
          (wiring))
        """, StandardCharsets.UTF_8);
    // (a KiCad board beside it with one courtyard: the board then has local rules, which the narrow ends need)
    Files.writeString(tmp.resolve("w.kicad_pcb"), """
        (kicad_pcb (version 20240108) (generator "test")
          (layers (0 "F.Cu" signal))
          (footprint "L" (layer "F.Cu") (at 3 28)
            (property "Reference" "PW" (at 0 0) (layer "F.SilkS"))
            (fp_rect (start -1.1 -1.1) (end 1.1 1.1) (stroke (width 0.05) (type solid)) (fill none) (layer "F.CrtYd")))
        )
        """, StandardCharsets.UTF_8);
    Board board = Dsn.readDsn(tmp.resolve("w.dsn").toString()).board;
    System.out.println("T112 ends: " + Router.ends(Dsn.readDsn(tmp.resolve("w.dsn").toString()).board).said());
    RoutingResult raw = Router.routeBoard(board, Router.args().drcRounds(0).dropViolators(false)); // (as drawn: no repair)
    System.out.println("T112 raw: unrouted " + raw.unrouted.size() + " violations " + raw.violations);
    for (var e : raw.polylines.entrySet()) {
      StringBuilder s = new StringBuilder("T112 wire " + e.getKey() + " net " + raw.wireNet.get(e.getKey()) + ":");
      double[] last = null;
      for (double[] q : e.getValue()) {
        if (last == null || Math.hypot(q[0] - last[0], q[1] - last[1]) > 0.3) {
          s.append(String.format(java.util.Locale.ROOT, " %.3f,%.3f", q[0], q[1]));
          last = q;
        }
      }
      System.out.println(s);
    }
    to.etc.rr.io.Design design = Dsn.readDsn(tmp.resolve("w.dsn").toString());
    RoutingResult r = Router.routeBoard(design.board);
    to.etc.rr.io.Ses.writeSes(design, r, tmp.resolve("w.ses").toString(), false);
    for (String l : Files.readAllLines(tmp.resolve("w.ses"))) {
      if (l.contains("path") || l.contains("(net ")) {
        System.out.println("T112 ses " + l.strip());
      }
    }
    System.out.println("T112 whole: unrouted " + r.unrouted.size() + " violations " + r.violations);
    assertEquals(0, r.unrouted.size());
    assertTrue(r.violations.isEmpty(), "" + r.violations);
  }
}
