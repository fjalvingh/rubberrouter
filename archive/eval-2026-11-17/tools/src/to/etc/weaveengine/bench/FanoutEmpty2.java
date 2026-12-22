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
import to.etc.weaveengine.board.Pad;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.plan.Dogbone;
import to.etc.weaveengine.plan.Fanout;
import to.etc.weaveengine.plan.Fanout2;

/** Scratch: the plane fanout on the board with nothing routed (only the dog-bones): what it leaves. */
public final class FanoutEmpty2 {
  public static void main(String[] argv) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(argv[1], "--quiet")), new PrintStream(new java.io.ByteArrayOutputStream()));
    Board board = Router.neck(p.design().board).board();
    Map<String, Object> d = new LinkedHashMap<>();
    for (int k = 2; k < argv.length; k++) {
      int depth = Integer.parseInt(argv[k]);
      Board b = board;
      Map<Integer, List<double[]>> lines = new LinkedHashMap<>();
      Map<Integer, Integer> wireNet = new LinkedHashMap<>();
      Map<Integer, Integer> wireLayer = new LinkedHashMap<>();
      if (depth > 0) {
        Dogbone.Result r = Dogbone.place(board, depth);
        b = r.board();
        int w = 0;
        for (Dogbone.Bone bone : r.bones()) {
          lines.put(w, bone.line());
          wireNet.put(w, bone.net());
          wireLayer.put(w, bone.layer());
          w++;
        }
      }
      long t0 = System.nanoTime();
      Fanout2.Result f = Fanout2.fanout(b, lines, wireNet, wireLayer, List.of(), null);
      List<Integer> left = new ArrayList<>();
      for (Pad q : f.left()) {
        left.add(q.padId);
      }
      List<double[]> vias = new ArrayList<>();
      for (Pad q : f.vias()) {
        vias.add(q.centre());
      }
      System.out.println("depth " + depth + ": lonely " + Fanout.lonely(b).size() + ", vias " + f.vias().size() + ", traces " + f.traces().size() + ", left " + left.size() + " (" + (System.nanoTime() - t0) / 1e9 + " s)");
      d.put(String.valueOf(depth), Map.of("left", left, "vias", vias));
    }
    Files.writeString(Path.of(argv[0]), new GsonBuilder().create().toJson(d));
  }
}
