package to.etc.rr.cli;

import java.util.List;

/** Said ARGS...: what the router says of a board before routing it (the rules, the pairs), with the command line's arguments. Scratch, 2026-12-10. */
public final class Said {
  public static void main(String[] argv) throws Exception {
    Cli.prepare(Cli.parse(List.of(argv)), System.out);
  }
}
