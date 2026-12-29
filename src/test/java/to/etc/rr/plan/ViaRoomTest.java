package to.etc.rr.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import to.etc.rr.topo.PlanarMap;
import to.etc.rr.topo.Site;
import to.etc.rr.topo.Sites;
import to.etc.rr.topo.TopoState;
import to.etc.rr.topo.ViaRoom;

/** T94: the search's room for a via ({@link ViaRoom}) against the via made there, and what its gates then hold. */
class ViaRoomTest {
  /**
   * Every point the finder may try on a routed layer (five a triangle), for every net of the board: the via is made as a
   * commit makes it, and its gates are looked at. Where the search says yes none is over capacity. Where it says no one is,
   * but for the few that a hair more would hold: the search measures from the via's middle.
   */
  private static int[] compare(Context ctx, double hair) {
    int[] n = new int[4]; // yes and holds, yes and over, no and over, no and holds
    double least = Sites.MIN_ROOM * Sites.SITE_RADIUS;
    for (Layer l : ctx.layers) {
      PlanarMap pmap = l.pmap;
      TopoState state = l.state;
      int triangles = pmap.numTriangles;
      pmap.keepSpots();
      for (int net : new java.util.TreeSet<>(ctx.conns.values().stream().map(c -> c.netId).toList())) {
        double keep = Sites.keepOff(ctx.board.rules, net);
        for (int t = 0; t < triangles; t++) {
          int a = pmap.triV[3 * t];
          int b = pmap.triV[3 * t + 1];
          int d = pmap.triV[3 * t + 2];
          if (pmap.vx[a] >= Sites.FAR) {
            continue;
          }
          double[] in = Sites.incentre(pmap, t);
          double[][] pts = {
            in, {(pmap.vx[a] + pmap.vx[b] + pmap.vx[d]) / 3, (pmap.vy[a] + pmap.vy[b] + pmap.vy[d]) / 3},
            {(pmap.vx[a] + in[0]) / 2, (pmap.vy[a] + in[1]) / 2}, {(pmap.vx[b] + in[0]) / 2, (pmap.vy[b] + in[1]) / 2},
            {(pmap.vx[d] + in[0]) / 2, (pmap.vy[d] + in[1]) / 2}};
          for (double[] p : pts) {
            if (Sites.room(pmap, t, p) < least) {
              continue;
            }
            ViaRoom room = new ViaRoom(pmap, state, net, keep, least);
            boolean yes = room.reckoned(t, p[0], p[1]);
            assertEquals(yes, room.holds(t, p[0], p[1]), "as it is worked out for the table");
            assertEquals(yes, room.holds(t, p[0], p[1]), "as the table has it");
            boolean almost = yes || new ViaRoom(pmap, state, net, keep - hair, least).holds(t, p[0], p[1]);
            int log = Sites.log(pmap).size();
            int journal = Sites.journal(state).size();
            boolean over = false;
            try {
              Site s = Sites.create(pmap, state, t, p, null, Sites.SITE_RADIUS, false);
              Sites.setNet(pmap, state, s, net, keep);
              for (int e : s.spokes) {
                over |= state.overflow(e) != 0;
              }
            } catch (Sites.NoRoom e) {
              continue;
            } finally {
              Sites.undo(pmap, state, log, journal);
            }
            n[yes ? over ? 1 : 0 : over ? 2 : 3]++;
            assertTrue(!yes || !over, "offered, and a gate is over capacity");
            assertTrue(yes || over || almost, "refused, and every gate holds with more than a hair to spare");
          }
        }
      }
    }
    return n;
  }

  @Test
  void theSearchOffersWhatTheGatesWillHold() {
    int[] all = new int[4];
    for (Context ctx : List.of(ContextTest.routed(PlanBoards.crossingBoard(6)), ContextTest.routed(PlanBoards.multiBoard()), ContextTest.routed(PlanBoards.padAtTheWall()), ContextTest.routed(PlanBoards.wallBoard()))) {
      int[] n = compare(ctx, 3 * Sites.SITE_RADIUS);
      for (int i = 0; i < 4; i++) {
        all[i] += n[i];
      }
    }
    assertEquals(0, all[1]);
    assertTrue(all[0] > 1000 && all[2] > 1000, "both answers are met: " + all[0] + " and " + all[2]);
    assertTrue(all[3] < all[0] / 100, "refused within the hair: " + all[3] + " of " + all[0]);
  }
}
