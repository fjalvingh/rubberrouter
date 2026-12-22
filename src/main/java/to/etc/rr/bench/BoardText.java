package to.etc.rr.bench;

import java.io.OutputStream;
import java.io.PrintStream;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.locationtech.jts.geom.Geometry;
import to.etc.rr.board.Board;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.cli.Cli;

/**
 * A board as the router reads it, as lines of text for the measuring scripts of {@code tools/}.
 *
 * <pre>
 * java -cp JAR to.etc.rr.bench.BoardText names BOARD.dsn &gt; tools/names/BOARD.txt
 * java -cp JAR to.etc.rr.bench.BoardText pads BOARD.dsn &gt; PADS.txt
 * </pre>
 *
 * <p>{@code names}: the layers ("layer index name"), the nets as the router numbers them ("id name")
 * and the plane nets ("plane id"); a run's dump names its nets by these numbers. {@code pads}: the
 * rules ("rule ..."), the layers, the nets with their width ("net id width name"), and every pad and
 * piece of fixed copper or keepout with its outline ("pad|obstacle id name net layers x,y x,y ...").
 */
public final class BoardText {
  private BoardText() {}

  public static void main(String[] argv) throws Exception {
    if (argv.length != 2 || !(argv[0].equals("names") || argv[0].equals("pads"))) {
      System.err.println("usage: BoardText names|pads BOARD.dsn");
      System.exit(2);
    }
    Cli.Prepared p =
        Cli.prepare(Cli.parse(List.of(argv[1], "--quiet")), new PrintStream(OutputStream.nullOutputStream()));
    Board b = p.design().board;
    PrintStream out = System.out;
    if (argv[0].equals("names")) {
      for (int i = 0; i < b.layers.size(); i++) {
        out.println("layer " + i + " " + b.layers.get(i));
      }
      for (var e : b.netNames.entrySet()) {
        out.println(e.getKey() + " " + e.getValue());
      }
      for (int n : b.planeNets) {
        out.println("plane " + n);
      }
      return;
    }
    out.println(
        "rule clearance " + (b.rules.clearance - b.rules.margin) + " width " + b.rules.traceWidth + " margin " + b.rules.margin);
    for (int i = 0; i < b.layers.size(); i++) {
      out.println("layer " + i + " " + b.layers.get(i));
    }
    for (var e : b.netNames.entrySet()) {
      out.println("net " + e.getKey() + " " + b.rules.width(e.getKey()) + " " + e.getValue());
    }
    for (Pad q : b.pads) {
      line(out, "pad", q.padId, q.name, q.netId, q.layers, q.shape);
    }
    int k = 0;
    for (Obstacle o : b.obstacles) {
      line(out, "obstacle", k++, o.copper ? "copper" : "keepout", o.netId, o.layers, o.shape);
    }
  }

  private static void line(PrintStream out, String kind, int id, String name, int net, Set<Integer> layers, Geometry g) {
    StringBuilder s = new StringBuilder(kind + " " + id + " " + (name == null || name.isEmpty() ? "-" : name.replace(' ', '_')) + " " + net + " "
        + (layers == null ? "*" : layers.toString().replace(" ", "")));
    for (var c : g.getCoordinates()) {
      s.append(String.format(Locale.ROOT, " %.4f,%.4f", c.x, c.y));
    }
    out.println(s);
  }
}
