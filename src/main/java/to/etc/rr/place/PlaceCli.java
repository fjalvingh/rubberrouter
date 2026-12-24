package to.etc.rr.place;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.locationtech.jts.geom.Envelope;
import to.etc.rr.Switches;
import to.etc.rr.board.BadInput;
import to.etc.rr.cli.Cli;
import to.etc.rr.io.KicadParts;
import to.etc.rr.io.KicadParts.Part;

/**
 * The command line of the placement mode, {@code rr --place}. So far it only tells which parts it
 * would place ({@code --list}).
 */
public final class PlaceCli {
  private PlaceCli() {}

  private static final String USAGE =
      "usage: rr --place --list [--move REF[,REF...]] BOARD.kicad_pcb\n"
          + "\n"
          + "  --list        tell which parts stay and which are to be placed; nothing is written\n"
          + "  --move REFS   place these too although they are on the board (R1,C* ...); a locked part stays\n"
          + "\n"
          + "A part stays where it is when it is locked or touches the board; one wholly outside the\n"
          + "outline (Edge.Cuts) is to be placed.\n";

  /** Runs the command; returns its exit status (those of {@link Cli}). */
  public static int main(List<String> argv, PrintStream out, PrintStream err) {
    String board = null;
    boolean list = false;
    List<String> move = new ArrayList<>();
    for (int i = 0; i < argv.size(); i++) {
      String a = argv.get(i);
      if (a.equals("--help") || a.equals("-h")) {
        out.print(USAGE);
        return 0;
      } else if (a.equals("--list")) {
        list = true;
      } else if (a.equals("--move") && i + 1 < argv.size()) {
        for (String m : argv.get(++i).split(",")) {
          if (!m.isBlank()) {
            move.add(m.strip());
          }
        }
      } else if (a.startsWith("-") || board != null) {
        return wrong(err, "cannot take the argument " + a);
      } else {
        board = a;
      }
    }
    if (board == null) {
      return wrong(err, "no board given");
    }
    if (!board.endsWith(".kicad_pcb")) {
      return wrong(err, "the placement needs the board file (.kicad_pcb), not " + board);
    }
    if (!list) {
      return wrong(err, "placing is not built yet: --list tells which parts would be placed");
    }
    try {
      Switches.check();
    } catch (BadInput e) {
      return wrong(err, e.getMessage());
    }
    try {
      KicadParts parts = KicadParts.read(Path.of(board));
      tell(parts, InitialSet.of(parts, move), out);
      return 0;
    } catch (IOException | RuntimeException | Error e) {
      return Cli.failed(e, err);
    }
  }

  private static int wrong(PrintStream err, String message) {
    err.print(USAGE + "rr: error: " + message + "\n");
    return 2;
  }

  private static void tell(KicadParts board, InitialSet set, PrintStream out) {
    Envelope b = board.outline.getEnvelopeInternal();
    int pieces = board.outline.getNumGeometries();
    out.printf(
        Locale.ROOT,
        "board: %.1f x %.1f mm, %.0f mm2%s; %d parts%n",
        b.getWidth(),
        b.getHeight(),
        board.outline.getArea(),
        pieces > 1 ? " in " + pieces + " pieces" : "",
        board.parts.size());
    line(out, "stay, locked", set.of(InitialSet.Why.LOCKED));
    line(out, "stay, on the board", set.of(InitialSet.Why.ON_BOARD));
    line(out, "stay, without pads", set.of(InitialSet.Why.NO_PADS));
    line(out, "to place, outside the board", set.of(InitialSet.Why.OUTSIDE));
    line(out, "to place, named", set.of(InitialSet.Why.NAMED));
    if (!set.overEdge.isEmpty()) {
      line(out, "note: stay, though partly past the edge", set.overEdge);
    }
    if (!set.namedLocked.isEmpty()) {
      line(out, "note: named to be moved, but locked", set.namedLocked);
    }
    List<Part> bare = set.toPlace().stream().filter(p -> !p.yard()).toList();
    if (!bare.isEmpty()) {
      line(out, "note: to place, without a closed courtyard (sized by pads and drawings)", bare);
    }
  }

  private static void line(PrintStream out, String what, List<Part> parts) {
    String names = parts.stream().map(Part::reference).collect(Collectors.joining(" "));
    out.println(what + ": " + parts.size() + (parts.isEmpty() ? "" : " (" + names + ")"));
  }
}
