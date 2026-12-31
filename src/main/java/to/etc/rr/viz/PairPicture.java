package to.etc.rr.viz;

import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.geom.PathIterator;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.operation.distance.DistanceOp;
import org.locationtech.jts.simplify.DouglasPeuckerSimplifier;
import to.etc.rr.PairTrouble;
import to.etc.rr.RoutingResult;
import to.etc.rr.board.Board;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pair;
import to.etc.rr.plan.Diagnosis;
import to.etc.rr.util.Num;

/**
 * The picture of a differential pair that could not be laid (T102, drawn anew in T105), for one who knows nothing of how the router works:
 * on the left the whole way it tried, and under it in words what went wrong; on the right that place, large. The pair is drawn as it would
 * lie there, its two traces bright, at their width; what is in its way in duller colours, each with its name; an arrow over the widest free
 * space there, with how wide it is and what the pair needs; the rest grey.
 *
 * <p>It is shown in the window of notes, whose SVG reader knows no text, no titles and no clipping: so the words are drawn as
 * outlines, and what reaches out of a part is cut by the geometry.
 */
public final class PairPicture {
  private PairPicture() {}

  private static final GeometryFactory GF = new GeometryFactory();

  /** Pixels: the side of the whole view and of the close one, and the edge round them. */
  private static final double SMALL = 400.0;

  private static final double LARGE = 720.0;
  private static final double EDGE = 12.0;

  private static final String GROUND = "#14181a";
  private static final String BOARD = "#1d2a22";
  private static final String KEEPOUT = "#4a2020";
  private static final String GREY = "#8b908a";
  private static final String P = "#b6f35a";
  private static final String N = "#4fc3ff";
  private static final String WAY = "#ffffff";
  private static final String TIGHT = "#ff3fd0";
  private static final String WORDS = "#e8e4da";

  /** The colour of a pad of another net that the words name. */
  private static final String TOLD = "#d9a441";

  /** The colours of what is in the way, in their order: told apart, and all duller than the pair that was not laid. */
  private static final String[] THEIRS = {"#a06f3c", "#7d6a9e", "#94893f", "#96605a", "#4f857a", "#7f6f62"};

  /**
   * What is drawn, in both parts. {@code layer}: the trouble's (-1: none). {@code by}: the nets in the way, each with its colour (a
   * pair's two have one). {@code told}: the pads of other nets that the words under the picture name ({@link #told}). {@code zone}: the gap and the way on its layer, as wide as the pair. {@code body}: mm, the pair's width over both traces. {@code gate}: the gap without room, null if none.
   */
  private record Scene(
      Board board, RoutingResult laid, Pair pair, List<Pad> pads, List<Pad> named, List<Diagnosis.Open> open, int layer,
      Map<Integer, String> by, List<Pad> told, double body, Gate gate, Geometry zone, boolean lead, String reason) {
    /** Whether {@code shape} of {@code net} is drawn as in the way: any of a pair in the way, of another net only what lies on the gap or the way. */
    boolean blocks(int net, Geometry shape) {
      return by.containsKey(net) && (PairTrouble.pairOf(laid, net) != null || zone.intersects(shape));
    }

    Scene with(List<Pad> names) {
      return new Scene(board, laid, pair, pads, named, open, layer, by, names, body, gate, zone, lead, reason);
    }

    /** What is shown of the pad {@code q} that the words name: itself, or where it is not on the trouble's layer the via that brings it there (itself if none). */
    Pad shown(Pad q) {
      if (layer >= 0 && !q.on(layer)) {
        for (Pad v : laid.board.pads) {
          if (v.boneOf == q.padId && v.on(layer)) {
            return v;
          }
        }
      }
      return q;
    }

    /** Whether the wire lies on the trouble's layer (or that is not known). */
    boolean here(int wire) {
      return layer < 0 || laid.wireLayer.getOrDefault(wire, 0) == layer;
    }

    boolean blocks(int wire) {
      int net = laid.wireNet.getOrDefault(wire, -1);
      List<double[]> pts = laid.polylines.get(wire);
      return by.containsKey(net) && pts.size() > 1 && blocks(net, string(pts)) && (PairTrouble.pairOf(laid, net) != null || layer < 0 || laid.wireLayer.getOrDefault(wire, 0) == layer);
    }
  }

  /**
   * A gap with no room: from the copper at its one end to that at its other. {@code freeA}, {@code freeB}: the ends of the widest place in
   * it that nothing lies on, from copper to copper.
   * {@code owe}: the ends the pair keeps its clearance from (its own copper is none). {@code nets}: whose traces and vias lie on it.
   */
  private record Gate(Coordinate a, Coordinate b, String from, String to, int owe, Coordinate freeA, Coordinate freeB, Set<Integer> nets) {
    double free() {
      return freeA.distance(freeB);
    }

    double length() {
      return a.distance(b);
    }

    Coordinate middle() {
      return new Coordinate((a.x + b.x) / 2.0, (a.y + b.y) / 2.0);
    }
  }

  /** A part of the picture: the board's area {@code of}, drawn {@code side} pixels wide from ({@code left}, {@code top}). */
  private record Part(Envelope of, double left, double top, double side) {
    double scale() {
      return side / of.getWidth();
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

    Envelope frame() {
      return new Envelope(left + 2.0, left + side - 2.0, top + 2.0, top + side - 2.0);
    }

    /** The board's area under a rectangle of the picture. */
    Geometry under(Envelope e) {
      double x0 = of.getMinX() + (e.getMinX() - left) / scale();
      double x1 = of.getMinX() + (e.getMaxX() - left) / scale();
      double y1 = of.getMaxY() - (e.getMinY() - top) / scale();
      double y0 = of.getMaxY() - (e.getMaxY() - top) / scale();
      return GF.toGeometry(new Envelope(x0, x1, y0, y1));
    }
  }

  /**
   * The picture of {@code pair}, which {@code laid} (the routing of the pairs alone) left open. {@code pads}: all its pads; {@code named}: those
   * the reason names. {@code lead}: the pair has its way, and {@code open} are its traces from there to its pads. {@code reason}: why it was
   * not laid, in the router's words. {@code layer} (-1: none), {@code x}, {@code y}: the place of the trouble.
   */
  public static String draw(
      Board board, RoutingResult laid, Pair asked, int wide, List<Pad> pads, List<Pad> named, List<Diagnosis.Open> open,
      boolean lead, String reason, int layer, double x, double y) {
    // (without a KiCad project beside the board the pair has no width of its own: its traces are the net's, as PairNets.join takes them)
    double each = Math.max(Math.max(board.rules.drawn(asked.p()), board.rules.drawn(asked.n())), Double.isNaN(asked.width()) ? 0.0 : asked.width());
    Pair pair = new Pair(asked.name(), asked.p(), asked.n(), asked.gap(), each, asked.skew(), asked.areaGap());
    double body = 2.0 * pair.width() + (Double.isNaN(pair.gap()) ? board.rules.clearance(pair.p()) : pair.gap());
    Set<Integer> own = new LinkedHashSet<>(List.of(pair.p(), pair.n(), wide));
    Diagnosis.Tight tight = null;
    List<double[]> way = List.of();
    int side = -1; // (the net of the trace to a pad, where it is that which is open)
    for (Diagnosis.Open o : open) {
      if (tight == null && !o.tight().isEmpty()) {
        tight = PairTrouble.worst(o);
        way = o.way();
        side = lead ? o.net() : -1;
      }
    }
    Gate gate = tight == null ? null : gate(board, laid, pair, own, tight, way, side);
    // what is in the way: what the reason names, and what lies on the gap
    Set<Integer> nets = new LinkedHashSet<>(gate == null ? Set.of() : gate.nets());
    for (Diagnosis.Open o : open) {
      for (Diagnosis.Blocker b : o.blockers()) {
        if (b.kind() == Diagnosis.Kind.WIRE) {
          nets.add(b.net());
        }
      }
    }
    Map<Integer, String> by = new LinkedHashMap<>();
    Map<String, String> colours = new LinkedHashMap<>();
    for (int net : nets) {
      Pair q = PairTrouble.pairOf(laid, net);
      if (own.contains(net) || q != null && q.name().equals(pair.name())) {
        continue; // (its own trace to its pads is not in its way)
      }
      String c = colours.computeIfAbsent(name(laid, net), k -> THEIRS[colours.size() % THEIRS.length]);
      by.put(net, c);
      if (q != null) {
        by.put(q.p(), c);
        by.put(q.n(), c);
      }
    }
    List<Geometry> zone = new ArrayList<>();
    if (gate != null) {
      zone.add(GF.createLineString(new Coordinate[] {gate.a(), gate.b()}).buffer(1e-3));
    }
    for (Diagnosis.Open o : open) {
      for (int i = 1; i < o.way().size(); i++) {
        double[] a = o.way().get(i - 1);
        double[] b = o.way().get(i);
        if (a[0] == b[0] && (layer < 0 || a[0] == layer)) {
          zone.add(piece(new double[] {a[1], a[2]}, new double[] {b[1], b[2]}).buffer(body / 2.0));
        }
      }
    }
    Scene bare = new Scene(board, laid, pair, pads, named, open, layer, by, List.of(), lead ? pair.width() : body, gate, org.locationtech.jts.operation.union.UnaryUnionOp.union(zone, GF), lead, reason);
    Scene s = bare.with(told(board, pair, String.join(" ", story(bare, colours.keySet())), x, y));

    Envelope whole = new Envelope(x, x, y, y);
    for (Pad q : pads) {
      whole.expandToInclude(q.shape.getEnvelopeInternal());
    }
    for (Diagnosis.Open o : open) {
      for (double[] p : o.way()) {
        whole.expandToInclude(p[1], p[2]);
      }
    }
    double half = Math.min(15.0, Math.max(2.0, 6.0 * body));
    Coordinate at = new Coordinate(x, y);
    if (gate != null) {
      at = gate.middle();
      half = Math.max(half, Math.min(15.0, 0.62 * gate.length()));
    }
    if (open.isEmpty()) { // (the pads that cannot be brought together: all of them in it)
      Envelope e = new Envelope(x, x, y, y);
      for (Pad q : named.isEmpty() ? pads : named) {
        e.expandToInclude(q.shape.getEnvelopeInternal());
      }
      half = Math.max(half, 0.6 * Math.max(e.getWidth(), e.getHeight()));
    }
    Part left = new Part(square(whole, 1.15, 2.0 * half), EDGE, EDGE, SMALL);
    Part right = new Part(new Envelope(at.x - half, at.x + half, at.y - half, at.y + half), 2.0 * EDGE + SMALL, EDGE, LARGE);

    double width = SMALL + LARGE + 3.0 * EDGE;
    double height = LARGE + 2.0 * EDGE;
    StringBuilder out = new StringBuilder();
    out.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(f(width)).append("\" height=\"").append(f(height))
        .append("\" viewBox=\"0 0 ").append(f(width)).append(' ').append(f(height)).append("\">\n");
    rect(out, 0, 0, width, height, GROUND, null);
    whole(out, s, left, right.of());
    close(out, s, right);
    for (Part p : List.of(left, right)) {
      rect(out, p.left(), p.top(), p.side(), p.side(), "none", "#5a625c");
      bar(out, p);
    }
    words(out, s, colours);
    return out.append("</svg>\n").toString();
  }

  /**
   * The pads of other nets than the pair's that {@code words} name, in the board's order: "U1-A18", and "U1-A18/B18" for two of one part. Of
   * several with one name the one nearest to ({@code x}, {@code y}).
   */
  public static List<Pad> told(Board board, Pair pair, String words, double x, double y) {
    Set<String> names = new LinkedHashSet<>();
    for (String word : words.split("[\\s,;:]+")) {
      String w = word.endsWith(".") ? word.substring(0, word.length() - 1) : word;
      names.add(w);
      String[] of = w.split("/");
      int cut = of.length == 0 ? -1 : of[0].lastIndexOf('-');
      for (int i = 0; i < of.length && cut > 0; i++) {
        names.add(i == 0 ? of[0] : of[0].substring(0, cut + 1) + of[i]);
      }
    }
    Map<String, Pad> out = new LinkedHashMap<>();
    for (Pad q : board.pads) {
      if (q.name != null && !q.isVia && q.boneOf < 0 && q.netId != pair.p() && q.netId != pair.n() && names.contains(q.name)) {
        out.merge(q.name, q, (a, b) -> Math.hypot(b.centre()[0] - x, b.centre()[1] - y) < Math.hypot(a.centre()[0] - x, a.centre()[1] - y) ? b : a);
      }
    }
    return List.copyOf(out.values());
  }

  // ---- the two parts ----

  /** The whole way: the board and the other pairs faint, the way and the pair's ends clear, and where the close view lies. */
  private static void whole(StringBuilder out, Scene s, Part p, Envelope close) {
    Geometry window = GF.toGeometry(p.of());
    ground(out, s, p, window, 0.3);
    way(out, s, p, 0.012 * p.of().getWidth(), false);
    List<Envelope> taken = new ArrayList<>();
    double w = Math.max(16.0, close.getWidth() * p.scale());
    Envelope there = new Envelope(p.x(close.centre().x) - w / 2.0, p.x(close.centre().x) + w / 2.0, p.y(close.centre().y) - w / 2.0, p.y(close.centre().y) + w / 2.0);
    boolean apart = close.getWidth() < 0.8 * p.of().getWidth();
    if (apart) {
      Envelope in = there.intersection(p.frame());
      rect(out, in.getMinX(), in.getMinY(), in.getWidth(), in.getHeight(), "none", TIGHT);
      taken.add(in);
    }
    List<Geometry> clear = new ArrayList<>();
    for (Pad q : s.pads()) {
      clear.add(q.shape);
    }
    for (List<Pad> end : ends(s.pads(), 0.06 * p.of().getWidth())) {
      Envelope e = new Envelope();
      end.forEach(q -> e.expandToInclude(q.shape.getEnvelopeInternal()));
      circle(out, p, e.centre().x, e.centre().y, Math.max(6.0, 0.6 * p.scale() * Math.max(e.getWidth(), e.getHeight())), WORDS, 1.5);
      label(out, p, e.centre(), padNames(end), WORDS, taken, clear, 13.0);
    }
    if (apart) {
      label(out, p, close.centre(), "the trouble: see right", TIGHT, taken, clear, 13.0);
    }
  }

  /** The place of the trouble. */
  private static void close(StringBuilder out, Scene s, Part p) {
    Geometry window = GF.toGeometry(p.of());
    ground(out, s, p, window, 0.45);
    // what is in the way, over the rest
    List<Geometry> clear = new ArrayList<>(); // (what no label should lie on)
    for (int w : wires(s)) {
      int net = s.laid().wireNet.getOrDefault(w, -1);
      if (s.blocks(w) && s.here(w)) {
        double mm = s.laid().board.rules.drawn(net);
        line(out, p, window, s.laid().polylines.get(w), mm, s.by().get(net), 1.0);
        clear.add(string(s.laid().polylines.get(w)).buffer(mm / 2.0));
      }
    }
    for (Pad v : s.laid().vias) {
      if (s.blocks(v.netId, v.shape)) {
        shape(out, p, window, v.shape, s.by().get(v.netId), 1.0);
        clear.add(v.shape);
      }
    }
    for (Pad q : s.pads()) {
      shape(out, p, window, q.shape, q.netId == s.pair().p() ? P : N, 1.0);
      clear.add(q.shape);
    }
    for (Pad q : s.told()) {
      clear.add(s.shown(q).shape);
    }
    List<Geometry> way = way(out, s, p, (s.lead() ? 0.35 : 0.8) * s.body(), true);
    clear.addAll(way);
    List<Envelope> taken = new ArrayList<>();
    taken.add(new Envelope(p.left(), p.left() + 0.3 * p.side(), p.top() + p.side() - 40.0, p.top() + p.side())); // (the length to read by)
    Gate g = s.gate();
    if (g != null) {
      gate(out, p, g);
      clear.add(GF.createLineString(new Coordinate[] {g.freeA(), g.freeB()}).buffer(8.0 / p.scale()));
    }
    for (Diagnosis.Open o : s.open()) {
      if (g == null) {
        Diagnosis.Tight t = PairTrouble.worst(o);
        if (t != null) {
          circle(out, p, t.x(), t.y(), 14.0, TIGHT, 3.0);
          label(out, p, new Coordinate(t.x(), t.y()), "no room here", TIGHT, taken, clear, 15.0);
        }
      }
      if (o.layer() >= 0) {
        circle(out, p, o.x(), o.y(), 14.0, TIGHT, 3.0);
        label(out, p, new Coordinate(o.x(), o.y()), "a rule was broken here", TIGHT, taken, clear, 14.0);
      }
    }
    if (s.open().isEmpty() && s.named().size() >= 2) {
      double[] a = s.named().get(0).centre();
      double[] b = s.named().get(s.named().size() - 1).centre();
      dashed(out, p, a[0], a[1], b[0], b[1], TIGHT, 2.5);
      clear.add(piece(a, b).buffer(6.0 / p.scale()));
      label(out, p, new Coordinate((a[0] + b[0]) / 2.0, (a[1] + b[1]) / 2.0), "the pair cannot start here", TIGHT, taken, clear, 15.0);
    }
    // the names, the most telling first: they have the first choice of a place
    if (g != null) {
      label(out, p, new Coordinate((g.freeA().x + g.freeB().x) / 2.0, (g.freeA().y + g.freeB().y) / 2.0), room(s), TIGHT, taken, clear, 15.0, false);
    }
    Coordinate it = null; // (the middle of the longest straight piece of the pair's way in the view)
    double most = 0.0;
    for (Diagnosis.Open o : s.open()) {
      for (int i = 1; i < o.way().size(); i++) {
        double[] a = o.way().get(i - 1);
        double[] b = o.way().get(i);
        if (a[0] == b[0] && (s.layer() < 0 || a[0] == s.layer())) {
          Geometry in = piece(new double[] {a[1], a[2]}, new double[] {b[1], b[2]}).intersection(window);
          if (in.getLength() > most) {
            most = in.getLength();
            it = in.getCentroid().getCoordinate();
          }
        }
      }
    }
    if (it != null && !way.isEmpty()) {
      Geometry all = org.locationtech.jts.operation.union.UnaryUnionOp.union(way);
      it = DistanceOp.nearestPoints(all, GF.createPoint(it))[0]; // (on it as it is drawn)
      label(out, p, it, shortName(s.pair().name()) + ": " + (s.lead() ? "a trace that is missing" : "not laid"), WORDS, taken, clear, 15.0);
    }
    Set<String> told = new LinkedHashSet<>();
    for (int net : s.by().keySet()) {
      String name = name(s.laid(), net);
      Coordinate at = told.contains(name) ? null : longest(s, window, net);
      if (at != null) {
        told.add(name);
        label(out, p, at, shortName(name), s.by().get(net), taken, clear, 15.0);
      }
    }
    for (Pad q : s.pads()) {
      Coordinate c = q.shape.getCentroid().getCoordinate();
      if (p.holds(c.x, c.y) && q.name != null) {
        label(out, p, c, q.name, q.netId == s.pair().p() ? P : N, taken, clear, 14.0);
      }
    }
    for (Pad q : s.told()) {
      Pad drawn = s.shown(q);
      Coordinate c = drawn.shape.getCentroid().getCoordinate();
      if (p.holds(c.x, c.y)) {
        label(out, p, c, drawn == q ? q.name : "via of " + q.name, TOLD, taken, clear, 14.0);
      }
    }
  }

  /** The board, its pads and the traces that do not matter here, all grey; in the close view only those on the trouble's layer. */
  private static void ground(StringBuilder out, Scene s, Part p, Geometry window, double strength) {
    shape(out, p, window, s.board().outline, BOARD, 1.0);
    for (Obstacle o : s.board().obstacles) {
      if (o.netId < 0) {
        shape(out, p, window, o.shape, KEEPOUT, 0.7);
      }
    }
    for (int w : wires(s)) {
      int net = s.laid().wireNet.getOrDefault(w, -1);
      Pair of = PairTrouble.pairOf(s.laid(), net);
      if (of != null && of.name().equals(s.pair().name())) { // (what there is of the pair itself)
        String c = name(s, net, s.pair().p()) ? P : name(s, net, s.pair().n()) ? N : WAY;
        line(out, p, window, s.laid().polylines.get(w), s.laid().board.rules.drawn(net), c, 0.4);
      } else if (p.side() == SMALL) {
        line(out, p, window, s.laid().polylines.get(w), s.laid().board.rules.drawn(net), s.blocks(w) ? s.by().get(net) : GREY, s.blocks(w) ? 0.9 : strength);
      } else if (!s.blocks(w) && s.here(w)) {
        line(out, p, window, s.laid().polylines.get(w), s.laid().board.rules.drawn(net), GREY, strength);
      }
    }
    for (Pad v : s.laid().vias) {
      shape(out, p, window, v.shape, GREY, strength);
    }
    for (Pad q : s.board().pads) {
      if (q.netId != s.pair().p() && q.netId != s.pair().n() && (p.side() == SMALL || s.layer() < 0 || q.on(s.layer()))) {
        shape(out, p, window, q.shape, GREY, 0.55);
      }
    }
    for (Pad q : s.told()) {
      shape(out, p, window, s.shown(q).shape, TOLD, p.side() == SMALL ? 0.8 : 1.0);
    }
    if (p.side() == SMALL) {
      for (Pad q : s.pads()) {
        shape(out, p, window, q.shape, q.netId == s.pair().p() ? P : N, 1.0);
      }
    }
  }

  /** Whether {@code net} is the pair's side {@code side}, or made for that side's trace to its pads. */
  private static boolean name(Scene s, int net, int side) {
    String real = s.laid().board.netNames.getOrDefault(side, "");
    return net == side || !real.isEmpty() && s.laid().board.netNames.getOrDefault(net, "").startsWith(real + " (to ");
  }

  /** The laid wires, the trouble's layer last: it lies on top. */
  private static List<Integer> wires(Scene s) {
    List<Integer> out = new ArrayList<>(s.laid().polylines.keySet());
    out.sort(
        java.util.Comparator.comparing((Integer w) -> s.laid().wireLayer.getOrDefault(w, 0) == s.layer())
            .thenComparingInt(w -> -s.laid().wireLayer.getOrDefault(w, 0))
            .thenComparingInt(w -> w));
    return out;
  }

  /**
   * The pair as it would lie on the way that was looked for: its two traces, each on the side its pad is at, as wide and as far apart as they
   * are ({@code large}; in the whole view as wide as can be seen), and on to its pads; of a pair that has its way the one trace that is
   * missing. {@code large}: only what is on the trouble's layer. The points the way was found by lie in the middle of each gap it passes: of
   * those only the turns are kept that reach out further than {@code smooth} mm, and rounded. Returns what was drawn.
   */
  private static List<Geometry> way(StringBuilder out, Scene s, Part p, double smooth, boolean large) {
    Geometry window = GF.toGeometry(p.of());
    List<Geometry> drawn = new ArrayList<>();
    double mm = large ? s.pair().width() : 2.4 / p.scale();
    double off = s.lead() ? 0.0 : large ? (s.body() - s.pair().width()) / 2.0 : 1.5 / p.scale();
    for (Diagnosis.Open o : s.open()) {
      int n = o.way().size();
      if (n < 2) {
        continue;
      }
      if (s.lead() && !drawn.isEmpty()) { // (one at a time: that of the place)
        break;
      }
      double side = 1.0;
      if (!s.lead()) { // (P on the side its pad is at, at the end nearest to the place)
        Coordinate at = p.of().centre();
        boolean first = Math.hypot(o.way().get(0)[1] - at.x, o.way().get(0)[2] - at.y) < Math.hypot(o.way().get(n - 1)[1] - at.x, o.way().get(n - 1)[2] - at.y);
        double[] a = first ? o.way().get(0) : o.way().get(n - 2);
        double[] b = first ? o.way().get(1) : o.way().get(n - 1);
        double[] e = first ? a : b;
        Pad pp = nearest(s, s.pair().p(), e);
        Pad pn = nearest(s, s.pair().n(), e);
        if (pp != null && pn != null) {
          double left = -(b[2] - a[2]) * (pp.centre()[0] - pn.centre()[0]) + (b[1] - a[1]) * (pp.centre()[1] - pn.centre()[1]);
          side = left >= 0.0 ? 1.0 : -1.0;
        }
      }
      List<List<double[]>> runs = new ArrayList<>(); // (a run a layer; in the whole view one)
      List<Boolean> starts = new ArrayList<>();
      List<Boolean> stops = new ArrayList<>();
      int from = 0;
      for (int i = 1; i <= n; i++) {
        if (i < n && o.way().get(i)[0] == o.way().get(from)[0]) {
          continue;
        }
        List<double[]> run = new ArrayList<>();
        for (double[] q : o.way().subList(from, i)) {
          run.add(new double[] {q[1], q[2]});
        }
        if (run.size() > 1) {
          List<double[]> pts = new ArrayList<>();
          for (Coordinate c : DouglasPeuckerSimplifier.simplify(string(run), smooth).getCoordinates()) {
            pts.add(new double[] {c.x, c.y});
          }
          if (!large && !runs.isEmpty()) {
            runs.get(0).addAll(pts);
            stops.set(0, i == n);
          } else if (!large || s.layer() < 0 || o.way().get(from)[0] == s.layer()) {
            runs.add(pts);
            starts.add(from == 0);
            stops.add(i == n);
          }
        }
        from = i;
      }
      for (int sort = 0; sort < 2; sort++) { // (first a dark edge round both, then its pads, then the two)
        if (sort == 1) {
          for (Pad q : s.pads()) {
            shape(out, p, window, q.shape, q.netId == s.pair().p() ? P : N, 1.0);
          }
        }
        for (int k = 0; k < runs.size(); k++) {
          List<double[]> mid = round(runs.get(k));
          for (double d : s.lead() ? new double[] {0.0} : new double[] {side, -side}) {
            int net = s.lead() ? name(s, o.net(), s.pair().p()) ? s.pair().p() : s.pair().n() : d == side ? s.pair().p() : s.pair().n();
            List<double[]> pts = beside(mid, d * off);
            Pad a = starts.get(k) ? nearest(s, net, o.way().get(0)) : null;
            Pad b = stops.get(k) ? nearest(s, net, o.way().get(n - 1)) : null;
            if (a != null) {
              pts.add(0, a.centre());
            }
            if (b != null) {
              pts.add(b.centre());
            }
            if (sort == 0) {
              line(out, p, window, pts, mm + (large ? 6.0 : 3.0) / p.scale(), GROUND, 1.0);
              drawn.add(string(pts).buffer(mm / 2.0));
            } else {
              line(out, p, window, pts, mm, net == s.pair().p() ? P : N, 1.0);
            }
          }
        }
      }
    }
    return drawn;
  }

  /** The pair's pad of {@code net} nearest to the end {@code e} of a way {layer, x, y}, on its layer; null where none is near. */
  private static Pad nearest(Scene s, int net, double[] e) {
    Pad best = null;
    double least = 4.0;
    for (Pad q : s.pads()) {
      double d = Math.hypot(q.centre()[0] - e[1], q.centre()[1] - e[2]);
      if (q.netId == net && q.on((int) e[0]) && d < least) {
        least = d;
        best = q;
      }
    }
    return best;
  }

  /** {@code pts} with its corners cut, twice. */
  private static List<double[]> round(List<double[]> pts) {
    List<double[]> is = pts;
    for (int t = 0; t < 2 && is.size() > 2; t++) {
      List<double[]> to = new ArrayList<>(List.of(is.get(0)));
      for (int i = 1; i < is.size(); i++) {
        double[] a = is.get(i - 1);
        double[] b = is.get(i);
        if (i > 1) {
          to.add(new double[] {0.75 * a[0] + 0.25 * b[0], 0.75 * a[1] + 0.25 * b[1]});
        }
        if (i < is.size() - 1) {
          to.add(new double[] {0.25 * a[0] + 0.75 * b[0], 0.25 * a[1] + 0.75 * b[1]});
        }
      }
      to.add(is.get(is.size() - 1));
      is = to;
    }
    return is;
  }

  /** The line {@code off} mm to the left of {@code pts} (to its right: less than none). */
  private static List<double[]> beside(List<double[]> pts, double off) {
    List<double[]> out = new ArrayList<>();
    for (int i = 0; i < pts.size(); i++) {
      double nx = 0.0;
      double ny = 0.0;
      for (int k = Math.max(1, i); k <= Math.min(pts.size() - 1, i + 1); k++) {
        double dx = pts.get(k)[0] - pts.get(k - 1)[0];
        double dy = pts.get(k)[1] - pts.get(k - 1)[1];
        double l = Math.hypot(dx, dy);
        if (l > 1e-9) {
          nx -= dy / l;
          ny += dx / l;
        }
      }
      double l = Math.hypot(nx, ny);
      double far = l < 1e-9 ? 0.0 : off * Math.min(1.6, i == 0 || i == pts.size() - 1 ? 1.0 : 2.0 / l) / l;
      out.add(new double[] {pts.get(i)[0] + far * nx, pts.get(i)[1] + far * ny});
    }
    return out;
  }

  // ---- the gap ----

  /** The gap {@code t}, and what lies on it; null where neither of its ends is a pad or via that is known. */
  private static Gate gate(Board board, RoutingResult laid, Pair pair, Set<Integer> own, Diagnosis.Tight t, List<double[]> way, int side) {
    Map<Integer, Pad> pads = new LinkedHashMap<>();
    laid.vias.forEach(v -> pads.put(v.padId, v));
    laid.board.pads.forEach(q -> pads.put(q.padId, q));
    Pad pa = pad(pads, t.a());
    Pad pb = pad(pads, t.b());
    Coordinate mid = new Coordinate(t.x(), t.y());
    pa = pa == null ? via(laid, t.a(), t.layer(), mid) : pa;
    pb = pb == null ? via(laid, t.b(), t.layer(), mid) : pb;
    if (pa == null && pb == null) {
      return null;
    }
    Geometry ga = copper(board, laid, pa);
    Geometry gb = copper(board, laid, pb);
    if (pa != null && pb != null && ga.distance(gb) < 1e-6) { // (a pair's own pad and the place its traces start from, beside it)
      ga = pa.shape;
      gb = pb.shape;
    }
    Coordinate a;
    Coordinate b;
    if (pa != null && pb != null && pa != pb) {
      Coordinate[] near = DistanceOp.nearestPoints(ga, gb);
      a = near[0];
      b = near[1];
      // (two pads side by side are as near all along: across it where the way passes)
      Coordinate on = passes(way, t.layer(), mid, 2.0 * a.distance(b));
      Coordinate c = DistanceOp.nearestPoints(ga, GF.createPoint(on))[0];
      Coordinate d = DistanceOp.nearestPoints(gb, GF.createPoint(on))[0];
      if (c.distance(d) < 1.15 * a.distance(b)) {
        a = c;
        b = d;
      }
    } else { // (the middle is known: the other end lies as far from it as the one)
      Coordinate c = DistanceOp.nearestPoints(pa != null ? ga : gb, GF.createPoint(mid))[0];
      Coordinate d = new Coordinate(2.0 * mid.x - c.x, 2.0 * mid.y - c.y);
      a = pa != null ? c : d;
      b = pa != null ? d : c;
    }
    if (a.distance(b) < 1e-6) {
      return null;
    }
    // what lies on it, as stretches of its length
    LineString across = GF.createLineString(new Coordinate[] {a, b});
    List<Stretch> on = new ArrayList<>();
    Set<Integer> nets = new LinkedHashSet<>();
    for (var e : laid.polylines.entrySet()) {
      int net = laid.wireNet.getOrDefault(e.getKey(), -1);
      if (laid.wireLayer.getOrDefault(e.getKey(), 0) == t.layer() && e.getValue().size() > 1 && !own.contains(net)) {
        LineString l = string(e.getValue());
        double half = laid.board.rules.drawn(net) / 2.0;
        if (l.getEnvelopeInternal().distance(across.getEnvelopeInternal()) <= half && l.distance(across) < half && covers(on, across, l.buffer(half), name(laid, net))) {
          nets.add(net);
        }
      }
    }
    for (Pad v : laid.vias) {
      if (v != pa && v != pb && v.on(t.layer()) && v.shape.getEnvelopeInternal().intersects(across.getEnvelopeInternal()) && covers(on, across, v.shape, name(laid, v.netId))) {
        nets.add(v.netId);
      }
    }
    on.sort(java.util.Comparator.comparingDouble(Stretch::from));
    on.add(new Stretch(across.getLength(), across.getLength(), pb != null ? gb : GF.createPoint(b), ""));
    Stretch last = new Stretch(0.0, 0.0, pa != null ? ga : GF.createPoint(a), "");
    Stretch before = last;
    Stretch after = on.get(on.size() - 1);
    double widest = -1.0;
    for (Stretch d : on) {
      if (d.of().equals(last.of()) && !d.of().isEmpty()) { // (between the two traces of a pair, or beside a trace's own via, nothing else goes)
        last = new Stretch(last.from(), Math.max(last.to(), d.to()), last.shape().union(d.shape()), d.of());
        continue;
      }
      if (d.from() - last.to() > widest) {
        widest = d.from() - last.to();
        before = last;
        after = d;
      }
      last = d.to() > last.to() ? d : last;
    }
    Coordinate fa = along(across, Math.min(before.to(), after.from()));
    Coordinate fb = along(across, after.from());
    if (widest > 1e-6) { // (the gap may be crossed at a slant: the room is the shortest way from the one copper to the other there)
      Geometry round = GF.createPoint(new Coordinate((fa.x + fb.x) / 2.0, (fa.y + fb.y) / 2.0)).buffer(0.6 * widest);
      Geometry one = before.shape().intersection(round);
      Geometry other = after.shape().intersection(round);
      if (!one.isEmpty() && !other.isEmpty()) {
        Coordinate[] near = DistanceOp.nearestPoints(one, other);
        fa = near[0];
        fb = near[1];
      }
    }
    int owe = 2;
    for (Diagnosis.Blocker e : java.util.Arrays.asList(t.a(), t.b())) {
      owe -= e != null && (side >= 0 ? e.net() == side : own(laid, pair, own, e.net())) ? 1 : 0;
    }
    return new Gate(a, b, said(board, laid, pair, t.a(), pa), said(board, laid, pair, t.b(), pb), owe, fa, fb, nets);
  }

  /** The copper of {@code q}: where it is the place a pair's two traces start from, which is a pad to the routing only, the pair's pads there. */
  private static Geometry copper(Board board, RoutingResult laid, Pad q) {
    Pair of = q == null || q.isVia ? null : PairTrouble.pairOf(laid, q.netId);
    if (of == null) {
      return q == null ? null : q.shape;
    }
    Geometry out = null;
    for (Pad r : board.pads) {
      if ((r.netId == of.p() || r.netId == of.n()) && r.shape.distance(q.shape) < 0.8) {
        out = out == null ? r.shape : out.union(r.shape);
      }
    }
    return out == null ? q.shape : out;
  }

  private static boolean own(RoutingResult laid, Pair pair, Set<Integer> own, int net) {
    Pair of = net < 0 ? null : PairTrouble.pairOf(laid, net);
    return net >= 0 && own.contains(net) || of != null && of.name().equals(pair.name());
  }

  /** The point of the way on {@code layer} nearest to {@code mid}; {@code mid} itself where it stays further off than {@code most}. */
  private static Coordinate passes(List<double[]> way, int layer, Coordinate mid, double most) {
    Coordinate best = mid;
    double least = most;
    for (int i = 1; i < way.size(); i++) {
      double[] a = way.get(i - 1);
      double[] b = way.get(i);
      if (a[0] == layer && b[0] == layer) {
        Coordinate c = DistanceOp.nearestPoints(piece(new double[] {a[1], a[2]}, new double[] {b[1], b[2]}), GF.createPoint(mid))[0];
        if (c.distance(mid) < least) {
          least = c.distance(mid);
          best = c;
        }
      }
    }
    return best;
  }

  /** The via {@code b} of a pair, which had one wide via for its two when it was found: of the two that nearest to {@code mid}. */
  private static Pad via(RoutingResult laid, Diagnosis.Blocker b, int layer, Coordinate mid) {
    Pair of = b == null || b.kind() != Diagnosis.Kind.VIA ? null : PairTrouble.pairOf(laid, b.net());
    Pad best = null;
    double least = 2.0;
    for (Pad v : of == null ? List.<Pad>of() : laid.vias) {
      double d = v.shape.distance(GF.createPoint(mid));
      if (v.on(layer) && of == PairTrouble.pairOf(laid, v.netId) && d < least) {
        least = d;
        best = v;
      }
    }
    return best;
  }

  private static Pad pad(Map<Integer, Pad> pads, Diagnosis.Blocker b) {
    if (b == null || b.kind() == Diagnosis.Kind.WIRE || b.kind() == Diagnosis.Kind.COPPER || b.kind() == Diagnosis.Kind.EDGE) {
      return null;
    }
    Pad q = pads.get(b.id());
    return q == null || q.shape == null || q.shape.isEmpty() ? null : q;
  }

  /** An end of a gap, for its label; {@code q}: its pad, if it has one. */
  private static String said(Board board, RoutingResult laid, Pair pair, Diagnosis.Blocker b, Pad q) {
    if (b != null && b.kind() == Diagnosis.Kind.PAD && q != null) { // (where a pair's traces come together, off its pads, is a pad to the routing only)
      Pair of = PairTrouble.pairOf(laid, q.netId);
      if (of != null && board.pads.stream().noneMatch(r -> (r.netId == of.p() || r.netId == of.n()) && r.shape.distance(q.shape) < 1e-3)) {
        return of.name().equals(pair.name()) ? "its own start" : "the start of " + shortName(of.name());
      }
    }
    return b == null ? "" : switch (b.kind()) {
      case PAD -> padNames(List.of(b.name().split("/(?=[^/]*-[^/]*$)")), "");
      case VIA -> {
        Pair of = PairTrouble.pairOf(laid, b.net());
        yield of == null ? "a via" : of.name().equals(pair.name()) ? "its own vias" : "vias of " + shortName(of.name());
      }
      case PLANE_VIA -> b.name().isEmpty() ? "a plane via" : "the plane via of " + b.name();
      case DOGBONE, WAY_OUT -> "the via of " + b.name();
      case EDGE -> "the board's edge";
      case COPPER -> b.net() >= 0 ? "copper" : "a keepout";
      default -> "";
    };
  }

  /** A stretch of a gap, mm from its one end, and the copper that lies on it. */
  private record Stretch(double from, double to, Geometry shape, String of) {}

  private static Coordinate along(LineString across, double mm) {
    Coordinate a = across.getCoordinateN(0);
    Coordinate b = across.getCoordinateN(1);
    double k = mm / across.getLength();
    return new Coordinate(a.x + k * (b.x - a.x), a.y + k * (b.y - a.y));
  }

  /** Adds the stretch of {@code across} under {@code g}; whether there is one. */
  private static boolean covers(List<Stretch> on, LineString across, Geometry g, String of) {
    Geometry in = across.intersection(g);
    if (in.getLength() < 1e-9) {
      return false;
    }
    double lo = Double.POSITIVE_INFINITY;
    double hi = 0.0;
    for (Coordinate c : in.getCoordinates()) {
      double d = c.distance(across.getCoordinateN(0));
      lo = Math.min(lo, d);
      hi = Math.max(hi, d);
    }
    on.add(new Stretch(lo, hi, g, of));
    return true;
  }

  /** mm: what the pair takes of a gap: its two traces, their gap, and its clearance on either side. */
  private static double needs(Scene s) {
    return s.body() + (s.gate() == null || !s.gate().nets().isEmpty() ? 2 : s.gate().owe()) * s.board().rules.clearance(s.pair().p()); // (body: of a trace to its pads the one trace)
  }

  /** Whether the straight measure across the gap shows that there is no room; where it does not, the router counted the gap as full. */
  private static boolean narrow(Scene s) {
    return s.gate().free() < needs(s) - 0.005;
  }

  private static String room(Scene s) {
    return Num.fixed(s.gate().free(), 2) + " mm free, the " + (s.lead() ? "trace" : "pair") + " needs " + Num.fixed(needs(s), 2) + " mm";
  }

  /** An arrow over the free place, from copper to copper. */
  private static void gate(StringBuilder out, Part p, Gate g) {
    double ax = p.x(g.freeA().x);
    double ay = p.y(g.freeA().y);
    double bx = p.x(g.freeB().x);
    double by = p.y(g.freeB().y);
    double l = Math.hypot(bx - ax, by - ay);
    if (l < 4.0) {
      circle(out, p, g.freeA().x, g.freeA().y, 7.0, TIGHT, 3.0);
      return;
    }
    double ux = (bx - ax) / l;
    double uy = (by - ay) / l;
    double h = Math.min(13.0, 0.3 * l);
    for (String[] c : new String[][] {{GROUND, "7", "3"}, {TIGHT, "3", "0"}}) {
      out.append("<path d=\"M").append(f(ax + h * ux)).append(' ').append(f(ay + h * uy)).append('L').append(f(bx - h * ux)).append(' ').append(f(by - h * uy))
          .append("\" fill=\"none\" stroke=\"").append(c[0]).append("\" stroke-width=\"").append(c[1]).append("\"/>\n");
      for (int k = 0; k < 2; k++) {
        double x = k == 0 ? ax : bx;
        double y = k == 0 ? ay : by;
        double d = k == 0 ? h : -h;
        double w = Math.max(4.0, 0.42 * h);
        out.append("<path d=\"M").append(f(x)).append(' ').append(f(y)).append('L').append(f(x + d * ux - w * uy)).append(' ').append(f(y + d * uy + w * ux))
            .append('L').append(f(x + d * ux + w * uy)).append(' ').append(f(y + d * uy - w * ux)).append("Z\" fill=\"").append(c[0])
            .append("\" stroke=\"").append(c[0]).append("\" stroke-width=\"").append(c[2]).append("\"/>\n");
      }
    }
  }

  // ---- the words ----

  /** Under the whole view: what went wrong, and what the colours and lines mean. */
  private static void words(StringBuilder out, Scene s, Map<String, String> colours) {
    double x = EDGE + 2.0;
    double y = 2.0 * EDGE + SMALL + 16.0;
    text(out, x, y, 17.0, WORDS, shortName(s.pair().name()) + " was not laid");
    y += 24.0;
    for (String sentence : story(s, colours.keySet())) {
      for (String l : wrap(sentence, 54)) {
        text(out, x, y, 14.0, WORDS, l);
        y += 19.0;
      }
      y += 5.0;
    }
    y += 6.0;
    String here = s.layer() >= 0 && s.layer() < s.board().layers.size() ? s.board().layers.get(s.layer()) : null;
    boolean ways = s.open().stream().anyMatch(o -> !o.way().isEmpty());
    if (ways && !s.lead()) {
      rect(out, x, y - 10.0, 26.0, 4.0, P, null);
      rect(out, x, y - 3.0, 26.0, 4.0, N, null);
      y = said(out, x, y, "the pair, P and N, on the way the router tried");
    } else {
      rect(out, x, y - 11.0, 12.0, 12.0, P, null);
      rect(out, x + 14.0, y - 11.0, 12.0, 12.0, N, null);
      y = said(out, x, y, s.lead() ? "the pair, P and N; faint: what of it is laid" : "the pair's own pads: P and N");
    }
    if (s.gate() != null) {
      rect(out, x, y - 6.0, 26.0, 3.0, TIGHT, null);
      y = said(out, x, y, "the widest free space at the tightest place");
    }
    if (!s.by().isEmpty()) {
      double at = x;
      for (String c : new LinkedHashSet<>(colours.values())) {
        if (at < x + 26.0) {
          rect(out, at, y - 11.0, 12.0, 12.0, c, null);
          at += 14.0;
        }
      }
      y = said(out, x, y, "already laid, and in its way");
    }
    if (!s.told().isEmpty()) {
      rect(out, x, y - 11.0, 12.0, 12.0, TOLD, null);
      y = said(out, x, y, s.told().size() == 1 ? "the other pad named above" : "the other pads named above");
    }
    rect(out, x, y - 9.0, 26.0, 8.0, "#565b56", null);
    said(out, x, y, "all other pads and traces" + (here == null ? "" : " (large: on " + here + " only)"));
  }

  private static double said(StringBuilder out, double x, double y, String words) {
    text(out, x + 34.0, y, 12.5, WORDS, words);
    return y + 19.0;
  }

  /** What went wrong, in sentences. */
  private static List<String> story(Scene s, Collection<String> inTheWay) {
    List<String> out = new ArrayList<>();
    String here = s.layer() >= 0 && s.layer() < s.board().layers.size() ? " on " + s.board().layers.get(s.layer()) : "";
    if (s.open().isEmpty()) {
      if (s.named().size() >= 2) {
        out.add("Its two traces cannot start or end side by side at " + padNames(s.named()) + ".");
      }
      out.add("The router says: " + s.reason() + ".");
      return out;
    }
    if (s.lead()) {
      Set<String> to = new LinkedHashSet<>();
      for (Diagnosis.Open o : s.open()) {
        for (Pad q : s.pads()) {
          if (q.padId == o.src() || q.padId == o.dst()) {
            to.add(q.name);
          }
        }
      }
      out.add("The pair itself has its way, but its traces do not reach all of its pads" + (to.isEmpty() ? "" : ": see " + padNames(List.copyOf(to), "")) + ".");
    }
    boolean shut = s.open().stream().allMatch(o -> o.way().isEmpty());
    Gate g = s.gate();
    List<String> theirs = new ArrayList<>();
    for (String n : inTheWay) {
      theirs.add(shortName(n));
    }
    String by = theirs.size() > 3 ? String.join(", ", theirs.subList(0, 3)) + " and others" : join(theirs);
    if (s.open().stream().anyMatch(o -> o.cause() == Diagnosis.Cause.CROSSING)) {
      out.add((s.lead() ? "One of them" : "It") + " cannot get to its other end without crossing traces that are already laid.");
    }
    if (g != null) {
      String ends = g.from().isEmpty() || g.to().isEmpty() ? (g.from() + g.to()).isEmpty() ? "" : " beside " + g.from() + g.to() : " between " + g.from() + " and " + g.to();
      String it = s.lead() ? "the trace" : "the pair";
      out.add((shut ? "It cannot get away from its pads" : (s.lead() ? "One has" : "It has") + " to pass") + here + ends + (shut ? "." : ", at the pink arrow."));
      String needs = Num.fixed(needs(s), 2) + " mm" + (s.lead() ? " with its clearance" : " (two traces, the space between them, and the clearance " + (needs(s) > s.body() + 1.5 * s.board().rules.clearance(s.pair().p()) ? "on both sides)" : "beside them)"));
      String free = Num.fixed(g.free(), 2) + " mm";
      out.add(
          narrow(s) ? "Only " + free + " is free there; " + it + " needs " + needs + "."
              : free + " is free there and " + it + " needs " + needs + ", so it looks wide enough. But the router counted it as full: see whether it can be laid by hand.");
    } else if (s.open().stream().anyMatch(o -> o.layer() >= 0)) {
      out.add("Its trace broke a rule at the pink ring" + here + ", and was taken out.");
    } else {
      out.add(shut ? "There is no way at all for it." : "No way was found that has room for it.");
    }
    if (!theirs.isEmpty()) {
      out.add((g != null && g.nets().isEmpty() ? "Further along, in its way: " : "In its way: ") + by + ".");
    }
    return out;
  }

  private static String join(List<String> names) {
    return names.size() < 2 ? String.join("", names) : String.join(", ", names.subList(0, names.size() - 1)) + " and " + names.get(names.size() - 1);
  }

  static List<String> wrap(String s, int most) {
    List<String> out = new ArrayList<>();
    StringBuilder b = new StringBuilder();
    for (String w : s.split(" ")) {
      if (!b.isEmpty() && b.length() + 1 + w.length() > most) {
        out.add(b.toString());
        b.setLength(0);
      }
      b.append(b.isEmpty() ? "" : " ").append(w);
    }
    out.add(b.toString());
    return out;
  }

  /** The name of a net in the way: of the pair it is a side of, else its own. */
  private static String name(RoutingResult laid, int net) {
    Pair of = PairTrouble.pairOf(laid, net);
    return of != null ? of.name() : laid.board.netNames.getOrDefault(net, "net " + net);
  }

  /** The last piece of a net's name: a sheet's path before it says nothing at the place. */
  private static String shortName(String name) {
    int cut = name.lastIndexOf('/');
    return cut >= 0 && cut < name.length() - 1 ? name.substring(cut + 1) : name;
  }

  /** The pads by the ends they lie at: those within {@code near} mm of one another. */
  private static List<List<Pad>> ends(List<Pad> pads, double near) {
    List<List<Pad>> out = new ArrayList<>();
    for (Pad q : pads) {
      List<Pad> into = null;
      for (List<Pad> e : out) {
        if (into == null && e.stream().anyMatch(r -> r.shape.distance(q.shape) <= near)) {
          into = e;
        }
      }
      if (into == null) {
        out.add(into = new ArrayList<>());
      }
      into.add(q);
    }
    return out;
  }

  /** "J5-3, J5-2" as "J5-3/2". */
  private static String padNames(List<Pad> pads) {
    return padNames(pads.stream().filter(q -> q.name != null).map(q -> q.name).toList(), "");
  }

  private static String padNames(List<String> names, String none) {
    if (names.isEmpty()) {
      return none;
    }
    Map<String, List<String>> of = new LinkedHashMap<>();
    for (String name : names) {
      int cut = name.lastIndexOf('-');
      of.computeIfAbsent(cut < 0 ? "" : name.substring(0, cut + 1), k -> new ArrayList<>()).add(name.substring(cut + 1));
    }
    List<String> out = new ArrayList<>();
    of.forEach((part, numbers) -> out.add(part + String.join("/", numbers)));
    return String.join(", ", out);
  }

  // ---- a name, with a line to what it names ----

  /** The middle of the longest piece of {@code net} in the view, on the trouble's layer; null where it has none there. */
  private static Coordinate longest(Scene s, Geometry window, int net) {
    double best = 0.0;
    Coordinate at = null;
    for (int w : wires(s)) {
      String of = name(s.laid(), s.laid().wireNet.getOrDefault(w, -1));
      if (!of.equals(name(s.laid(), net)) || !s.blocks(w) || !s.here(w)) {
        continue;
      }
      List<double[]> pts = s.laid().polylines.get(w);
      for (int i = 1; i < pts.size(); i++) {
        Geometry g = piece(pts.get(i - 1), pts.get(i)).intersection(window);
        if (g.getLength() > best) {
          best = g.getLength();
          at = g.getCentroid().getCoordinate();
        }
      }
    }
    return at;
  }

  /**
   * {@code words} near {@code at}, with a line and a dot there, all in {@code colour}: at the place, of those round it, that covers the least of
   * {@code clear} and of no other label.
   */
  private static void label(StringBuilder out, Part p, Coordinate at, String words, String colour, List<Envelope> taken, List<Geometry> clear, double size) {
    label(out, p, at, words, colour, taken, clear, size, true);
  }

  private static void label(
      StringBuilder out, Part p, Coordinate at, String words, String colour, List<Envelope> taken, List<Geometry> clear, double size, boolean dot) {
    double wide = width(words, size) + 10.0;
    double high = size + 8.0;
    double x = p.x(at.x);
    double y = p.y(at.y);
    Envelope best = null;
    double least = Double.POSITIVE_INFINITY;
    for (double far : new double[] {22.0, 40.0, 65.0, 95.0, 130.0, 175.0, 230.0}) {
      for (int k = 0; k < 16; k++) {
        double dx = Math.cos(k * Math.PI / 8.0);
        double dy = Math.sin(k * Math.PI / 8.0);
        double cx = x + dx * (far + wide / 2.0 * Math.abs(dx));
        double cy = y + dy * (far + high / 2.0 * Math.abs(dy));
        Envelope e = new Envelope(cx - wide / 2.0, cx + wide / 2.0, cy - high / 2.0, cy + high / 2.0);
        if (!p.frame().contains(e) || taken.stream().anyMatch(t -> t.intersects(e))) {
          continue;
        }
        Geometry under = p.under(e);
        double on = 0.0;
        for (Geometry g : clear) {
          if (g.getEnvelopeInternal().intersects(under.getEnvelopeInternal())) {
            on += g.intersection(under).getArea();
          }
        }
        double cost = far + 400.0 * on / under.getArea();
        if (cost < least) {
          least = cost;
          best = e;
        }
      }
    }
    if (best == null) {
      return;
    }
    taken.add(best);
    double ex = Math.max(best.getMinX(), Math.min(best.getMaxX(), x));
    double ey = Math.max(best.getMinY(), Math.min(best.getMaxY(), y));
    for (String[] c : new String[][] {{GROUND, "4"}, {colour, "1.5"}}) { // (dark round it: it is seen on every ground)
      out.append("<path d=\"M").append(f(x)).append(' ').append(f(y)).append('L').append(f(ex)).append(' ').append(f(ey))
          .append("\" fill=\"none\" stroke=\"").append(c[0]).append("\" stroke-width=\"").append(c[1]).append("\"/>\n");
    }
    if (dot) {
      out.append("<circle cx=\"").append(f(x)).append("\" cy=\"").append(f(y)).append("\" r=\"3.5\" fill=\"").append(colour)
          .append("\" stroke=\"").append(GROUND).append("\" stroke-width=\"1\"/>\n");
    }
    rect(out, best.getMinX(), best.getMinY(), best.getWidth(), best.getHeight(), GROUND, colour);
    text(out, best.getMinX() + 5.0, best.getMinY() + 0.5 * high + 0.36 * size, size, WORDS, words);
  }

  /** How wide {@code words} are drawn, in pixels. */
  private static double width(String words, double size) {
    try {
      return new Font(Font.SANS_SERIF, Font.PLAIN, 100)
              .createGlyphVector(new FontRenderContext(null, true, true), words).getLogicalBounds().getWidth() * size / 100.0;
    } catch (RuntimeException | LinkageError e) {
      return 0.6 * size * words.length();
    }
  }

  private static LineString string(List<double[]> pts) {
    Coordinate[] c = new Coordinate[pts.size()];
    for (int i = 0; i < c.length; i++) {
      c[i] = new Coordinate(pts.get(i)[0], pts.get(i)[1]);
    }
    return GF.createLineString(c);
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
    if (!p.of().contains(whole.getEnvelopeInternal()) && mm * p.scale() > 2.5) { // (cut as wide as it is: a line's end would stand out)
      shape(out, p, window, whole.buffer(mm / 2.0), colour, opacity);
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

  private static void circle(StringBuilder out, Part p, double x, double y, double r, String colour, double px) {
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
    double y = p.top() + p.side() - 12.0;
    String said = to.etc.rr.util.Num.g(mm) + " mm";
    double w = mm * p.scale();
    rect(out, x - 5.0, y - 22.0, Math.max(w, 60.0) + 10.0, 30.0, GROUND, null);
    rect(out, x, y, w, 3.0, WORDS, null);
    text(out, x, y - 6.0, 12.0, WORDS, said);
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
