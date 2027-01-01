package to.etc.rr.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import to.etc.rr.Router;
import to.etc.rr.board.Board;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;
import to.etc.rr.plan.Candidates.Candidate;
import to.etc.rr.topo.CostParams;
import to.etc.rr.topo.Kernel;
import to.etc.rr.topo.PlanarMap;
import to.etc.rr.topo.Search;
import to.etc.rr.topo.Search.Route;
import to.etc.rr.topo.Site;
import to.etc.rr.topo.Sites;
import to.etc.rr.topo.Step;
import to.etc.rr.topo.TopoState;

/**
 * The tests of the planning that need no router: on the context, the decomposition, a via plan
 * that does not fit, lifting and putting back, a shared via, and the search that rides on its
 * net's trace. A board "routed" here is routed by {@code Router.routeOnce}.
 */
class ContextTest {
  static List<Layer> layers(Board board) {
    List<Layer> out = new ArrayList<>();
    for (int i = 0; i < board.layers.size(); i++) {
      out.add(new Layer(i, board.layers.get(i), PlanarMap.build(board, i)));
    }
    return out;
  }

  static Context context(Board board, Options options) {
    List<Layer> layers = layers(board);
    Context.Decomposed d = Context.decompose(board, layers);
    return new Context(
        board, layers, d.pairs(), CostParams.forMap(layers.get(0).pmap), options, 0, 1, null, null);
  }

  /**
   * The board routed, as the context the phases worked in.
   */
  static Context routed(Board board) {
    Options options = new Options();
    options.portfolio = 1;
    options.slide = false;
    Context ctx = context(board, options);
    Router.routeOnce(ctx, 4, true);
    return ctx;
  }

  @Test
  void multiPinNetUsesASpanningTree() {
    Board board = Board.rectangle(30, 30, new Rules(0.2, 0.2), null);
    double[][] at = {{5, 5}, {25, 5}, {25, 25}, {5, 25}, {15, 15}};
    for (int i = 0; i < at.length; i++) {
      board.pads.add(Pad.circle(i, at[i][0], at[i][1], 0.6, 0));
    }
    board.pads.add(Pad.circle(5, 15, 5, 0.6, 1));
    board.pads.add(Pad.circle(6, 15, 25, 0.6, 1));
    Context.Decomposed d = Context.decompose(board, layers(board));
    assertTrue(d.buried().isEmpty());
    assertEquals(5, d.pairs().size()); // 4 edges for the 5-pin net, 1 for the 2-pin net
  }

  @Test
  void padsWhoseCopperTouchesAreJoinedAlready() {
    Board board = Board.rectangle(20, 10, new Rules(0.2, 0.2), null);
    board.pads.add(Pad.rect(0, 5, 5, 1.0, 1.0, 0));
    board.pads.add(Pad.rect(1, 5.6, 5, 1.0, 1.0, 0));
    board.pads.add(Pad.circle(2, 15, 5, 0.5, 0));
    Context.Decomposed d = Context.decompose(board, layers(board));
    assertTrue(d.buried().isEmpty());
    assertEquals(1, d.pairs().size());
    assertNotEquals(Set.of(0, 1), Set.of(d.pairs().get(0).a(), d.pairs().get(0).b()));
  }

  @Test
  void aPadShutInBesideOneOfItsNetIsBridged() {
    // 0086's C2-1: R1-1 of its net so near above it that the map merges them, C2-2, U1-5 and L1-1 of
    // other nets too near on its other sides; a straight trace C2-1 -> R1-1 keeps every clearance
    Board board = Board.rectangle(30, 30, new Rules(0.635, 0.2), null);
    board.pads.add(Pad.rect(0, 19.812, 23.368, 1.016, 1.016, 0)); // C2-1
    board.pads.add(Pad.rect(1, 20.066, 21.844, 1.016, 1.016, 0)); // R1-1
    board.pads.add(Pad.rect(2, 21.59, 23.368, 1.016, 1.016, 1)); // C2-2
    board.pads.add(Pad.rect(3, 20.096, 24.704, 1.2, 0.55, 1)); // U1-5
    board.pads.add(Pad.rect(4, 17.2085, 23.1075, 3.5, 1.6, 2)); // L1-1
    board.pads.add(Pad.rect(5, 25, 10, 1, 1, 0));
    board.pads.add(Pad.rect(6, 27, 27, 1, 1, 1));
    board.pads.add(Pad.rect(7, 5, 27, 1, 1, 2));
    Context.Decomposed d = Context.decompose(board, layers(board));
    assertEquals(List.of(0), d.buried());
    List<to.etc.rr.geom.Exits.Bridge> b = to.etc.rr.geom.Exits.bridges(board, d.buried());
    assertEquals(1, b.size());
    assertEquals(0, b.get(0).from());
    assertEquals(1, b.get(0).to());
  }

  /** Pads no new trace reaches that a kept trace joins: nothing to route between them, and one end lost to the rest. */
  @Test
  void whatAKeptTraceJoinsIsLostOnceOrNotAtAll() {
    Board board = Board.rectangle(30, 10, new Rules(0.2, 0.2), null);
    board.pads.add(Pad.rect(0, 4, 5, 1, 1, 0));
    board.pads.add(Pad.rect(1, 10, 5, 1, 1, 0));
    board.obstacles.add(new Obstacle(Geo.box(2, 3, 12, 7)));
    assertEquals(List.of(0, 1), Context.decompose(board, layers(board)).buried());
    Obstacle trace = new Obstacle(Geo.box(4, 4.9, 10, 5.1), 0, Set.of(0));
    trace.wired = true;
    board.obstacles.add(trace);
    assertEquals(List.of(), Context.decompose(board, layers(board)).buried());
    board.pads.add(Pad.rect(2, 26, 5, 1, 1, 0));
    assertEquals(List.of(0), Context.decompose(board, layers(board)).buried());
  }

  @Test
  void aPadNoTraceCanReachIsBuried() {
    Board board = Board.rectangle(30, 10, new Rules(0.2, 0.2), null);
    board.pads.add(Pad.rect(0, 3, 5, 1, 1, 0));
    board.pads.add(Pad.rect(1, 27, 5, 1, 1, 0));
    board.pads.add(Pad.rect(2, 15, 5, 1, 1, 0));
    board.obstacles.add(new Obstacle(Geo.box(13, 3, 17, 7)));
    Context.Decomposed d = Context.decompose(board, layers(board));
    assertEquals(List.of(2), d.buried());
    assertEquals(1, d.pairs().size());
  }

  @Test
  void spanningTreeTakesEqualWeightsInOrder() {
    // Equal weights: the entries are taken in row-major order (a stable sort).
    double[][] m = {{0, 1, 1, 2}, {1, 0, 1, 1}, {1, 1, 0, 1}, {2, 1, 1, 0}};
    List<int[]> tree = Context.minimumSpanningTree(m);
    assertEquals(
        List.of("[0, 1]", "[0, 2]", "[1, 3]"), tree.stream().map(Arrays::toString).toList());
  }

  /**
   * A route through vias goes in whole or not at all; ripping it takes its pieces and vias out
   * together.
   */
  @Test
  void aViaPlanThatDoesNotFitLeavesNoTrace() {
    Board board = PlanBoards.crossingBoard(4);
    Options options = new Options();
    options.portfolio = 1;
    Context ctx = context(board, options);
    int tried = 0;
    for (Connection conn : new ArrayList<>(ctx.conns.values())) {
      Plan path = Paths.find(ctx, conn, Paths.how().hardCap(true));
      assertNotNull(path);
      if (!path.vias().isEmpty() && tried == 0) {
        tried++;
        List<Object[]> before = new ArrayList<>();
        for (Layer l : ctx.layers) {
          before.add(
              new Object[] {
                l.state.snapshot(),
                Sites.log(l.pmap).size(),
                new TreeSet<>(l.pmap.sites.keySet()),
                l.pmap.numEdges
              });
        }
        // (The plan is refused once it is in, its vias settled: the most there is to take out
        // again.)
        int[] asked = new int[1];
        assertFalse(ctx.commit(conn, path, pieces -> asked[0]++ < 0));
        assertEquals(1, asked[0]);
        assertTrue(
            ctx.unrouted.contains(conn.wireId) && conn.pieces.length == 0 && ctx.conns.size() == 4);
        for (int i = 0; i < ctx.layers.size(); i++) {
          Layer layer = ctx.layers.get(i);
          TopoState.Snapshot snap = (TopoState.Snapshot) before.get(i)[0];
          int edges = (Integer) before.get(i)[3];
          TopoState.Snapshot now = layer.state.snapshot();
          assertEquals(snap.paths(), now.paths());
          for (int e = 0; e < now.order().size(); e++) {
            if (e < edges) {
              assertArrayEquals(snap.order().get(e), now.order().get(e));
            } else {
              assertEquals(0, now.order().get(e).length);
            }
          }
          assertArrayEquals(snap.corner(), Arrays.copyOf(now.corner(), snap.corner().length));
          assertEquals(before.get(i)[1], Sites.log(layer.pmap).size());
          assertEquals(before.get(i)[2], new TreeSet<>(layer.pmap.sites.keySet()));
          assertTrue(layer.state.invariantErrors().isEmpty());
        }
      }
      assertTrue(ctx.commit(conn, path));
      for (Layer layer : ctx.layers) {
        assertTrue(layer.state.invariantErrors().isEmpty());
      }
    }
    assertTrue(tried > 0 && ctx.unrouted.isEmpty());
    // Ripping a connection through vias takes its pieces and its vias out together.
    Connection split =
        ctx.conns.values().stream().filter(c -> c.pieces.length > 0).findFirst().orElseThrow();
    int[] pieces = split.pieces;
    int[] pads = split.sites;
    ctx.rip(pieces[1]);
    assertTrue(ctx.unrouted.contains(split.wireId));
    for (int w : pieces) {
      assertFalse(ctx.conns.containsKey(w));
    }
    for (int pad : pads) {
      for (Layer layer : ctx.layers) {
        assertFalse(layer.pmap.sites.containsKey(pad));
      }
    }
    for (Layer layer : ctx.layers) {
      assertTrue(layer.state.invariantErrors().isEmpty());
    }
  }

  private static void assertArrayEquals(int[] a, int[] b) {
    assertEquals(Arrays.toString(a), Arrays.toString(b));
  }

  /** All that a connection's coming and going touches. */
  private static List<Object> everything(Context ctx, List<int[]> sizes) {
    List<Object> out = new ArrayList<>();
    for (int i = 0; i < ctx.layers.size(); i++) {
      Layer l = ctx.layers.get(i);
      int edges = sizes.get(i)[0];
      int tris = sizes.get(i)[1];
      l.pmap.catchUp();
      TopoState.Snapshot snap = l.state.snapshot();
      for (int e = edges; e < snap.order().size(); e++) {
        assertEquals(0, snap.order().get(e).length);
      }
      for (int k = 3 * tris; k < snap.corner().length; k++) {
        assertEquals(0, snap.corner()[k]);
      }
      List<String> orders = new ArrayList<>();
      for (int e = 0; e < edges; e++) {
        orders.add(Arrays.toString(snap.order().get(e)));
      }
      out.add(orders);
      out.add(Arrays.toString(Arrays.copyOf(snap.corner(), 3 * tris)));
      List<String> wires = new ArrayList<>();
      for (var e : l.state.wirePath.entrySet()) {
        StringBuilder sb = new StringBuilder(e.getKey() + ":");
        for (Step s :
            e.getValue()) { // (a step's stored place is the one it was put in at: left out)
          sb.append(s.edge())
              .append('/')
              .append(s.tri())
              .append('/')
              .append(s.corner())
              .append(' ');
        }
        wires.add(sb.toString());
      }
      out.add(new ArrayList<>(new TreeSet<>(wires))); // (dicts: compared whatever their order)
      List<Double> cap = new ArrayList<>();
      List<Double> load = new ArrayList<>();
      List<Double> len = new ArrayList<>();
      for (int e = 0; e < edges; e++) {
        cap.add(Math.rint(l.state.cap[e] * 1e9) / 1e9);
        load.add(Math.rint(l.state.load[e] * 1e9) / 1e9);
        len.add(Math.rint(l.pmap.edgeLen[e] * 1e9) / 1e9);
      }
      out.add(cap);
      out.add(load);
      out.add(len);
      out.add(Arrays.toString(Arrays.copyOf(l.pmap.triV, 3 * tris)));
      out.add(Arrays.toString(Arrays.copyOf(l.pmap.edgeV, 2 * edges)));
      out.add(Arrays.toString(Arrays.copyOf(l.pmap.edgeT, 2 * edges)));
      out.add(Arrays.toString(Arrays.copyOf(l.pmap.trN, 2 * edges)));
      List<String> tr = new ArrayList<>();
      for (int h = 0; h < 2 * edges; h++) {
        for (int j = 0; j < l.pmap.trN[h]; j++) {
          tr.add(
              Arrays.toString(
                  Arrays.copyOfRange(
                      l.pmap.tr, (2 * h + j) * PlanarMap.TR, (2 * h + j + 1) * PlanarMap.TR)));
        }
      }
      out.add(tr);
      List<String> sites = new ArrayList<>();
      for (var e : l.pmap.sites.entrySet()) {
        Site s = e.getValue();
        sites.add(
            e.getKey()
                + ":"
                + Arrays.toString(s.centre)
                + "/"
                + s.net
                + "/"
                + s.keep
                + "/"
                + new TreeSet<>(s.spokes));
      }
      out.add(new ArrayList<>(new TreeSet<>(sites)));
      List<String> paths = new ArrayList<>();
      for (var e : l.paths.entrySet()) {
        paths.add(e.getKey() + ":" + Arrays.toString(e.getValue().gates));
      }
      out.add(new ArrayList<>(new TreeSet<>(paths)));
    }
    List<String> conns = new ArrayList<>();
    for (var e : ctx.conns.entrySet()) {
      Connection c = e.getValue();
      conns.add(
          e.getKey()
              + ":"
              + c.layer
              + "/"
              + Arrays.toString(c.pieces)
              + "/"
              + Arrays.toString(c.sites)
              + "/"
              + c.parent
              + "/"
              + c.src
              + "/"
              + c.dst);
    }
    out.add(new ArrayList<>(new TreeSet<>(conns)));
    out.add(new ArrayList<>(ctx.unrouted));
    return out;
  }

  /** Names the first part of {@link #everything} that differs. */
  private static void assertSameAs(List<Object> want, List<Object> got, String what) {
    assertEquals(want.size(), got.size());
    for (int i = 0; i < want.size(); i++) {
      Object a = want.get(i);
      Object b = got.get(i);
      if (a instanceof List<?> la && b instanceof List<?> lb && la.size() == lb.size()) {
        for (int k = 0; k < la.size(); k++) {
          assertEquals(la.get(k), lb.get(k), what + ": part " + i + " entry " + k);
        }
      }
      assertEquals(a, b, what + ": part " + i);
    }
  }

  /**
   * Phase 4 tries another plan for a connection through vias and, if it is no better, has
   * everything as it was.
   */
  @Test
  void aConnectionLiftedIsPutBackExactly() {
    Context ctx = routed(PlanBoards.crossingBoard(6));
    List<Connection> through = new ArrayList<>();
    for (Connection c : ctx.conns.values()) {
      if (c.parent == null && c.sites.length > 0) {
        through.add(c);
      }
    }
    assertTrue(through.size() >= 2);
    List<int[]> sizes = new ArrayList<>();
    for (Layer l : ctx.layers) {
      sizes.add(new int[] {l.pmap.numEdges, l.pmap.numTriangles});
    }
    List<Object> before = everything(ctx, sizes);
    int tried = 0;
    for (Connection conn : through) {
      // Lifted and put straight back.
      Context.Lifted saved = ctx.lift(conn);
      assertTrue(!conn.routed() && !everything(ctx, sizes).equals(before));
      ctx.putBack(conn, saved);
      assertSameAs(before, everything(ctx, sizes), "put back");
      // Searching while it is out changes nothing either; nor does a plan put in and refused once
      // it is in.
      saved = ctx.lift(conn);
      Plan plan = Paths.find(ctx, conn, Paths.how().hardCap(true).congestion(false));
      List<Integer> asked = new ArrayList<>();
      assertNotNull(plan);
      assertFalse(ctx.commit(conn, plan, pieces -> asked.add(pieces.size()) && false));
      tried += asked.isEmpty() ? 0 : 1;
      ctx.putBack(conn, saved);
      assertSameAs(before, everything(ctx, sizes), "refused and put back");
    }
    assertTrue(tried >= 2); // the plans did go in, with their vias, before they were refused
    for (Layer layer : ctx.layers) {
      assertTrue(layer.state.checkInvariants());
    }
  }

  @Test
  void aSharedViaStaysWhileATraceIsOnIt() {
    Context ctx = routed(PlanBoards.oneFrontTwoBack());
    Map<Integer, Site> site = ctx.layers.get(0).pmap.sites;
    assertEquals(1, site.size());
    int pad = site.keySet().iterator().next();
    List<Connection> users = new ArrayList<>();
    for (Connection c : ctx.conns.values()) {
      if (c.parent == null && Arrays.stream(c.sites).anyMatch(p -> p == pad)) {
        users.add(c);
      }
    }
    assertEquals(2, users.size());
    Context.Lifted saved = ctx.lift(users.get(0));
    assertTrue(
        site.containsKey(pad) && site.get(pad).active()); // the other connection's traces end on it
    for (Layer layer : ctx.layers) {
      assertTrue(layer.state.checkInvariants());
    }
    ctx.putBack(users.get(0), saved);
    assertTrue(users.get(0).routed());
    for (Layer layer : ctx.layers) {
      assertTrue(layer.state.checkInvariants());
    }
    for (Connection conn : users) {
      ctx.rip(conn.wireId);
    }
    assertTrue(site.isEmpty()); // gone with the last
    for (Layer layer : ctx.layers) {
      assertTrue(layer.state.wirePath.isEmpty());
    }
  }

  /**
   * A connection through a pad of its net may leave the pad beside the piece it came by. Lifted and
   * put back, every gate has its wires in the order it had.
   */
  @Test
  void piecesThatShareAGateArePutBackAsTheyWere() {
    Context ctx = routed(PlanBoards.padAtTheWall());
    Connection whole =
        ctx.conns.values().stream().filter(c -> c.pieces.length == 2).findFirst().orElseThrow();
    List<Object> before = orders(ctx);
    for (Connection conn : new ArrayList<>(ctx.conns.values())) {
      if (conn.parent != null) {
        continue;
      }
      Context.Lifted saved = ctx.lift(conn);
      assertNotEquals(before, orders(ctx));
      ctx.putBack(conn, saved);
      assertEquals(before, orders(ctx));
      for (Layer layer : ctx.layers) {
        assertTrue(layer.state.checkInvariants());
      }
    }
    assertTrue(whole.routed());
  }

  private static List<Object> orders(Context ctx) {
    List<Object> out = new ArrayList<>();
    for (Layer layer : ctx.layers) {
      List<String> rows = new ArrayList<>();
      for (var row : layer.state.gateOrder) {
        rows.add(row.toString());
      }
      out.add(rows);
      List<Double> load = new ArrayList<>();
      for (int e = 0; e < layer.state.load.length; e++) {
        load.add(Math.rint(layer.state.load[e] * 1e9) / 1e9);
      }
      out.add(load);
    }
    return out;
  }

  /**
   * Beside a trace of its net a wire is nearly free, and the search's estimate of what is left has
   * to know that: taken as a full length, it turns the search away from every way that first goes
   * further from the goal.
   */
  @Test
  void aSearchTakesTheDetourThatLeadsToItsNetsTrace() {
    Board board = PlanBoards.wallBoard();
    PlanarMap pmap = PlanarMap.build(board, 0);
    TopoState state = new TopoState(pmap);
    // straight along the far side of the wall
    state.insert(1, Search.route(pmap, state, 1, 3, Search.options().net(0)).steps, 1.0, 0);
    Route alone = Search.route(pmap, state, 0, 1);
    Route found = Search.route(pmap, state, 0, 1, Search.options().net(0));
    // Round the wall's end and all the way back is new trace twice the wall's length. Round the end
    // and then with the trace that is there, it is half that.
    assertTrue(alone.cost > 72);
    assertEquals(alone.cost, alone.length, 1e-6 * alone.cost);
    Set<Integer> mine = new HashSet<>();
    for (Step s : state.wirePath.get(1)) {
      mine.add(s.edge());
    }
    int shared = 0;
    for (int g : found.gates()) {
      if (mine.contains(g)) {
        shared++;
      }
    }
    assertTrue(found.cost < 0.6 * alone.cost && shared > 5);
    assertTrue(found.length > 72); // as long a way, most of it not new
  }

  /**
   * A copy is independent: what goes into it leaves the original as it was, and the other way
   * round.
   */
  @Test
  void aCopyIsIndependent() {
    Options options = new Options();
    options.portfolio = 1;
    Context ctx = context(PlanBoards.crossingBoard(4), options);
    Context copy = ctx.copy();
    for (Connection conn : new ArrayList<>(copy.conns.values())) {
      assertTrue(Paths.place(copy, conn, Paths.find(copy, conn, Paths.how().hardCap(true))));
    }
    assertTrue(copy.unrouted.isEmpty() && !copy.layers.get(0).pmap.sites.isEmpty());
    assertEquals(4, ctx.unrouted.size());
    for (Layer l : ctx.layers) {
      assertTrue(l.state.wirePath.isEmpty() && l.pmap.sites.isEmpty() && l.paths.isEmpty());
    }
    for (Connection c : ctx.conns.values()) {
      assertTrue(!c.routed() && c.parent == null);
    }
    assertEquals(4, ctx.conns.size());
    // The original, routed the same way, comes out the same as its copy did.
    for (Connection conn : new ArrayList<>(ctx.conns.values())) {
      assertTrue(Paths.place(ctx, conn, Paths.find(ctx, conn, Paths.how().hardCap(true))));
    }
    for (int i = 0; i < ctx.layers.size(); i++) {
      assertEquals(copy.layers.get(i).state.wirePath, ctx.layers.get(i).state.wirePath);
    }
  }

  /** Progress and the picture of the routing go to the sinks; a variant no longer wanted stops. */
  @Test
  void progressAndSnapshotsAreSentAndAStopStops() {
    List<Map<String, Object>> events = new java.util.concurrent.CopyOnWriteArrayList<>();
    List<String> phases = new ArrayList<>();
    Options options = new Options();
    options.portfolio = 1;
    Board board = PlanBoards.crossingBoard(4);
    List<Layer> layers = layers(board);
    Context ctx =
        new Context(
            board,
            layers,
            Context.decompose(board, layers).pairs(),
            null,
            options,
            0,
            1,
            (phase, done, total) -> phases.add(phase),
            events::add);
    Map<Integer, List<Candidate>> cands = Candidates.generateAll(ctx);
    Commit.commitAll(ctx, cands, Select.select(ctx, cands));
    assertTrue(phases.contains("commit"));
    Map<String, Object> progress = events.get(0);
    assertEquals("progress", progress.get("type"));
    assertEquals("commit", progress.get("phase"));
    assertEquals(1, progress.get("pass"));
    assertEquals(0, progress.get("variant"));
    Map<String, Object> snap = events.get(1);
    assertEquals("snapshot", snap.get("type")); // the first report sends a picture at once
    assertEquals(false, snap.get("final"));
    assertEquals(4, snap.get("total"));
    ctx.emitSnapshot(true, null);
    snap = events.get(events.size() - 1);
    assertEquals(4, snap.get("routed"));
    assertEquals(0, ((List<?>) snap.get("open")).size());
    assertEquals(ctx.layers.get(0).pmap.sites.size(), ((List<?>) snap.get("vias")).size());
    List<?> wires = (List<?>) snap.get("wires");
    assertEquals(ctx.layers.get(0).paths.size() + ctx.layers.get(1).paths.size(), wires.size());
    assertTrue(((Events.Wire) wires.get(0)).points().size() >= 2);
    assertEquals(
        Map.of("F.Cu", ctx.layers.get(0).paths.size(), "B.Cu", ctx.layers.get(1).paths.size()),
        snap.get("per_layer"));
    ctx.stop = to.etc.rr.Parallel.stopFlag();
    ctx.stop.set();
    org.junit.jupiter.api.Assertions.assertThrows(
        to.etc.rr.Parallel.Stopped.class, () -> ctx.report("rip-up"));
  }

  /**
   * What is open at the end of a pass and fits goes in if its drawing keeps the rules ({@code
   * Router.fillLast}); one taken off for a rule its trace broke is left alone.
   */
  @Test
  void whatIsOpenAtTheEndAndFitsGoesIn() {
    Context ctx = routed(PlanBoards.crossingBoard(6));
    int w = -1;
    for (Connection c : ctx.conns.values()) {
      if (c.routed() && c.parent == null) {
        w = c.wireId;
        break;
      }
    }
    int open = ctx.unrouted.size();
    ctx.rip(w);
    assertEquals(open + 1, ctx.unrouted.size());
    to.etc.rr.realize.Relax.Realized now = Router.realize(ctx);
    assertTrue(now.violations().isEmpty());

    // taken off for a rule: not tried again
    ctx.broke.put(
        w,
        new to.etc.rr.realize.Drc.Violation(
            "clearance", new int[] {w}, 0.15, 0.2, new double[] {0, 0}, 0));
    assertTrue(now == Router.fillLast(ctx, now));
    assertEquals(open + 1, ctx.unrouted.size());

    ctx.broke.clear();
    to.etc.rr.realize.Relax.Realized filled = Router.fillLast(ctx, now);
    assertEquals(open, ctx.unrouted.size());
    assertTrue(ctx.conns.get(w).routed());
    assertTrue(filled.violations().isEmpty());
    assertTrue(ctx.broke.isEmpty());
    for (Layer layer : ctx.layers) {
      assertTrue(layer.state.overflowedGates().isEmpty());
      assertEquals(List.of(), layer.state.invariantErrors());
    }
  }

  /**
   * A gate narrowed after a rule was broken beside it ({@code Router.penalise}) is narrowed for the
   * rest of the pass; {@code Router.giveBack} gives it the room its width has, once, and a gate
   * whose ends have changed since is left as it is.
   */
  @Test
  void aNarrowedGateGetsItsRoomBack() {
    Context ctx = routed(PlanBoards.crossingBoard(6));
    int w = -1;
    for (Connection c : ctx.conns.values()) {
      if (c.routed() && c.parent == null && c.layer != null) {
        w = c.wireId;
        break;
      }
    }
    Layer layer = ctx.layers.get(ctx.conns.get(w).layer);
    int gate = -1;
    for (int g : layer.paths.get(w).gates) {
      if (layer.pmap.edgeKind[g] == to.etc.rr.topo.PlanarMap.GATE) {
        gate = g;
        break;
      }
    }
    assertTrue(gate >= 0);
    double room = layer.state.cap[gate];
    double[] at = {layer.pmap.edgeMid[2 * gate], layer.pmap.edgeMid[2 * gate + 1]};
    assertTrue(
        Router.penalise(
            ctx,
            List.of(
                new to.etc.rr.realize.Drc.Violation(
                    "clearance", new int[] {w}, 0.15, 0.2, at, layer.index))));
    assertEquals(1, ctx.narrowed.size());
    int narrowed = ctx.narrowed.get(0).edge();
    assertEquals(layer.state.load[narrowed] - 1.0, layer.state.cap[narrowed], 1e-12);
    assertEquals(1, ctx.copy().narrowed.size());

    assertEquals(1, Router.giveBack(ctx));
    assertEquals(
        to.etc.rr.topo.Sites.capacityOf(layer.pmap, narrowed), layer.state.cap[narrowed], 1e-12);
    if (narrowed == gate) {
      assertEquals(room, layer.state.cap[gate], 1e-12);
    }
    assertTrue(ctx.narrowed.isEmpty());
    assertEquals(0, Router.giveBack(ctx));

    // a record of a gate that is another gate by now gives nothing back
    Context.Narrowed was =
        new Context.Narrowed(layer.index, narrowed, layer.pmap.edgeV[2 * narrowed + 1], layer.pmap.edgeV[2 * narrowed], 99.0);
    layer.state.cap[narrowed] -= 1.0;
    ctx.narrowed.add(was);
    assertEquals(0, Router.giveBack(ctx));
    layer.state.cap[narrowed] += 1.0;

    // a gate a broken rule's trace passes may be kept narrow, and stays on the list
    layer.state.cap[narrowed] -= 1.0;
    Context.Narrowed here = new Context.Narrowed(layer.index, narrowed, layer.pmap.edgeV[2 * narrowed], layer.pmap.edgeV[2 * narrowed + 1], 99.0);
    Context.Narrowed off = new Context.Narrowed(1 - layer.index, narrowed, 0, 1, 99.0); // (the same number on the other layer)
    var broken = List.of(new to.etc.rr.realize.Drc.Violation("clearance", new int[] {w}, 0.15, 0.2, at, layer.index));
    java.util.Set<Context.Narrowed> keep = Router.narrowedAt(ctx, broken, List.of(here, off));
    assertEquals(java.util.Set.of(here), keep);
    ctx.narrowed.add(here);
    assertEquals(0, Router.giveBack(ctx, keep));
    assertEquals(List.of(here), ctx.narrowed);
    assertEquals(1, Router.giveBack(ctx));
  }

  /**
   * The drawing's repair holds a disc only as far as the trace's corridor lets it move ({@code
   * Relax.corridorCap}): pushed straight away from a centre beside it, a trace goes no further than
   * the free space of the map, and never more than the disc asks.
   */
  @Test
  void aDiscPushesATraceNoFurtherThanItsCorridor() {
    Context ctx = routed(PlanBoards.crossingBoard(6));
    to.etc.rr.realize.Relax.Realized now = Router.realize(ctx);
    int tried = 0;
    int held = 0;
    int further = 0;
    for (Layer layer : ctx.layers) {
      var pmap = layer.pmap;
      for (int w : layer.state.wirePath.keySet()) {
        List<double[]> line = now.polylines().get(w);
        if (line == null) {
          continue;
        }
        for (int i = 0; i + 1 < line.size(); i++) {
          double[] a = line.get(i);
          double[] b = line.get(i + 1);
          double len = Math.hypot(b[0] - a[0], b[1] - a[1]);
          if (len < 0.2) {
            continue;
          }
          double[] foot = {(a[0] + b[0]) / 2, (a[1] + b[1]) / 2};
          for (int side : new int[] {1, -1}) {
            // a centre 0.05 mm beside the trace, a disc asking 5 mm
            double cx = foot[0] - side * (b[1] - a[1]) / len * 0.05;
            double cy = foot[1] + side * (b[0] - a[0]) / len * 0.05;
            double r = 5.0;
            double cap =
                to.etc.rr.realize.Relax.corridorCap(layer.state, ctx.board, w, foot, cx, cy, r);
            tried++;
            assertTrue(cap <= r);
            // going on through every gate no wire crosses (we.capEmpty): never less, and as much inside the free space
            double far = to.etc.rr.realize.Relax.corridorCap(layer.state, ctx.board, w, foot, cx, cy, r, Integer.MAX_VALUE);
            double none = to.etc.rr.realize.Relax.corridorCap(layer.state, ctx.board, w, foot, cx, cy, r, 0);
            assertTrue(far <= r && far >= none - 1e-9, "wire " + w + ": " + far + " for " + none);
            further += far > none + 1e-9 ? 1 : 0;
            if (far < r) {
              double[] q = {cx + far * (foot[0] - cx) / 0.05, cy + far * (foot[1] - cy) / 0.05};
              boolean in = false;
              for (int t = 0; t < pmap.triV.length / 3 && !in; t++) {
                in = to.etc.rr.realize.Relax.inTriangle(pmap, t, q[0], q[1], 1e-9);
              }
              assertTrue(in, "pushed out of the free space: wire " + w + " to " + q[0] + "," + q[1]);
            }
            if (cap >= r) {
              continue; // (out of its corridor already, or nothing to hold to)
            }
            held++;
            double dx = (foot[0] - cx) / 0.05;
            double dy = (foot[1] - cy) / 0.05;
            double[] p = {cx + cap * dx, cy + cap * dy};
            boolean free = false;
            for (int t = 0; t < pmap.triV.length / 3 && !free; t++) {
              free = to.etc.rr.realize.Relax.inTriangle(pmap, t, p[0], p[1], 1e-9);
            }
            assertTrue(free, "pushed out of the free space: wire " + w + " to " + p[0] + "," + p[1]);
          }
        }
      }
    }
    assertTrue(held > 0 && held <= tried, held + " of " + tried);
    assertTrue(further > 0, "no push went on past an empty gate");
  }

  /**
   * T117 ({@code we.capOwnNet}): a gate beside a trace's way that only traces of its own net cross holds a push no
   * more than an empty one: pushed towards such a gate from just beside itself, the trace may go on past it. (Kept
   * back from it as from a foreign trace, it never reached the gate.)
   */
  @Test
  void aGateOnlyTheTracesOwnNetCrossesDoesNotHoldAPush() {
    Context ctx = routed(PlanBoards.multiBoard());
    to.etc.rr.realize.Relax.Realized now = Router.realize(ctx);
    int gates = 0;
    int past = 0;
    for (Layer layer : ctx.layers) {
      var pmap = layer.pmap;
      var state = layer.state;
      for (var path : state.wirePath.entrySet()) {
        int w = path.getKey();
        List<double[]> line = now.polylines().get(w);
        if (line == null || state.netOf(w) < 0) {
          continue;
        }
        java.util.Set<Integer> crossed = new java.util.HashSet<>();
        java.util.Set<Integer> tris = new java.util.LinkedHashSet<>();
        for (int i = 0; i < path.getValue().size(); i++) {
          crossed.add(path.getValue().get(i).edge());
          if (i >= 1 && path.getValue().get(i).tri() >= 0) {
            tris.add(path.getValue().get(i).tri());
          }
        }
        for (int t : tris) {
          for (int j = 0; j < 3; j++) {
            int e = pmap.triE[3 * t + j];
            var on = state.gateOrder.get(e);
            boolean own = on.size() > 0;
            for (int q = 0; q < on.size(); q++) {
              own &= state.netOf(on.get(q)) == state.netOf(w);
            }
            if (pmap.edgeKind[e] != to.etc.rr.topo.PlanarMap.GATE || crossed.contains(e) || !own) {
              continue;
            }
            // the gate's middle, and the point of the trace nearest to it, inside this triangle
            double mx = (pmap.vx[pmap.edgeV[2 * e]] + pmap.vx[pmap.edgeV[2 * e + 1]]) / 2.0;
            double my = (pmap.vy[pmap.edgeV[2 * e]] + pmap.vy[pmap.edgeV[2 * e + 1]]) / 2.0;
            double[] foot = null;
            for (int i = 0; i + 1 < line.size(); i++) {
              for (double f = 0.0; f <= 1.0; f += 0.05) {
                double[] p = {line.get(i)[0] + f * (line.get(i + 1)[0] - line.get(i)[0]), line.get(i)[1] + f * (line.get(i + 1)[1] - line.get(i)[1])};
                if (to.etc.rr.realize.Relax.inTriangle(pmap, t, p[0], p[1], 1e-9)
                    && (foot == null || Math.hypot(p[0] - mx, p[1] - my) < Math.hypot(foot[0] - mx, foot[1] - my))) {
                  foot = p;
                }
              }
            }
            double toGate = foot == null ? 0.0 : Math.hypot(foot[0] - mx, foot[1] - my);
            if (toGate < 0.05) {
              continue;
            }
            gates++;
            // a centre 0.05 mm behind the trace, a disc asking 5 mm: past the gate, which is 0.05 + toGate away
            double cx = foot[0] - 0.05 * (mx - foot[0]) / toGate;
            double cy = foot[1] - 0.05 * (my - foot[1]) / toGate;
            double cap = to.etc.rr.realize.Relax.corridorCap(state, ctx.board, w, foot, cx, cy, 5.0);
            past += cap > 0.05 + toGate + 1e-6 ? 1 : 0;
          }
        }
      }
    }
    assertTrue(gates > 0, "the board has no gate beside a trace that only its own net crosses");
    assertTrue(past > 0, "no push went on past a gate of its own net, of " + gates);
  }

  /**
   * A via that Slide takes back (without a test: it stood there) takes back with it a via that
   * moved next to where it stood, which was tested only against where the first was going. On the
   * mainboard two vias of two nets were left 0.107 mm apart (KiCad asks 0.15); the router's check
   * does not measure via against via.
   */
  @Test
  void aViaTakenBackTakesBackTheViaThatMovedBesideItsPlace() {
    Context ctx = routed(PlanBoards.crossingBoard(6));
    List<Integer> vias = new ArrayList<>();
    for (var e : ctx.layers.get(0).pmap.sites.entrySet()) {
      if (e.getValue().active()) {
        vias.add(e.getKey());
      }
    }
    java.util.Collections.sort(vias);
    assertTrue(vias.size() >= 2, "two vias");
    int a = vias.get(0);
    int b = vias.get(1);
    double limit = ctx.board.rules.viaDiameter(0) + ctx.board.rules.widestAny() + 0.02;
    double[] atB = ctx.padCentre(b);
    // A stood just beside where B is now; B has moved there from where it stood
    java.util.Map<Integer, double[]> was = new java.util.LinkedHashMap<>();
    was.put(a, new double[] {atB[0] + 0.8 * limit, atB[1]});
    was.put(b, atB.clone());
    assertEquals(new java.util.TreeSet<>(List.of(a, b)), Slide.goingBack(ctx, List.of(a), was));
    // B going back leaves A where it is: A stands clear of B's place
    assertEquals(java.util.Set.of(b), Slide.goingBack(ctx, List.of(b), was));
    // and far from where anything stood, nothing goes with it
    was.put(a, new double[] {atB[0] + 3 * limit, atB[1]});
    assertEquals(java.util.Set.of(a), Slide.goingBack(ctx, List.of(a), was));
  }

  /**
   * A via with a stub for {@code of}'s net at {@code pad}: one piece from the pad that ends in a
   * new via, at the cheapest place the pad reaches through gaps with room where a via may stand
   * and goes in. A connection of its own, as a way out is ({@code Escape}); null if no place takes
   * it.
   */
  private static Connection stub(Context ctx, Connection of, int pad, int other) {
    double[] goal = ctx.padCentre(other);
    double[][] taken = Paths.taken(ctx, List.of());
    for (Layer layer : ctx.layers) {
      if (!layer.pmap.padEdges.containsKey(pad)) {
        continue;
      }
      Search.Found f =
          Search.search(
              layer.pmap,
              layer.state,
              pad,
              other,
              Search.options()
                  .params(ctx.params)
                  .weight(of.weight)
                  .net(of.netId)
                  .reach(true)
                  .target(goal)
                  .through(false)
                  .hardCap(true));
      var seen = f.reach();
      Paths.Points pts =
          seen == null
              ? null
              : Paths.viaPoints(
                  ctx, of.netId, layer.index, seen, goal, Double.POSITIVE_INFINITY, taken, 0.0, 1.0);
      if (pts == null) {
        continue;
      }
      List<Integer> order = new ArrayList<>();
      for (int k = 0; k < pts.size(); k++) {
        order.add(k);
      }
      order.sort(
          (i, j) ->
              pts.cost()[i] != pts.cost()[j]
                  ? Double.compare(pts.cost()[i], pts.cost()[j])
                  : Integer.compare(i, j));
      for (int k : order) {
        Route r = seen.routeTo(pts.tri()[k]);
        if (r == null) {
          continue;
        }
        r.layer = layer.index;
        Plan part = Plan.onOneLayer(r);
        List<Plan.Joint> joints = new ArrayList<>(part.joints);
        joints.add(Plan.Joint.via(pts.x()[k], pts.y()[k]));
        int id = ctx.nextWire;
        Connection made = new Connection(id, of.netId, pad, other);
        made.weight = of.weight;
        ctx.nextWire = id + 1; // (its piece takes the next)
        if (ctx.commit(made, new Plan(part.routes, joints, r.cost, null))) {
          ctx.conns.put(id, made);
          return made;
        }
        ctx.nextWire = id;
      }
    }
    return null;
  }

  private static List<int[]> sizes(Context ctx) {
    List<int[]> out = new ArrayList<>();
    for (Layer l : ctx.layers) {
      out.add(new int[] {l.pmap.numEdges, l.pmap.numTriangles});
    }
    return out;
  }

  /**
   * A via with a stub, a pad joined to a via that ends there (as a plane via is, or a way out), is
   * carried as a routed via is (T10's first question). Its plan is one piece that ends in a new
   * via. On a routed board it goes in beside the traces; lifted and put back, everything is as it
   * was; it is drawn, from the pad to the via; the via moves with the stub on it; another copy of
   * the maps takes it up from a snapshot, as the race's winner is taken up; and ripped, its trace
   * and its via are gone and all else is still routed.
   */
  @Test
  void aViaWithAStubIsCarriedAsARoutedViaIs() {
    Context given = routed(PlanBoards.crossingBoard(6));
    Context ctx = given.copy();
    Connection of = null;
    for (Connection c : ctx.conns.values()) {
      if (c.parent == null && c.routed() && (of == null || c.wireId < of.wireId)) {
        of = c;
      }
    }
    assertNotNull(of);
    Set<Integer> routed = new TreeSet<>();
    for (Connection c : ctx.conns.values()) {
      if (c.parent == null && c.routed()) {
        routed.add(c.wireId);
      }
    }
    Connection stub = stub(ctx, of, of.src, of.dst);
    assertNotNull(stub, "a place for the via");
    assertEquals(1, stub.pieces.length);
    assertEquals(1, stub.sites.length);
    int via = stub.sites[0];
    int wire = stub.pieces[0];
    Connection piece = ctx.conns.get(wire);
    assertTrue(piece.src == of.src && piece.dst == via && piece.parent == stub.wireId);
    int on = 0;
    for (Layer l : ctx.layers) {
      Site site = l.pmap.sites.get(via);
      assertTrue(site != null && site.active() && site.net == of.netId);
      on += l.state.wirePath.containsKey(wire) ? 1 : 0; // (on the others the via has no trace)
      assertTrue(l.state.invariantErrors().isEmpty());
    }
    assertEquals(1, on);

    // lifted and put back
    List<Object> with = everything(ctx, sizes(ctx));
    Context.Lifted saved = ctx.lift(stub);
    assertFalse(stub.routed());
    ctx.putBack(stub, saved);
    assertSameAs(with, everything(ctx, sizes(ctx)), "put back");

    // drawn: from the pad to the via, and nothing breaks a rule
    to.etc.rr.realize.Relax.Realized drawn = Router.realize(ctx);
    assertTrue(drawn.violations().isEmpty(), () -> String.valueOf(drawn.violations()));
    List<double[]> line = drawn.polylines().get(wire);
    double[] at = ctx.padCentre(via).clone();
    double[] from = ctx.padCentre(of.src);
    // (the via stands clear of the pad: there is a trace between them)
    assertTrue(Geo.hypot(at[0] - from[0], at[1] - from[1]) > 0.8, "the stub has a length");
    double[] a = line.get(0);
    double[] b = line.get(line.size() - 1);
    assertEquals(0.0, Math.min(Geo.hypot(a[0] - at[0], a[1] - at[1]), Geo.hypot(b[0] - at[0], b[1] - at[1])), 1e-6);
    assertTrue(Math.min(Geo.hypot(a[0] - from[0], a[1] - from[1]), Geo.hypot(b[0] - from[0], b[1] - from[1])) < 0.8);

    // the via moves with its stub on it
    boolean moved = false;
    for (double[] d : new double[][] {{1, 0}, {0, 1}, {-1, 0}, {0, -1}}) {
      moved = moved || ctx.moveVia(via, new double[] {at[0] + 0.05 * d[0], at[1] + 0.05 * d[1]});
    }
    assertTrue(moved, "the via moves");
    double[] now = ctx.padCentre(via).clone();
    assertEquals(0.05, Geo.hypot(now[0] - at[0], now[1] - at[1]), 1e-9);
    for (Layer l : ctx.layers) {
      assertTrue(l.state.invariantErrors().isEmpty());
    }
    to.etc.rr.realize.Relax.Realized again = Router.realize(ctx);
    assertTrue(again.violations().isEmpty(), () -> String.valueOf(again.violations()));
    List<double[]> line2 = again.polylines().get(wire);
    double[] a2 = line2.get(0);
    double[] b2 = line2.get(line2.size() - 1);
    assertEquals(0.0, Math.min(Geo.hypot(a2[0] - now[0], a2[1] - now[1]), Geo.hypot(b2[0] - now[0], b2[1] - now[1])), 1e-6);

    // another copy of the maps takes it up from a snapshot
    Context.Snapshot snap = ctx.snapshot();
    List<List<Sites.LogEntry>> logs = new ArrayList<>();
    for (Layer l : ctx.layers) {
      logs.add(List.copyOf(Sites.log(l.pmap)));
    }
    given.conns.put(stub.wireId, new Connection(stub.wireId, stub.netId, stub.src, stub.dst));
    given.restore(snap, logs);
    assertSameAs(everything(ctx, sizes(ctx)), everything(given, sizes(ctx)), "taken up");
    Connection theirs = given.conns.get(stub.wireId);
    assertTrue(Arrays.equals(stub.pieces, theirs.pieces) && Arrays.equals(stub.sites, theirs.sites));
    assertTrue(given.conns.get(wire).dst == via && given.conns.get(wire).parent == stub.wireId);
    for (Layer l : given.layers) {
      Site site = l.pmap.sites.get(via);
      assertTrue(site != null && site.active() && site.net == of.netId);
      assertEquals(0.0, Geo.hypot(site.centre[0] - now[0], site.centre[1] - now[1]), 1e-12);
      assertTrue(l.state.invariantErrors().isEmpty());
    }

    // ripped: the trace and the via are gone, all else is still routed
    for (Context c : List.of(ctx, given)) {
      c.rip(wire);
      assertFalse(c.conns.containsKey(wire));
      assertFalse(c.conns.get(stub.wireId).routed());
      Set<Integer> still = new TreeSet<>();
      for (Connection k : c.conns.values()) {
        if (k.parent == null && k.routed()) {
          still.add(k.wireId);
        }
      }
      assertEquals(routed, still);
      for (Layer l : c.layers) {
        assertFalse(l.pmap.sites.containsKey(via));
        assertFalse(l.state.wirePath.containsKey(wire));
        assertTrue(l.state.invariantErrors().isEmpty());
      }
      assertTrue(Router.realize(c).violations().isEmpty());
    }
  }

  /**
   * {@code Router.penalise} narrows a gate where the wire takes room: one it takes none on (a wire
   * between two pads of its own net, load 0) is passed over even if it is the nearest, since
   * narrowing it moves nothing.
   */
  @Test
  void aGateTheWireTakesNoRoomOnIsNotTheOneNarrowed() {
    Context ctx = routed(PlanBoards.crossingBoard(6));
    int w = -1;
    List<Integer> gates = new ArrayList<>();
    for (Connection c : ctx.conns.values()) {
      if (!c.routed() || c.parent != null || c.layer == null) {
        continue;
      }
      Layer l = ctx.layers.get(c.layer);
      List<Integer> mine = new ArrayList<>();
      for (int g : l.paths.get(c.wireId).gates) {
        if (l.pmap.edgeKind[g] == to.etc.rr.topo.PlanarMap.GATE && l.state.load[g] > 0) {
          mine.add(g);
        }
      }
      if (mine.size() >= 2) {
        w = c.wireId;
        gates = mine;
        break;
      }
    }
    assertTrue(w >= 0, "a wire over two gates");
    Layer layer = ctx.layers.get(ctx.conns.get(w).layer);
    int nearest = gates.get(0);
    double[] at = {layer.pmap.edgeMid[2 * nearest], layer.pmap.edgeMid[2 * nearest + 1]};
    double load = layer.state.load[nearest];
    layer.state.load[nearest] = 0.0; // (as on a gate between two pads of its own net)
    try {
      assertTrue(
          Router.penalise(
              ctx,
              List.of(
                  new to.etc.rr.realize.Drc.Violation(
                      "clearance", new int[] {w}, 0.15, 0.2, at, layer.index))));
      int narrowed = ctx.narrowed.get(0).edge();
      assertNotEquals(nearest, narrowed);
      assertTrue(layer.state.load[narrowed] > 0);
      assertEquals(layer.state.load[narrowed] - 1.0, layer.state.cap[narrowed], 1e-12);
    } finally {
      layer.state.load[nearest] = load;
    }
  }

  /**
   * The diagnosis of a connection that is open with room for it ({@link Diagnosis}): by itself it
   * says only that it fits; if it was taken off for a rule its trace broke ({@link Context#broke},
   * which the router fills in) it says which rule, and the traces it broke it with are what is in
   * its way. A copy of the context knows it too.
   */
  @Test
  void aConnectionTakenOffForARuleSaysWhichRule() {
    Context ctx = routed(PlanBoards.crossingBoard(6));
    List<Integer> whole = new ArrayList<>();
    for (Connection c : ctx.conns.values()) {
      if (c.routed() && c.parent == null) {
        whole.add(c.wireId);
      }
    }
    int w = whole.get(0);
    int other = whole.get(1);
    Set<Integer> open = new HashSet<>(ctx.unrouted);
    ctx.rip(w);
    Diagnosis.Open fits =
        Diagnosis.connections(ctx).stream().filter(o -> o.wire() == w).findFirst().orElseThrow();
    assertEquals(Diagnosis.Cause.FITS, fits.cause());
    assertTrue(fits.blockers().isEmpty());

    ctx.broke.put(
        w,
        new to.etc.rr.realize.Drc.Violation(
            "clearance", new int[] {other, w}, 0.15, 0.2, new double[] {3.5, -2.25}, 0));
    for (Context c : List.of(ctx, ctx.copy())) {
      List<Diagnosis.Open> why = Diagnosis.connections(c);
      assertEquals(open.size() + 1, why.size());
      Diagnosis.Open broke = why.stream().filter(o -> o.wire() == w).findFirst().orElseThrow();
      assertEquals(Diagnosis.Cause.RULE, broke.cause());
      assertEquals("clearance (0.15 mm where 0.2 is asked)", broke.note());
      assertEquals(0, broke.layer()); // (and where)
      assertEquals(3.5, broke.x(), 0.0);
      assertEquals(-2.25, broke.y(), 0.0);
      assertTrue(
          to.etc.rr.cli.Cli.whyNote(broke, c.board).contains("clearance (0.15 mm where 0.2 is asked) on F.Cu at (3.500, -2.250), with a trace of"),
          to.etc.rr.cli.Cli.whyNote(broke, c.board));
      assertEquals(-1, fits.layer());
      assertEquals(
          List.of(new Diagnosis.Blocker(Diagnosis.Kind.WIRE, other, ctx.conns.get(other).netId, "")),
          broke.blockers());
    }
    // T117: a trace too near a pad: the pad the check names is what it is with, not the pad nearest the place
    // (which is the trace's own where it leaves one).
    to.etc.rr.realize.Drc.Violation pad =
        new to.etc.rr.realize.Drc.Violation("clearance", new int[] {w}, 0.15, 0.2, new double[] {3.5, -2.25}, 0);
    Pad far = null;
    for (Pad p : ctx.board.pads) {
      if (p.netId != ctx.conns.get(w).netId
          && (far == null || p.shape.distance(to.etc.rr.geom.Geo.point(3.5, -2.25)) > far.shape.distance(to.etc.rr.geom.Geo.point(3.5, -2.25)))) {
        far = p;
      }
    }
    pad.pad = far;
    ctx.broke.put(w, pad);
    Diagnosis.Open named = Diagnosis.connections(ctx).stream().filter(o -> o.wire() == w).findFirst().orElseThrow();
    assertEquals(List.of(new Diagnosis.Blocker(Diagnosis.Kind.PAD, far.padId, far.netId, far.name)), named.blockers());
    // and too near copper that is no pad (an area, a hole): that, not the pad nearest the place
    to.etc.rr.realize.Drc.Violation area =
        new to.etc.rr.realize.Drc.Violation("clearance", new int[] {w}, 0.15, 0.2, new double[] {3.5, -2.25}, 0);
    area.obstacle = new to.etc.rr.board.Obstacle(to.etc.rr.geom.Geo.polygon(List.of(new double[] {3, -3}, new double[] {4, -3}, new double[] {4, -2.5})), -1, java.util.Set.of(0));
    ctx.broke.put(w, area);
    named = Diagnosis.connections(ctx).stream().filter(o -> o.wire() == w).findFirst().orElseThrow();
    assertEquals(List.of(new Diagnosis.Blocker(Diagnosis.Kind.COPPER, 0, -1, "")), named.blockers());
  }

  /**
   * A wall with two gaps: the upper one has room for one trace of either net, the lower one only
   * for a normal trace. The normal connection has taken the upper gap, which is the wide one's only
   * way. {@code other}: whether the lower gap is there at all.
   */
  static Board twoGaps(boolean other) {
    Board board = Board.rectangle(30, 20, new Rules(0.2, 0.2), null);
    board.pads.add(Pad.circle(0, 12, 13.5, 0.4, 0)); // the normal net, nearer the upper gap
    board.pads.add(Pad.circle(1, 18, 13.5, 0.4, 0));
    board.pads.add(Pad.circle(2, 12, 16.5, 0.4, 1)); // the wide net
    board.pads.add(Pad.circle(3, 18, 16.5, 0.4, 1));
    board.rules.netWidth.put(1, 0.5);
    double[][] walls =
        other
            ? new double[][] {{0, 4.65}, {5.35, 14.5}, {15.5, 20}}
            : new double[][] {{0, 14.5}, {15.5, 20}};
    for (double[] y : walls) {
      board.addKeepout(
          List.of(
              new double[] {14.5, y[0]}, new double[] {15.5, y[0]}, new double[] {15.5, y[1]}, new double[] {14.5, y[1]}),
          null);
    }
    return board;
  }

  /**
   * {@link Ripup#rescue}: a connection that is open because a wire is in its only way gets that
   * way if the wire has another, and the wire takes the other; {@link Ripup#fill}, which only adds,
   * leaves it open. If the wire has no other way, nothing changes, exactly.
   */
  @Test
  void aWireInTheOnlyWayOfAnOpenConnectionGivesWay() {
    for (boolean other : new boolean[] {true, false}) {
      Options options = new Options();
      options.portfolio = 1;
      Context ctx = context(twoGaps(other), options);
      Connection normal = null;
      Connection wide = null;
      for (Connection c : ctx.conns.values()) {
        if (c.netId == 0) {
          normal = c;
        } else {
          wide = c;
        }
      }
      assertTrue(Paths.place(ctx, normal, Paths.find(ctx, normal, Paths.how().hardCap(true)), Paths.how().hardCap(true)));
      assertEquals(0, Ripup.fill(ctx), "the wide one has no way while the normal one is in the gap");
      assertFalse(wide.routed());
      boolean was = Ripup.checkUndo;
      Ripup.checkUndo = true; // (a try that is not kept leaves the board exactly as it was)
      try {
        assertEquals(other ? 1 : 0, Ripup.rescue(ctx, Set.of(), Ripup.RESCUE_SWEEPS));
      } finally {
        Ripup.checkUndo = was;
      }
      assertEquals(other, wide.routed());
      assertTrue(normal.routed());
      for (Layer layer : ctx.layers) {
        assertTrue(layer.state.overflowedGates().isEmpty());
        assertEquals(List.of(), layer.state.invariantErrors());
      }
      // and one that is held is not moved
      if (other) {
        Context held = context(twoGaps(true), options);
        Connection n2 = held.conns.values().stream().filter(c -> c.netId == 0).findFirst().orElseThrow();
        assertTrue(Paths.place(held, n2, Paths.find(held, n2, Paths.how().hardCap(true)), Paths.how().hardCap(true)));
        assertEquals(0, Ripup.rescue(held, Set.of(n2.wireId), Ripup.RESCUE_SWEEPS));
      }
    }
  }

  /**
   * Three balls of one array 1 mm apart and a pad of their net 10 mm off: without the array they
   * are joined ball to ball and once to the pad; as a power net's balls each is joined to the pad
   * (its own way out of the array). Two balls with nothing outside are joined to each other.
   */
  @Test
  void aPowerNetsBallsAreEachJoinedFromOutsideTheirArray() {
    List<Integer> pads = List.of(0, 1, 2, 3);
    Map<Integer, double[]> at =
        Map.of(0, new double[] {0, 0}, 1, new double[] {1, 0}, 2, new double[] {2, 0}, 3, new double[] {1, 10});
    List<Context.PadPair> plain = Context.spanningPairs(pads, at, List.of(), Set.of(), null);
    assertEquals(3, plain.size());
    assertEquals(1, plain.stream().filter(pp -> pp.a() == 3 || pp.b() == 3).count());
    List<Context.PadPair> fed = Context.spanningPairs(pads, at, List.of(), Set.of(), new int[] {0, 0, 0, -1});
    assertEquals(3, fed.size());
    for (Context.PadPair pp : fed) {
      assertTrue(pp.a() == 3 || pp.b() == 3, "a ball joined to a ball");
      assertTrue(pp.dist() < 11.0, "the real length is given");
    }
    List<Context.PadPair> alone =
        Context.spanningPairs(List.of(0, 1), at, List.of(), Set.of(), new int[] {0, 0});
    assertEquals(1, alone.size());
    assertEquals(1.0, alone.get(0).dist(), 1e-9);
  }

  /** Of a BGA's nets, a wide one with balls in the array and a pad outside it is fed so. */
  @Test
  void theWideNetsWithBallsInAnArrayAreTheOnesFedFromOutside() {
    Board board = DogboneTest.bga(8, Set.of());
    // ball 10 and ball 11 onto net 10, which has its pad on the ring round the array too
    for (Pad p : board.pads) {
      if (p.padId == 11) {
        p.netId = 10;
      }
    }
    board.rules.netWidth.put(10, 0.5);
    Map<Integer, Integer> fed = Context.powerBalls(board);
    assertEquals(Map.of(10, 2), fed);
    board.rules.netWidth.remove(10);
    assertTrue(Context.powerBalls(board).isEmpty(), "a net of the default width is not");
  }

  /**
   * A plan whose piece leaves its new via across an edge of another triangle than the one the via
   * goes into is refused, and leaves the context as it was: the same plan with the via where the
   * piece starts goes in. (Glasgow, 2026-12-13: such a piece stopped the variant with "... is not
   * an edge of the site's triangle"; the piece there left a via its plan had made.)
   */
  @Test
  void aPieceThatDoesNotLeaveItsNewViasTriangleIsRefused() {
    Board board = Board.rectangle(20, 10, new Rules(0.2, 0.2), List.of("F.Cu", "B.Cu"));
    board.netNames.put(0, "A");
    board.pads.add(Pad.rect(0, 3, 5, 0.4, 0.4, 0, 0.0, "J1-1", Set.of(0)));
    board.pads.add(Pad.rect(1, 17, 5, 0.4, 0.4, 0, 0.0, "J2-1", Set.of(1)));
    // (small pads of no net along both edges, so the maps' triangles are small)
    int id = 2;
    for (int x = 1; x < 20; x += 2) {
      board.pads.add(Pad.circle(id++, x, 1, 0.2, -1, "T" + id, null, true));
      board.pads.add(Pad.circle(id++, x, 9, 0.2, -1, "B" + id, null, true));
    }
    Context ctx = context(board, new Options());
    ctx.refusals = new ArrayList<>();
    Connection conn = ctx.conns.values().iterator().next();
    int front = conn.src == 0 ? 0 : 1; // the pad on F.Cu is the connection's start
    assertEquals(0, front, "the connection starts at the pad on F.Cu");
    double[] x = {7.3, 3.9};
    double[] y = {12.7, 6.1};
    Layer f = ctx.layers.get(0);
    Layer b = ctx.layers.get(1);
    assertNotEquals(Paths.locate(b.pmap, x[0], x[1]), Paths.locate(b.pmap, y[0], y[1]), "the two points lie in other triangles");
    for (boolean wrong : new boolean[] {true, false}) {
      double[] at = wrong ? x : y;
      // the piece on F.Cu to the via, and the piece on B.Cu from the place y to the other pad
      Search.Found to =
          Search.search(f.pmap, f.state, conn.src, conn.dst,
              Search.options().params(ctx.params).weight(conn.weight).net(conn.netId).reach(true).target(at).through(false));
      Route first = to.reach().routeTo(Paths.locate(f.pmap, at[0], at[1]));
      first.layer = 0;
      int tri = Paths.locate(b.pmap, y[0], y[1]);
      Search.Found from =
          Search.search(b.pmap, b.state, null, conn.dst,
              Search.options().params(ctx.params).weight(conn.weight).net(conn.netId)
                  .seeds(new Search.Seeds(new int[] {tri}, new double[] {0.0}, new double[] {y[0]}, new double[] {y[1]})));
      Route second = from.route();
      second.layer = 1;
      int wires = ctx.nextWire;
      int pads = ctx.nextPad;
      Plan plan = new Plan(List.of(first, second), List.of(Plan.Joint.via(at[0], at[1])), first.cost + second.cost, null);
      boolean in = ctx.commit(conn, plan);
      for (Layer l : ctx.layers) {
        assertEquals(null, l.state.inconsistency(), "the state of layer " + l.index);
      }
      if (wrong) {
        assertFalse(in, "the piece leaves the via at x across an edge of the triangle at y");
        assertEquals("a piece does not leave its new via across an edge of the via's triangle", ctx.refusals.get(0).why());
        assertEquals(wires, ctx.nextWire);
        assertEquals(pads, ctx.nextPad);
        for (Layer l : ctx.layers) {
          assertTrue(l.pmap.sites.values().stream().noneMatch(Site::active), "no via left on layer " + l.index);
        }
      } else {
        assertTrue(in, "with the via where the piece starts, the plan goes in");
      }
    }
  }
  /**
   * What became of the via points one search offers, each committed alone and taken out again:
   * {@code [0]} offered; {@code [1]} refused for a gate between the new via and another site, on
   * the layer the search was on, that holds only the wires that cut that corner, each of the usual
   * weight and none of the via's own net; {@code [2]} refused for anything else; {@code [3]}
   * placed; {@code [4]} placed with a wire of the via's own net in a gate between it and another
   * site.
   */
  private static void tryPoints(Context ctx, Connection of, int pad, int other, Layer layer, Search.Reach seen, Kernel.ViaPoints pts, int[] out) {
    PlanarMap pmap = layer.pmap;
    for (int k = 0; k < pts.x().length; k++) {
      Route r = seen.routeTo(pts.tri()[k]);
      if (r == null) {
        continue;
      }
      r.layer = layer.index;
      int t = pts.tri()[k];
      int[] corners = {pmap.triV[3 * t], pmap.triV[3 * t + 1], pmap.triV[3 * t + 2]};
      int[] cut = {layer.state.corner[3 * t], layer.state.corner[3 * t + 1], layer.state.corner[3 * t + 2]};
      Plan part = Plan.onOneLayer(r);
      List<Plan.Joint> joints = new ArrayList<>(part.joints);
      joints.add(Plan.Joint.via(pts.x()[k], pts.y()[k]));
      int id = ctx.nextWire;
      Connection made = new Connection(id, of.netId, pad, other);
      made.weight = of.weight;
      ctx.nextWire = id + 1;
      ctx.refusals = new ArrayList<>();
      ctx.record();
      boolean placed = ctx.commit(made, new Plan(part.routes, joints, r.cost, null));
      boolean own = false;
      if (placed) {
        Site st = pmap.sites.get(made.sites[0]);
        for (int e : st.spokes) {
          Site a = pmap.siteOfVertex.get(pmap.edgeV[2 * e]);
          Site b = pmap.siteOfVertex.get(pmap.edgeV[2 * e + 1]);
          if (a != null && b != null) {
            for (int w : layer.state.gateOrder.get(e).toArray()) {
              own |= w < id && ctx.conns.get(w).netId == of.netId;
            }
          }
        }
      }
      ctx.undo();
      ctx.nextWire = id;
      List<Context.Refusal> said = ctx.refusals;
      ctx.refusals = null;
      out[0]++;
      if (placed) {
        out[3]++;
        out[4] += own ? 1 : 0;
        continue;
      }
      boolean between = false;
      for (Context.Refusal why : said) {
        if (!why.why().equals("no room beside the via") || why.layer() != layer.index) {
          continue;
        }
        int c = corners[0] == why.vertex() ? 0 : corners[1] == why.vertex() ? 1 : corners[2] == why.vertex() ? 2 : -1;
        boolean plain = c >= 0 && pmap.siteOfVertex.get(why.vertex()) != null && why.wires().length == cut[c];
        for (int w : why.wires()) {
          plain &= w < id && ctx.conns.get(w).weight == 1.0 && ctx.conns.get(w).netId != of.netId;
        }
        between |= plain;
      }
      out[between ? 1 : 2]++;
    }
  }

  /**
   * The via points every pad of the routed connections reaches, as {@code Paths.viaPoints} asks for
   * them without the other sites' keep-off ({@code without}) and with it ({@code with}), and those
   * the keep-off takes away ({@code taken}), each tried by {@link #tryPoints}. {@code lifted}: the
   * connection's own trace is taken out first, so that no wire of the via's own net is about.
   */
  private static void offered(Context routed, boolean lifted, int[] without, int[] with, int[] taken) {
    Rules rules = routed.board.rules;
    List<Integer> tops = new ArrayList<>();
    for (Connection c : routed.conns.values()) {
      if (c.parent == null && c.routed()) {
        tops.add(c.wireId);
      }
    }
    tops.sort(Integer::compare);
    for (int top : tops) {
      Context ctx = routed.copy();
      Connection of = ctx.conns.get(top);
      int[] ends = {of.src, of.dst};
      if (lifted) {
        ctx.rip(top);
      }
      for (int end = 0; end < 2; end++) {
        int pad = ends[end];
        int other = ends[1 - end];
        double[] goal = ctx.padCentre(other);
        double[][] vias = Paths.taken(ctx, List.of());
        for (Layer layer : ctx.layers) {
          if (!layer.pmap.padEdges.containsKey(pad)) {
            continue;
          }
          Search.Found f =
              Search.search(
                  layer.pmap,
                  layer.state,
                  pad,
                  other,
                  Search.options().params(ctx.params).weight(of.weight).net(of.netId).reach(true).target(goal).through(false).hardCap(true));
          Search.Reach seen = f.reach();
          if (seen == null) {
            continue;
          }
          PlanarMap pmap = layer.pmap;
          Legal legal = ctx.legal(of.netId);
          Kernel.ViaPoints[] pts = new Kernel.ViaPoints[2];
          for (int v = 0; v < 2; v++) { // (as Paths.viaPoints asks: without the sites' keep-off, and with it)
            pts[v] =
                Kernel.viaPoints(
                    seen.tris, seen.cost, seen.tris.length, 0.0, Double.POSITIVE_INFINITY, goal[0], goal[1], 1.0,
                    pmap.triV, pmap.vx, pmap.vy, layer.state.corner, pmap.pitch, Sites.keepOff(rules, of.netId),
                    Sites.MIN_ROOM * Sites.SITE_RADIUS, legal.grid, legal.nx, legal.ny, legal.x0, legal.y0, Legal.GRID,
                    vias[0], vias[1], vias.length > 2 ? vias[2] : null,
                    (rules.viaDiameter(of.netId) + rules.largestVia()) / 2.0 + rules.widestAny() + 0.02,
                    v == 0 ? null : Sites.vertexKeep(pmap));
          }
          tryPoints(ctx, of, pad, other, layer, seen, pts[0], without);
          tryPoints(ctx, of, pad, other, layer, seen, pts[1], with);
          Set<List<Double>> kept = new HashSet<>();
          for (int k = 0; k < pts[1].x().length; k++) {
            kept.add(List.of(pts[1].x()[k], pts[1].y()[k]));
          }
          List<Integer> gone = new ArrayList<>();
          for (int k = 0; k < pts[0].x().length; k++) {
            if (!kept.contains(List.of(pts[0].x()[k], pts[0].y()[k]))) {
              gone.add(k);
            }
          }
          assertEquals(pts[0].x().length - pts[1].x().length, gone.size(), "the keep-off only takes points away");
          double[] gx = new double[gone.size()];
          double[] gy = new double[gone.size()];
          double[] gc = new double[gone.size()];
          int[] gt = new int[gone.size()];
          for (int k = 0; k < gone.size(); k++) {
            gx[k] = pts[0].x()[gone.get(k)];
            gy[k] = pts[0].y()[gone.get(k)];
            gc[k] = pts[0].cost()[gone.get(k)];
            gt[k] = pts[0].tri()[gone.get(k)];
          }
          tryPoints(ctx, of, pad, other, layer, seen, new Kernel.ViaPoints(gx, gy, gc, gt), taken);
        }
      }
    }
  }

  /**
   * A via the search offers beside another site is not refused, when it is placed, for the gate
   * between the two: the search takes the other site's keep-off from the room at that corner
   * ({@code Sites.vertexKeep}, the switch {@code we.x.viaKeeps}), as the gate's capacity does.
   * Without it the search offers points that the commit refuses for exactly that gate, with nothing
   * in it but the wires the search counted at the corner. What the keep-off takes away the commit
   * refuses as well, but for one kind: the search counts every wire that cuts a corner, the gate's
   * load leaves out a wire of the via's own net beside it, so with the net's own trace about a
   * point can be taken away that would have been placed. With that trace lifted there is none.
   */
  @Test
  void aViaOfferedBesideAnotherSiteIsNotRefusedForTheGateBetweenThem() {
    Context routed = routed(PlanBoards.crossingBoard(6));
    int sites = 0;
    for (Layer l : routed.layers) {
      sites += new HashSet<>(l.pmap.siteOfVertex.values()).size();
    }
    assertTrue(sites >= 4, "the routed board has vias");
    for (boolean lifted : new boolean[] {false, true}) {
      int[] without = new int[5];
      int[] with = new int[5];
      int[] taken = new int[5];
      offered(routed, lifted, without, with, taken);
      assertTrue(without[1] > 0, "without the keep-off, points are refused for the gate between the two sites: " + without[1]);
      assertEquals(0, with[1], "with it, none is");
      assertEquals(without[0] - with[0], taken[0]);
      assertEquals(without[1], taken[1], "all of those are among what the keep-off takes away");
      assertEquals(taken[4], taken[3], "taken away and yet placed: only with a wire of the via's own net in the gate");
      if (lifted) {
        assertEquals(0, taken[3], "and with no such wire about, every point taken away is one the commit refuses");
      }
    }
    if (Paths.X_VIA_KEEPS) { // (the finder itself, once the switch is on)
      int[] with = new int[5];
      Context ctx = routed.copy();
      for (Connection of : new ArrayList<>(ctx.conns.values())) {
        if (of.parent != null || !of.routed()) {
          continue;
        }
        double[][] vias = Paths.taken(ctx, List.of());
        for (Layer layer : ctx.layers) {
          if (!layer.pmap.padEdges.containsKey(of.src)) {
            continue;
          }
          double[] goal = ctx.padCentre(of.dst);
          Search.Reach seen =
              Search.search(
                      layer.pmap,
                      layer.state,
                      of.src,
                      of.dst,
                      Search.options().params(ctx.params).weight(of.weight).net(of.netId).reach(true).target(goal).through(false).hardCap(true))
                  .reach();
          Paths.Points pts = seen == null ? null : Paths.viaPoints(ctx, of.netId, layer.index, seen, goal, Double.POSITIVE_INFINITY, vias, 0.0, 1.0);
          if (pts != null) {
            tryPoints(ctx, of, of.src, of.dst, layer, seen, new Kernel.ViaPoints(pts.x(), pts.y(), pts.cost(), pts.tri()), with);
          }
        }
      }
      assertTrue(with[0] > 0);
      assertEquals(0, with[1], "the finder offers no point that is refused for the gate between the two sites");
    }
  }

}
