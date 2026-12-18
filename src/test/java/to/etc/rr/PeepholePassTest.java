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
import to.etc.rr.board.Pad;
import to.etc.rr.io.Check;
import to.etc.rr.io.Design;
import to.etc.rr.io.Dsn;
import to.etc.rr.io.Ses;
import to.etc.rr.plan.Options;

/** {@link PeepholePass}: the finished routing tidied by the router itself ({@code -Dwe.tidy}). */
class PeepholePassTest {
  /**
   * blinkSP1 routed without and with the tidying. With it every connection is still routed and no
   * rule is broken, the session written of it measures clean, the traces are not longer and the
   * vias not more; every wire has its net and its layer, every via is one of the board's pads, and
   * what the result says of its vias and its copper is what it holds.
   */
  @Test
  @Tag("slow")
  void aRoutedBoardIsTidiedAndStaysClean(@TempDir Path tmp) throws Exception {
    Design design = Dsn.readDsn("boards/blinkSP1.dsn");
    Options off = new Options();
    off.tidy = false;
    RoutingResult plain = Router.routeBoard(design.board, Router.args().options(off));
    assertTrue(plain.unrouted.isEmpty(), () -> "unrouted " + plain.unrouted);

    Design again = Dsn.readDsn("boards/blinkSP1.dsn");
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
}
