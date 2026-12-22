package to.etc.rr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.locationtech.jts.geom.LineString;
import to.etc.rr.geom.Geo;
import to.etc.rr.io.Check;
import to.etc.rr.io.Design;
import to.etc.rr.io.Dsn;
import to.etc.rr.io.Ses;

/** T40: a session written with its curves as arcs ({@code -Dwe.ses.arcs}) is the same copper. */
class SesArcsTest {
  private static Map<String, List<LineString>> byNetAndLayer(Check.Session s) {
    Map<String, List<LineString>> out = new LinkedHashMap<>();
    for (Check.Wire w : s.wires()) {
      if (w.points().size() >= 2) {
        out.computeIfAbsent(w.net() + " on " + w.layer(), k -> new ArrayList<>()).add(Geo.line(w.points()));
      }
    }
    return out;
  }

  /** The farthest any corner of {@code of}'s traces lies from {@code from}'s traces of the same net and layer. */
  private static double farthest(Map<String, List<LineString>> of, Map<String, List<LineString>> from) {
    double worst = 0.0;
    for (var e : of.entrySet()) {
      List<LineString> there = from.get(e.getKey());
      assertTrue(there != null, e.getKey());
      for (LineString line : e.getValue()) {
        for (var c : line.getCoordinates()) {
          double near = Double.POSITIVE_INFINITY;
          for (LineString t : there) {
            near = Math.min(near, t.distance(Geo.point(c.x, c.y)));
          }
          worst = Math.max(worst, near);
        }
      }
    }
    return worst;
  }

  @Test
  void theSessionWithArcsIsTheSameCopper(@TempDir Path tmp) throws Exception {
    Design design = Dsn.readDsn("boards/juno-chorus.dsn");
    RoutingResult result = Router.routeBoard(design.board);
    Path plain = tmp.resolve("plain.ses");
    Path arcs = tmp.resolve("arcs.ses");
    Ses.writeSes(design, result, plain.toString(), false, false);
    Ses.writeSes(design, result, arcs.toString(), false, true);
    String with = Files.readString(arcs);
    String without = Files.readString(plain);
    assertFalse(without.contains("qarc"));
    int n = with.split("\\(wire \\(qarc ", -1).length - 1;
    assertTrue(n > 20, n + " arcs");
    // the vias and every line that is no wire are the same
    assertEquals(
        without.lines().filter(l -> !l.contains("(wire ")).toList(), with.lines().filter(l -> !l.contains("(wire ")).toList());
    // the copper: within the 1 um a curve's corners may stand off its arc, and the rounding of the session's units
    Check.Session a = Check.readSession(plain.toString());
    Check.Session b = Check.readSession(arcs.toString());
    assertEquals(a.vias().size(), b.vias().size());
    assertTrue(farthest(byNetAndLayer(b), byNetAndLayer(a)) < 0.0012, "an arc's points off the drawn line");
    assertTrue(farthest(byNetAndLayer(a), byNetAndLayer(b)) < 0.0012, "a drawn corner off the arcs");
    // fewer tracks: a path's pieces and one for an arc
    assertTrue(tracks(with) < tracks(without), tracks(with) + " tracks where " + tracks(without));
    // and it keeps the rules as the plain one does
    Check.Measured m = Check.measure(design, arcs.toString());
    assertTrue(m.ok(), m::toString);
  }

  private static int tracks(String session) {
    int n = 0;
    var m = java.util.regex.Pattern.compile("\\(wire \\((path|qarc) \\S+ \\d+ ([-\\d ]+)\\)\\)").matcher(session);
    while (m.find()) {
      n += m.group(1).equals("qarc") ? 1 : m.group(2).trim().split(" +").length / 2 - 1;
    }
    return n;
  }
}
