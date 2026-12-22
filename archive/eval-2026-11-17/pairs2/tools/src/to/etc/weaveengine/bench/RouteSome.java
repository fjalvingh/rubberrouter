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
    if (Boolean.getBoolean("clean")) { // (-Dclean=true: the classes of the nets left out go too)
      Set<Integer> have = new HashSet<>();
      for (Pad q : board.pads) {
        if (q.netId >= 0 && !board.planeNets.contains(q.netId)) {
          have.add(q.netId);
        }
      }
      System.out.println("base clearance " + board.rules.baseClearance() + " width " + board.rules.baseWidth());
      board.rules.netClearance.keySet().retainAll(have);
      board.rules.netWidth.keySet().retainAll(have);
      System.out.println("base clearance " + board.rules.baseClearance() + " width " + board.rules.baseWidth() + " default " + board.rules.clearance + " " + board.rules.traceWidth);
    }
    p.options().fanout = Boolean.getBoolean("fanout"); // (-Dfanout=true: plane vias too)
    p.options().rescue = !"false".equals(System.getProperty("rescue")); // (-Drescue=false: no give-way pass)
    RoutingResult r = Router.routeBoard(board, Router.args().options(p.options()).seed(args.seed).workers(args.workers));
    Ses.writeSes(p.design(), r, ses, true);
    System.out.println(r.stats.routed + "/" + r.stats.connections + " routed, " + r.stats.vias + " vias, dog-bones: " + r.stats.dogboned + ", necked: " + r.stats.necked + ", " + r.stats.timeTotal + " s");
    for (Router.Raced x : r.stats.race) {
      System.out.println("  variant " + x.variant() + ": open " + x.key().open() + ", violations " + x.key().violations() + ", vias " + x.key().vias());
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
    }
    for (var pr : r.pairs) {
      System.out.println("  pair " + Cli.pairNote(pr, r.board));
    }
    for (var o : r.why) {
      if (o.planePad()) {
        System.out.println("  no plane: " + name(pads, o.src()) + " (" + names.get(o.net()) + "): " + Cli.whyNote(o, r.board));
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
