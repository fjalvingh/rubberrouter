import java.nio.file.*;
import java.util.*;
import to.etc.rr.board.*;
import to.etc.rr.io.*;
import to.etc.rr.viz.Svg;

/** Draws a board and a session file with the router's own picture: DrawSes board.dsn routed.ses out.svg pxPerMm [part] */
public class DrawSes {
  public static void main(String[] a) throws Exception {
    Design d = Dsn.readDsn(a[0]);
    Board b = d.board;
    Check.Session s = Check.readSession(a[1]);
    Map<String, Integer> netId = new HashMap<>();
    for (var e : b.netNames.entrySet()) netId.put(e.getValue(), e.getKey());
    Svg.Picture pic = new Svg.Picture();
    pic.polylines = new LinkedHashMap<>();
    pic.wireNet = new HashMap<>();
    pic.wireLayer = new HashMap<>();
    int w = 0;
    for (Check.Wire x : s.wires()) {
      pic.polylines.put(w, x.points());
      pic.wireNet.put(w, netId.getOrDefault(x.net(), -1));
      int li = Math.max(0, b.layers.indexOf(x.layer()));
      int last = b.layers.size() - 1;
      pic.wireLayer.put(w, li == last && li > 1 ? 1 : li >= 1 && li < last ? li + 1 : li); // the bottom in the second colour, as on two layers; inner layers the third and fourth
      w++;
    }
    int id = 1_000_000;
    for (Check.Via v : s.vias()) {
      b.pads.add(Pad.circle(id++, v.x(), v.y(), (v.diameter() > 0 ? v.diameter() : b.rules.viaDiameter) / 2, netId.getOrDefault(v.net(), -1), "via", null, true));
    }
    pic.scale = Double.parseDouble(a[3]);
    Files.writeString(Path.of(a[2]), Svg.render(b, pic));
    var env = b.outline.getEnvelopeInternal();
    System.out.println("board " + env + " wires " + w + " vias " + s.vias().size());
    if (a.length > 4) {
      double x0 = 1e9, y0 = 1e9, x1 = -1e9, y1 = -1e9;
      for (Pad p : b.pads) if (p.name != null && p.name.startsWith(a[4] + "-")) {
        var e = p.shape.getEnvelopeInternal();
        x0 = Math.min(x0, e.getMinX()); y0 = Math.min(y0, e.getMinY()); x1 = Math.max(x1, e.getMaxX()); y1 = Math.max(y1, e.getMaxY());
      }
      double sc = pic.scale, pad = pic.padding, h = (env.getMaxY() - env.getMinY()) * sc + 2 * pad;
      System.out.printf(Locale.ROOT, "part %s mm %.2f %.2f %.2f %.2f svg-area %.1f:%.1f:%.1f:%.1f%n", a[4], x0, y0, x1, y1,
          (x0 - env.getMinX()) * sc + pad, h - ((y1 - env.getMinY()) * sc + pad), (x1 - env.getMinX()) * sc + pad, h - ((y0 - env.getMinY()) * sc + pad));
    }
  }
}
