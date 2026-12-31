package to.etc.rr.viz;

import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.geom.PathIterator;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.Polygon;
import to.etc.rr.PairTrouble;
import to.etc.rr.RoutingResult;
import to.etc.rr.board.Board;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pair;
import to.etc.rr.plan.Diagnosis;

/**
 * The picture of a differential pair that could not be laid (T102): on the left the whole way it wanted, on the right the place
 * of the trouble drawn large. It is shown in the window of notes, whose SVG reader knows no text, no titles and no clipping: so the
 * labels are drawn as outlines, and what reaches out of a part is cut by the geometry.
 */
public final class PairPicture {
  private PairPicture() {}

  private static final GeometryFactory GF = new GeometryFactory();

  /** Pixels: a part's side, the edge round it, the line of words under it. */
  private static final double SIDE = 560.0;

  private static final double EDGE = 12.0;
  private static final double FOOT = 64.0;

  private static final String GROUND = "#14181a";
  private static final String BOARD = "#1d2a22";
  private static final String KEEPOUT = "#4a2020";
  private static final String PAD = "#7d7f78";
  private static final String VIA = "#9aa4ad";
  private static final String P = "#b6f35a";
  private static final String N = "#4fc3ff";
  private static final String WAY = "#ffffff";
  private static final String TIGHT = "#ff3fd0";
  private static final String WORDS = "#e8e4da";

  /** What is drawn, for both parts. {@code by}: the nets of the traces in the way. */
  private record Scene(
      Board board, RoutingResult laid, Pair pair, List<Pad> pads, List<Pad> named, List<Diagnosis.Open> open, Set<Integer> by) {}

  /** A part of the picture: the board's area {@code of}, drawn from ({@code left}, {@code top}). */
  private record Part(Envelope of, double left, double top) {
    double scale() {
      return SIDE / of.getWidth();
    }

    double x(double x) {
      return left + (x - of.getMinX()) * scale();
    }

    double y(double y) {
      return top + (of.getMaxY() - y) * scale();
    }

    boolean holds(double x, double y) {
      return of.contains(x, y);
    }
  }

  /**
   * The picture of {@code pair}, which {@code laid} (the routing of the pairs alone) left open. {@code pads}: all its pads; {@code named}: those
   * the reason names. {@code layer} (-1: none), {@code x}, {@code y}: the place of the trouble.
   */
  public static String draw(
      Board board, RoutingResult laid, Pair pair, int wide, List<Pad> pads, List<Pad> named, List<Diagnosis.Open> open, int layer, double x, double y) {
    Set<Integer> by = new LinkedHashSet<>();
    for (Diagnosis.Open o : open) {
      for (Diagnosis.Blocker b : o.blockers()) {
        if (b.kind() == Diagnosis.Kind.WIRE && b.net() != wide && b.net() != pair.p() && b.net() != pair.n()) {
          Pair q = PairTrouble.pairOf(laid, b.net());
          if (q == null) {
            by.add(b.net());
          } else if (!q.name().equals(pair.name())) { // (its own trace to its pads is not in its way)
            by.add(q.p());
            by.add(q.n());
          }
        }
      }
    }
    Scene s = new Scene(board, laid, pair, pads, named, open, by);

    Envelope whole = new Envelope();
    for (Pad q : pads) {
      whole.expandToInclude(q.shape.getEnvelopeInternal());
    }
    for (Diagnosis.Open o : open) {
      for (double[] p : o.way()) {
        whole.expandToInclude(p[1], p[2]);
      }
    }
    whole.expandToInclude(x, y);
    double body = 2.0 * pair.width() + (Double.isNaN(pair.gap()) ? board.rules.clearance(pair.p()) : pair.gap());
    double half = Math.min(15.0, Math.max(2.0, 7.0 * body));
    if (open.isEmpty()) { // (the pads that cannot be brought together: all of them in it)
      Envelope e = new Envelope(x, x, y, y);
      for (Pad q : named.isEmpty() ? pads : named) {
        e.expandToInclude(q.shape.getEnvelopeInternal());
      }
      half = Math.max(half, 0.6 * Math.max(e.getWidth(), e.getHeight()));
    }
    Part left = new Part(square(whole, 1.08, 2.0 * half), EDGE, EDGE);
    Part right = new Part(new Envelope(x - half, x + half, y - half, y + half), 2.0 * EDGE + SIDE, EDGE);

    double width = 2.0 * SIDE + 3.0 * EDGE;
    double height = SIDE + EDGE + FOOT;
    StringBuilder out = new StringBuilder();
    out.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(f(width)).append("\" height=\"").append(f(height))
        .append("\" viewBox=\"0 0 ").append(f(width)).append(' ').append(f(height)).append("\">\n");
    rect(out, 0, 0, width, height, GROUND, null);
    part(out, s, left, false);
    part(out, s, right, true);
    // where the close view lies in the whole one
    Envelope in = right.of().intersection(left.of());
    if (in.getWidth() < 0.8 * left.of().getWidth()) {
      double w = Math.max(10.0, in.getWidth() * left.scale());
      double h = Math.max(10.0, in.getHeight() * left.scale());
      rect(out, left.x(in.centre().x) - w / 2.0, left.y(in.centre().y) - h / 2.0, w, h, "none", TIGHT);
    }
    for (Part p : List.of(left, right)) {
      rect(out, p.left(), p.top(), SIDE, SIDE, "none", "#5a625c");
      bar(out, p);
    }
    double base = SIDE + EDGE + 20.0;
    text(out, EDGE, base, 14.0, WORDS, pair.name() + (open.isEmpty() ? ": its pads" : ": the way it wanted"));
    text(out, 2.0 * EDGE + SIDE, base, 14.0, WORDS, "The trouble, large" + (layer >= 0 && layer < board.layers.size() ? ": " + board.layers.get(layer) : ""));
    double at = EDGE;
    double low = base + 26.0;
    at = key(out, at, low, P, "P");
    at = key(out, at, low, N, "N");
    for (int l : layersUsed(s)) {
      at = key(out, at, low, colour(l), board.layers.get(l));
    }
    if (!open.isEmpty()) {
      at = key(out, at, low, WAY, "the way");
      key(out, at, low, TIGHT, "no room");
    }
    return out.append("</svg>\n").toString();
  }

  private static void part(StringBuilder out, Scene s, Part p, boolean large) {
    Geometry window = GF.toGeometry(p.of());
    shape(out, p, window, s.board().outline, BOARD, 1.0);
    for (Obstacle o : s.board().obstacles) {
      if (o.netId < 0) {
        shape(out, p, window, o.shape, KEEPOUT, 0.7);
      }
    }
    // the laid pairs, what is in the way clear and the rest faint; the front last, on top
    List<Integer> wires = new ArrayList<>(s.laid().polylines.keySet());
    wires.sort(java.util.Comparator.comparingInt((Integer w) -> -s.laid().wireLayer.getOrDefault(w, 0)).thenComparingInt(w -> w));
    for (int w : wires) {
      int net = s.laid().wireNet.getOrDefault(w, -1);
      double mm = s.laid().board.rules.drawn(net);
      line(out, p, window, s.laid().polylines.get(w), mm, colour(s.laid().wireLayer.getOrDefault(w, 0)), s.by().contains(net) ? 0.95 : 0.4);
    }
    for (Pad v : s.laid().vias) {
      shape(out, p, window, v.shape, VIA, s.by().contains(v.netId) ? 1.0 : 0.6);
    }
    for (Pad q : s.board().pads) {
      if (q.netId != s.pair().p() && q.netId != s.pair().n()) {
        shape(out, p, window, q.shape, q.isVia ? VIA : PAD, q.on(0) ? 0.75 : 0.35); // (a pad of the back alone: faint)
      }
    }
    for (Pad q : s.pads()) {
      shape(out, p, window, q.shape, q.netId == s.pair().p() ? P : N, 1.0);
    }
    for (Diagnosis.Open o : s.open()) {
      if (o.way().isEmpty()) { // (shut in: the straight line to where it had to go)
        straight(out, p, s, o);
      }
      for (int i = 1; i < o.way().size(); i++) {
        double[] a = o.way().get(i - 1);
        double[] b = o.way().get(i);
        dashed(out, p, a[1], a[2], b[1], b[2], WAY, 2.0);
        if (a[0] != b[0]) { // (it changes its layer there)
          ring(out, p, b[1], b[2], 5.0, WAY, 1.5);
        }
      }
      for (Diagnosis.Tight t : o.tight()) {
        ring(out, p, t.x(), t.y(), large ? 12.0 : 4.0, TIGHT, large ? 3.0 : 2.0);
      }
      if (o.layer() >= 0) {
        ring(out, p, o.x(), o.y(), large ? 12.0 : 4.0, TIGHT, large ? 3.0 : 2.0);
      }
    }
    if (s.open().isEmpty() && s.named().size() >= 2) {
      double[] a = s.named().get(0).centre();
      double[] b = s.named().get(s.named().size() - 1).centre();
      dashed(out, p, a[0], a[1], b[0], b[1], TIGHT, 2.0);
    }
    // names: in the whole view the pair's own pads, in the close one also those of others that are large enough to hold one
    List<Envelope> taken = new ArrayList<>();
    List<Pad> own = new ArrayList<>(s.named()); // (those the reason names have the first choice of a place)
    for (Pad q : s.pads()) {
      if (!own.contains(q)) {
        own.add(q);
      }
    }
    for (Pad q : own) {
      beside(out, p, q, taken);
    }
    if (large) {
      for (Pad q : s.board().pads) {
        if (!q.isVia && q.netId != s.pair().p() && q.netId != s.pair().n()) {
          inside(out, p, q, taken);
        }
      }
      Set<String> told = new LinkedHashSet<>();
      for (int net : s.by()) {
        name(out, p, window, s, net, taken, told);
      }
    }
  }

  private static void straight(StringBuilder out, Part p, Scene s, Diagnosis.Open o) {
    double[] a = null;
    double[] b = null;
    for (Pad q : s.laid().board.pads) {
      a = q.padId == o.src() ? q.centre() : a;
      b = q.padId == o.dst() ? q.centre() : b;
    }
    if (a != null && b != null) {
      dashed(out, p, a[0], a[1], b[0], b[1], WAY, 1.0);
    }
  }

  /** The name of a trace in the way, at the middle of its longest piece in the view; a pair's two traces have the pair's name, once. */
  private static void name(StringBuilder out, Part p, Geometry window, Scene s, int net, List<Envelope> taken, Set<String> told) {
    double best = 0.0;
    double[] at = null;
    for (var e : s.laid().polylines.entrySet()) {
      if (s.laid().wireNet.getOrDefault(e.getKey(), -1) != net) {
        continue;
      }
      List<double[]> pts = e.getValue();
      for (int i = 1; i < pts.size(); i++) {
        Geometry g = piece(pts.get(i - 1), pts.get(i)).intersection(window);
        if (g.getLength() > best) {
          best = g.getLength();
          Coordinate c = g.getCentroid().getCoordinate();
          at = new double[] {c.x, c.y};
        }
      }
    }
    Pair of = PairTrouble.pairOf(s.laid(), net);
    String name = of != null ? of.name() : s.board().netNames.getOrDefault(net, String.valueOf(net));
    if (at != null && told.add(name)) {
      double size = 12.0;
      double wide = 0.56 * size * name.length();
      double left = Math.max(p.left() + 4.0, Math.min(p.left() + SIDE - wide - 4.0, p.x(at[0]) - wide / 2.0));
      double y = Math.max(p.top() + size + 2.0, Math.min(p.top() + SIDE - 6.0, p.y(at[1])));
      Envelope room = new Envelope(left - 3.0, left + wide + 3.0, y - size, y + 5.0);
      for (int i = 0; i < 6 && hits(room, taken); i++) { // (below the names that are there)
        y += y + 2.0 * size < p.top() + SIDE ? size + 6.0 : 0.0;
        room = new Envelope(left - 3.0, left + wide + 3.0, y - size, y + 5.0);
      }
      taken.add(room);
      rect(out, room.getMinX(), room.getMinY(), room.getWidth(), room.getHeight(), GROUND, null);
      text(out, left, y, size, WORDS, name);
    }
  }

  private static boolean hits(Envelope e, List<Envelope> taken) {
    return taken.stream().anyMatch(t -> t.intersects(e));
  }

  /** The name of a pad of the pair beside it: right, left, above or below, the first that is free. */
  private static void beside(StringBuilder out, Part p, Pad q, List<Envelope> taken) {
    double[] c = q.centre();
    if (q.name == null || !p.holds(c[0], c[1])) {
      return;
    }
    double size = 13.0;
    double wide = 0.6 * size * q.name.length();
    Envelope e = q.shape.getEnvelopeInternal();
    double x = p.x(c[0]);
    double y = p.y(c[1]);
    double w = e.getWidth() * p.scale() / 2.0 + 5.0;
    double h = e.getHeight() * p.scale() / 2.0 + 4.0;
    double[][] at = {{x + w, y + 0.35 * size}, {x - w - wide, y + 0.35 * size}, {x - wide / 2.0, y - h}, {x - wide / 2.0, y + h + 0.8 * size}};
    Envelope frame = new Envelope(p.left(), p.left() + SIDE, p.top(), p.top() + SIDE);
    for (double[] a : at) {
      Envelope room = new Envelope(a[0] - 1.0, a[0] + wide + 1.0, a[1] - 0.85 * size, a[1] + 0.25 * size);
      if (frame.contains(room) && !hits(room, taken)) {
        taken.add(room);
        rect(out, room.getMinX(), room.getMinY(), room.getWidth(), room.getHeight(), GROUND, null);
        text(out, a[0], a[1], size, WORDS, q.name);
        return;
      }
    }
  }

  /** The name of another net's pad on it, where it has the room. */
  private static void inside(StringBuilder out, Part p, Pad q, List<Envelope> taken) {
    if (q.name == null) {
      return;
    }
    double size = 11.0;
    double wide = 0.6 * size * q.name.length();
    double[] c = q.centre();
    double x = p.x(c[0]);
    double y = p.y(c[1]);
    Envelope e = q.shape.getEnvelopeInternal();
    Envelope room = new Envelope(x - wide / 2.0, x + wide / 2.0, y - size / 2.0, y + size / 2.0);
    if (e.getWidth() * p.scale() > wide + 2.0 && e.getHeight() * p.scale() > size
        && new Envelope(p.left(), p.left() + SIDE, p.top(), p.top() + SIDE).contains(room) && !hits(room, taken)) {
      taken.add(room);
      text(out, x - 0.47 * wide, y + 0.35 * size, size, "#0d0f0e", q.name);
    }
  }

  /** The layers the laid pairs run on. */
  private static Set<Integer> layersUsed(Scene s) {
    return new java.util.TreeSet<>(s.laid().wireLayer.values());
  }

  private static String colour(int layer) {
    return Svg.LAYER_COLORS[Math.floorMod(layer, Svg.LAYER_COLORS.length)];
  }

  /** The square round {@code e}, {@code more} times its longer side and at least {@code least} wide. */
  private static Envelope square(Envelope e, double more, double least) {
    double h = Math.max(least, more * Math.max(e.getWidth(), e.getHeight())) / 2.0;
    Coordinate c = e.centre();
    return new Envelope(c.x - h, c.x + h, c.y - h, c.y + h);
  }

  // ---- marks on the picture ----

  private static void shape(StringBuilder out, Part p, Geometry window, Geometry g, String fill, double opacity) {
    if (!g.getEnvelopeInternal().intersects(p.of())) {
      return;
    }
    Geometry in = p.of().contains(g.getEnvelopeInternal()) ? g : cut(g, window);
    StringBuilder d = new StringBuilder();
    for (int i = 0; i < in.getNumGeometries(); i++) {
      if (in.getGeometryN(i) instanceof Polygon q) {
        ring(d, p, q.getExteriorRing());
        for (int k = 0; k < q.getNumInteriorRing(); k++) {
          ring(d, p, q.getInteriorRingN(k));
        }
      }
    }
    if (!d.isEmpty()) {
      out.append("<path d=\"").append(d).append("\" fill=\"").append(fill).append("\" fill-rule=\"evenodd\" opacity=\"").append(f(opacity)).append("\"/>\n");
    }
  }

  private static Geometry cut(Geometry g, Geometry window) {
    try {
      return g.intersection(window);
    } catch (org.locationtech.jts.geom.TopologyException e) { // (an outline that crosses itself)
      return g.buffer(0.0).intersection(window);
    }
  }

  private static void ring(StringBuilder d, Part p, LineString r) {
    Coordinate[] c = r.getCoordinates();
    for (int i = 0; i < c.length - 1; i++) {
      d.append(i == 0 ? 'M' : 'L').append(f(p.x(c[i].x))).append(' ').append(f(p.y(c[i].y)));
    }
    d.append('Z');
  }

  private static void line(StringBuilder out, Part p, Geometry window, List<double[]> pts, double mm, String colour, double opacity) {
    if (pts == null || pts.size() < 2) {
      return;
    }
    Coordinate[] c = new Coordinate[pts.size()];
    for (int i = 0; i < c.length; i++) {
      c[i] = new Coordinate(pts.get(i)[0], pts.get(i)[1]);
    }
    LineString whole = GF.createLineString(c);
    if (!whole.getEnvelopeInternal().intersects(p.of())) {
      return;
    }
    Geometry in = p.of().contains(whole.getEnvelopeInternal()) ? whole : whole.intersection(window);
    for (int i = 0; i < in.getNumGeometries(); i++) {
      if (in.getGeometryN(i) instanceof LineString l && l.getNumPoints() > 1) {
        StringBuilder d = new StringBuilder();
        for (Coordinate q : l.getCoordinates()) {
          d.append(d.isEmpty() ? 'M' : 'L').append(f(p.x(q.x))).append(' ').append(f(p.y(q.y)));
        }
        out.append("<path d=\"").append(d).append("\" fill=\"none\" stroke=\"").append(colour).append("\" stroke-width=\"")
            .append(f(Math.max(1.0, mm * p.scale()))).append("\" stroke-linejoin=\"round\" opacity=\"").append(f(opacity)).append("\"/>\n");
      }
    }
  }

  private static LineString piece(double[] a, double[] b) {
    return GF.createLineString(new Coordinate[] {new Coordinate(a[0], a[1]), new Coordinate(b[0], b[1])});
  }

  private static void dashed(StringBuilder out, Part p, double ax, double ay, double bx, double by, String colour, double px) {
    Geometry g = piece(new double[] {ax, ay}, new double[] {bx, by}).intersection(GF.toGeometry(p.of()));
    if (g instanceof LineString l && l.getNumPoints() > 1) {
      Coordinate a = l.getCoordinateN(0);
      Coordinate b = l.getCoordinateN(l.getNumPoints() - 1);
      out.append("<path d=\"M").append(f(p.x(a.x))).append(' ').append(f(p.y(a.y))).append('L').append(f(p.x(b.x))).append(' ').append(f(p.y(b.y)))
          .append("\" fill=\"none\" stroke=\"").append(colour).append("\" stroke-width=\"").append(f(px)).append("\" stroke-dasharray=\"6 4\"/>\n");
    }
  }

  private static void ring(StringBuilder out, Part p, double x, double y, double r, String colour, double px) {
    if (p.holds(x, y)) {
      out.append("<circle cx=\"").append(f(p.x(x))).append("\" cy=\"").append(f(p.y(y))).append("\" r=\"").append(f(r))
          .append("\" fill=\"none\" stroke=\"").append(colour).append("\" stroke-width=\"").append(f(px)).append("\"/>\n");
    }
  }

  private static void rect(StringBuilder out, double x, double y, double w, double h, String fill, String stroke) {
    out.append("<rect x=\"").append(f(x)).append("\" y=\"").append(f(y)).append("\" width=\"").append(f(w)).append("\" height=\"").append(f(h))
        .append("\" fill=\"").append(fill).append('"').append(stroke == null ? "" : " stroke=\"" + stroke + "\" stroke-width=\"1.5\"").append("/>\n");
  }

  /** A length to read the part by: 1, 2 or 5 times a power of ten, about a quarter of its side. */
  private static void bar(StringBuilder out, Part p) {
    double most = p.of().getWidth() / 4.0;
    double mm = Math.pow(10.0, Math.floor(Math.log10(most)));
    mm = 5.0 * mm <= most ? 5.0 * mm : 2.0 * mm <= most ? 2.0 * mm : mm;
    double x = p.left() + 10.0;
    double y = p.top() + SIDE - 12.0;
    String said = to.etc.rr.util.Num.g(mm) + " mm";
    double w = mm * p.scale();
    rect(out, x - 5.0, y - 22.0, Math.max(w, 60.0) + 10.0, 30.0, GROUND, null);
    rect(out, x, y, w, 3.0, WORDS, null);
    text(out, x, y - 6.0, 12.0, WORDS, said);
  }

  /** A colour and what it means; where the next begins. */
  private static double key(StringBuilder out, double x, double y, String colour, String said) {
    rect(out, x, y - 10.0, 18.0, 10.0, colour, null);
    text(out, x + 23.0, y, 12.0, WORDS, said);
    return x + 23.0 + 0.6 * 12.0 * said.length() + 16.0;
  }

  /** Words as outlines; where there is no font to take them from, as text. */
  private static void text(StringBuilder out, double x, double y, double size, String colour, String words) {
    PathIterator it;
    try {
      it = new Font(Font.SANS_SERIF, Font.PLAIN, 100)
          .createGlyphVector(new FontRenderContext(null, true, true), words).getOutline().getPathIterator(null);
    } catch (RuntimeException | LinkageError e) {
      out.append("<text x=\"").append(f(x)).append("\" y=\"").append(f(y)).append("\" font-family=\"sans-serif\" font-size=\"").append(f(size))
          .append("\" fill=\"").append(colour).append("\">").append(Svg.esc(words)).append("</text>\n");
      return;
    }
    StringBuilder d = new StringBuilder();
    double[] c = new double[6];
    double k = size / 100.0;
    for (; !it.isDone(); it.next()) {
      int kind = it.currentSegment(c);
      int n = kind == PathIterator.SEG_CLOSE ? 0 : kind == PathIterator.SEG_CUBICTO ? 3 : kind == PathIterator.SEG_QUADTO ? 2 : 1;
      d.append(switch (kind) {
        case PathIterator.SEG_MOVETO -> 'M';
        case PathIterator.SEG_LINETO -> 'L';
        case PathIterator.SEG_QUADTO -> 'Q';
        case PathIterator.SEG_CUBICTO -> 'C';
        default -> 'Z';
      });
      for (int i = 0; i < n; i++) {
        d.append(i > 0 ? " " : "").append(f(x + k * c[2 * i])).append(' ').append(f(y + k * c[2 * i + 1]));
      }
    }
    if (!d.isEmpty()) {
      out.append("<path d=\"").append(d).append("\" fill=\"").append(colour).append("\"/>\n");
    }
  }

  private static String f(double v) {
    String s = String.format(Locale.ROOT, "%.2f", v);
    return s.endsWith(".00") ? s.substring(0, s.length() - 3) : s;
  }
}
