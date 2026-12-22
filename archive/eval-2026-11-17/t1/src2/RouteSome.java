package to.etc.weaveengine.bench;

import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import to.etc.weaveengine.Router;
import to.etc.weaveengine.RoutingResult;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Pad;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.io.Check;
import to.etc.weaveengine.io.Ses;
import to.etc.weaveengine.plan.Connection;

/** Scratch: routes only the nets named in a file (one per line); the other pads lose their net. */
public final class RouteSome {
  public static void main(String[] argv) throws Exception {
    String ses = argv[0];
    Set<String> keep = new HashSet<>(Files.readAllLines(Path.of(argv[1])));
    List<String> cli = new ArrayList<>(List.of(argv).subList(2, argv.length));
    cli.add("--quiet");
    Cli.Args args = Cli.parse(cli);
    Cli.Prepared p = Cli.prepare(args, new PrintStream(System.out));
    Board board = p.design().board;
    Map<Integer, String> names = board.netNames;
    int kept = 0;
    for (Pad q : board.pads) {
      if (q.netId >= 0 && !board.planeNets.contains(q.netId) && !keep.contains(names.get(q.netId))) {
        q.netId = -1;
      } else if (q.netId >= 0 && !board.planeNets.contains(q.netId)) {
        kept++;
      }
    }
    System.out.println("pads kept on a routed net: " + kept);
    p.options().fanout = Boolean.getBoolean("fanout"); // (-Dfanout=true: plane vias too)
    p.options().rescue = !"false".equals(System.getProperty("rescue")); // (-Drescue=false: no give-way pass)
    Map<String, Number> costs = new HashMap<>(); // (-Dcost=name=value,name=value: cost parameters by name)
    for (String nv : System.getProperty("cost", "").split(",")) {
      if (nv.contains("=")) {
        costs.put(nv.split("=")[0], Double.parseDouble(nv.split("=")[1]));
      }
    }
    RoutingResult r = Router.routeBoard(board, Router.args().options(p.options()).seed(args.seed).workers(args.workers).overrides(costs));
    Ses.writeSes(p.design(), r, ses, true);
    System.out.println(r.stats.routed + "/" + r.stats.connections + " routed, " + r.stats.vias + " vias, dog-bones: " + r.stats.dogboned + ", necked: " + r.stats.necked + ", " + r.stats.timeTotal + " s");
    System.out.println("branched: " + r.stats.branched);
    System.out.println("stitched: " + r.stats.stitched);
    for (Router.Raced x : r.stats.race) {
      System.out.println("  variant " + x.variant() + ": open " + x.key().open() + ", violations " + x.key().violations() + ", vias " + x.key().vias());
      // the stage log: the main negotiation's rounds, why it stopped, its best, and the open after each stage
      int neg = 0; String stop = ""; int best = Integer.MAX_VALUE, bestAt = -1; StringBuilder curve = new StringBuilder(); StringBuilder st = new StringBuilder();
      boolean main = true;
      for (String s : x.stages()) {
        if (s.startsWith("round") && main) {
          String[] f = s.split(" ");
          int key = Integer.parseInt(f[9]);
          if (neg % 5 == 0) curve.append(key).append(' ');
          if (key < best) { best = key; bestAt = neg; }
          if (s.contains("(stop")) stop = s.substring(s.indexOf("(stop") + 7, s.length() - 1);
          neg++;
        } else if (s.startsWith("gate ")) {
          if (main) System.out.println("    " + s);
        } else if (s.startsWith(" ") || s.startsWith("replay") || s.startsWith("cut ")) {
          System.out.println("      " + s);
        } else if (!s.startsWith("round")) {
          if (s.startsWith("negotiated")) main = false;
          String[] f = s.split(" ");
          if (f.length > 2) {
            st.append(f[0]).append('=').append(f[2]).append(' ');
          }
          System.out.println("      " + s);
        }
      }
      System.out.println("    negotiation " + neg + " rounds, stop " + stop + ", best key " + best + " at " + bestAt + "; key every 5: " + curve);
      System.out.println("    stages: " + st);
    }
    Map<Integer, Pad> pads = new HashMap<>();
    for (Pad q : r.board.pads) {
      pads.put(q.padId, q);
    }
    Map<Integer, to.etc.weaveengine.plan.Diagnosis.Open> whyOf = new HashMap<>();
    for (var o : r.why) {
      if (!o.planePad()) {
        whyOf.put(o.wire(), o);
      }
    }
    for (int w : r.unrouted) {
      Connection c = r.connections.get(w);
      System.out.println("  unrouted: " + names.get(c.netId) + ": " + name(pads, c.src) + " -> " + name(pads, c.dst)
          + (whyOf.containsKey(w) ? ": " + Cli.whyNote(whyOf.get(w), r.board) : ""));
      if (Boolean.getBoolean("tight") && whyOf.containsKey(w)) { // (-Dtight=true: the gates with no room for it)
        for (var t : whyOf.get(w).tight()) {
          System.out.println(String.format("      tight L%d (%.3f %.3f) room %.3f need %.3f lost %.3f a %s b %s wires %s", t.layer(), t.x(), t.y(), t.room(), t.need(), t.lost(), t.a() == null ? "-" : t.a().kind() + " " + t.a().name() + " " + r.board.netNames.get(t.a().net()), t.b() == null ? "-" : t.b().kind() + " " + t.b().name() + " " + r.board.netNames.get(t.b().net()), t.wires()));
        }
      }
    }
    String list = System.getProperty("list"); // (-Dlist=NET: every connection of that net)
    if (list != null) {
      for (var e : new java.util.TreeMap<>(r.connections).entrySet()) {
        Connection c = e.getValue();
        if (!list.equals(names.get(c.netId)) || c.parent != null) {
          continue;
        }
        StringBuilder b = new StringBuilder("  conn " + e.getKey() + ": " + name(pads, c.src) + " -> " + name(pads, c.dst)
            + (r.unrouted.contains(e.getKey()) ? " OPEN" : "") + " layer " + c.layer + " pieces " + java.util.Arrays.toString(c.pieces));
        for (int w : c.pieces.length > 0 ? c.pieces : new int[] {e.getKey()}) {
          Connection pc = r.connections.get(w);
          List<double[]> line = r.polylines.get(w);
          b.append("\n      wire " + w + " " + name(pads, pc.src) + " -> " + name(pads, pc.dst) + " L" + pc.layer
              + (line == null ? " (no line)" : String.format(" %.2f,%.2f -> %.2f,%.2f", line.get(0)[0], -line.get(0)[1], line.get(line.size() - 1)[0], -line.get(line.size() - 1)[1])));
        }
        System.out.println(b);
      }
    }
    for (String line : Cli.escapeNotes(r)) {
      System.out.println("  " + line);
    }
    for (var o : r.why) {
      if (o.planePad()) {
        System.out.println("  no plane: " + name(pads, o.src()) + " (" + names.get(o.net()) + "): " + Cli.whyNote(o, r.board));
      }
    }
    String round = System.getProperty("round"); // (-Dround=U1-K10: the gates round the via or pad that stands for it)
    if (round != null) {
      for (Pad q : r.board.pads) {
        if (!q.name.equals(round)) {
          continue;
        }
        int id = q.boned >= 0 ? q.boned : q.padId;
        Connection c0 = null;
        for (Connection c : r.connections.values()) {
          if (c.parent == null && (c.src == id || c.dst == id)) {
            c0 = c;
          }
        }
        System.out.println("round " + round + ": pad " + id + " conn " + (c0 == null ? "-" : c0.wireId + " weight " + c0.weight + " net " + names.get(c0.netId)));
        for (to.etc.weaveengine.plan.Layer layer : r.layers) {
          to.etc.weaveengine.topo.PlanarMap m = layer.pmap;
          List<Integer> es = m.padEdges.get(id);
          if (es == null) {
            continue;
          }
          Set<Integer> ring = new HashSet<>();
          for (int e : es) {
            ring.add(m.edgeV[2 * e]);
            ring.add(m.edgeV[2 * e + 1]);
          }
          int[] vn = m.vertexNets();
          for (int e = 0; e < m.numEdges; e++) {
            if (m.edgeKind[e] != to.etc.weaveengine.topo.PlanarMap.GATE) {
              continue;
            }
            int u = m.edgeV[2 * e];
            int v = m.edgeV[2 * e + 1];
            if (ring.contains(u) == ring.contains(v)) {
              continue;
            }
            int o = ring.contains(u) ? v : u;
            System.out.println(String.format("  L%d g%d (%.3f %.3f)-(%.3f %.3f) len %.3f width %.4f cap %.3f load %.3f on %.3f fits %s other end net %s wires %s",
                layer.index, e, m.vx[u], m.vy[u], m.vx[v], m.vy[v], m.edgeLen[e], m.edgeWidth[e], layer.state.cap[e], layer.state.load[e],
                c0 == null ? -1.0 : layer.state.on(e, c0.weight, c0.netId), c0 == null ? "-" : layer.state.fits(e, c0.weight, c0.netId),
                vn[o] < 0 ? "-" : names.get(vn[o]), layer.state.gateOrder.get(e)));
          }
        }
      }
    }
    System.out.println("  what is open, by the part in its way:");
    for (String line : Cli.whyNotes(r.why, r.board)) {
      System.out.println("    " + line);
    }
    Check.Measured m = Check.measure(p.design(), ses);
    System.out.println("measured ok: " + m.ok());
    System.out.println("vias in a no-via area: " + m.viasInKeepout + ", via holes apart at least " + m.holeToHole + " (rule " + m.requiredHoles + ")");
    if (p.options().fanout) {
      System.out.println("fanout vias " + r.stats.fanout + ", plane pads left " + r.stats.planeLeft.size() + ", stubs " + r.wireCap.size());
      System.out.println("wrong width: " + m.wrongWidth);
      for (int n : board.planeNets) {
        System.out.println("  widths of " + names.get(n) + ": " + m.widths.get(names.get(n)));
      }
    }
  }

  static String name(Map<Integer, Pad> pads, int id) {
    Pad q = pads.get(id);
    return q == null ? "pad " + id : q.boneOf >= 0 && pads.containsKey(q.boneOf) ? pads.get(q.boneOf).name : q.name;
  }
}
