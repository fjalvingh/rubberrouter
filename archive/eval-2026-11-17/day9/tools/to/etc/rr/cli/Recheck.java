package to.etc.rr.cli;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import to.etc.rr.io.Check;

/**
 * Recheck DSN SES [arguments of rr]: measures a stored session against its board as the command
 * line would after routing it (the board read and its rules set by Cli.prepare), and prints every
 * measure. Scratch (2026-12-09): the independent check's new measures over the stored runs.
 */
public final class Recheck {
  public static void main(String[] argv) throws Exception {
    List<String> a = new ArrayList<>();
    a.add(argv[0]);
    for (int i = 2; i < argv.length; i++) {
      a.add(argv[i]);
    }
    Cli.Prepared p = Cli.prepare(Cli.parse(a), new PrintStream(new ByteArrayOutputStream()));
    long t = System.nanoTime();
    Check.Measured m = Check.measure(p.design(), argv[1], p.wantClearance(), p.wantEdge());
    System.out.printf(
        java.util.Locale.ROOT,
        "%s: %s  trace-pad %.4f trace-trace %.4f (rule %.4f) trace-edge %.4f (rule %.4f) keepout %.4f | via-via %.4f holes %.4f (rule %.4f)"
            + " | NEW via-pad %.4f via-edge %.4f via-keepout %.4f outside %d | wrongWidth %s crossings %d viasInKeepout %d | %d traces %d vias, %.1f s%s%n",
        argv[1], m.ok() ? "OK" : "VIOLATIONS", m.trackToPad, m.trackToTrack, m.requiredClearance, m.trackToEdge, m.requiredEdge, m.trackToKeepout,
        m.viaToVia, m.holeToHole, m.requiredHoles, m.viaToPad, m.viaToEdge, m.viaToKeepout, m.outside, m.wrongWidth, m.crossings, m.viasInKeepout,
        m.traces, m.vias, (System.nanoTime() - t) / 1e9, Check.viasSaid(m) + Check.whereSaid(m));
  }
}
