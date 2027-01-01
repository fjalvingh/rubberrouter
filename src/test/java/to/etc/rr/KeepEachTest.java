package to.etc.rr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.locationtech.jts.geom.Envelope;
import to.etc.rr.board.Board;
import to.etc.rr.board.Locals;
import to.etc.rr.geom.Geo;
import to.etc.rr.io.Design;
import to.etc.rr.io.Dsn;
import to.etc.rr.io.Kicad;

/**
 * T111: of several traces that go round a corner side by side, each keeps what the rules ask where it runs itself, not
 * what they ask where the farthest of them runs ({@code we.keepEach}).
 */
class KeepEachTest {
  @TempDir Path tmp;

  /**
   * A block with its corner at (10, -10) and five traces of 0.3 mm round that corner, 0.1 mm inside an area that reaches 0.95
   * mm past it. The outer ones come near its edge; the two nearest to the corner lie well inside.
   */
  @Test
  void theTracesNearestTheCornerAreDrawnByTheRulesThere() throws Exception {
    StringBuilder places = new StringBuilder();
    StringBuilder nets = new StringBuilder();
    StringBuilder names = new StringBuilder();
    for (int i = 0; i < 5; i++) {
      places.append("(component T (place A%d 2000 %d front 0)) (component T (place B%d %d -2000 front 0)) ".formatted(i, -11000 - 700 * i, i, 11000 + 700 * i));
      nets.append("(net N%d (pins A%d-1 B%d-1)) ".formatted(i, i, i));
      names.append("N").append(i).append(' ');
    }
    Files.writeString(tmp.resolve("e.dsn"), """
        (pcb e
          (parser (host_cad weaveengine)) (resolution um 10) (unit um)
          (structure (layer F.Cu (type signal))
            (boundary (path pcb 0 0 0 20000 0 20000 -20000 0 -20000 0 0))
            (keepout "" (polygon F.Cu 0 0 0 10000 0 10000 -10000 0 -10000))
            (rule (width 300) (clearance 100)))
          (placement %s)
          (library (image T (pin S 1 0 0)) (padstack S (shape (polygon F.Cu 0 -150 -150 150 -150 150 150 -150 150 -150 -150)) (attach off)))
          (network %s (class kicad_default %s (rule (width 300) (clearance 100))))
          (wiring))
        """.formatted(places, nets, names), StandardCharsets.UTF_8);
    Design design = Dsn.readDsn(tmp.resolve("e.dsn").toString());
    Board board = design.board;
    Locals l = new Locals();
    l.necks.put(l.area("narrow", Geo.F.toGeometry(new Envelope(6.0, 10.95, -10.95, -6.0)), null), 0.1);
    l.prepare(Kicad.reach(board.rules, l));
    board.rules.locals = l;
    RoutingResult r = Router.routeBoard(board);
    assertEquals(0, r.unrouted.size());
    // where the traces cross the diagonal out of the corner
    List<Double> at = r.polylines.values().stream().map(KeepEachTest::onTheDiagonal).sorted().toList();
    assertTrue(at.get(1) - at.get(0) < 0.21, "0.2 apart in the area, 0.4 outside it (0.246 by the farthest trace's rules): " + at);
  }

  /** How far from the corner a line crosses the diagonal. */
  private static double onTheDiagonal(List<double[]> line) {
    for (int i = 0; i + 1 < line.size(); i++) {
      double a = line.get(i)[0] - 10.0 + line.get(i)[1] + 10.0;
      double b = line.get(i + 1)[0] - 10.0 + line.get(i + 1)[1] + 10.0;
      if (a <= 0.0 && b >= 0.0 || a >= 0.0 && b <= 0.0) {
        double t = a == b ? 0.0 : a / (a - b);
        return Math.hypot(line.get(i)[0] + t * (line.get(i + 1)[0] - line.get(i)[0]) - 10.0, line.get(i)[1] + t * (line.get(i + 1)[1] - line.get(i)[1]) + 10.0);
      }
    }
    throw new AssertionError("the line does not go round the corner");
  }
}
