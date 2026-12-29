package to.etc.rr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import to.etc.rr.io.Design;
import to.etc.rr.io.Dsn;

/**
 * T97: a net that is narrow beside a row of pads and wide a little further on is held in the gap beside the pads by what
 * the rules ask there, not as if it were wide in it already ({@code we.keepFits}).
 */
class KeepFitsTest {
  @TempDir Path tmp;

  /**
   * A row of six pads; S, a trace of 0.2 mm, on the first and W, one of 2 mm that is narrowed inside the part's courtyard, on
   * the second, both to the right through the gap between the row and a disc of copper.
   */
  private Design board(int gap, int ox, int cy, int wide, int cr) throws Exception {
    Path dir = Files.createDirectories(tmp.resolve("k" + gap + "_" + ox + "_" + cy + "_" + wide + "_" + cr));
    // the row: pads 0.3 x 1.2 at 0.65 from x = 10; S on 1, W on 2; a wall left of it and under it; the obstacle over it
    StringBuilder pins = new StringBuilder();
    for (int i = 0; i < 6; i++) pins.append("(pin P ").append(i + 1).append(' ').append(i * 650).append(" 0) ");
    int oy = -10000 + 600 + gap + 500;
    String dsn = """
        (pcb k
          (parser (host_cad weaveengine)) (resolution um 10) (unit um)
          (structure (layer F.Cu (type signal))
            (boundary (path pcb 0 0 0 30000 0 30000 -20000 0 -20000 0 0))
            (keepout "" (polygon F.Cu 0 9000 -3000 9500 -3000 9500 -12000 9000 -12000))
            (keepout "" (polygon F.Cu 0 9500 -11200 20000 -11200 20000 -11700 9500 -11700))
            (keepout "" (polygon F.Cu 0 9500 -3000 %d -3000 %d -3500 9500 -3500))
            (keepout "" (circle F.Cu 1000 %d %d))
            (keepout "" (polygon F.Cu 0 %d -3000 %d -3000 %d %d %d %d))
            (rule (width 200) (clearance 200)))
          (placement (component U (place U1 10000 -10000 front 0)) (component T (place J1 26000 -6000 front 0)) (component B (place J2 26000 -12000 front 0)))
          (library
            (image U %s) (image T (pin SQ 1 0 0)) (image B (pin BIG 1 0 0))
            (padstack P (shape (polygon F.Cu 0 -150 -600 150 -600 150 600 -150 600 -150 -600)) (attach off))
            (padstack SQ (shape (polygon F.Cu 0 -400 -400 400 -400 400 400 -400 400 -400 -400)) (attach off))
            (padstack BIG (shape (polygon F.Cu 0 -1500 -1500 1500 -1500 1500 1500 -1500 1500 -1500 -1500)) (attach off)))
          (network (net S (pins U1-1 J1-1)) (net W (pins U1-2 J2-1))
            (net A (pins U1-3)) (net B (pins U1-4)) (net C (pins U1-5)) (net D (pins U1-6))
            (class kicad_default S A B C D (rule (width 200) (clearance 200)))
            (class pw W (rule (width %d) (clearance 200))))
          (wiring))
        """.formatted(ox, ox, ox, oy, ox - 250, ox + 250, ox + 250, oy, ox - 250, oy, pins, wide);
    Files.writeString(dir.resolve("k.dsn"), dsn, StandardCharsets.UTF_8);
    Files.writeString(dir.resolve("k.kicad_pcb"), """
        (kicad_pcb (version 20240108) (generator "test") (layers (0 "F.Cu" signal))
          (footprint "U" (layer "F.Cu") (at 10 10) (property "Reference" "U1" (at 0 0) (layer "F.SilkS"))
            (fp_rect (start -0.6 -%s) (end %s 0.9) (stroke (width 0.05) (type solid)) (fill none) (layer "F.CrtYd"))))
        """.formatted(cy / 1000.0, cr / 1000.0), StandardCharsets.UTF_8);
    return Dsn.readDsn(dir.resolve("k.dsn").toString());
  }

  /** Held as if W were 2 mm wide in the gap, S is drawn over the pads: 4 faults in the first drawing of each of these. */
  @Test
  void aTraceBesideANetNarrowedThereIsDrawnInTheGap() throws Exception {
    for (int gap : new int[] {1100, 1120, 1140, 1160}) {
      RoutingResult r = Router.routeBoard(board(gap, 11900, 2000, 2000, 3900).board);
      String drawn = r.stats.race.get(0).stages().stream().filter(q -> q.startsWith("drawn")).findFirst().orElseThrow();
      int faults = Integer.parseInt(drawn.replaceAll(".*violations (\\d+).*", "$1"));
      assertTrue(faults <= 1, "gap " + gap + ": " + drawn);
      assertEquals(0, r.unrouted.size(), "gap " + gap);
    }
  }
}
