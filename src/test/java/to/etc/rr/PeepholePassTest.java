package to.etc.rr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.io.Check;
import to.etc.rr.io.Design;
import to.etc.rr.io.Dsn;
import to.etc.rr.io.Ses;
import to.etc.rr.plan.Options;
import to.etc.rr.realize.Peephole;

/** {@link PeepholePass}: the finished routing tidied by the router itself ({@code -Dwe.tidy}). */
class PeepholePassTest {
  /**
   * juno-chorus routed without and with the tidying. With it every connection is still routed and no
   * rule is broken, the session written of it measures clean, the traces are not longer and the
   * vias not more; every wire has its net and its layer, every via is one of the board's pads, and
   * what the result says of its vias and its copper is what it holds.
   */
  @Test
  @Tag("slow")
  void aRoutedBoardIsTidiedAndStaysClean(@TempDir Path tmp) throws Exception {
    Design design = Dsn.readDsn("boards/juno-chorus.dsn");
    Options off = new Options();
    off.tidy = false;
    RoutingResult plain = Router.routeBoard(design.board, Router.args().options(off));
    assertTrue(plain.unrouted.isEmpty(), () -> "unrouted " + plain.unrouted);

    Design again = Dsn.readDsn("boards/juno-chorus.dsn");
    Options on = new Options();
    on.tidy = true;
    RoutingResult tidied = Router.routeBoard(again.board, Router.args().options(on));
    assertTrue(tidied.unrouted.isEmpty(), () -> "unrouted " + tidied.unrouted);
    assertTrue(tidied.violations.isEmpty(), tidied.violations::toString);

    for (var e : tidied.polylines.entrySet()) {
      assertNotNull(tidied.wireNet.get(e.getKey()), "wire " + e.getKey() + " has no net");
      assertNotNull(tidied.wireLayer.get(e.getKey()), "wire " + e.getKey() + " has no layer");
      assertTrue(e.getValue().size() >= 2, "wire " + e.getKey() + " has no length");
    }
    Set<Integer> pads = new HashSet<>();
    for (Pad p : tidied.board.pads) {
      pads.add(p.padId);
    }
    List<Pad> vias = tidied.vias();
    for (Pad v : vias) {
      assertTrue(pads.contains(v.padId), "via " + v.padId + " is not among the board's pads");
    }
    assertEquals(vias.size(), tidied.stats.vias);
    assertTrue(vias.size() <= plain.vias().size(), vias.size() + " vias, " + plain.vias().size() + " without");
    assertTrue(tidied.stats.copper <= plain.stats.copper + 1e-6, tidied.stats.copper + " mm, " + plain.stats.copper + " without");

    Path ses = tmp.resolve("blink.ses");
    Ses.writeSes(again, tidied, ses.toString());
    Check.Measured m = Check.measure(again, ses.toString());
    assertTrue(m.ok(), m::toString);
  }

  /**
   * A via left on a pad of its own net is a warning: the report's line counts them, and each has a
   * remark with its net, the pad, the place and why it was not moved. A routing without one says
   * nothing.
   */
  @Test
  void aViaLeftOnAPadOfItsNetIsWarnedOf() {
    Board board = TestBoards.demoBoard();
    RoutingResult result = Router.routeBoard(board);
    assertEquals("", result.stats.viasOnPads);
    assertEquals(List.of(), PeepholePass.onPads(result));
    assertTrue(result.stats.remarks.stream().noneMatch(r -> r.topic().equals("viaOnPad")));

    Pad pad = result.board.pads.stream().filter(p -> !p.isVia).findFirst().orElseThrow();
    double[] c = pad.centre();
    Pad via = Pad.circle(900, c[0] + 0.1, c[1], 0.3, pad.netId, "", null, true);
    PeepholePass.warn(result, List.of(new Peephole.OnPad(via, pad, "no free place within 1.5 mm: traces are in the way")));
    assertEquals("1 via stands on a pad of its own net: it needs filling and capping, or moving by hand", result.stats.viasOnPads);
    List<RoutingResult.Remark> said = result.stats.remarks.stream().filter(r -> r.topic().equals("viaOnPad")).toList();
    assertEquals(1, said.size());
    RoutingResult.Remark r = said.get(0);
    assertEquals("warning", r.severity());
    assertEquals(List.of(pad.padId), r.pads());
    assertEquals(via.centre()[0], r.x(), 1e-9);
    assertEquals(via.centre()[1], r.y(), 1e-9);
    assertTrue(r.title().contains("a via on") && r.title().contains("traces are in the way"), r.title());
    assertTrue(r.text().contains("filled and capped"), r.text());
  }
}
