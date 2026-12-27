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

/** The command line of the placement mode, {@code rr --place}. */
public final class PlaceCli {
  private PlaceCli() {}

  private static final String USAGE =
      "usage: rr --place [--list] [--move REFS] [--only REFS] [--pair-names NAMES] [-o OUT.ses] BOARD.kicad_pcb\n"
          + "\n"
          + "Places the parts that lie wholly outside the board (Edge.Cuts), the larger ones first in\n"
          + "importance, drawn together by their signal nets. A part that is locked or touches the board\n"
          + "stays where it is. Writes a session file for KiCad: File, Import, Specctra Session.\n"
          + "\n"
          + "  --list        only tell which parts stay and which are to be placed; nothing is written\n"
          + "  --move REFS   place these too although they are on the board (R1,C* ...); a locked part stays\n"
          + "  --only REFS   of the parts to place, only these; the others are left where they are\n"
          + "  --pair-names NAMES\n"
          + "                take as differential pairs nets that KiCad pairs by name and the router does not:\n"
          + "                '*SRX*,CLK_P0' (whole names, a sheet's /path/ too, with * and ?, separated by\n"
          + "                commas; one net of a pair is enough), as for the routing\n"
          + "  -o OUT.ses    the session to write (default: BOARD-placed.ses beside the board)\n";

  /** Runs the command; returns its exit status (those of {@link Cli}). */
  public static int main(List<String> argv, PrintStream out, PrintStream err) {
    String board = null;
    boolean list = false;
    String output = null;
    String pairNames = "";
    List<String> move = new ArrayList<>();
    List<String> only = new ArrayList<>();
    for (int i = 0; i < argv.size(); i++) {
      String a = argv.get(i);
      if (a.equals("--help") || a.equals("-h")) {
        out.print(USAGE);
        return 0;
      } else if (a.equals("--list")) {
        list = true;
      } else if ((a.equals("--move") || a.equals("--only")) && i + 1 < argv.size()) {
        for (String m : argv.get(++i).split(",")) {
          if (!m.isBlank()) {
            (a.equals("--move") ? move : only).add(m.strip());
          }
        }
      } else if (a.equals("--pair-names") && i + 1 < argv.size()) {
        pairNames = argv.get(++i);
      } else if (a.equals("-o") && i + 1 < argv.size()) {
        output = argv.get(++i);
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
    try {
      Switches.check();
    } catch (BadInput e) {
      return wrong(err, e.getMessage());
    }
    try {
      KicadParts parts = KicadParts.read(Path.of(board));
      InitialSet set = InitialSet.of(parts, move, only);
      tell(parts, set, out);
      Pairs pairs = Pairs.of(parts, pairNames);
      pairs.told(list).forEach(out::println);
      out.printf(Locale.ROOT, "signal nets now: %.0f mm (half the box round each net's pads, summed)%n", Placer.lengthNow(parts));
      if (!list && !set.toPlace().isEmpty()) {
        Placer.Result r = Placer.place(parts, set, pairs);
        String to = output != null ? output : board.substring(0, board.length() - ".kicad_pcb".length()) + "-placed.ses";
        PlacementSes.write(Path.of(to), Path.of(board).getFileName().toString(), r.placed());
        line(out, "placed", r.placed().stream().map(Placer.Placed::part).toList());
        if (!r.noRoom().isEmpty()) {
          line(out, "not placed, no room found", r.noRoom());
        }
        if (!r.noNets().isEmpty()) {
          line(out, "not placed, no net says where", r.noNets());
        }
        out.printf(Locale.ROOT, "signal nets placed: %.0f mm%n", r.length());
        if (r.chips() != null) {
          out.println("chips with pin 1 " + r.chips().corner() + ", seen from their side of the board: " + r.chips().so());
          if (!r.chips().placed().isEmpty()) {
            line(out, "chips placed otherwise, for shorter nets or for room", r.chips().placed());
          }
          if (!r.chips().stayed().isEmpty()) {
            line(out, "chips that stay and lie otherwise", r.chips().stayed());
          }
        }
        if (!r.beside().isEmpty()) {
          line(out, "small capacitors placed beside their chip", r.beside());
        }
        if (!r.further().isEmpty()) {
          line(out, "small capacitors further from their chip, for want of room", r.further());
        }
        if (r.crowded()) {
          out.println(crowded(r.full()));
        }
        if (parts.wired) {
          out.println("note: the board has tracks or vias. The placing does not look at them, and KiCad's import of the session"
                  + " removes those that are not locked");
        }
        out.println("wrote " + to);
        return r.noRoom().isEmpty() ? 0 : 1;
      }
      return 0;
    } catch (IOException | RuntimeException | Error e) {
      return Cli.failed(e, err);
    }
  }

  /** What is said of a board too full for the room the placing wants ({@link Placer.Result#crowded}). */
  static String crowded(double full) {
    return String.format(
        Locale.ROOT,
        "note: the board is full: with little room for their traces the parts need %s of the free area, and the placing aims at"
            + " %.0f %%. Take this placement as a start only: it may not route as well as one made by hand",
        full > 9.99 ? "more than 999 %" : String.format(Locale.ROOT, "%.0f %%", 100.0 * full),
        100.0 * Placer.aimed());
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
    if (!set.of(InitialSet.Why.LEFT).isEmpty()) {
      line(out, "left outside, not named by --only", set.of(InitialSet.Why.LEFT));
    }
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
