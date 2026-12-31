package to.etc.rr.topo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.util.IntList;
import to.etc.rr.util.Rng;

/**
 * The wires on the map's gates ({@link TopoState}): putting in and taking out, the invariants,
 * snapshot and restore, and how wires of one net on a gate count.
 */
class TopoStateTest {
  @Test
  void insertRemoveCounts() {
    PlanarMap pmap = SearchTest.grid();
    TopoState state = new TopoState(pmap);
    Search.Route r = Search.route(pmap, state, 0, 24);
    state.insert(1, r.steps);
    assertTrue(state.checkInvariants());
    for (int g : r.gates()) {
      assertEquals(1, state.usage(g));
    }
    int sum = 0;
    for (int c : state.corner) {
      sum += c;
    }
    assertEquals(r.steps.size() - 1, sum);
    assertThrows(IllegalArgumentException.class, () -> state.insert(1, r.steps));
    state.remove(1);
    for (IntList o : state.gateOrder) {
      assertTrue(o.isEmpty());
    }
    for (int c : state.corner) {
      assertEquals(0, c);
    }
  }

  @Test
  void pathMayNotCrossAGateTwice() {
    PlanarMap pmap = SearchTest.grid();
    TopoState state = new TopoState(pmap);
    Search.Route r = Search.route(pmap, state, 0, 24);
    List<Step> twice = new ArrayList<>(r.steps);
    twice.add(r.steps.get(1));
    assertThrows(IllegalArgumentException.class, () -> state.insert(1, twice));
    // a place the gate does not have: refused, and the state is as it was
    Step at = r.steps.get(0);
    for (int slot : new int[] {-1, state.gateOrder.get(at.edge()).size() + 1}) {
      List<Step> off = List.of(new Step(at.edge(), at.tri(), at.corner(), slot));
      long before = state.epoch;
      assertThrows(IllegalArgumentException.class, () -> state.insert(9, off, 1.0, 3));
      assertEquals(before, state.epoch);
      assertFalse(state.wirePath.containsKey(9));
      assertEquals(-1, state.netOf(9));
    }
  }

  @Test
  void invariantsDetectACrossing() {
    PlanarMap pmap = SearchTest.grid();
    TopoState state = new TopoState(pmap);
    int[][] pairs = {{0, 24}, {1, 23}};
    for (int wire = 1; wire <= 2; wire++) {
      state.insert(wire, Search.route(pmap, state, pairs[wire - 1][0], pairs[wire - 1][1]).steps);
    }
    int shared = -1;
    for (int g = 0; g < state.gateOrder.size(); g++) {
      if (state.gateOrder.get(g).size() == 2) {
        shared = g;
        break;
      }
    }
    IntList row = state.gateOrder.get(shared); // swap two wires on one gate only
    int a = row.get(0);
    row.set(0, row.get(1));
    row.set(1, a);
    assertFalse(state.checkInvariants());
  }

  @Test
  void snapshotRestore() {
    PlanarMap pmap = SearchTest.grid();
    TopoState state = new TopoState(pmap);
    state.insert(1, Search.route(pmap, state, 0, 24).steps);
    TopoState.Snapshot snap = state.snapshot();
    state.insert(2, Search.route(pmap, state, 4, 20).steps);
    state.restore(snap);
    assertEquals(Set.of(1), state.wirePath.keySet());
    assertTrue(state.checkInvariants());
  }

  /** Random inserts and removes via the search, invariants after every one. */
  @Test
  void randomInsertRemoveKeepsInvariants() {
    PlanarMap pmap = SearchTest.grid();
    TopoState state = new TopoState(pmap);
    Rng rng = new Rng(7);
    List<Integer> pads = SearchTest.pads(pmap);
    List<Integer> live = new ArrayList<>();
    int wire = 0;
    int ops = 0;
    int peak = 0;
    while (ops < 3000) {
      if (!live.isEmpty() && (rng.random() < 0.45 || live.size() > 30)) {
        state.remove(live.remove(rng.randrange(live.size())));
      } else {
        List<Integer> ab = rng.sample(pads, 2);
        Search.Route r = Search.route(pmap, state, ab.get(0), ab.get(1));
        if (r == null) {
          continue;
        }
        wire++;
        state.insert(wire, r.steps);
        live.add(wire);
      }
      ops++;
      assertEquals(List.of(), state.invariantErrors(), "after " + ops + " operations");
      for (IntList o : state.gateOrder) {
        peak = Math.max(peak, o.size());
      }
    }
    assertTrue(peak > 2); // the test did exercise shared gates
  }

  /**
   * Neighbours of one net on a gate are one trace and count once; a foreign wire put in between
   * makes them two, and the load has to say so.
   */
  @Test
  void aWireBetweenTwoOfOneNetSplitsTheirRun() {
    Board board = Board.rectangle(10, 10);
    board.pads.add(Pad.circle(0, 2, 5, 0.3, -1));
    board.pads.add(Pad.circle(1, 8, 5, 0.3, -1));
    PlanarMap pmap = PlanarMap.build(board, 0);
    TopoState state = new TopoState(pmap);
    int e = 0;
    while (pmap.edgeKind[e] != 0) {
      e++;
    }
    state.insert(1, List.of(new Step(e, -1, -1, 0)), 1.0, 7);
    state.insert(2, List.of(new Step(e, -1, -1, 1)), 1.0, 7);
    assertEquals(1.0, state.load[e]); // one trace
    assertEquals(1.0, state.tally(e));
    state.insert(3, List.of(new Step(e, -1, -1, 1)), 1.0, 8); // between them
    assertEquals(3.0, state.load[e]); // now three
    assertEquals(3.0, state.tally(e));
    state.remove(3);
    assertEquals(1.0, state.load[e]);
    assertEquals(1.0, state.tally(e));
  }

  /**
   * A pad's own edge with nothing on it but wires of its net is never over-full, however many and
   * however wide: they all end in the pad's copper (T1: MPU_3V3's pads joined by several of its
   * connections stayed over-full in every round when a second wire came onto the edge).
   */
  @Test
  void aPadEdgeTakesEveryWireOfItsNet() {
    Board board = Board.rectangle(10, 10);
    board.pads.add(Pad.circle(0, 2, 5, 0.3, 7));
    board.pads.add(Pad.circle(1, 8, 5, 0.3, -1));
    PlanarMap pmap = PlanarMap.build(board, 0);
    TopoState state = new TopoState(pmap);
    int e = pmap.padEdges.get(0).get(0);
    assertEquals(PlanarMap.TERMINAL, pmap.edgeKind[e]);
    double wide = state.cap[e] + 2.0;
    state.insert(1, List.of(new Step(e, -1, -1, 0)), wide, 7);
    assertTrue(state.fits(e, wide, 7));
    state.insert(2, List.of(new Step(e, -1, -1, 1)), wide, 7);
    assertTrue(state.load[e] > state.cap[e]);
    assertEquals(0, state.overflow(e));
    assertTrue(state.overflowedGates().isEmpty());
    assertTrue(state.fits(e, wide, 7));
    assertFalse(state.fits(e, wide, 8));
  }

  /** The gates on which wire 1 lies beside a corner of a pad it ends on, each with how many of its ends are such corners. */
  private static java.util.Map<Integer, Integer> besideItsPads(PlanarMap pmap, TopoState state, int from, int to) {
    java.util.Map<Integer, Integer> out = new java.util.LinkedHashMap<>();
    for (Step s : state.wirePath.get(1)) {
      int e = s.edge();
      int n = 0;
      for (int v : new int[] {pmap.edgeU(e), pmap.edgeVv(e)}) {
        for (int pad : new int[] {from, to}) {
          for (int k : pmap.padEdges.get(pad)) {
            if (pmap.edgeV[2 * k] == v) {
              n++;
            }
          }
        }
      }
      if (n > 0 && pmap.edgeKind[e] == PlanarMap.GATE) {
        out.put(e, n);
      }
    }
    return out;
  }

  /** T106: a wide wire keeps its extra width from the gate's other side only where the near corner is its own pad's; one of the base width puts the same on as ever. */
  @Test
  void aWideWireBesideItsOwnPadCountsHalfItsExtraWidthLess() {
    PlanarMap pmap = SearchTest.grid();
    for (double w : new double[] {1.0, 2.5}) {
      TopoState state = new TopoState(pmap);
      Search.Route r = Search.route(pmap, state, 0, 24);
      state.insert(1, r.steps, w, pmap.padNet.getOrDefault(0, 7));
      var beside = besideItsPads(pmap, state, 0, 24);
      assertFalse(beside.isEmpty());
      for (int e : r.gates()) {
        if (pmap.edgeKind[e] == PlanarMap.GATE) {
          assertEquals(w - beside.getOrDefault(e, 0) * (w - 1.0) / 2.0, state.load[e], 1e-12);
        }
      }
      // a wire of another net between it and the pad: it is outermost no longer, and counts in full
      int e = beside.keySet().iterator().next();
      if (beside.get(e) == 1) {
        boolean atU = pmap.cornerOf(0, pmap.edgeU(e)) || pmap.cornerOf(24, pmap.edgeU(e));
        state.insert(2, List.of(new Step(e, -1, -1, atU ? 0 : 1)), 1.0, 99);
        assertEquals(w + 1.0, state.load[e], 1e-12);
        state.remove(2);
        assertEquals(w - (w - 1.0) / 2.0, state.load[e], 1e-12);
      }
    }
  }

  /** The load kept by putting in and taking out is that of the wires there are, wide ones beside their own pads too. */
  @Test
  void theLoadKeptIsTheLoadCountedAnew() {
    PlanarMap pmap = SearchTest.grid();
    Rng rng = new Rng(3);
    TopoState state = new TopoState(pmap);
    int spared = 0;
    for (int step = 0; step < 400; step++) {
      int w = 1 + (int) (rng.random() * 14);
      if (state.wirePath.containsKey(w)) {
        state.remove(w);
      } else {
        int a = (int) (rng.random() * 25);
        int b = (int) (rng.random() * 25);
        Search.Route r = a == b ? null : Search.route(pmap, state, a, b);
        if (r == null) {
          continue;
        }
        state.insert(w, r.steps, new double[] {1.0, 1.7, 2.5}[w % 3], w % 5);
      }
      for (int e = 0; e < pmap.numEdges; e++) {
        assertEquals(state.tally(e), state.load[e], 1e-9);
        IntList row = state.gateOrder.get(e);
        if (!row.isEmpty() && state.spared(e, row.get(0), pmap.edgeU(e)) > 0.0) {
          spared++;
        }
      }
    }
    assertTrue(spared > 50, "gates with a wire beside its own pad: " + spared);
  }

  /** The search takes a gate for wide enough exactly where the state then holds it for not over-full. */
  @Test
  void theSearchCountsAWideWireAtItsOwnPadAsTheStateDoes() {
    PlanarMap pmap = SearchTest.grid();
    int net = 7; // (the grid's pads have nets of their own: the wire's two ends are one net)
    pmap.padNet.put(0, net);
    pmap.padNet.put(24, net);
    double w = 2.5;
    TopoState state = new TopoState(pmap);
    Search.Route r = Search.route(pmap, state, 0, 24);
    state.insert(1, r.steps, w, net);
    double[] need = state.load.clone();
    int[] gates = r.gates();
    state.remove(1);
    java.util.Arrays.fill(state.cap, 0.0);
    for (int e : gates) {
      state.cap[e] = need[e];
    }
    Search.Options o = Search.options().weight(w).net(net).hardCap(true);
    Search.Found found = Search.search(pmap, state, 0, 24, o);
    assertTrue(found.route() != null, "refused with just the room the state counts");
    for (int e : gates) {
      if (pmap.edgeKind[e] == PlanarMap.GATE) {
        double had = state.cap[e];
        state.cap[e] = had - 1e-6;
        assertTrue(Search.search(pmap, state, 0, 24, o).route() == null, "let through a gate over its room");
        state.cap[e] = had;
      }
    }
  }
}
