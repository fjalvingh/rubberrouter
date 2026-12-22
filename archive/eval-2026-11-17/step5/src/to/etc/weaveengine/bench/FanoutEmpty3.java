package to.etc.weaveengine.bench;

import java.io.PrintStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import to.etc.weaveengine.Router;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Pad;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.plan.Dogbone;
import to.etc.weaveengine.plan.Fanout;

/** Scratch: the plane fanout on the board with nothing routed but the dog-bones: what it leaves. */
public final class FanoutEmpty3 {
  public static void main(String[] argv) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(argv[0], "--quiet")), new PrintStream(new java.io.ByteArrayOutputStream()));
    Board board = Router.neck(p.design().board).board();
    Dogbone.Result r = Dogbone.place(board, 3);
    Board b = r.board();
    Map<Integer, List<double[]>> lines = new LinkedHashMap<>();
    Map<Integer, Integer> wireNet = new LinkedHashMap<>();
    Map<Integer, Integer> wireLayer = new LinkedHashMap<>();
    int w = 0;
    for (Dogbone.Bone bone : r.bones()) {
      lines.put(w, bone.line());
      wireNet.put(w, bone.net());
      wireLayer.put(w, bone.layer());
      w++;
    }
    long t0 = System.nanoTime();
    Fanout.Result f = Fanout.fanout(b, lines, wireNet, wireLayer, List.of(), null);
    System.out.println("lonely " + Fanout.lonely(b).size() + ", vias " + f.vias().size() + ", traces " + f.traces().size()
        + ", left " + f.left().size() + " (" + (System.nanoTime() - t0) / 1e9 + " s)");
    Map<String, Integer> byNet = new TreeMap<>();
    StringBuilder names = new StringBuilder();
    for (Pad q : f.left()) {
      byNet.merge(b.netNames.getOrDefault(q.netId, "?"), 1, Integer::sum);
      names.append(q.name).append(' ');
    }
    System.out.println(byNet);
    System.out.println(names);
  }
}
