package to.etc.weaveengine.bench;

import com.google.gson.GsonBuilder;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import to.etc.weaveengine.Router;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Component;
import to.etc.weaveengine.board.Obstacle;
import to.etc.weaveengine.board.Pad;
import to.etc.weaveengine.board.Pour;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.plan.Dogbone;
import to.etc.weaveengine.plan.Fanout;

/** Scratch: the board as the router sees it before routing, and the dog-bones at some depths. */
public final class DumpPlan {
  public static void main(String[] argv) throws Exception {
    String out = argv[0];
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(argv[1], "--quiet")), new PrintStream(System.out));
    Board board = Router.neck(p.design().board).board();
    Map<String, Object> d = new LinkedHashMap<>();
    d.put("layers", board.layers);
    d.put("outline", board.outline.toText());
    d.put("net_names", board.netNames);
    d.put("plane_nets", board.planeNets);
    d.put("routed_nets", board.nets().keySet());
    d.put("clearance", board.rules.clearance);
    d.put("trace_width", board.rules.traceWidth);
    d.put("via_diameter", board.rules.viaDiameter);
    List<Object> pads = new ArrayList<>();
    for (Pad q : board.pads) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", q.padId);
      m.put("name", q.name);
      m.put("net", q.netId);
      m.put("c", q.centre());
      m.put("layers", q.layers);
      m.put("via", q.isVia);
      m.put("wkt", q.shape.toText());
      pads.add(m);
    }
    d.put("pads", pads);
    List<Object> pours = new ArrayList<>();
    for (Pour q : board.pours) {
      pours.add(Map.of("net", q.net(), "layer", q.layer(), "wkt", q.outline().toText()));
    }
    d.put("pours", pours);
    List<Object> obs = new ArrayList<>();
    for (Obstacle o : board.obstacles) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("net", o.netId);
      m.put("layers", o.layers);
      m.put("copper", o.copper);
      m.put("wkt", o.shape.toText());
      obs.add(m);
    }
    d.put("obstacles", obs);
    List<Object> comps = new ArrayList<>();
    for (Component c : board.components) {
      comps.add(Map.of("ref", c.reference, "pads", c.pads, "x", c.x, "y", c.y));
    }
    d.put("components", comps);
    List<Integer> lonely = new ArrayList<>();
    for (Pad q : Fanout.lonely(board)) {
      lonely.add(q.padId);
    }
    d.put("lonely", lonely);
    Map<String, Object> depths = new LinkedHashMap<>();
    for (int k = 2; k < argv.length; k++) {
      int depth = Integer.parseInt(argv[k]);
      Dogbone.Result r = Dogbone.place(board, depth);
      List<Object> bones = new ArrayList<>();
      Map<Integer, Pad> byId = new LinkedHashMap<>();
      for (Pad q : r.board().pads) {
        byId.put(q.padId, q);
      }
      for (Dogbone.Bone b : r.bones()) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ball", b.ball());
        m.put("via", b.via());
        m.put("net", b.net());
        m.put("at", byId.get(b.via()).centre());
        bones.add(m);
      }
      List<Integer> left = new ArrayList<>();
      for (Pad q : Fanout.lonely(r.board())) {
        left.add(q.padId);
      }
      depths.put(String.valueOf(depth), Map.of("said", r.said(), "bones", bones, "lonely", left));
      System.out.println("depth " + depth + ": " + r.said() + "; lonely after " + left.size());
    }
    d.put("depths", depths);
    Files.writeString(Path.of(out), new GsonBuilder().serializeSpecialFloatingPointValues().create().toJson(d));
    System.out.println("lonely before dog-bones " + lonely.size() + ", pads " + board.pads.size());
  }
}
