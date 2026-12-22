package to.etc.rr;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;

/** The version and home page. */
public final class Version {
  public static final String VERSION = "0.1.0";
  public static final String HOME = "https://github.com/fjalvingh/rubberrouter";

  /** The commit the jar was built from ("... with changes" if the source had any), or "unknown". */
  public static final String COMMIT = commit();

  private Version() {}

  private static String commit() {
    try (java.io.InputStream in = Version.class.getResourceAsStream("/META-INF/rr-commit.txt")) {
      return in == null ? "unknown" : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).strip();
    } catch (java.io.IOException e) {
      return "unknown";
    }
  }

  /** What made a run, in a line for its log: the version, the commit, the program's digest, the switches. */
  public static String made() {
    String program = to.etc.rr.plan.Checkpoint.program();
    java.util.List<String> on = new java.util.ArrayList<>();
    Switches.given().forEach((k, v) -> on.add("-D" + k + "=" + v));
    return "RubberRouter " + VERSION + ", commit " + COMMIT + ", program "
        + (program.matches("[0-9a-f]{64}") ? program.substring(0, 12) : program)
        + "; switches: " + (on.isEmpty() ? "none" : String.join(" ", on));
  }

  /**
   * Characters the console's encoding cannot show (Windows, with the output redirected) are printed
   * as replacements instead of stopping the program.
   *
   * <p>A Java {@link PrintStream} already replaces what its encoding cannot show; this makes the
   * two streams such print streams in the console's encoding ({@code stdout.encoding}, {@code
   * stderr.encoding}) that flush every line, so that what a front end prints arrives in order and
   * whole, whatever reads it.
   */
  public static void safeOutput() {
    System.setOut(stream(FileDescriptor.out, System.out, "stdout.encoding"));
    System.setErr(stream(FileDescriptor.err, System.err, "stderr.encoding"));
  }

  private static PrintStream stream(FileDescriptor fd, PrintStream now, String property) {
    String name = System.getProperty(property);
    java.nio.charset.Charset charset;
    try {
      charset = name != null ? java.nio.charset.Charset.forName(name) : now.charset();
    } catch (RuntimeException e) {
      charset = now.charset();
    }
    return new PrintStream(new FileOutputStream(fd), true, charset);
  }
}
