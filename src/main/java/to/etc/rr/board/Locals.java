package to.etc.rr.board;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.locationtech.jts.algorithm.RobustLineIntersector;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.prep.PreparedGeometry;
import org.locationtech.jts.geom.prep.PreparedGeometryFactory;
import org.locationtech.jts.index.strtree.STRtree;
import to.etc.rr.geom.Geo;

/**
 * Design rules that hold only for some items: KiCad's custom rules (a {@code .kicad_dru}, read by
 * {@code io.Kicad}) and the neck-downs the router adds inside fine-pitch parts ({@code
 * Router.neck}).
 *
 * <p>A rule names areas (rule areas, courtyards), net classes, net names, kinds of copper and
 * layers in its condition, and sets a clearance or a track width where it holds. As KiCad checks
 * them, the last rule that holds for a pair of items (tested both ways round) gives their clearance,
 * replacing the classes' (which then do not count, even where they ask more); none, and the larger
 * of the two classes' holds. A track width rule holds for one track: its limits clamp the width the
 * net's class gives, and its {@code opt} is taken where it is narrower.
 *
 * <p>An item here is a {@link Side}: its net, kind and layer, and the areas it is in as three masks
 * (one bit per {@link Area}): {@code whole}, areas that contain it all; {@code in}, areas it surely
 * touches; {@code maybe}, areas it may touch. For a real item (a pad, a stretch of trace) {@code in}
 * and {@code maybe} are the same, and a rule's condition is plainly true or false. For an item the
 * router has not placed yet (a trace somewhere near a vertex of its map, the copper that may come
 * near a pad) they span what it may be, and the condition is true, false or unknown, with {@code &&},
 * {@code ||} and {@code !} as in three-valued logic. Where it is unknown, the clearance is taken as
 * the larger of the rule's and what follows if it does not hold: so the router's plans keep at least
 * the clearance KiCad will ask, near the edge of an area too, and the checks of what was laid (the
 * real items) are exact.
 *
 * <p>The values here are in mm, as written: the routing margin is added where they are used, as
 * {@link Rules#addMargin} adds it to the classes'.
 */
public final class Locals {
  /** Kinds of copper. */
  public static final int TRACK = 0;

  public static final int VIA = 1;
  public static final int PAD = 2;

  /** A zone, drawing, text or keepout. */
  public static final int OTHER = 3;

  /** Truth values. */
  static final int F = 0;

  static final int T = 1;
  static final int U = 2;

  /** A rule area or a part's courtyard, on some copper layers (null: on all). */
  public static final class Area {
    public final String name;
    public final Geometry shape;
    public final Set<Integer> layers;

    /** {@link #layers} below 64, a bit each: asked for every gate of every map (T72: the set itself was 7 % of a settling). */
    private final long layerBits;

    final PreparedGeometry exact;
    PreparedGeometry core;
    PreparedGeometry halo;
    Envelope haloBox;

    /** The shape shrunk by {@link Locals#reach}: what is near a point in it is surely in the area. */
    public Geometry coreShape;

    /**
     * The segments of the outline (two points each), to be asked by where they are ({@link #crossings}); null where the
     * outline is not of lines only.
     */
    private final STRtree edges;

    public Area(String name, Geometry shape, Set<Integer> layers) {
      this.name = name;
      this.shape = shape;
      // (in layer order whenever it is walked, as Pad.layers)
      this.layers = layers == null ? null : java.util.Collections.unmodifiableSet(new java.util.TreeSet<>(layers));
      long bits = 0L;
      if (layers != null) {
        for (int l : layers) {
          bits |= l >= 0 && l < 64 ? 1L << l : 0L;
        }
      }
      this.layerBits = bits;
      this.exact = PreparedGeometryFactory.prepare(shape);
      this.edges = edges(shape);
    }

    private static STRtree edges(Geometry shape) {
      Geometry outline;
      try {
        outline = shape.getBoundary();
      } catch (IllegalArgumentException e) {
        return null; // (a mixed collection has none)
      }
      STRtree tree = new STRtree();
      for (int i = 0; i < outline.getNumGeometries(); i++) {
        if (!(outline.getGeometryN(i) instanceof LineString ring)) {
          return null;
        }
        Coordinate[] c = ring.getCoordinates();
        for (int k = 0; k + 1 < c.length; k++) {
          if (!c[k].equals2D(c[k + 1])) {
            tree.insert(new Envelope(c[k], c[k + 1]), new Coordinate[] {c[k], c[k + 1]});
          }
        }
      }
      tree.build(); // (here, not at the first question: the workers ask at the same time)
      return tree;
    }

    /**
     * The points inside the segment from {@code p} to {@code q} where it meets the outline: the points the overlay of the
     * segment and the whole outline gives ({@link #meets}), in its order, but for the segment's own ends, found among
     * the outline's segments near it only. (An end on the outline is no place to cut, and most segments asked have one
     * there: they were cut at that edge before.) Null where the segment runs along the outline, which is left to the
     * overlay.
     */
    List<Coordinate> crossings(Coordinate p, Coordinate q) {
      if (edges == null) {
        return null;
      }
      if (p.equals2D(q)) {
        // (a point is cut nowhere. A line cut by several areas at the same place has the place as often, and each
        // such doubled point on an edge was a segment along it)
        return List.of();
      }
      List<?> near = edges.query(new Envelope(p, q));
      if (near.isEmpty()) {
        return List.of();
      }
      RobustLineIntersector li = new RobustLineIntersector();
      List<Coordinate> out = new ArrayList<>();
      for (Object o : near) {
        Coordinate[] e = (Coordinate[]) o;
        li.computeIntersection(p, q, e[0], e[1]);
        if (!li.hasIntersection()) {
          continue;
        }
        if (li.getIntersectionNum() != 1) {
          return null;
        }
        Coordinate c = new Coordinate(li.getIntersection(0));
        boolean had = c.equals2D(p) || c.equals2D(q); // (an end on the outline, or a crossing that comes to the end exactly)
        for (Coordinate x : out) {
          had |= x.equals2D(c); // (a corner of the outline is on two of its segments; so two crossings beside it can be)
        }
        if (!had) {
          out.add(c);
        }
      }
      out.sort(null);
      return out;
    }

    /** The points where the segment meets the outline, by the overlay of the two: none where it does not cross the edge. */
    Coordinate[] meets(Coordinate p, Coordinate q) {
      LineString seg = Geo.F.createLineString(new Coordinate[] {p, q});
      if (!exact.intersects(seg) || exact.containsProperly(seg)) {
        return new Coordinate[0];
      }
      return seg.intersection(shape.getBoundary()).getCoordinates();
    }

    public boolean on(int layer) {
      return layers == null || (layer >= 0 && layer < 64 ? (layerBits >>> layer & 1L) != 0L : layers.contains(layer));
    }
  }

  /** A condition: true, false or unknown ({@link #T}, {@link #F}, {@link #U}) for a pair. */
  public interface Cond {
    /**
     * T, F or U for items {@code a} and {@code b}, the nets' classes and names as {@code l} has them
     * (the rules' own copy, which may know nets made after the rules were read: a pair's).
     */
    int eval(Locals l, Side a, Side b);
  }

  /**
   * A rule: where it holds, and what it sets (NaN: not that). Its layers: null, all.
   *
   * @param clearance mm, the margin not in it
   */
  public record Rule(
      String name,
      Cond cond,
      Set<Integer> layers,
      double clearance,
      double minWidth,
      double optWidth,
      double maxWidth) {
    public boolean on(int layer) {
      return layers == null || layers.contains(layer);
    }

    public boolean width() {
      return !Double.isNaN(minWidth) || !Double.isNaN(optWidth) || !Double.isNaN(maxWidth);
    }
  }

  /** An item as the rules see it; see the class comment. */
  public record Side(int net, int kind, int layer, long whole, long in, long maybe) {
    /** A real item: what it is in is known. */
    public static Side exact(int net, int kind, int layer, long whole, long in) {
      return new Side(net, kind, layer, whole, in, in);
    }
  }

  /** The second item of a rule about one (a track width): nothing holds of it. */
  public static final Side NONE = new Side(-2, -1, -1, 0, 0, 0);

  /** A net of the default class whose name no rule names. */
  public static final int NEUTRAL = -3;

  public final List<Area> areas = new ArrayList<>();
  public final List<Rule> rules = new ArrayList<>();

  /** Area -> the width any trace narrows to inside it ({@code Router.neck}). */
  public final Map<Integer, Double> necks = new LinkedHashMap<>();

  /**
   * The nets whose trace is no wider than {@code width} in an area ({@link #ends}); {@code grid}: the area is a ball
   * grid's courtyard and the width what passes between two of its balls at the default clearance ({@code Router.neck}).
   */
  public record End(Set<Integer> nets, double width, boolean grid) {
    public End(Set<Integer> nets, double width) {
      this(nets, width, false);
    }
  }

  /**
   * Area -> the nets a trace of which narrows to a width inside it, and that width: round the pads
   * of a net that are narrower than its trace ({@code Router.ends}). Other nets keep their width
   * there.
   */
  public final Map<Integer, End> ends = new LinkedHashMap<>();

  /**
   * A net of fixed width (a pair joined into one, {@link Rules#fixedWidth}) -> area -> the width it
   * narrows to inside that area: the pair's neck-down ({@code plan.PairNets}, {@code
   * -Dwe.pairs.neck}). No other local rule changes such a net's width.
   */
  public final Map<Integer, Map<Integer, Double>> fixedNecks = new LinkedHashMap<>();

  /**
   * T68 ({@code -Dwe.pairs.leadsWide}): nets whose traces do not take a rule's preferred width where that is less than
   * their own (nor, where such a rule holds, a ball grid's neck-down, which is reckoned at the default clearance). All
   * else of the rules holds for them: the clearances, the least and the greatest width.
   */
  public final Set<Integer> ownWidth = new java.util.TreeSet<>();

  /** Each part's courtyard, front and back (either may be null), for the rules and the necks. */
  public final Map<String, Geometry[]> courtyards = new LinkedHashMap<>();

  /** Net -> its class (KiCad's name), for every net of a class; others are "Default". */
  public final Map<Integer, String> netClass = new LinkedHashMap<>();

  /** Net -> name. */
  public Map<Integer, String> netNames = new LinkedHashMap<>();

  /** Copper layer names, by index. */
  public List<String> layerNames = new ArrayList<>();


  /** Whether the clearance rules count (not where one clearance is set for every net). */
  public boolean clearances = true;

  /** The NetName patterns the rules use: a net's {@link #signature} tells which it matches. */
  final List<String> names = new ArrayList<>();

  /**
   * Net name -> what the pair it belongs to by KiCad's rule is called and its other net's name ({@link
   * Pair#kicads}), for the rules that ask it; empty where none does.
   */
  public Map<String, String[]> paired = Map.of();

  /** What the rules could not use, for the user. */
  public final List<String> notes = new ArrayList<>();

  /** mm: how far round an item copper it may meet can reach (see {@link #prepare}). */
  public double reach = 0.0;

  public Locals() {}

  /** A copy whose lists may change without changing this one's (areas and rules are shared). */
  public Locals copy() {
    Locals c = new Locals();
    c.areas.addAll(areas);
    c.rules.addAll(rules);
    c.necks.putAll(necks);
    c.ends.putAll(ends);
    c.fixedNecks.putAll(fixedNecks); // (each net's map is not changed once put)
    c.ownWidth.addAll(ownWidth);
    c.courtyards.putAll(courtyards);
    c.netClass.putAll(netClass);
    c.netNames = netNames;
    c.layerNames = layerNames;
    c.clearances = clearances;
    c.names.addAll(names);
    c.paired = paired;
    c.notes.addAll(notes);
    c.reach = reach;
    return c;
  }

  /** Whether anything here changes a clearance or width anywhere. */
  public boolean active() {
    if (!necks.isEmpty() || !ends.isEmpty() || !fixedNecks.isEmpty()) {
      return true;
    }
    for (Rule r : rules) {
      if (r.width() || (clearances && !Double.isNaN(r.clearance))) {
        return true;
      }
    }
    return false;
  }

  /**
   * While a condition is compiled for what holds beside its areas (a rule's most width, `Kicad.beside`): how far (mm)
   * each area it names is grown; 0 otherwise.
   */
  public double grow;

  /** The bit of a new area (or of the one there is of that name and shape). */
  public int area(String name, Geometry shape, Set<Integer> layers) {
    for (int i = 0; i < areas.size(); i++) {
      Area a = areas.get(i);
      if (a.name.equals(name) && a.shape.equalsExact(shape) && java.util.Objects.equals(a.layers, layers == null ? null : Set.copyOf(layers))) {
        return i;
      }
    }
    if (areas.size() >= 64) {
      throw new BadInput(
          "the design rules name more than 64 rule areas, courtyards and neck-downs together, the most the router"
              + " keeps apart (the one too many: '" + name + "'): it cannot route the board with all its rules kept");
    }
    areas.add(new Area(name, shape, layers));
    return areas.size() - 1;
  }

  /** Index of a NetName pattern among those a net's signature tells. */
  public int name(String pattern) {
    int i = names.indexOf(pattern);
    if (i < 0) {
      names.add(pattern);
      i = names.size() - 1;
    }
    return i;
  }

  /**
   * Readies the areas for the questions of where an item may be: each area shrunk and grown by
   * {@code reach}, how far from an item the copper it may meet can be.
   */
  public void prepare(double reach) {
    this.reach = reach;
    for (Area a : areas) {
      a.coreShape = Geo.buffer(a.shape, -reach);
      a.core = PreparedGeometryFactory.prepare(a.coreShape);
      Geometry halo = Geo.buffer(a.shape, reach);
      a.halo = PreparedGeometryFactory.prepare(halo);
      a.haloBox = halo.getEnvelopeInternal();
    }
  }

  // -- where things are ------------------------------------------------------------------

  /** The areas on {@code layer} that contain the point. */
  public long at(double x, double y, int layer) {
    long m = 0;
    Point p = null;
    for (int i = 0; i < areas.size(); i++) {
      Area a = areas.get(i);
      if (!a.on(layer) || !a.haloBox.contains(x, y)) {
        continue;
      }
      if (p == null) {
        p = Geo.point(x, y);
      }
      if (a.exact.covers(p)) {
        m |= 1L << i;
      }
    }
    return m;
  }

  /** The areas on {@code layer} the shape touches (0) and those that contain it all (1). */
  public long[] of(Geometry shape, int layer) {
    long in = 0;
    long whole = 0;
    Envelope box = shape.getEnvelopeInternal();
    for (int i = 0; i < areas.size(); i++) {
      Area a = areas.get(i);
      if (!a.on(layer) || !a.haloBox.intersects(box)) {
        continue;
      }
      if (a.exact.intersects(shape)) {
        in |= 1L << i;
        if (a.exact.covers(shape)) {
          whole |= 1L << i;
        }
      }
    }
    return new long[] {in, whole};
  }

  /**
   * The areas a trace's segment from {@code a} to {@code b}, {@code half} its width on each side,
   * has copper in ({@code in}) and lies wholly in ({@code whole}), as {@link #of}: KiCad holds a
   * track to an area's rule wherever any of its copper is in the area, not only where its centre
   * line is. The segment's outline is made only where an area is near.
   */
  /**
   * Whether no area on {@code layer} is near {@code box}: a trace inside the box then lies in none,
   * and is held to none ({@link #at} gives 0 everywhere in it, {@link #ofSegment} {0, 0}, {@link
   * #split} leaves a line as it is).
   */
  public boolean none(Envelope box, int layer) {
    for (Area a : areas) {
      if (a.on(layer) && a.haloBox.intersects(box)) {
        return false;
      }
    }
    return true;
  }

  public long[] ofSegment(double[] a, double[] b, double half, int layer) {
    Envelope box = new Envelope(a[0], b[0], a[1], b[1]);
    box.expandBy(half);
    Geometry shape = null;
    long in = 0;
    long whole = 0;
    for (int i = 0; i < areas.size(); i++) {
      Area r = areas.get(i);
      if (!r.on(layer) || !r.haloBox.intersects(box)) {
        continue;
      }
      if (shape == null) {
        shape = Geo.buffer(Geo.line(a, b), half);
      }
      if (r.exact.intersects(shape)) {
        in |= 1L << i;
        if (r.exact.covers(shape)) {
          whole |= 1L << i;
        }
      }
    }
    return new long[] {in, whole};
  }

  /**
   * A place in a plan: where the item and the copper that may come near it are: for a point, the
   * areas whose shrunk shape holds it surely, those whose grown one does maybe; for a shape, its own
   * areas exactly and the same for what is near.
   */
  public record Place(int layer, long ownWhole, long ownIn, long ownMaybe, long nearIn, long nearMaybe) {}

  /** The place of a point (a vertex of a map, a via, the middle of a gate). */
  public Place placeAt(double x, double y, int layer) {
    long sure = 0;
    long may = 0;
    Point p = null;
    for (int i = 0; i < areas.size(); i++) {
      Area a = areas.get(i);
      if (!a.on(layer) || !a.haloBox.contains(x, y)) {
        continue;
      }
      if (p == null) {
        p = Geo.point(x, y);
      }
      if (a.halo.covers(p)) {
        may |= 1L << i;
        if (a.core.covers(p)) {
          sure |= 1L << i;
        }
      }
    }
    return new Place(layer, sure, sure, may, sure, may);
  }

  /**
   * {@link #placeAt} over a layer cut into cells: a cell that no area's edge runs through is one place, worked out when it is
   * first asked for; in the others the areas are looked at for the point itself. The answers are those of {@code placeAt}.
   */
  static final class Grid {
    private static final int CELLS = 2_000_000;

    /** For a cell that is more than one place. */
    private static final Place MIXED = new Place(-1, 0, 0, 0, 0, 0);

    private final Locals l;
    private final int layer;
    private final Place outside;
    private final double x0;
    private final double y0;
    private final double cell;
    private final int nx;
    private final int ny;
    private final java.util.concurrent.atomic.AtomicReferenceArray<Place> places;

    Grid(Locals l, int layer) {
      this.l = l;
      this.layer = layer;
      this.outside = new Place(layer, 0, 0, 0, 0, 0);
      org.locationtech.jts.geom.Envelope all = new org.locationtech.jts.geom.Envelope();
      for (Area a : l.areas) {
        if (a.on(layer)) {
          all.expandToInclude(a.haloBox);
        }
      }
      if (all.isNull()) {
        x0 = y0 = cell = 0.0;
        nx = ny = 0;
        places = null;
        return;
      }
      x0 = all.getMinX();
      y0 = all.getMinY();
      cell = Math.max(0.2, Math.sqrt(all.getWidth() * all.getHeight() / CELLS));
      nx = (int) (all.getWidth() / cell) + 1;
      ny = (int) (all.getHeight() / cell) + 1;
      places = new java.util.concurrent.atomic.AtomicReferenceArray<>(nx * ny);
    }

    Place at(double x, double y) {
      if (places == null || x < x0 || y < y0) {
        return outside;
      }
      int i = (int) ((x - x0) / cell);
      int j = (int) ((y - y0) / cell);
      if (i >= nx || j >= ny) {
        return outside;
      }
      Place got = places.get(i * ny + j);
      if (got == null) {
        got = of(i, j);
        places.set(i * ny + j, got);
      }
      return got == MIXED ? l.placeAt(x, y, layer) : got;
    }

    /** The one place of a cell (a hair larger all round than it is, for the rounding), or {@link #MIXED}. */
    private Place of(int i, int j) {
      org.locationtech.jts.geom.Envelope box =
          new org.locationtech.jts.geom.Envelope(x0 + i * cell - 1e-6, x0 + (i + 1) * cell + 1e-6, y0 + j * cell - 1e-6, y0 + (j + 1) * cell + 1e-6);
      Geometry shape = Geo.F.toGeometry(box);
      long sure = 0;
      long may = 0;
      for (int k = 0; k < l.areas.size(); k++) {
        Area a = l.areas.get(k);
        if (!a.on(layer) || !a.haloBox.intersects(box) || a.halo.disjoint(shape)) {
          continue;
        }
        if (!a.halo.covers(shape)) {
          return MIXED;
        }
        may |= 1L << k;
        if (a.core.covers(shape)) {
          sure |= 1L << k;
        } else if (!a.core.disjoint(shape)) {
          return MIXED;
        }
      }
      return may == 0 ? outside : new Place(layer, sure, sure, may, sure, may);
    }
  }

  /**
   * The place of a trace that runs somewhere within {@code radius} of a point (round a vertex of a
   * map, at the distance the wires between it and the vertex keep it): the areas whose shrunk shape
   * holds all of that surely, those whose grown one reaches into it maybe.
   */
  public Place placeWithin(double x, double y, double radius, int layer) {
    if (radius <= 0.0) {
      return placeAt(x, y, layer);
    }
    long sure = 0;
    long may = 0;
    Geometry disc = null;
    for (int i = 0; i < areas.size(); i++) {
      Area a = areas.get(i);
      if (!a.on(layer)
          || x + radius < a.haloBox.getMinX()
          || x - radius > a.haloBox.getMaxX()
          || y + radius < a.haloBox.getMinY()
          || y - radius > a.haloBox.getMaxY()) {
        continue;
      }
      if (disc == null) {
        disc = Geo.buffer(Geo.point(x, y), radius);
      }
      if (a.halo.intersects(disc)) {
        may |= 1L << i;
        if (a.core.covers(disc)) {
          sure |= 1L << i;
        }
      }
    }
    return new Place(layer, sure, sure, may, sure, may);
  }

  /**
   * The place of a trace whose copper lies within {@code radius} of a point, all of it: in an area surely where that holds
   * everything within that distance, maybe where it reaches into it. (Not for what is asked of copper near the trace: that
   * may lie farther out, {@link #placeWithin}.)
   */
  public Place placeOfTrace(double x, double y, double radius, int layer) {
    long sure = 0;
    long may = 0;
    Point at = null;
    for (int i = 0; i < areas.size(); i++) {
      Area a = areas.get(i);
      Envelope box = a.shape.getEnvelopeInternal();
      if (!a.on(layer) || x + radius < box.getMinX() || x - radius > box.getMaxX() || y + radius < box.getMinY() || y - radius > box.getMaxY()) {
        continue;
      }
      if (at == null) {
        at = Geo.point(x, y);
      }
      boolean in = a.exact.covers(at);
      boolean clear = a.shape.getBoundary().distance(at) >= radius; // (the outline is farther away than the copper reaches)
      if (in || !clear) {
        may |= 1L << i;
        if (in && clear) {
          sure |= 1L << i;
        }
      }
    }
    return new Place(layer, sure, sure, may, sure, may);
  }

  /** The place of a fixed item: its own areas, and what is near it. */
  public Place placeOf(Geometry shape, int layer) {
    long[] own = of(shape, layer);
    long sure = 0;
    long may = 0;
    Envelope box = shape.getEnvelopeInternal();
    for (int i = 0; i < areas.size(); i++) {
      Area a = areas.get(i);
      if (!a.on(layer) || !a.haloBox.intersects(box)) {
        continue;
      }
      if (a.halo.intersects(shape)) {
        may |= 1L << i;
        if (a.core.covers(shape)) {
          sure |= 1L << i;
        }
      }
    }
    return new Place(layer, own[1], own[0], own[0], sure, may);
  }

  /** A mixed collection's polygons only; a polygonal geometry as it is. */
  private static Geometry areal(Geometry g) {
    if (g instanceof org.locationtech.jts.geom.GeometryCollection
        && !(g instanceof org.locationtech.jts.geom.MultiPolygon)) {
      return Geo.ofPolygons(Geo.polygons(g));
    }
    return g;
  }

  /**
   * An overlay ({@code OverlayNG.INTERSECTION} or {@code DIFFERENCE}), by the classic overlay; only
   * where that fails on nearly coincident edges (a non-noded intersection), by the snapping one.
   */
  private static Geometry overlay(Geometry a, Geometry b, int op) {
    try {
      return op == org.locationtech.jts.operation.overlayng.OverlayNG.INTERSECTION ? a.intersection(b) : a.difference(b);
    } catch (org.locationtech.jts.geom.TopologyException e) {
      return org.locationtech.jts.operation.overlayng.OverlayNGRobust.overlay(a, b, op);
    }
  }

  /**
   * A fixed item cut where what is near it changes: by the shrunk shape of each area whose edge it
   * crosses (that area's rules may hold for what is near one part, and surely do near the other).
   * Each part with its place: its own areas are those of the whole item, as KiCad tests the item;
   * what is near it is the part's. One part, the item, where it crosses no edge.
   */
  public List<Map.Entry<Geometry, Place>> parts(Geometry shape, int layer) {
    long[] own = of(shape, layer);
    List<Geometry> pieces = new ArrayList<>(List.of(shape));
    Envelope box = shape.getEnvelopeInternal();
    for (Area a : areas) {
      if (!a.on(layer) || !a.haloBox.intersects(box) || a.coreShape.isEmpty()) {
        continue;
      }
      List<Geometry> next = new ArrayList<>();
      for (Geometry g : pieces) {
        if (!a.halo.intersects(g) || a.core.covers(g) || !a.core.intersects(g)) {
          next.add(g);
          continue;
        }
        // Where the item touches the area's edge the overlay can add lines or points beside the
        // polygons (a GeometryCollection, which the next area's difference refuses): an item's
        // part is its area only.
        Geometry in = areal(overlay(g, a.coreShape, org.locationtech.jts.operation.overlayng.OverlayNG.INTERSECTION));
        Geometry out = areal(overlay(g, a.coreShape, org.locationtech.jts.operation.overlayng.OverlayNG.DIFFERENCE));
        if (!in.isEmpty()) {
          next.add(in);
        }
        if (!out.isEmpty()) {
          next.add(out);
        }
      }
      pieces = next;
    }
    List<Map.Entry<Geometry, Place>> out = new ArrayList<>();
    for (Geometry g : pieces) {
      Place p = placeOf(g, layer);
      out.add(Map.entry(g, new Place(layer, own[1], own[0], own[0], p.nearIn, p.nearMaybe)));
    }
    return out;
  }

  /** The place of several points together (a gate: its two ends and its middle). */
  public static Place join(Place a, Place b) {
    return new Place(
        a.layer,
        a.ownWhole & b.ownWhole,
        a.ownIn & b.ownIn,
        a.ownMaybe | b.ownMaybe,
        a.nearIn & b.nearIn,
        a.nearMaybe | b.nearMaybe);
  }

  /**
   * The polyline with a vertex where it crosses the edge of an area on {@code layer}, so that each
   * of its segments is inside or outside each area all along (its width and clearance are then those
   * of the place it is in).
   */
  public List<double[]> split(List<double[]> line, int layer) {
    if (line.size() < 2 || areas.isEmpty()) {
      return line;
    }
    List<double[]> out = null;
    for (int s = 0; s + 1 < line.size(); s++) {
      double[] p = line.get(s);
      double[] q = line.get(s + 1);
      List<double[]> cuts = null;
      for (Area a : areas) {
        if (!a.on(layer)) {
          continue;
        }
        Envelope box = new Envelope(p[0], q[0], p[1], q[1]);
        if (!a.haloBox.intersects(box)) {
          continue;
        }
        // (the overlay goes through the whole outline for every segment: at an area with a long outline, a ring round
        // a chip, that was a third of a run's time)
        Coordinate from = new Coordinate(p[0], p[1]);
        Coordinate to = new Coordinate(q[0], q[1]);
        List<Coordinate> quick = a.crossings(from, to);
        for (Coordinate c : quick != null ? quick.toArray(new Coordinate[0]) : a.meets(from, to)) {
          double t = Math.abs(q[0] - p[0]) > Math.abs(q[1] - p[1])
              ? (c.x - p[0]) / (q[0] - p[0])
              : (c.y - p[1]) / (q[1] - p[1]);
          if (t > 1e-9 && t < 1 - 1e-9 && Geo.hypot(c.x - p[0], c.y - p[1]) > 1e-4 && Geo.hypot(c.x - q[0], c.y - q[1]) > 1e-4) {
            if (cuts == null) {
              cuts = new ArrayList<>();
            }
            cuts.add(new double[] {t, c.x, c.y});
          }
        }
      }
      if (cuts != null) {
        if (out == null) {
          out = new ArrayList<>(line.subList(0, s + 1));
        }
        cuts.sort((u, v) -> Double.compare(u[0], v[0]));
        for (double[] c : cuts) {
          out.add(new double[] {c[1], c[2]});
        }
      }
      if (out != null) {
        out.add(q);
      }
    }
    return out == null ? line : out;
  }

  // -- the rules ---------------------------------------------------------------------------

  /** A net's class name ("Default" for none). */
  public String classOf(int net) {
    if (net == NEUTRAL || net < 0) {
      return "Default";
    }
    return netClass.getOrDefault(net, "Default");
  }

  /** A net's name ("" for none). */
  public String nameOf(int net) {
    if (net < 0) {
      return "";
    }
    return netNames.getOrDefault(net, "");
  }

  /**
   * What tells a net apart for the rules: its class, its class clearance, the names it matches,
   * and the areas it narrows in at its ends ({@link #ends}).
   */
  public String signature(Rules r, int net) {
    StringBuilder s = new StringBuilder(classOf(net)).append('|').append(r.clearance(net)).append('|');
    if (r.fixedWidth.contains(net)) {
      s.append("w|");
      for (var e : fixedNecks.getOrDefault(net, Map.of()).entrySet()) {
        s.append('n').append(e.getKey()).append('=').append(e.getValue()).append('|');
      }
    }
    for (String p : names) {
      s.append(to.etc.rr.io.Dru.matches(p, nameOf(net)) ? '1' : '0');
    }
    if (paired.containsKey(nameOf(net))) {
      s.append("|p").append(nameOf(net));
    }
    for (var e : ends.entrySet()) {
      if (e.getValue().nets().contains(net)) {
        s.append("|e").append(e.getKey());
      }
    }
    if (ownWidth.contains(net)) {
      s.append("|o");
    }
    return s.toString();
  }

  /** What tells a net apart for the rules between a via of it and other copper: its class, the names it matches, its pair. */
  public String viaSignature(int net) {
    StringBuilder s = new StringBuilder(classOf(net)).append('|');
    for (String p : names) {
      s.append(to.etc.rr.io.Dru.matches(p, nameOf(net)) ? '1' : '0');
    }
    return paired.containsKey(nameOf(net)) ? s.append("|p").append(nameOf(net)).toString() : s.toString();
  }

  static int and(int a, int b) {
    if (a == F || b == F) {
      return F;
    }
    return a == T && b == T ? T : U;
  }

  static int or(int a, int b) {
    if (a == T || b == T) {
      return T;
    }
    return a == F && b == F ? F : U;
  }

  static int not(int a) {
    return a == U ? U : a == T ? F : T;
  }

  /** {@code area} of the mask bits: T if surely in one, F if surely in none. */
  static int inAny(long mask, Side s) {
    if ((s.in & mask) != 0) {
      return T;
    }
    return (s.maybe & mask) == 0 ? F : U;
  }

  /** Enclosed by one of the mask bits. */
  static int wholeIn(long mask, Side s) {
    if ((s.whole & mask) != 0) {
      return T;
    }
    return (s.maybe & mask) == 0 ? F : U;
  }

  /** The clearance two items keep, the margin in it (and not what either asks of its own). */
  public double pair(Rules r, Side a, Side b) {
    double acc = Double.NEGATIVE_INFINITY;
    if (clearances) {
      for (int i = rules.size() - 1; i >= 0; i--) {
        Rule rule = rules.get(i);
        if (Double.isNaN(rule.clearance) || !rule.on(a.layer)) {
          continue;
        }
        int v = or(rule.cond.eval(this, a, b), rule.cond.eval(this, b, a));
        if (v == F) {
          continue;
        }
        double c = rule.clearance + r.margin;
        if (v == T) {
          return Math.max(acc, c);
        }
        acc = Math.max(acc, c);
      }
    }
    return Math.max(acc, Math.max(classClearance(r, a.net), classClearance(r, b.net)));
  }

  /**
   * The clearance a rule of the board's own gives two items for certain (the margin in it), or NaN
   * where none holds for them. A zone's own clearance counts only there: a rule goes before it
   * ({@code plan.Planes}).
   */
  public double ruled(Rules r, Side a, Side b) {
    if (clearances) {
      for (int i = rules.size() - 1; i >= 0; i--) {
        Rule rule = rules.get(i);
        if (Double.isNaN(rule.clearance) || !rule.on(a.layer)) {
          continue;
        }
        if (or(rule.cond.eval(this, a, b), rule.cond.eval(this, b, a)) == T) {
          return rule.clearance + r.margin;
        }
      }
    }
    return Double.NaN;
  }

  static double classClearance(Rules r, int net) {
    return net == NEUTRAL ? r.clearance : r.clearance(net);
  }

  /** The width of a net's trace in the areas of {@code mask} on {@code layer}. */
  public double width(Rules r, int net, int layer, long mask) {
    double w = r.width(net);
    if (r.fixedWidth.contains(net)) {
      for (var e : fixedNecks.getOrDefault(net, Map.of()).entrySet()) {
        if ((mask & (1L << e.getKey())) != 0) {
          w = Math.min(w, e.getValue());
        }
      }
      return w;
    }
    for (var e : necks.entrySet()) {
      if ((mask & (1L << e.getKey())) != 0) {
        w = Math.min(w, e.getValue());
      }
    }
    for (var e : ends.entrySet()) {
      if ((mask & (1L << e.getKey())) != 0 && e.getValue().nets().contains(net)) {
        w = Math.min(w, e.getValue().width());
      }
    }
    Side a = Side.exact(net, TRACK, layer, mask, mask);
    for (int i = rules.size() - 1; i >= 0; i--) {
      Rule rule = rules.get(i);
      if (!rule.width() || !rule.on(layer)) {
        continue;
      }
      if (rule.cond.eval(this, a, NONE) == T) {
        if (!Double.isNaN(rule.optWidth)) {
          w = ownWidth.contains(net) ? ownIn(r, net, mask) : Math.min(w, rule.optWidth);
        }
        if (!Double.isNaN(rule.minWidth)) {
          w = Math.max(w, rule.minWidth);
        }
        if (!Double.isNaN(rule.maxWidth)) {
          w = Math.min(w, rule.maxWidth);
        }
        break;
      }
    }
    return w;
  }

  /** The width of a net of {@link #ownWidth} in the areas of {@code mask}: its own, less only round narrower pads. */
  private double ownIn(Rules r, int net, long mask) {
    double w = r.width(net);
    for (var e : ends.entrySet()) {
      if ((mask & (1L << e.getKey())) != 0 && !e.getValue().grid() && e.getValue().nets().contains(net)) {
        w = Math.min(w, e.getValue().width());
      }
    }
    return w;
  }

  /**
   * The minimum width the rule that holds for a net's trace in the areas of {@code mask} on {@code
   * layer} gives (0: none).
   */
  public double leastIn(int net, int layer, long mask) {
    Side a = Side.exact(net, TRACK, layer, mask, mask);
    for (int i = rules.size() - 1; i >= 0; i--) {
      Rule rule = rules.get(i);
      if (!rule.width() || !rule.on(layer)) {
        continue;
      }
      if (rule.cond.eval(this, a, NONE) == T) {
        return Double.isNaN(rule.minWidth) ? 0.0 : rule.minWidth;
      }
    }
    return 0.0;
  }

  /**
   * The narrowest a net's trace may be anywhere by the rules' minimum widths: the largest minimum of
   * a rule that may hold for one of its traces somewhere (for {@code Router.reach}, which narrows a
   * net all along).
   */
  public double leastWidth(int net) {
    long all = areas.size() >= 64 ? -1L : (1L << areas.size()) - 1;
    Side a = new Side(net, TRACK, -1, 0L, 0L, all);
    double least = 0.0;
    for (Rule rule : rules) {
      if (!Double.isNaN(rule.minWidth) && rule.cond.eval(this, a, NONE) != F) {
        least = Math.max(least, rule.minWidth);
      }
    }
    return least;
  }

  /** The masks between {@code lo} and {@code hi} (at most 2^8; beyond, only the two ends). */
  static long[] masks(long lo, long hi) {
    long free = hi & ~lo;
    int n = Long.bitCount(free);
    if (n > 8) {
      return new long[] {lo, hi};
    }
    long[] bits = new long[n];
    long f = free;
    for (int i = 0; i < n; i++) {
      bits[i] = Long.lowestOneBit(f);
      f &= f - 1;
    }
    long[] out = new long[1 << n];
    for (int k = 0; k < out.length; k++) {
      long m = lo;
      for (int i = 0; i < n; i++) {
        if ((k & (1 << i)) != 0) {
          m |= bits[i];
        }
      }
      out[k] = m;
    }
    return out;
  }

  /** The kinds of copper an item of {@code kind} may come near. */
  static int[] partners(int kind) {
    return kind == TRACK || kind == VIA ? new int[] {TRACK, VIA, PAD, OTHER} : new int[] {TRACK, VIA};
  }

  /**
   * Per-board answers about places for the router's plans, remembered: what an item asks of foreign
   * copper near it, how wide a trace is there, and the narrowest trace and smallest clearance the map
   * there is built for. Made for one board and its rules as they are; not to be kept across a change
   * of the rules.
   */
  public static final class View {
    final Rules r;
    final Locals l;

    /** Nets that are routed, one of each (signature, width). */
    final List<Integer> groups = new ArrayList<>();

    /** One net of each signature. */
    final List<Integer> signatures = new ArrayList<>();

    /** Signature -> its net in {@link #signatures}; net -> that net. */
    final Map<String, Integer> repOf = new HashMap<>();

    final Map<Integer, Integer> rep = new HashMap<>();

    /** (Shared by the threads that route copies of a board: only answers are added, all equal.) */
    final Map<Object, Double> memo = new java.util.concurrent.ConcurrentHashMap<>();

    /** Signature and width -> the index in {@link #groups} of the net that stands for them. */
    final Map<String, Integer> kindOf = new HashMap<>();

    /** Net -> its kind (-1: none), as asked ({@link #kind}). */
    final Map<Integer, Integer> kinds = new java.util.concurrent.ConcurrentHashMap<>();

    /** Layer -> what {@link #at} has found. */
    private final Map<Integer, Grid> grids = new java.util.concurrent.ConcurrentHashMap<>();

    /** Place -> {@link #shares} there. */
    final Map<Place, double[]> shared = new java.util.concurrent.ConcurrentHashMap<>();

    public View(Rules r, Iterable<Integer> nets) {
      this.r = r;
      this.l = r.locals;
      Set<String> seen = new LinkedHashSet<>();
      List<Integer> all = new ArrayList<>();
      for (int n : nets) {
        all.add(n);
      }
      all.add(NEUTRAL);
      all.add(-1);
      for (int n : all) {
        String s = l.signature(r, n);
        Integer id = repOf.get(s);
        if (id == null) {
          id = n;
          repOf.put(s, n);
          signatures.add(n);
        }
        rep.put(n, id);
        if (n >= 0 && seen.add(s + "|" + r.width(n))) {
          kindOf.put(s + "|" + r.width(n), groups.size());
          groups.add(n);
        }
      }
    }

    /** The net that stands for {@code net} in the rules (one of its signature). */
    int rep(int net) {
      Integer s = rep.get(net);
      if (s != null) {
        return s;
      }
      Integer id = repOf.get(l.signature(r, net));
      return id == null ? net : id;
    }

    private record AskKey(int rep, int kind, Place p) {}

    private record WidthKey(int rep, double w, Place p, boolean up) {}

    private record BaseKey(int what, Place p) {}

    /**
     * What an item of {@code net} and {@code kind} at {@code p} may ask of foreign copper near it: the
     * most any copper that may be there may need (a pair whose larger need the other item asks
     * anyway is left to that one). The margin in it; not the item's own local clearance.
     */
    public double ask(int net, int kind, Place p) {
      int rep = rep(net);
      AskKey key = new AskKey(rep, kind, p);
      Double got = memo.get(key);
      if (got != null) {
        return got;
      }
      Side own = new Side(rep, kind, p.layer, p.ownWhole, p.ownIn, p.ownMaybe);
      double base = Double.NEGATIVE_INFINITY;
      int[] pk = partners(kind);
      for (int k : pk) {
        base = Math.max(base, l.pair(r, own, near(NEUTRAL, k, p)));
      }
      double most = base;
      for (int other : signatures) {
        for (int k : pk) {
          Side them = near(other, k, p);
          double v = l.pair(r, own, them);
          if (v <= base) {
            continue;
          }
          double self = Double.NEGATIVE_INFINITY;
          for (int k2 : partners(k)) {
            self = Math.max(self, l.pair(r, them, near(NEUTRAL, k2, p)));
          }
          if (v > self) {
            most = Math.max(most, v);
          }
        }
      }
      memo.put(key, most);
      return most;
    }

    private record OwedKey(int rep, int kind, Place p) {}

    /**
     * What a fixed item of {@code net} and {@code kind} at {@code p} is inflated by, for the
     * clearance: what a trace near it owes it beyond what the trace carries itself. A wire is
     * counted, and drawn, with what its own class asks there over the smallest clearance of any
     * routed net ({@link #ask} less {@link #baseClearance}); the item's copper has to stand in for
     * the rest of what the two need between them, for whichever routed net leaves most.
     *
     * <p>That is {@link #ask} where the class clearances hold (a net of the smallest clearance
     * owes the item all the item asks). It is less where a rule lets some nets closer than the
     * item asks of the others (a neck-down for differential pairs): there the smallest clearance
     * is theirs, every other net carries its own difference, and inflating the item by all it
     * asks counted that difference twice: a gap between two vias with room for one trace was
     * shut to every net but the pairs.
     */
    public double owed(int net, int kind, Place p) {
      int rep = rep(net);
      OwedKey key = new OwedKey(rep, kind, p);
      Double got = memo.get(key);
      if (got != null) {
        return got;
      }
      Side own = new Side(rep, kind, p.layer, p.ownWhole, p.ownIn, p.ownMaybe);
      double most = Double.NEGATIVE_INFINITY;
      for (long m : masks(p.nearIn, p.nearMaybe)) {
        Place q = new Place(p.layer, m, m, m, m, m);
        double base = baseClearance(q);
        most = Math.max(most, base);
        for (int n : groups) {
          Side them = new Side(rep(n), TRACK, p.layer, m, m, m);
          most = Math.max(most, l.pair(r, own, them) - ask(n, TRACK, q) + base);
        }
      }
      if (groups.isEmpty()) {
        most = ask(net, kind, p);
      }
      most = Math.min(most, ask(net, kind, p)); // (never more than it was)
      memo.put(key, most);
      return most;
    }

    static Side near(int net, int kind, Place p) {
      return new Side(net, kind, p.layer, p.nearIn, p.nearIn, p.nearMaybe);
    }

    /** The widest a trace of the net may be at {@code p} (up) or the narrowest. */
    public double width(int net, Place p, boolean up) {
      double w = r.width(net);
      WidthKey key = new WidthKey(rep(net), w, p, up);
      Double got = memo.get(key);
      if (got != null) {
        return got;
      }
      double v = up ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY;
      for (long m : masks(p.ownIn, p.ownMaybe)) {
        double x = l.width(r, net, p.layer, m);
        v = up ? Math.max(v, x) : Math.min(v, x);
      }
      memo.put(key, v);
      return v;
    }

    /** The narrowest trace any routed net may have at {@code p}. */
    public double baseWidth(Place p) {
      BaseKey key = new BaseKey(0, p);
      Double got = memo.get(key);
      if (got != null) {
        return got;
      }
      double v = Double.POSITIVE_INFINITY;
      for (int n : groups) {
        v = Math.min(v, width(n, p, false));
      }
      if (groups.isEmpty()) {
        v = r.baseWidth();
      }
      memo.put(key, v);
      return v;
    }

    /**
     * The narrowest trace that may come near a fixed item at {@code p}, taken where that is widest of
     * the places such a trace may be in: the item's copper is inflated for it, and a trace wider than
     * the narrowest of its own place carries the difference ({@link #baseWidth}), so it keeps at
     * least its own half width off the item.
     */
    public double baseWidthNear(Place p) {
      BaseKey key = new BaseKey(1, p);
      Double got = memo.get(key);
      if (got != null) {
        return got;
      }
      double v = Double.NEGATIVE_INFINITY;
      for (long m : masks(p.nearIn, p.nearMaybe)) {
        v = Math.max(v, baseWidth(new Place(p.layer, m, m, m, m, m)));
      }
      memo.put(key, v);
      return v;
    }

    /** The smallest clearance a routed net's trace asks at {@code p}. */
    public double baseClearance(Place p) {
      BaseKey key = new BaseKey(2, p);
      Double got = memo.get(key);
      if (got != null) {
        return got;
      }
      double v = Double.POSITIVE_INFINITY;
      for (int n : groups) {
        v = Math.min(v, ask(n, TRACK, p));
      }
      if (groups.isEmpty()) {
        v = r.baseClearance();
      }
      memo.put(key, v);
      return v;
    }

    /**
     * The smallest clearance a trace may keep from a fixed item at {@code p}: of the places it may be
     * in, the one where that is largest (as {@link #baseWidthNear}).
     */
    public double baseClearanceNear(Place p) {
      BaseKey key = new BaseKey(3, p);
      Double got = memo.get(key);
      if (got != null) {
        return got;
      }
      double v = Double.NEGATIVE_INFINITY;
      for (long m : masks(p.nearIn, p.nearMaybe)) {
        v = Math.max(v, baseClearance(new Place(p.layer, m, m, m, m, m)));
      }
      memo.put(key, v);
      return v;
    }

    private record PairKey(int a, int b, Place p) {}

    /** The clearance two traces of these nets keep at {@code p} (the most it may be). */
    public double between(int netA, int netB, Place p) {
      int a = rep(netA);
      int b = rep(netB);
      PairKey key = new PairKey(Math.min(a, b), Math.max(a, b), p);
      Double got = memo.get(key);
      if (got != null) {
        return got;
      }
      Side x = new Side(a, TRACK, p.layer, p.ownWhole, p.ownIn, p.ownMaybe);
      Side y = new Side(b, TRACK, p.layer, p.ownWhole, p.ownIn, p.ownMaybe);
      double v = l.pair(r, x, y);
      memo.put(key, v);
      return v;
    }

    /** The place of a map's gate: its two ends and its middle. */
    public Place gate(double[] u, double[] v, int layer) {
      Place p = l.placeAt(u[0], u[1], layer);
      p = join(p, l.placeAt(v[0], v[1], layer));
      return join(p, l.placeAt((u[0] + v[0]) / 2.0, (u[1] + v[1]) / 2.0, layer));
    }

    /** {@link #gate(double[], double[], int)} of a gate whose ends' places are known ({@link #at}): from u to v. */
    public Place gate(double ux, double uy, Place atU, double vx, double vy, Place atV, int layer) {
      return join(join(atU, atV), at((ux + vx) / 2.0, (uy + vy) / 2.0, layer));
    }

    /** The place of a point, as {@link Locals#placeAt} says it, for a caller that asks it of very many. */
    public Place at(double x, double y, int layer) {
      return grids.computeIfAbsent(layer, k -> new Grid(l, k)).at(x, y);
    }

    /**
     * The capacity of a gate {@code width} wide at {@code p}, in wires of weight 1 ({@code
     * TopoState}): what is left between the copper at its ends (inflated for the base there) and the
     * first trace's room there, in the room a wire takes there of what its weight says. The class
     * arithmetic where the rules change nothing.
     */
    public double capacity(double width, Place p, double pitch) {
      return capacity(width, p, pitch, Double.NaN, Double.NaN);
    }

    /**
     * {@link #capacity(double, Place, double)} of a gate whose ends stand on copper grown for the
     * base widths {@code baseU} and {@code baseV} (NaN: not known, the place's own; {@link
     * #GROWN_BASE}).
     */
    public double capacity(double width, Place p, double pitch, double baseU, double baseV) {
      double here = here(p, baseU, baseV);
      double k = scale(p);
      if (k == 1.0 && here == pitch) {
        return width / pitch + 1.0;
      }
      return (width + here) / (k * pitch);
    }

    /** The width at which {@link #capacity(double, Place, double, double, double)} is {@code wires}. */
    public double widthFor(double wires, Place p, double pitch, double baseU, double baseV) {
      return wires * scale(p) * pitch - here(p, baseU, baseV);
    }

    /** The first trace's room at p, between ends grown for these base widths. */
    private double here(Place p, double baseU, double baseV) {
      double here = pitch(p);
      if (GROWN_BASE && !(Double.isNaN(baseU) && Double.isNaN(baseV))) {
        double b = baseWidth(p);
        here += ((Double.isNaN(baseU) ? b : baseU) + (Double.isNaN(baseV) ? b : baseV)) / 2.0 - b;
      }
      return here;
    }

    /**
     * On ({@code -Dwe.grownBase=false} off; the user, 2026-12-02): a gate's capacity, and what a drawn wire keeps from
     * a vertex, count the copper there as grown for the base width it is in fact grown for ({@code
     * PlanarMap.vBase}, from {@link #baseWidthNear}: the widest base of the places near the item),
     * not for the narrowest base the gate's or the vertex's own place may have ({@link
     * #baseWidth}). In the band of twice the reach round an area's edge, where a point is only
     * "maybe" inside, the copper is grown for the wide base and the gate was counted, and drawn,
     * as if for the narrow one: each gate there the difference of the two too narrow. (PCBWorld
     * 0203 with {@code -Dwe.endsLeast}: 0.029 mm, 6 % of a trace, round every pad of the QFN. The
     * mainboard: 2559 gates, 155 of them between balls at the edge of U1's field shut to every
     * trace with room for a whole one.)
     */
    public static final boolean GROWN_BASE = !"false".equals(System.getProperty("we.grownBase"));

    /**
     * Experiment ({@code -Dwe.grownSites}, off; with {@link #GROWN_BASE} only): a via site's
     * vertices carry the board's base width as the base they were grown for. A via keeps foreign
     * traces off by half the board's base trace ({@code Sites.keepOff}), whatever the place, and a
     * gate at it was counted, and a wire past it drawn, for the place's own base: inside a necked
     * area each via end half the difference too careful.
     */
    public static final boolean GROWN_SITES = GROWN_BASE && Boolean.getBoolean("we.grownSites");

    /** The base pitch at {@code p}: the narrowest trace and the smallest clearance there. */
    public double pitch(Place p) {
      return baseWidth(p) + baseClearance(p);
    }

    /**
     * How much room a wire takes at {@code p}, of what its weight says (the room of its class, {@code
     * Context}): the most of any routed net. 1 where the rules change nothing. The capacity of a gate
     * there is counted in wires that take that much ({@link #capacity}); a net that takes less of
     * its weight there puts less on the gate ({@link #shares}).
     */
    public double scale(Place p) {
      BaseKey key = new BaseKey(4, p);
      Double got = memo.get(key);
      if (got != null) {
        return got;
      }
      double v = 0.0;
      for (int n : groups) {
        v = Math.max(v, taken(n, p));
      }
      if (groups.isEmpty()) {
        v = 1.0;
      }
      memo.put(key, v);
      return v;
    }

    /** The room a trace of net {@code n} takes at {@code p}, of the room of its class. */
    private double taken(int n, Place p) {
      double there = width(n, p, true) + 2 * ask(n, TRACK, p) - baseClearance(p);
      double class_ = r.width(n) + 2 * r.clearance(n) - r.baseClearance();
      return there / class_;
    }

    /** The number of kinds of routed net: one for each signature and width. */
    public int kinds() {
      return groups.size();
    }

    /** The kind of a net: which entry of {@link #shares} is its own (-1: none, it is not routed). */
    public int kind(int net) {
      Integer k = kinds.get(net);
      if (k == null) {
        k = net < 0 ? Integer.valueOf(-1) : kindOf.getOrDefault(l.signature(r, net) + "|" + r.width(net), -1);
        kinds.put(net, k);
      }
      return k;
    }

    /**
     * Per kind of net, how much of its weight a wire puts on a gate at {@code p}: the room its trace
     * takes there of the room the gate's capacity is counted in ({@link #scale}), at most 1.
     *
     * <p>A weight is one number for a net, the room of its class against the narrowest trace of the
     * board. Where the rules make every net as narrow as the next (the neck inside a ball field), a
     * net of a wide class takes far less than its weight says, and a gate with room for one such
     * trace must not refuse it because some other net, narrow everywhere, shrinks by nothing there.
     * (All entries 1: the one array {@link #WHOLE} whatever the number of kinds.)
     */
    public double[] shares(Place p) {
      double[] got = shared.get(p);
      if (got != null) {
        return got;
      }
      double k = scale(p);
      double[] out = new double[groups.size()];
      boolean whole = true;
      for (int i = 0; i < out.length; i++) {
        out[i] = Math.min(1.0, taken(groups.get(i), p) / k);
        whole &= out[i] == 1.0;
      }
      if (whole) {
        out = WHOLE;
      }
      shared.put(p, out);
      return out;
    }

    /** {@link #shares} where every net puts its whole weight on a gate. */
    public static final double[] WHOLE = new double[0];
  }
}
