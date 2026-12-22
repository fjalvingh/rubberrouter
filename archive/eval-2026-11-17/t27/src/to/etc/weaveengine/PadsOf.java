package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.*;
import to.etc.weaveengine.board.*;
import to.etc.weaveengine.cli.Cli;

/** PadsOf BOARD.dsn: the board's pads and fixed copper as lines "pad|obstacle id name net layers x,y x,y ...", its rules as "rule ...", nets "net id name width". */
public final class PadsOf {
  public static void main(String[] argv) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(argv[0], "--quiet")), new PrintStream(java.io.OutputStream.nullOutputStream()));
    Board b = p.design().board;
    System.out.println("rule clearance " + (b.rules.clearance - b.rules.margin) + " width " + b.rules.traceWidth + " margin " + b.rules.margin);
    for (int i = 0; i < b.layers.size(); i++) System.out.println("layer " + i + " " + b.layers.get(i));
    for (var e : b.netNames.entrySet()) System.out.println("net " + e.getKey() + " " + b.rules.width(e.getKey()) + " " + e.getValue());
    for (Pad q : b.pads) out("pad", q.padId, q.name, q.netId, q.layers, q.shape);
    int k = 0;
    for (Obstacle o : b.obstacles) out("obstacle", k++, o.copper ? "copper" : "keepout", o.netId, o.layers, o.shape);
  }

  static void out(String kind, int id, String name, int net, Set<Integer> layers, org.locationtech.jts.geom.Geometry g) {
    StringBuilder s = new StringBuilder(kind + " " + id + " " + (name == null || name.isEmpty() ? "-" : name.replace(' ', '_')) + " " + net + " " + (layers == null ? "*" : layers.toString().replace(" ", "")));
    for (var c : g.getCoordinates()) s.append(String.format(Locale.ROOT, " %.4f,%.4f", c.x, c.y));
    System.out.println(s);
  }
}
