package to.etc.weaveengine.bench;

import java.util.List;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.io.Check;

/** CheckSes board.dsn routed.ses: the independent check of a written session, as the command line runs it. */
public final class CheckSes {
  public static void main(String[] argv) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(argv[0])), new java.io.PrintStream(java.io.OutputStream.nullOutputStream()));
    Check.Measured m = Check.measure(p.design(), argv[1], p.wantClearance(), p.wantEdge());
    System.out.printf("ok %s trace-pad %.4f trace-trace %.4f via-via %.4f holes %.4f crossings %d%n",
        m.ok(), m.trackToPad, m.trackToTrack, m.viaToVia, m.holeToHole, m.crossings);
  }
}
