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
 * T113: a trace keeps its spacing from where its neighbour leaves its pad just beyond the last gate the two share, also
 * where it passes no corner of that pad ({@code we.keepParted}).
 */
class KeepPartedTest {
  @TempDir Path tmp;

  /**
   * As at the mainboard's balls M1 and M2: two traces come between a via and M1 and part there, one to M1 and one to M2 below it.
   * The one to M1 was drawn straight to it, 0.299 mm from where the other reaches M2 for the 0.316 that is asked.
   */
  @Test
  void aTraceKeepsOffThePointWhereItsNeighbourTurnsToItsPad() throws Exception {
    Files.writeString(tmp.resolve("p.dsn"), """
        (pcb p
          (parser (host_cad weaveengine)) (resolution um 10) (unit um)
          (structure (layer F.Cu (type signal))
            (boundary (path pcb 0 0 0 10000 0 10000 -10000 0 -10000 0 0))
            (keepout "" (polygon F.Cu 0 8300 -5600 10000 -5600 10000 -10000 8300 -10000))
            (keepout "" (polygon F.Cu 0 8850 0 10000 0 10000 -5700 8850 -5700))
            (rule (width 158) (clearance 158)))
          (placement
            (component T (place M1 8500 -4500 front 0) (place M2 8500 -5000 front 0) (place A1 6600 -6260 front 0) (place A2 7100 -7040 front 0))
            (component V (place V1 8290 -5450 front 0)))
          (library
            (image T (pin S 1 0 0)) (image V (pin W 1 0 0))
            (padstack S (shape (circle F.Cu 155)) (attach off))
            (padstack W (shape (circle F.Cu 510)) (attach off)))
          (network
            (net N1 (pins A1-1 M1-1)) (net N2 (pins A2-1 M2-1)) (net X (pins V1-1))
            (class kicad_default N1 N2 X (rule (width 158) (clearance 158))))
          (wiring))
        """, StandardCharsets.UTF_8);
    Board board = Dsn.readDsn(tmp.resolve("p.dsn").toString()).board;
    RoutingResult r = Router.routeBoard(board, Router.args().drcRounds(0).dropViolators(false)); // (as drawn: no repair)
    assertEquals(0, r.unrouted.size());
    assertTrue(r.violations.isEmpty(), "" + r.violations);
  }
}
