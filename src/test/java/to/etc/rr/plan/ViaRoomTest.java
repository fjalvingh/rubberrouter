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
          for (int k = 0; k < pts.length; k++) {
            double[] p = pts[k];
            if (Sites.room(pmap, t, p) < least) {
              continue;
            }
            ViaRoom room = new ViaRoom(pmap, state, net, keep, least);
            boolean yes = room.reckoned(t, p[0], p[1]);
            assertEquals(yes, room.holds(t, p[0], p[1]), "as it is worked out for the table");
            assertEquals(yes, room.holds(t, p[0], p[1]), "as the table has it");
            // (by triangle: the entries outlive this net's turn and the vias made and undone below, and must notice both)
            assertEquals(yes, room.holds(t, k, p[0], p[1]), "as it is worked out for the triangle's entry");
            assertEquals(yes, new ViaRoom(pmap, state, net, keep, least).holds(t, k, p[0], p[1]), "as the triangle's entry has it");
            assertEquals(yes ? 1 : 2, room.known(t, k), "known without working it out, by the one that found it");
            assertEquals(yes ? 1 : 2, new ViaRoom(pmap, state, net, keep, least).known(t, k), "known, by one made after it");
            double[] off = {(p[0] + pmap.vx[a]) / 2, (p[1] + pmap.vy[a]) / 2}; // (a point that is not one of the five)
            boolean there = room.reckoned(t, off[0], off[1]);
            assertEquals(there, room.hold(new int[] {t}, new double[] {off[0]}, new double[] {off[1]})[0], "another point, worked out");
            assertEquals(there, new ViaRoom(pmap, state, net, keep, least).hold(new int[] {t, t}, new double[] {p[0], off[0]}, new double[] {p[1], off[1]})[1], "another point, as kept");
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

  /**
   * {@link ViaRoom#known} against {@link ViaRoom#holds(int, int, double, double)}, as a search asks them: one object for a
   * net and a layer, nothing changed under it, every triangle's five points in turn, and the triangle before asked once
   * more after each (so the entry it keeps of the triangle last asked is left and come back to). What is known is never
   * another answer than the one worked out, before it is asked and after.
   */
  private static int[] knownAsHeld(Context ctx) {
    int[] n = new int[3]; // points, known before they were asked of this object, asked again from another triangle
    double least = Sites.MIN_ROOM * Sites.SITE_RADIUS;
    for (Layer l : ctx.layers) {
      PlanarMap pmap = l.pmap;
      pmap.keepSpots();
      for (int net : new java.util.TreeSet<>(ctx.conns.values().stream().map(c -> c.netId).toList())) {
        double keep = Sites.keepOff(ctx.board.rules, net);
        ViaRoom one = new ViaRoom(pmap, l.state, net, keep, least);
        int tWas = -1;
        boolean[] was = new boolean[5];
        boolean[] asked = new boolean[5];
        for (int t = 0; t < pmap.numTriangles; t++) {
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
          boolean[] now = new boolean[5];
          boolean[] did = new boolean[5];
          for (int k = 0; k < pts.length; k++) {
            double[] p = pts[k];
            if (Sites.room(pmap, t, p) < least) {
              continue;
            }
            boolean yes = new ViaRoom(pmap, l.state, net, keep, least).reckoned(t, p[0], p[1]);
            int before = one.known(t, k);
            assertTrue(before == 0 || before == (yes ? 1 : 2), "known before it was asked, and another answer");
            assertEquals(yes, one.holds(t, k, p[0], p[1]), "held as it is worked out");
            assertEquals(yes ? 1 : 2, one.known(t, k), "known after it was asked");
            now[k] = yes;
            did[k] = true;
            n[0]++;
            n[1] += before != 0 ? 1 : 0;
            for (int j = 0; tWas >= 0 && j < 5; j++) { // (the triangle before, from this one, and back)
              if (asked[j]) {
                assertEquals(was[j] ? 1 : 2, one.known(tWas, j), "the triangle before, asked again");
                n[2]++;
              }
            }
            assertEquals(yes ? 1 : 2, one.known(t, k), "and this one after the other");
          }
          tWas = t;
          was = now;
          asked = did;
        }
      }
    }
    return n;
  }

  @Test
  void whatIsKnownOfAPointIsWhatHolds() {
    int[] all = new int[3];
    for (Context ctx : List.of(ContextTest.routed(PlanBoards.crossingBoard(6)), ContextTest.routed(PlanBoards.multiBoard()), ContextTest.routed(PlanBoards.padAtTheWall()), ContextTest.routed(PlanBoards.wallBoard()))) {
      int[] n = knownAsHeld(ctx);
      for (int i = 0; i < 3; i++) {
        all[i] += n[i];
      }
    }
    assertTrue(all[0] > 2000 && all[2] > 2000, "points asked: " + all[0] + ", asked again from the next triangle: " + all[2]);
    assertTrue(all[1] > 0, "some were known before this object asked them (another net's of the same via and loads): " + all[1]);
  }

  /** Point k of triangle t as {@link to.etc.rr.topo.Kernel#viaPoints} has it. */
  private static double[] point(PlanarMap pmap, int t, int k) {
    int a = pmap.triV[3 * t];
    int b = pmap.triV[3 * t + 1];
    int d = pmap.triV[3 * t + 2];
    if (k == 1) {
      return new double[] {(pmap.vx[a] + pmap.vx[b] + pmap.vx[d]) / 3, (pmap.vy[a] + pmap.vy[b] + pmap.vy[d]) / 3};
    }
    double[] in = Sites.incentre(pmap, t);
    if (k == 0) {
      return in;
    }
    int v = pmap.triV[3 * t + k - 2];
    return new double[] {(pmap.vx[v] + in[0]) / 2, (pmap.vy[v] + in[1]) / 2};
  }

  /** Every net asks every point of every triangle, so that all is known; first what is still known must be so. Returns how many answers were still known. */
  private static int askAll(PlanarMap pmap, TopoState state, List<Integer> nets, Context ctx, String after) {
    double least = Sites.MIN_ROOM * Sites.SITE_RADIUS;
    int still = 0;
    for (int fill = 0; fill < 2; fill++) {
      for (int net : nets) {
        ViaRoom room = new ViaRoom(pmap, state, net, Sites.keepOff(ctx.board.rules, net), least);
        ViaRoom anew = new ViaRoom(pmap, state, net, Sites.keepOff(ctx.board.rules, net), least);
        for (int t = 0; t < pmap.numTriangles; t++) {
          if (pmap.vx[pmap.triV[3 * t]] >= Sites.FAR) {
            continue;
          }
          long word = room.word(t);
          for (int k = 0; k < 5; k++) {
            double[] p = point(pmap, t, k);
            int known = (int) (word >>> 2 * k) & 3;
            if (fill == 0 && known != 0) {
              assertEquals(anew.reckoned(t, p[0], p[1]) ? 1 : 2, known, "still known after " + after + ", triangle " + t + " point " + k + " net " + net);
              still++;
            } else if (fill == 1) {
              boolean yes = room.holds(t, k, p[0], p[1]);
              assertEquals(anew.reckoned(t, p[0], p[1]), yes, "asked after " + after);
              double[] off = {(p[0] + pmap.vx[pmap.triV[3 * t]]) / 2, (p[1] + pmap.vy[pmap.triV[3 * t]]) / 2};
              assertEquals(anew.reckoned(t, off[0], off[1]), room.hold(new int[] {t}, new double[] {off[0]}, new double[] {off[1]})[0], "another point, after " + after);
            }
          }
        }
      }
    }
    return still;
  }

  /**
   * What is kept a word a triangle is not compared with the wires when it is asked, so every change must clear it: each wire
   * is taken out and put back, vias are made, woken, moved and undone, and the wires of a snapshot are put in, and after
   * each of them no answer still known is another than the one worked out.
   */
  @Test
  void aChangeLeavesNoOldAnswer() {
    int still = 0;
    int changes = 0;
    int moved = 0;
    for (Context ctx : List.of(ContextTest.routed(PlanBoards.crossingBoard(6)), ContextTest.routed(PlanBoards.multiBoard()))) {
      List<Integer> nets = new java.util.ArrayList<>(new java.util.TreeSet<>(ctx.conns.values().stream().map(c -> c.netId).toList()));
      for (Layer l : ctx.layers) {
        PlanarMap pmap = l.pmap;
        TopoState state = l.state;
        pmap.keepSpots();
        askAll(pmap, state, nets, ctx, "nothing");
        TopoState.Snapshot before = state.snapshot();
        for (int w : List.copyOf(state.wirePath.keySet())) {
          // (its places as they are now: other wires have come since it was put in)
          List<to.etc.rr.topo.Step> path = state.wirePath.get(w).stream()
              .map(s -> new to.etc.rr.topo.Step(s.edge(), s.tri(), s.corner(), state.gateOrder.get(s.edge()).index(w))).toList();
          double weight = state.weight.get(w);
          state.remove(w);
          still += askAll(pmap, state, nets, ctx, "wire " + w + " taken out");
          state.insert(w, path, weight, null);
          still += askAll(pmap, state, nets, ctx, "wire " + w + " put back");
          changes += 2;
        }
        int triangles = pmap.numTriangles;
        for (int t = 0; t < triangles; t += 7) {
          if (pmap.vx[pmap.triV[3 * t]] >= Sites.FAR) {
            continue;
          }
          int log = Sites.log(pmap).size();
          int journal = Sites.journal(state).size();
          int net = nets.get(t % nets.size());
          try {
            Site s = Sites.create(pmap, state, t, Sites.incentre(pmap, t), null, Sites.SITE_RADIUS, false);
            still += askAll(pmap, state, nets, ctx, "a site made");
            Sites.setNet(pmap, state, s, net, Sites.keepOff(ctx.board.rules, net));
            still += askAll(pmap, state, nets, ctx, "a via woken");
            int corner = pmap.triV[3 * t]; // (a good way towards a corner, as far as there is room)
            for (double part = 0.6; part > 0.1; part -= 0.1) {
              double[] to = {s.centre[0] + part * (pmap.vx[corner] - s.centre[0]), s.centre[1] + part * (pmap.vy[corner] - s.centre[1])};
              if (Sites.move(pmap, state, s, to)) {
                still += askAll(pmap, state, nets, ctx, "a via moved");
                moved++;
                break;
              }
            }
          } catch (Sites.NoRoom e) {
            continue;
          } finally {
            Sites.undo(pmap, state, log, journal);
          }
          still += askAll(pmap, state, nets, ctx, "a via undone");
          changes += 4;
        }
        for (int w : List.copyOf(state.wirePath.keySet())) {
          state.remove(w);
        }
        askAll(pmap, state, nets, ctx, "all wires taken out");
        state.restore(before);
        askAll(pmap, state, nets, ctx, "a snapshot put in");
      }
    }
    assertTrue(changes > 20 && moved > 5 && still > 10_000, "changes: " + changes + ", vias moved: " + moved + ", answers that outlived one: " + still);
  }
}
