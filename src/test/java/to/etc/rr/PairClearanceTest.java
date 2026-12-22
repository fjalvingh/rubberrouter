package to.etc.rr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import to.etc.rr.io.Check;
import to.etc.rr.io.Design;
import to.etc.rr.io.Dsn;
import to.etc.rr.io.Ses;

/** The clearance a pair keeps from the pads of nets of another class, laid alone first ({@link PairsFirst}). */
class PairClearanceTest {
  @TempDir Path tmp;

  /**
   * The straight way of the pair D runs between two pads of nets whose class asks 1 mm, 1.1 mm apart. In the
   * first stage those pads were copper of no net, held at the default 0.125, and the pair was laid
   * between them (cm5io's Ethernet connector, 2026-12-22): it has to go round.
   */
  @Test
  void aPairKeepsTheClearanceOfAnotherNetsClass() throws Exception {
    Path dsn = tmp.resolve("tap.dsn");
    Files.writeString(dsn, DSN, StandardCharsets.UTF_8);
    Design design = Dsn.readDsn(dsn.toString());
    RoutingResult result = Router.routeBoard(design.board);
    assertTrue(result.unrouted.isEmpty(), () -> result.unrouted.toString());
    assertEquals(1, design.board.pairs.size());
    assertTrue(result.pairs.toString().contains("laid alone first and kept"), result.pairs::toString);
    Path ses = tmp.resolve("tap.ses");
    Ses.writeSes(design, result, ses.toString());
    Check.Measured m = Check.measure(design, ses.toString());
    assertTrue(m.ok(), m::toString);
  }

  private static final String DSN =
      """
      (pcb tap
        (parser (host_cad weaveengine))
        (resolution um 10) (unit um)
        (structure (layer F.Cu (type signal)) (layer B.Cu (type signal))
          (boundary (path pcb 0 0 0 30000 0 30000 -20000 0 -20000 0 0))
          (via V) (rule (width 130) (clearance 125)))
        (placement (component S (place P1 3000 -9800 front 0) (place P2 27000 -9800 front 0) (place N1 3000 -10200 front 0) (place N2 27000 -10200 front 0)) (component T (place T1 15000 -8700 front 0) (place U1 15000 -11300 front 0) (place T2 3000 -3000 front 0) (place U2 3000 -17000 front 0)))
        (library (image S (pin SQ 1 0 0)) (image T (pin TH 1 0 0))
          (padstack SQ (shape (polygon F.Cu 0 -300 -100 300 -100 300 100 -300 100 -300 -100)) (attach off))
          (padstack TH (shape (circle F.Cu 1500)) (shape (circle B.Cu 1500)) (attach off))
          (padstack V (shape (circle F.Cu 450)) (shape (circle B.Cu 450)) (attach off)))
        (network (net D_P (pins P1-1 P2-1)) (net D_N (pins N1-1 N2-1)) (net T (pins T1-1 T2-1)) (net U (pins U1-1 U2-1))
          (class pair D_P D_N (circuit (use_via V)) (rule (width 130) (clearance 130)))
          (class taps T U (circuit (use_via V)) (rule (width 300) (clearance 1000))))
        (wiring))
      """;
}
