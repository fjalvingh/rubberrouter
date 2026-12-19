import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import org.locationtech.jts.algorithm.Orientation;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.Polygon;
import to.etc.rr.board.Board;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.io.Check;
import to.etc.rr.io.Dsn;

/**
 * A routed board as a small SVG, for the pages of docs/: {@code BoardPicture board.dsn routed.ses out.svg
 * [WIDTH [X0 Y0 X1 Y1 | PART [MARGIN]]]}.
 *
 * <p>The board and its pads come from the DSN, the traces and vias from the session file, at their true widths.
 * WIDTH: how wide the picture says it is, in pixels (default 1400; it scales to any size). X0 Y0 X1 Y1: only
 * that part of the board, mm in the DSN's coordinates (y up); PART: only the surroundings of the pads of that
 * part (its reference), MARGIN mm round them (default 2).
 *
 * <p>Small, since a page loads it whole: one path for all traces of one layer and width, a unit of 0.01 mm
 * and whole numbers only, each point given by its distance from the one before, round things as a line of no
 * length with round ends, and no titles ({@code viz.Svg}, the router's own picture, has those).
 */
public final class BoardPicture {
  /** The top, the bottom, the inner layers from the top down. */
  private static final String TOP = "#e0483c";
  private static final String BOTTOM = "#3c7be0";
  private static final String[] INNER = {"#35b56a", "#c9a227", "#b06cff", "#22cfcf"};
  private static final String BOARD = "#1b2a1f";
  private static final String PAD = "#d9b23c";
  private static final String PAD_BELOW = "#94782c"; // (of the bottom only, under the layers above it)
  private static final String VIA = "#b8c2cc";

  private final Envelope view;
  private final StringBuilder out = new StringBuilder();

  private BoardPicture(Envelope view) {
    this.view = view;
  }

  public static void main(String[] a) throws Exception {
    Board board = Dsn.readDsn(a[0]).board;
    Check.Session session = Check.readSession(a[1]);
    int width = a.length > 3 ? Integer.parseInt(a[3]) : 1400;
    Envelope view = new Envelope(board.outline.getEnvelopeInternal());
    view.expandBy(0.01 * Math.max(view.getWidth(), view.getHeight()));
    if (a.length >= 8) {
      view = new Envelope(Double.parseDouble(a[4]), Double.parseDouble(a[6]), Double.parseDouble(a[5]), Double.parseDouble(a[7]));
    } else if (a.length > 4) {
      view = new Envelope();
      for (Pad p : board.pads) {
        if (p.name != null && p.name.startsWith(a[4] + "-")) {
          view.expandToInclude(p.shape.getEnvelopeInternal());
        }
      }
      view.expandBy(a.length > 5 ? Double.parseDouble(a[5]) : 2.0);
    }
    String svg = new BoardPicture(view).draw(board, session, width);
    Files.writeString(Path.of(a[2]), svg, StandardCharsets.UTF_8);
    System.out.printf(
        Locale.ROOT, "%s: %d kB, x %.1f to %.1f, y %.1f to %.1f mm, %d vias on the board%n",
        a[2], svg.length() / 1024, view.getMinX(), view.getMaxX(), view.getMinY(), view.getMaxY(), session.vias().size());
  }

  private String draw(Board board, Check.Session session, int width) {
    long w = units(view.getWidth());
    long h = units(view.getHeight());
    out.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(width).append("\" height=\"")
        .append(Math.round((double) width * h / w)).append("\" viewBox=\"0 0 ").append(w).append(' ').append(h).append("\">\n");
    out.append("<rect width=\"").append(w).append("\" height=\"").append(h).append("\" fill=\"#121212\"/>\n");
    StringBuilder d = new StringBuilder();
    ring(d, board.outline.getExteriorRing());
    for (int i = 0; i < board.outline.getNumInteriorRing(); i++) {
      ring(d, board.outline.getInteriorRingN(i));
    }
    out.append("<path fill=\"" + BOARD + "\" fill-rule=\"evenodd\" stroke=\"#7a8a7d\" stroke-width=\"15\" d=\"").append(d).append("\"/>\n");
    d.setLength(0);
    for (Obstacle o : board.obstacles) {
      if (!o.copper && seen(o.shape.getEnvelopeInternal())) {
        ring(d, o.shape.getExteriorRing());
      }
    }
    path("fill=\"#3a1717\" stroke=\"#a03535\" stroke-width=\"8\"", d);

    // the traces, the bottom first and the top last; all of one layer and width in one path
    int last = board.layers.size() - 1;
    for (int layer = last; layer >= 0; layer--) {
      String colour = layer == 0 ? TOP : layer == last ? BOTTOM : INNER[(layer - 1) % INNER.length];
      Map<Long, StringBuilder> byWidth = new TreeMap<>();
      Map<Long, long[]> ends = new TreeMap<>(); // (where each width's path stands)
      for (Check.Wire x : session.wires()) {
        if (!x.layer().equals(board.layers.get(layer))) {
          continue;
        }
        Envelope e = new Envelope();
        for (double[] p : x.points()) {
          e.expandToInclude(p[0], p[1]);
        }
        e.expandBy(x.width());
        if (seen(e)) {
          long t = units(x.width());
          StringBuilder to = byWidth.computeIfAbsent(t, k -> new StringBuilder());
          ends.put(t, x.centre() == null ? line(to, x.points(), ends.get(t)) : arc(to, x.points(), x.centre(), ends.get(t)));
        }
      }
      if (!byWidth.isEmpty()) {
        out.append("<g fill=\"none\" stroke=\"").append(colour).append("\" stroke-linecap=\"round\" stroke-linejoin=\"round\" opacity=\".88\">\n");
        byWidth.forEach((t, p) -> path("stroke-width=\"" + t + "\"", p));
        out.append("</g>\n");
      }
      if (layer == last && last > 0) {
        pads(board, last, true);
      }
    }

    pads(board, last, false);
    Map<Long, StringBuilder> round = new TreeMap<>();
    Map<Long, StringBuilder> holes = new TreeMap<>();
    for (Check.Via v : session.vias()) {
      double size = v.diameter() > 0 ? v.diameter() : board.rules.viaDiameter;
      if (seen(new Envelope(v.x() - size, v.x() + size, v.y() - size, v.y() + size))) {
        dot(round, size, v.x(), v.y());
        dot(holes, v.drill() > 0 ? v.drill() : board.rules.viaDrill, v.x(), v.y());
      }
    }
    dots(VIA, round);
    dots("#121212", holes);
    return out.append("</svg>\n").toString();
  }

  /** The pads of the bottom only ({@code below}), or all others: the round ones by their size, the rest as they are. */
  private void pads(Board board, int last, boolean below) {
    StringBuilder other = new StringBuilder();
    Map<Long, StringBuilder> round = new TreeMap<>();
    for (Pad p : board.pads) {
      Envelope e = p.shape.getEnvelopeInternal();
      boolean bottomOnly = last > 0 && p.layers != null && p.layers.size() == 1 && p.layers.contains(last);
      if (bottomOnly != below || !seen(e)) {
        continue;
      }
      double r = radius(p.shape);
      if (r > 0) {
        dot(round, 2 * r, e.centre().x, e.centre().y);
      } else {
        ring(other, p.shape.getExteriorRing());
      }
    }
    path("fill=\"" + (below ? PAD_BELOW : PAD) + "\"", other);
    dots(below ? PAD_BELOW : PAD, round);
  }

  private boolean seen(Envelope e) {
    return view.intersects(e);
  }

  private static long units(double mm) {
    return Math.round(mm * 100.0);
  }

  private long x(double mm) {
    return units(mm - view.getMinX());
  }

  private long y(double mm) {
    return units(view.getMaxY() - mm);
  }

  private void path(String how, StringBuilder d) {
    if (!d.isEmpty()) {
      out.append("<path ").append(how).append(" d=\"").append(d).append("\"/>\n");
    }
  }

  private void dots(String colour, Map<Long, StringBuilder> bySize) {
    if (!bySize.isEmpty()) {
      out.append("<g stroke=\"").append(colour).append("\" stroke-linecap=\"round\">\n");
      bySize.forEach((size, d) -> path("stroke-width=\"" + size + "\"", d));
      out.append("</g>\n");
    }
  }

  private void dot(Map<Long, StringBuilder> bySize, double size, double x, double y) {
    bySize.computeIfAbsent(units(size), k -> new StringBuilder()).append('M').append(x(x)).append(' ').append(y(y)).append("h0");
  }

  /** A line; from where the path stands ({@code at}) if it begins there. Returns where the path then stands. */
  private long[] line(StringBuilder d, List<double[]> points, long[] at) {
    long[] now = at;
    boolean moved = false;
    for (int i = 0; i < points.size(); i++) {
      long[] p = {x(points.get(i)[0]), y(points.get(i)[1])};
      if (i == 0) {
        if (now == null || !Arrays.equals(p, now)) {
          d.append('M').append(p[0]).append(' ').append(p[1]);
          moved = true;
        }
      } else if (!Arrays.equals(p, now)) {
        step(d, p[0] - now[0], p[1] - now[1]);
        moved = false;
      }
      now = p;
    }
    if (moved) {
      d.append("h0"); // (shorter than a unit)
    }
    return now;
  }

  /**
   * An arc of the session (its chords, its centre), as an arc of the picture: round at any size. Never more than
   * half a turn (the session's are a quarter at most). One too small to show is a line.
   */
  private long[] arc(StringBuilder d, List<double[]> points, double[] centre, long[] at) {
    double[] from = points.get(0);
    double[] to = points.get(points.size() - 1);
    long[] a = {x(from[0]), y(from[1])};
    long[] b = {x(to[0]), y(to[1])};
    double r = Math.hypot(from[0] - centre[0], from[1] - centre[1]) * 100.0;
    if (Arrays.equals(a, b) || r < 1.0) {
      return line(d, points, at);
    }
    if (at == null || !Arrays.equals(a, at)) {
      d.append('M').append(a[0]).append(' ').append(a[1]);
    }
    // (the board's y goes up, the picture's down: counter-clockwise on the board is the picture's sweep 0)
    double cross = (from[0] - centre[0]) * (to[1] - centre[1]) - (from[1] - centre[1]) * (to[0] - centre[0]);
    String rr = r == Math.rint(r) ? Long.toString((long) r) : String.format(Locale.ROOT, "%.1f", r);
    d.append('a').append(rr).append(' ').append(rr).append(" 0 0 ").append(cross > 0 ? 0 : 1).append(' ')
        .append(b[0] - a[0]).append(' ').append(b[1] - a[1]);
    return b;
  }

  private static void step(StringBuilder d, long dx, long dy) {
    if (dy == 0) {
      d.append('h').append(dx);
    } else if (dx == 0) {
      d.append('v').append(dy);
    } else {
      d.append('l').append(dx).append(dy < 0 ? "" : " ").append(dy);
    }
  }

  /** A ring, always the same way round: where two overlap in one path, neither cuts a hole in the other. */
  private void ring(StringBuilder d, LineString ring) {
    List<double[]> points = new ArrayList<>();
    for (Coordinate c : ring.getCoordinates()) {
      points.add(new double[] {c.x, c.y});
    }
    if (Orientation.isCCW(ring.getCoordinates())) {
      Collections.reverse(points);
    }
    line(d, points.subList(0, points.size() - 1), null);
    d.append('z');
  }

  /** The radius of a shape that is a circle (a polygon of many corners, all as far from its middle); else 0. */
  private static double radius(Polygon shape) {
    Coordinate[] ring = shape.getExteriorRing().getCoordinates();
    Envelope e = shape.getEnvelopeInternal();
    if (ring.length < 12) {
      return 0.0;
    }
    Coordinate middle = e.centre();
    double least = Double.POSITIVE_INFINITY;
    double most = 0.0;
    for (Coordinate c : ring) {
      least = Math.min(least, c.distance(middle));
      most = Math.max(most, c.distance(middle));
    }
    return most - least < 0.02 * most ? most : 0.0;
  }
}
