package to.etc.rr.bench;

import java.io.OutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import to.etc.rr.LastTry;
import to.etc.rr.MainVias;
import to.etc.rr.Widen;
import to.etc.rr.Router;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.cli.Cli;
import to.etc.rr.geom.Geo;
import to.etc.rr.io.Check;
import to.etc.rr.io.Design;
import to.etc.rr.io.Ses;

/**
 * The wide nets' narrowed traces widened ({@link Widen}) on a board already routed, to try it without routing: {@code
 * WidenRun board.dsn run.ses out.ses [vias [pours]]}; with a fourth argument {@link MainVias} after it, with a fifth {@link to.etc.rr.PourEnds} after that. The tracks that fill the teardrops are traces in a session and are taken as such.
 */
public final class WidenRun {
  private WidenRun() {}

  public static void main(String[] a) throws Exception {
    Design design = Cli.prepare(Cli.parse(List.of(a[0], "--quiet")), new PrintStream(OutputStream.nullOutputStream())).design();
    Board board = Router.ends(Router.neck(design.board).board()).board();
    Map<String, Integer> netOf = new HashMap<>();
    design.netNames().forEach((k, v) -> netOf.put(v, k));
    Check.Session ses = Check.readSession(a[1]);
    Map<Integer, List<double[]>> lines = new LinkedHashMap<>();
    Map<Integer, Integer> nets = new LinkedHashMap<>();
    Map<Integer, Integer> layers = new LinkedHashMap<>();
    Map<Integer, Double> widths = new LinkedHashMap<>();
    for (Check.Wire w : ses.wires()) {
      List<double[]> line = new ArrayList<>();
      for (double[] p : w.points()) {
        if (line.isEmpty() || Geo.hypot(p[0] - line.get(line.size() - 1)[0], p[1] - line.get(line.size() - 1)[1]) > 1e-6) {
          line.add(p);
        }
      }
      if (line.size() < 2) {
        continue;
      }
      int k = lines.size();
      lines.put(k, line);
      nets.put(k, netOf.get(w.net()));
      layers.put(k, board.layers.indexOf(w.layer()));
      widths.put(k, w.width());
    }
    int id = 0;
    for (Pad p : board.pads) {
      id = Math.max(id, p.padId + 1);
    }
    List<Pad> vias = new ArrayList<>();
    for (Check.Via v : ses.vias()) {
      Pad p = Pad.circle(id++, v.x(), v.y(), v.diameter() / 2.0, netOf.get(v.net()), "", null, true);
      if (Math.abs(v.drill() - board.rules.viaDrill(p.netId)) > 1e-6) { // (its class's own: not said, or it is written as the default via)
        p.drill = v.drill();
      }
      p.clearance = board.rules.viaClearance(p);
      vias.add(p);
    }
    LastTry.Drawn was = new LastTry.Drawn(board, lines, nets, layers, Map.of(), widths, Map.of(), vias, Map.of());
    long t0 = System.nanoTime();
    LastTry.Drawn is = Widen.widened(design.board, was);
    System.out.printf(java.util.Locale.ROOT, "%d traces, %d after; %.1f s%n", lines.size(), is.polylines().size(), (System.nanoTime() - t0) / 1e9);
    if (a.length > 3) { // (T4 as well)
      is = MainVias.added(design.board, is);
    }
    if (a.length > 4) { // (and T69's overlap of a trace with its pour)
      is = to.etc.rr.PourEnds.joined(design.board, is);
    }
    Ses.writeSes(design, is, a[2]);
  }
}
