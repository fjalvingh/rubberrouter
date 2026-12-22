package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.*;
import to.etc.weaveengine.cli.Cli;

/** NetNames BOARD.dsn: the board's nets as the router numbers them, "id name" a line, and its layers ("layer index name"). */
public final class NetNames {
  public static void main(String[] argv) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(argv[0], "--quiet")), new PrintStream(java.io.OutputStream.nullOutputStream()));
    var b = p.design().board;
    for (int i = 0; i < b.layers.size(); i++) System.out.println("layer " + i + " " + b.layers.get(i));
    for (var e : b.netNames.entrySet()) System.out.println(e.getKey() + " " + e.getValue());
    for (int n : b.planeNets) System.out.println("plane " + n);
  }
}
