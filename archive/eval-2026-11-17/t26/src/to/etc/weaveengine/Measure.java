package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.*;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.io.Check;

/** Measure BOARD.dsn SESSION.ses: the session check of an existing result (io.Check), as the command line prints it. */
public final class Measure {
  public static void main(String[] argv) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(argv[0], "--quiet")), new PrintStream(java.io.OutputStream.nullOutputStream()));
    Check.Measured m = Check.measure(p.design(), argv[1], p.wantClearance(), p.wantEdge());
    System.out.printf("trace-pad %.4f, trace-trace %.4f (rule %.4f), trace-edge %.4f (rule %.4f), via-via %.4f, crossings %d, wrong widths %d -> %s%n",
        m.trackToPad, m.trackToTrack, m.requiredClearance, m.trackToEdge, m.requiredEdge, m.viaToVia, m.crossings, m.wrongWidth.size(), m.ok() ? "OK" : "VIOLATIONS");
  }
}
