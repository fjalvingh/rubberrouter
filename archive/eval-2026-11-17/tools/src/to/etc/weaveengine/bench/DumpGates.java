package to.etc.weaveengine.bench;

import com.google.gson.GsonBuilder;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import to.etc.weaveengine.Router;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Component;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.plan.Dogbone;
import to.etc.weaveengine.topo.PlanarMap;

/** Scratch: the gates of a layer's map between the pads of one part (width, capacity). */
public final class DumpGates {
  public static void main(String[] argv) throws Exception {
    String out = argv[0];
    String ref = argv[2];
    int depth = Integer.parseInt(argv[3]);
    int layer = Integer.parseInt(argv[4]);
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(argv[1], "--quiet")), new PrintStream(System.out));
    Board board = Router.neck(p.design().board).board();
    if (depth > 0) {
      board = Dogbone.place(board, depth).board();
    }
    long t0 = System.nanoTime();
    PlanarMap m = PlanarMap.build(board, layer);
    System.out.println("map: " + m.numTriangles + " triangles, " + (System.nanoTime() - t0) / 1e9 + " s, pitch " + m.pitch);
    Map<Integer, Integer> obsPad = new HashMap<>();
    for (Component c : board.components) {
      if (c.reference.equals(ref)) {
        for (int id : c.pads) {
          Integer o = m.padObs.get(id);
          if (o != null) {
            obsPad.put(o, id);
          }
        }
      }
    }
    List<Object> gates = new ArrayList<>();
    for (int e = 0; e < m.numEdges; e++) {
      int u = m.edgeV[2 * e];
      int v = m.edgeV[2 * e + 1];
      Integer a = obsPad.get(m.vObs[u]);
      Integer b = obsPad.get(m.vObs[v]);
      if (a == null && b == null) {
        continue;
      }
      Map<String, Object> g = new LinkedHashMap<>();
      g.put("a", a == null ? -1 : a);
      g.put("b", b == null ? -1 : b);
      g.put("oa", m.vObs[u]);
      g.put("ob", m.vObs[v]);
      g.put("kind", m.edgeKind[e]);
      g.put("len", m.edgeLen[e]);
      g.put("width", m.edgeWidth[e]);
      g.put("cap", m.edgeCap[e]);
      g.put("u", new double[] {m.vx[u], m.vy[u]});
      g.put("v", new double[] {m.vx[v], m.vy[v]});
      gates.add(g);
    }
    Map<String, Object> d = new LinkedHashMap<>();
    d.put("pitch", m.pitch);
    d.put("gates", gates);
    d.put("exit_windows", m.exitWindow);
    Files.writeString(Path.of(out), new GsonBuilder().serializeSpecialFloatingPointValues().create().toJson(d));
    System.out.println(gates.size() + " gates at " + ref);
  }
}
