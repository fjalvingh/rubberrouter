package to.etc.weaveengine;

import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Pad;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.plan.Connection;
import to.etc.weaveengine.plan.Context;
import to.etc.weaveengine.plan.Dogbone;
import to.etc.weaveengine.plan.Layer;
import to.etc.weaveengine.plan.Options;
import to.etc.weaveengine.plan.Paths;
import to.etc.weaveengine.plan.Plan;
import to.etc.weaveengine.topo.CostParams;

/**
 * Scratch: one pass (the plain variant) with the state of the connections at U1's rings printed at
 * every progress report. usage: Phases REF NETS|- board.dsn [options]
 */
public final class Phases {
  static final List<String> ROWS =
      List.of("A B C D E F G H J K L M N P R T U V W Y AA AB".split(" "));

  static int ring(String ball) {
    if (!ball.matches("[A-Z]+[0-9]+")) {
      return 99;
    }
    int k = 0;
    while (k < ball.length() && Character.isLetter(ball.charAt(k))) {
      k++;
    }
    int r = ROWS.indexOf(ball.substring(0, k)) + 1;
    int c = Integer.parseInt(ball.substring(k));
    return Math.min(Math.min(r, c), Math.min(23 - r, 23 - c));
  }

  static Context ctx;
  static Map<Integer, String> group = new HashMap<>();
  static Map<Integer, String> label = new HashMap<>();
  static String last = "";
  static long t0;
  static List<Integer> gates = new ArrayList<>();

  public static void main(String[] argv) throws Exception {
    String ref = argv[0] + "-";
    List<String> cli = new ArrayList<>(List.of(argv).subList(2, argv.length));
    cli.add("--quiet");
    Cli.Args args = Cli.parse(cli);
    Cli.Prepared p = Cli.prepare(args, new PrintStream(System.out));
    Board board = p.design().board;
    if (!argv[1].equals("-")) {
      Set<String> keep = new HashSet<>(Files.readAllLines(Path.of(argv[1])));
      for (Pad q : board.pads) {
        if (q.netId >= 0 && !board.planeNets.contains(q.netId) && !keep.contains(board.netNames.get(q.netId))) {
          q.netId = -1;
        }
      }
    }
    Options options = p.options();
    Integer workers = args.workers;
    Router.Args a = Router.args();
    if (options.narrow) {
      board = Router.neck(board).board();
    }
    if (options.dogbone && options.vias) {
      board = Dogbone.place(board, options.dogboneDepth).board();
    }
    List<Layer> layers = Router.layers(board, workers, a.maps);
    Context.Decomposed d = Context.decompose(board, layers);
    if (options.narrow && !d.buried().isEmpty()) {
      Router.Reached r = Router.reach(board, layers, d.buried(), workers, a.maps);
      board = r.board();
      layers = r.layers();
      if (!r.narrowed().isEmpty()) {
        d = Context.decompose(board, layers);
      }
    }
    CostParams params = CostParams.forMap(layers.get(0).pmap, a.overrides);
    if (Integer.getInteger("rounds") != null) {
      params.set("maxRounds", Integer.getInteger("rounds")); // (a short negotiation, to get to the clean-up)
    }
    if (System.getProperty("window") != null) {
      params.set("window", Double.parseDouble(System.getProperty("window")));
    }
    Map<Integer, Pad> pads = new HashMap<>();
    for (Pad q : board.pads) {
      pads.put(q.padId, q);
    }
    ctx = new Context(board, layers, d.pairs(), params, options, args.seed, workers, Phases::said, null);
    for (Connection c : ctx.conns.values()) {
      if (c.parent != null) {
        continue;
      }
      int least = 99;
      String names = "";
      for (int id : new int[] {c.src, c.dst}) {
        Pad q = pads.get(id);
        if (q != null && q.boneOf >= 0 && pads.containsKey(q.boneOf)) {
          q = pads.get(q.boneOf);
        }
        String n = q == null ? "pad" + id : q.name;
        names += (names.isEmpty() ? "" : " -> ") + n;
        if (n.startsWith(ref)) {
          least = Math.min(least, ring(n.substring(ref.length())));
        }
      }
      group.put(c.wireId, least == 99 ? "other" : least <= 2 ? "ring" + least : "deeper");
      label.put(c.wireId, board.netNames.get(c.netId) + ": " + names);
    }
    // The gates of the front layer between two balls of the outer ring.
    var m = layers.get(0).pmap;
    Map<Integer, Integer> outer = new HashMap<>();
    for (Pad q : board.pads) {
      if (q.name.startsWith(ref) && !q.isVia && ring(q.name.substring(ref.length())) == 1 && m.padObs.containsKey(q.padId)) {
        outer.put(m.padObs.get(q.padId), q.padId);
      }
    }
    for (int e = 0; e < m.numEdges; e++) {
      Integer x = outer.get(m.vObs[m.edgeV[2 * e]]);
      Integer y = outer.get(m.vObs[m.edgeV[2 * e + 1]]);
      if (x != null && y != null && !x.equals(y)) {
        gates.add(e);
      }
    }
    t0 = System.nanoTime();
    System.out.println("connections " + group.size() + ", buried " + d.buried().size());
    state("start");
    var got = Router.routeOnce(ctx, a.drcRounds, a.dropViolators);
    state("end");
    System.out.println("violations " + got.violations().size());
    // Why the open ones are open, as the map stands at the end.
    for (int w : new java.util.TreeSet<>(ctx.unrouted)) {
      Connection c = ctx.conns.get(w);
      if (c == null || c.parent != null) {
        continue;
      }
      String g = group.getOrDefault(w, "?");
      Plan plain = null;
      Plan relaxed = null;
      String err = "";
      try {
        plain = Paths.find(ctx, c);
        relaxed = Paths.find(ctx, c, Paths.how().mode("relaxed"));
      } catch (RuntimeException e) {
        err = " " + e;
      }
      Map<String, Integer> by = new TreeMap<>();
      if (relaxed != null) {
        for (int b : relaxed.blocking()) {
          Connection bc = ctx.conns.get(b);
          by.merge(bc == null ? "?" : ctx.board.netNames.get(bc.netId), 1, Integer::sum);
        }
      }
      System.out.println("  open " + g + " [" + label.get(w) + "] dead " + c.dead + " fails " + c.fails
          + " plain " + (plain != null) + " relaxed " + (relaxed == null ? "none" : "blocked by " + by) + err);
    }
  }

  static void said(String phase, double done, double total) {
    String key = phase.equals("rip-up") ? phase + " round " + ctx.rounds : phase;
    if (phase.equals("commit") && done < total && ((int) done) % 200 != 0) {
      return;
    }
    if (key.equals(last) && !phase.equals("commit")) {
      return;
    }
    last = key;
    state(key + (phase.equals("commit") ? " " + (int) done + "/" + (int) total : ""));
    if (phase.equals("refinement")) {
      why();
      if (Boolean.getBoolean("stop")) {
        System.exit(0);
      }
    }
  }

  /**
   * For each open connection of ring 2: whether a route exists with no gate over-full, and on the
   * cheapest route that may share gates, which gates have no room for it, how far from the part's
   * middle, and whose wires fill them.
   */
  static void why() {
    double cx = 150.0;
    double cy = -148.0;
    int hardOk = 0;
    int n = 0;
    for (int w : new java.util.TreeSet<>(ctx.unrouted)) {
      Connection c = ctx.conns.get(w);
      if (c == null || c.parent != null || !"ring2".equals(group.get(w))) {
        continue;
      }
      n++;
      Plan hard = Paths.find(ctx, c, Paths.how().hardCap(true));
      Plan soft = Paths.find(ctx, c);
      hardOk += hard != null ? 1 : 0;
      StringBuilder s = new StringBuilder("  why [" + label.get(w) + "] weight " + String.format("%.2f", c.weight) + " hard " + (hard != null) + " soft " + (soft != null));
      if (soft != null) {
        s.append(" vias ").append(soft.vias().size()).append(" length ").append(String.format("%.0f", soft.length())).append(" air ").append(String.format("%.0f", c.airLen)).append("; full:");
        int shown = 0;
        for (var r : soft.routes) {
          Layer l = ctx.layers.get(r.layer);
          for (int e : r.gates()) {
            if (l.state.fits(e, c.weight, c.netId)) {
              continue;
            }
            double x = (l.pmap.vx[l.pmap.edgeV[2 * e]] + l.pmap.vx[l.pmap.edgeV[2 * e + 1]]) / 2.0;
            double y = (l.pmap.vy[l.pmap.edgeV[2 * e]] + l.pmap.vy[l.pmap.edgeV[2 * e + 1]]) / 2.0;
            java.util.Set<String> nets = new java.util.TreeSet<>();
            for (int o : l.state.gateOrder.get(e).toArray()) {
              nets.add(ctx.board.netNames.get(ctx.conns.get(o).netId));
            }
            if (shown++ < 8) {
              s.append(String.format(" %s(%.1f,%.1f d%.1f cap %.0f load %.1f %s)", l.name, x, -y, Math.hypot(x - cx, y - cy), l.state.cap[e], l.state.load[e], nets));
            }
          }
        }
        s.append(" [").append(shown).append(" full gates]");
      }
      System.out.println(s);
    }
    System.out.println("  ring2 open " + n + ", with a route under the hard cap " + hardOk);
    System.out.flush();
  }

  static void state(String at) {
    Map<String, int[]> n = new LinkedHashMap<>();
    for (String g : List.of("ring1", "ring2", "deeper", "other")) {
      n.put(g, new int[4]);
    }
    for (var e : group.entrySet()) {
      Connection c = ctx.conns.get(e.getKey());
      int[] v = n.get(e.getValue());
      v[0]++;
      if (c.routed()) {
        v[1]++;
      } else {
        if (c.dead) {
          v[2]++;
        }
        if (c.fails > 0) {
          v[3]++;
        }
      }
    }
    StringBuilder s = new StringBuilder(String.format("%7.0fs %-28s", (System.nanoTime() - t0) / 1e9, at));
    for (var e : n.entrySet()) {
      int[] v = e.getValue();
      s.append(String.format(" | %s %d/%d dead %d failed %d", e.getKey(), v[1], v[0], v[2], v[3]));
    }
    var st = ctx.layers.get(0).state;
    int room = 0;
    int used = 0;
    int over = 0;
    for (int e : gates) {
      room += st.cap[e] >= 1.0 ? 1 : 0;
      used += st.usage(e) > 0 ? 1 : 0;
      over += st.load[e] > st.cap[e] + 1e-9 ? 1 : 0;
    }
    int all = 0;
    for (Layer l : ctx.layers) {
      all += l.state.overflowedGates().size();
    }
    s.append(String.format(" | outer gates %d: room %d used %d over %d | over-full gates %d, open %d", gates.size(), room, used, over, all, ctx.unrouted.size()));
    double drift = 0.0; // (a load kept by adding and taking off against the load counted afresh)
    for (Layer l : ctx.layers) {
      for (int e = 0; e < l.pmap.numEdges; e++) {
        drift = Math.max(drift, Math.abs(l.state.load[e] - l.state.tally(e)));
      }
    }
    s.append(String.format(", load drift %.1e", drift));
    System.out.println(s);
    System.out.flush();
  }
}
