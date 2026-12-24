package to.etc.rr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import to.etc.rr.io.Check;
import to.etc.rr.io.Design;
import to.etc.rr.io.Dsn;

/**
 * A custom rule that keeps the traces of some nets off a layer ({@code disallow track}): how it is read,
 * what the routing makes of it, and that a result which breaks it is not called clean. The board: 20 x
 * 10, two layers, nets A and B from left to right, a keepout on F.Cu across the middle, so that the only
 * way is by B.Cu.
 */
class ClosedLayerTest {
  @TempDir Path tmp;

  private Design board(String dru) throws Exception {
    Files.writeString(
        tmp.resolve("wall.dsn"),
        """
        (pcb wall
          (parser (host_cad weaveengine))
          (resolution um 10)
          (unit um)
          (structure
            (layer F.Cu (type signal))
            (layer B.Cu (type signal))
            (boundary (path pcb 0 0 0 20000 0 20000 -10000 0 -10000 0 0))
            (keepout "" (polygon F.Cu 0 9500 0 10500 0 10500 -10000 9500 -10000 9500 0))
            (via "Via[0-1]_600:300_um")
            (rule (width 200) (clearance 200))
          )
          (placement
            (component IMG (place P1 2000 -3000 front 0) (place P2 18000 -3000 front 0)
                           (place P3 2000 -7000 front 0) (place P4 18000 -7000 front 0))
          )
          (library
            (image IMG (pin SQ 1 0 0))
            (padstack SQ (shape (polygon F.Cu 0 -300 -300 300 -300 300 300 -300 300 -300 -300)) (attach off))
            (padstack "Via[0-1]_600:300_um" (shape (circle F.Cu 600)) (shape (circle B.Cu 600)) (attach off))
          )
          (network
            (net A (pins P1-1 P2-1))
            (net B (pins P3-1 P4-1))
            (class kicad_default A B (circuit (use_via "Via[0-1]_600:300_um")) (rule (width 200) (clearance 200)))
          )
          (wiring)
        )
        """);
    Files.writeString(
        tmp.resolve("wall.kicad_pcb"),
        """
        (kicad_pcb (version 20240108) (generator "test")
          (layers (0 "F.Cu" signal) (31 "B.Cu" signal))
          (zone (net 0) (net_name "") (layers "F.Cu") (name "HERE")
            (keepout (tracks allowed) (vias allowed) (pads allowed) (copperpour allowed) (footprints allowed))
            (polygon (pts (xy 0 0) (xy 5 0) (xy 5 5) (xy 0 5))))
        )
        """);
    Files.writeString(tmp.resolve("wall.kicad_dru"), "(version 1)\n" + dru);
    return Dsn.readDsn(tmp.resolve("wall.dsn").toString());
  }

  private static final String OFF_B =
      "(rule \"A on F.Cu\" (layer \"B.Cu\") (condition \"A.NetName == 'A'\") (constraint disallow track))";

  @Test
  void theRuleClosesTheLayerToItsNets() throws Exception {
    Design d = board(OFF_B);
    int a = d.netIds.get("A");
    assertEquals(Map.of(a, Set.of(1)), d.board.rules.netClosed);
    assertTrue(d.board.traces(0, a));
    assertFalse(d.board.traces(1, a));
    assertTrue(d.board.traces(1, d.netIds.get("B")));
    assertEquals(Map.of(a, Set.of(1)), d.board.rules.copy().netClosed);
    assertTrue(d.kicad.contains("no traces of 1 net on B.Cu (custom rule 'A on F.Cu')"), d.kicad);
    assertEquals(List.of(), d.kicadProblems);
  }

  /** What is not kept to is named: other copper than tracks, places the router does not tell apart. */
  @Test
  void whatIsNotKeptToIsNamed() throws Exception {
    Design vias = board(OFF_B.replace("disallow track", "disallow track via"));
    assertEquals(1, vias.board.rules.netClosed.size());
    assertEquals(1, vias.kicadProblems.size(), vias.kicadProblems::toString);
    assertTrue(vias.kicadProblems.get(0).contains("does not keep to disallow, which custom rule 'A on F.Cu' asks"));
    Design placed = board(OFF_B.replace("A.NetName == 'A'", "A.intersectsArea('HERE')").replace("B.Cu", "F.Cu"));
    assertEquals(Map.of(), placed.board.rules.netClosed);
    assertEquals(1, placed.kicadProblems.size(), placed.kicadProblems::toString);
    assertTrue(placed.kicadProblems.get(0).contains("holds in places"), placed.kicadProblems::toString);
    Design none = board(OFF_B.replace("'A'", "'NONE'"));
    assertTrue(none.kicadProblems.get(0).contains("holds for no net"), none.kicadProblems::toString);
    Design ignored = board(OFF_B.replace("(constraint", "(severity ignore) (constraint"));
    assertEquals(Map.of(), ignored.board.rules.netClosed);
    assertEquals(List.of(), ignored.kicadProblems);
  }

  @Test
  void aNetStaysOffTheLayerClosedToIt() throws Exception {
    RoutingResult free = Router.routeBoard(board("").board);
    assertEquals(0, free.unrouted.size());
    Design d = board(OFF_B);
    RoutingResult r = Router.routeBoard(d.board);
    assertEquals(1, r.unrouted.size());
    int a = d.netIds.get("A");
    r.wireLayer.forEach((w, layer) -> assertFalse(layer == 1 && r.wireNet.get(w) == a, "A on B.Cu"));
    assertTrue(r.wireLayer.entrySet().stream().anyMatch(e -> e.getValue() == 1 && r.wireNet.get(e.getKey()) != a), "B by B.Cu");
  }

  /** The nets made for a pair's routing keep off the layer as the pair's own do. */
  @Test
  void aPairStaysOffTheLayerClosedToIt() throws Exception {
    Design d = Dsn.readDsn("boards-large/omnibone-mainboard.dsn");
    to.etc.rr.board.Board board = d.board;
    for (to.etc.rr.board.Pair p : board.pairs) {
      board.rules.netClosed.put(p.p(), Set.of(3));
      board.rules.netClosed.put(p.n(), Set.of(3));
    }
    Set<Integer> before = Set.copyOf(board.netNames.keySet());
    assertEquals(9, board.pairs.size());
    to.etc.rr.board.Board made = to.etc.rr.plan.PairNets.join(board).board();
    int wide = 0;
    for (int n : made.netNames.keySet()) {
      if (!before.contains(n)) {
        assertTrue(made.rules.closed(n, 3), made.netNames.get(n));
        wide++;
      }
    }
    assertTrue(wide >= 9, wide + " nets made");
  }

  /** A deep ball whose net may run on its own layer only gets no dog-bone: its via would lead nowhere. */
  @Test
  void aBallGetsNoDogBoneToALayerClosedToIt() throws Exception {
    Design d = Dsn.readDsn("boards-large/omnibone-mainboard.dsn");
    to.etc.rr.board.Board board = d.board;
    int net = d.netIds.get("PCIE_REFCLK_P");
    assertTrue(boned(board, net), "a dog-bone where B.Cu is open to it");
    board.rules.netClosed.put(net, Set.of(3));
    assertFalse(boned(board, net), "none where it is closed");
  }

  private static boolean boned(to.etc.rr.board.Board board, int net) {
    return to.etc.rr.plan.Dogbone.place(board, 1).bones().stream().anyMatch(b -> b.net() == net);
  }

  @Test
  void aResultThatBreaksItIsNotClean() throws Exception {
    Path ses = tmp.resolve("wall.ses");
    Files.writeString(
        ses,
        """
        (session wall
          (routes
            (resolution um 10)
            (network_out
              (net %s
                (wire (path B.Cu 2000 50000 -50000 150000 -50000))))))
        """
            .formatted("A"));
    Check.Measured m = Check.measure(board(OFF_B), ses.toString());
    assertEquals(Set.of("A"), m.closedLayer);
    assertFalse(m.ok());
    assertTrue(Check.viasSaid(m).contains("on a layer a rule closes to them: A"));
    assertTrue(Check.measure(board(""), ses.toString()).closedLayer.isEmpty());
  }

}
