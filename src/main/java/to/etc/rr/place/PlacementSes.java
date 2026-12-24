package to.etc.rr.place;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import to.etc.rr.util.Num;

/**
 * Writes a session that only places parts. It names those that were placed and no other: KiCad moves
 * every part a session names, a locked one too.
 */
final class PlacementSes {
  private PlacementSes() {}

  static void write(Path to, String board, List<Placer.Placed> placed) throws IOException {
    List<String> out = new ArrayList<>();
    out.add("(session " + q(board));
    out.add("  (base_design " + q(board) + ")");
    out.add("  (placement");
    out.add("    (resolution um 10)");
    for (Placer.Placed p : placed) {
      out.add("    (component " + q(p.part().footprint()));
      // (a Specctra part on the back is turned the other way round: half a turn from KiCad's angle)
      double rot = ((p.rotation() + (p.part().back() ? 180.0 : 0.0)) % 360.0 + 360.0) % 360.0;
      out.add(
          "      (place " + q(p.part().reference()) + " " + Math.round(p.x() * 10000.0) + " " + Math.round(p.y() * 10000.0)
              + (p.part().back() ? " back " : " front ") + Num.g(rot) + ")");
      out.add("    )");
    }
    out.add("  )");
    out.add("  (was_is)");
    out.add("  (routes");
    out.add("    (resolution um 10)");
    out.add("    (parser (host_cad weaveengine))");
    out.add("    (library_out)");
    out.add("    (network_out)");
    out.add("  )");
    out.add(")");
    Files.write(to, out);
  }

  private static String q(String s) {
    return '"' + s.replace("\"", "") + '"';
  }
}
