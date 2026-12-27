package to.etc.rr.place;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.TreeSet;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.prep.PreparedGeometry;
import org.locationtech.jts.geom.prep.PreparedGeometryFactory;
import org.locationtech.jts.geom.util.AffineTransformation;
import to.etc.rr.geom.Geo;
import to.etc.rr.io.KicadParts;
import to.etc.rr.io.KicadParts.PadAt;
import to.etc.rr.io.KicadParts.Part;

/**
 * Places parts by their signal nets: a first arrangement for a person to go on from, not a finished
 * one (the user, 2026-12-24: not autonomous, not perfect; the larger parts and the nets other than
 * the power nets are what counts).
 *
 * <p>All parts with a signal net are moved, turned by quarters and exchanged at random, at first
 * freely and then less and less (simulated annealing), for the least length of the signal nets, half
 * the box round each net's pads, while overlaps cost more and more. Round each part room is kept for
 * the traces of its signal pins. Then each part, the largest first, takes the nearest place where it
 * really fits. A small capacitor over a supply is placed with its chip, as one part ({@link Decoupling}). The other parts on power
 * nets only come last, each beside a chip's pin on its supply. The two equal parts on the nets of a differential pair are placed as one ({@link Twins});
 * its ends are drawn to face each other, and other parts kept from before them.
 *
 * <p>The chips lie in one direction, pin 1 of all in the same corner ({@link PinOne}), but for one that would make its nets
 * much longer so ({@link #ASKEW}).
 *
 * <p>A part keeps its side. The result is the same every time: the random numbers are seeded, and of
 * {@link #STARTS} arrangements the shortest is taken.
 */
public final class Placer {
  /** A part and where its origin goes (DSN coordinates), with KiCad's angle. */
  public record Placed(Part part, double x, double y, double rotation) {}

  /**
   * {@code length}: of the signal nets, mm, over the parts on the board. {@code full}: how much of the free area
   * the parts need with little room for their traces ({@link #PIN_ROOM} a signal pin), 1 for all of it. {@code chips}:
   * which way the chips lie; null: there are fewer than two. {@code beside}: the small capacitors of a
   * supply placed each beside its chip ({@link Decoupling}), and {@code further} those that found no place so near.
   */
  public record Result(List<Placed> placed, List<Part> noRoom, List<Part> noNets, double length, double full, Chips chips, List<Part> beside, List<Part> further) {
    /**
     * Whether the board is too full for the room the placing wants: even the little room took more than the
     * share of the free area it aims at. Such a placement is a start only. (rp2350-pico2-bb48 and rp2040-devboard,
     * boards made as small as could be, routed with 31 and 13 connections open where the designer's had 19 and 7.)
     * By whole per cents, as it is told.
     */
    public boolean crowded() {
      return Math.round(100.0 * full) > Math.round(100.0 * FULL);
    }
  }

  /**
   * The chips on the board, those that stay too: the corner pin 1 of most is in, seen from their own side of the
   * board ({@link PinOne}), how many lie so, and those placed and those that stayed that do not.
   */
  public record Chips(String corner, int so, List<Part> placed, List<Part> stayed) {}

  /** The share of the free area the parts may take with their room: {@link Result#crowded} is told against it. */
  public static double aimed() {
    return FULL;
  }

  private static final int STARTS = 4;

  /** mm: the side of a cell of the map of what is taken. */
  private static final double CELL = 0.25;

  /** mm: a part's body keeps this from the edge and from the parts that stay. */
  private static final double EDGE = 0.5;

  static final double GAP = 0.25;

  /** mm: the steps in which a place is looked for by the shapes as they are; and by how much shapes may touch. */
  private static final double FINE = 0.2;

  private static final double HAIR = 0.001;

  /** mm of room round a part for each of its signal pins, and the most of it. */
  private static final double PIN_ROOM = 0.025;

  private static final double MOST_ROOM = 5.0;

  /**
   * How much of the free area the parts take with their room: the room for each pin is made as large as
   * that allows, up to {@link #WIDEST} times. (With no more than {@link #PIN_ROOM} km11g-small, a board
   * with much free area, was placed a third shorter than its designer's, and 48 of its connections
   * could not be routed.)
   */
  private static final double FULL = 0.7;

  private static final double WIDEST = 12.0;

  /**
   * A chip is a part with so many pins on signal nets or more, all of them on its own side of the board. Its traces
   * leave it on all sides and by vias under it. So it keeps {@link #CHIP_ROOM} mm free round it however full the board
   * is, and no part with a signal net lies under it on the other side, where there is another place: a capacitor of
   * its supply may ({@link #VIA_REACH}). (Connections open after routing: ulx3s, three arrangements, 27.7 where 51.7, the designer's 6;
   * rp2350-pico2-bb48, five, 23.2 where 29.8, the designer's 19.)
   */
  private static final int CHIP_PINS = 30;

  private static final double CHIP_ROOM = 3.0;

  /**
   * The via of a chip's signal pad comes on the other side of the board within so much of the chip's pitch from the
   * pad's middle, and takes {@link #VIA_ROOM} mm round its own middle (its radius and its clearance). No pad of a
   * power-only part lies there, where it has another place: a capacitor goes under the power pins of a chip, not
   * under the rows of its signal pins. (ulx3s, three arrangements: a BGA with 2 to 7 signal balls without a place for
   * their via where 28 to 35, 18.7 connections open after routing where 27.7.)
   */
  private static final double VIA_REACH = 0.75;

  private static final double VIA_ROOM = 0.35;

  /** Whether chips are told from other parts; not where that costs a part its place ({@link #run}). */
  private boolean chips = true;

  /** How often a part without room may push others aside, in one arrangement. */
  private static final int PUSHES = 150;

  /** The same while the chips are one part with their capacitors: with these a full board takes long, and it can do without ({@link #easily}). */
  private static final int EASY_PUSHES = 30;

  /** mm a pair's end costs for each mm the other lies beside the way straight out of it; and for ends the wrong way round. */
  private static final double ASIDE = 1.0;

  private static final double TWIST = 3.0;

  /** mm a mm2 of a part costs that lies in the way of a pair, within so many mm before the pads it leaves by. */
  private static final double INFRONT = 2.0;

  private static final double BEFORE = 2.5;

  /** mm: origins are put on this grid. */
  private static final double GRID = 0.1;

  /**
   * What a chip costs that lies in another direction than the others ({@link PinOne}): so much of what a turn moves the
   * pads of its signal nets, all together, and {@link #ASKEW_LEAST} mm at least. A turn can shorten the nets by little more than
   * that whole, so a chip lies otherwise only where nearly all its nets would have to go round it, or where it has no other place; one
   * of few pins never for its nets.
   */
  private static final double ASKEW = 0.6;

  private static final double ASKEW_LEAST = 25.0;

  /** A part to place, its pads about the middle of its body, for each quarter turn. */
  private static final class Block {
    final Part part;
    final int side;

    /** Of the body's middle from the part's origin, for each turn. */
    final double[][] middle = new double[4][];

    /** {half width, half height} of the body, for each turn. */
    final double[][] half = new double[4][];

    /** {x0, y0, x1, y1} about the middle of the pads that are on the other side (too); null: none. */
    final double[][] through = new double[4][];

    /** [turn][side]: body and pads as they are, about the middle, a hair smaller; what may lie on no other part. */
    final Geometry[][] shape = new Geometry[4][2];

    /** [turn][side]: the pads alone, for their distance to other pads. */
    final Geometry[][] pads = new Geometry[4][2];

    /** [turn][pad]{x, y}, of the pads on signal nets. */
    final double[][][] pad = new double[4][][];

    /** Two parts as one ({@link Twins}), and {@link #pad} with each in the other's place; null: a part by itself. */
    final Twins twins;

    final double[][][] exchanged;

    /** The pads {@link #pad} is of. */
    final List<PadAt> on;

    final int[] net;

    /** Whether it is a chip ({@link #CHIP_PINS}). */
    final boolean chip;

    /** {@link #net}, each once, sorted. */
    private final int[] distinct;

    double room;

    /** {x, y, turn} of every place, in steps of {@link #FINE}, where it lies free of all that stays; null: not looked for yet. */
    private List<double[]> places;

    /** The quarter turn at which it lies in the first of the {@link PinOne} directions; -1: it has none to keep. */
    final int first;

    /** What it costs that it lies in another direction than the board's, mm ({@link #ASKEW}). */
    final double askew;

    /** Degrees the part is turned by first, to stand at a quarter turn. */
    final double straight;

    /** {@code apart}: mm between pads, half of which each keeps round its own. */
    Block(Part part, Map<String, Integer> nets, double apart, Twins twins) {
      this.part = part;
      this.twins = twins;
      exchanged = twins == null ? null : new double[4][][];
      this.side = part.back() ? 1 : 0;
      on = part.at().stream().filter(p -> nets.containsKey(p.net())).toList();
      net = on.stream().mapToInt(p -> nets.get(p.net())).toArray();
      chip = chip(part, nets);
      distinct = Arrays.stream(net).distinct().sorted().toArray();
      // (a part that stands askew is put straight: its box would be twice its size)
      straight = -(part.rotation() - 90.0 * Math.round(part.rotation() / 90.0));
      Envelope e = new Envelope(straight(part.body()).getEnvelopeInternal());
      if (!part.yard()) {
        e.expandBy(GAP);
      }
      Envelope t = new Envelope();
      for (PadAt p : part.at()) {
        Envelope box = new Envelope(straight(p.box()).getEnvelopeInternal());
        box.expandBy(apart / 2.0);
        if (p.on(side)) {
          e.expandToInclude(box);
        }
        if (p.on(1 - side)) {
          t.expandToInclude(box);
        }
      }
      double mx = (e.getMinX() + e.getMaxX()) / 2.0;
      double my = (e.getMinY() + e.getMaxY()) / 2.0;
      Geometry body = part.yard() ? straight(part.body()) : straight(part.body()).buffer(GAP);
      for (int s = 0; s < 2; s++) {
        int at = s;
        Geometry p = Geo.union(part.at().stream().filter(a -> a.on(at)).map(a -> straight(a.box())).toList());
        Geometry all = s == side ? Geo.union(List.of(body, p)) : p;
        for (int r = 0; r < 4; r++) {
          pads[r][s] = about(p.buffer(-HAIR), mx, my, r);
          shape[r][s] = about(all.buffer(-HAIR), mx, my, r);
        }
      }
      for (int r = 0; r < 4; r++) {
        middle[r] = turn(mx - part.x(), my - part.y(), r);
        half[r] =
            r % 2 == 0
                ? new double[] {e.getWidth() / 2.0, e.getHeight() / 2.0}
                : new double[] {e.getHeight() / 2.0, e.getWidth() / 2.0};
        if (!t.isNull()) {
          double[] a = turn(t.getMinX() - mx, t.getMinY() - my, r);
          double[] b = turn(t.getMaxX() - mx, t.getMaxY() - my, r);
          through[r] =
              new double[] {Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.max(a[0], b[0]), Math.max(a[1], b[1])};
        }
        pad[r] = new double[on.size()][];
        for (int i = 0; i < pad[r].length; i++) {
          double[] at = about(on.get(i));
          pad[r][i] = turn(at[0], at[1], r);
        }
        if (twins != null) {
          double[] by = turn(twins.sx() * Math.cos(Math.toRadians(straight)) - twins.sy() * Math.sin(Math.toRadians(straight)),
              twins.sx() * Math.sin(Math.toRadians(straight)) + twins.sy() * Math.cos(Math.toRadians(straight)), r);
          exchanged[r] = new double[on.size()][];
          for (int i = 0; i < pad[r].length; i++) {
            int way = part.at().indexOf(on.get(i)) < twins.first().at().size() ? 1 : -1;
            exchanged[r][i] = new double[] {pad[r][i][0] + way * by[0], pad[r][i][1] + way * by[1]};
          }
        }
      }
      first = twins == null && PinOne.is(part) ? PinOne.first(part, straight) : -1;
      askew = price(part, nets);
    }

    /** The quarter turn at which it lies in direction {@code way}; -1: any will do. */
    int right(int way) {
      return first < 0 || way < 0 ? -1 : PinOne.turned(first, way, side == 1);
    }

    private static Geometry about(Geometry g, double mx, double my, int r) {
      return AffineTransformation.translationInstance(-mx, -my).rotate(r * Math.PI / 2.0).transform(g);
    }

    private Geometry straight(Geometry g) {
      return straight == 0.0 ? g : Geo.rotate(g, straight, part.x(), part.y());
    }

    /** A pad's place about the middle of the body, unturned. */
    double[] about(PadAt p) {
      Geometry g = straight(Geo.point(p.x(), p.y()));
      return new double[] {
        g.getCoordinate().x - part.x() - middle[0][0], g.getCoordinate().y - part.y() - middle[0][1]
      };
    }

    int[] distinct() {
      return distinct;
    }

    double area() {
      return 4.0 * half[0][0] * half[0][1];
    }
  }

  /** What is taken, on one side of the board: the sum of the taken cells below and left of each corner. */
  private static final class Taken {
    final int[][] sum;
    final double x0;
    final double y0;

    Taken(boolean[][] cell, double x0, double y0) {
      this.x0 = x0;
      this.y0 = y0;
      sum = new int[cell.length + 1][cell[0].length + 1];
      for (int i = 0; i < cell.length; i++) {
        for (int j = 0; j < cell[0].length; j++) {
          sum[i + 1][j + 1] = sum[i][j + 1] + sum[i + 1][j] - sum[i][j] + (cell[i][j] ? 1 : 0);
        }
      }
    }

    /** mm2 taken of a box; what lies past the map is taken. */
    double in(double ax, double ay, double bx, double by) {
      int i0 = (int) Math.floor((ax - x0) / CELL);
      int j0 = (int) Math.floor((ay - y0) / CELL);
      int i1 = (int) Math.ceil((bx - x0) / CELL);
      int j1 = (int) Math.ceil((by - y0) / CELL);
      int all = Math.max(0, i1 - i0) * Math.max(0, j1 - j0);
      int a = Math.clamp(i0, 0, sum.length - 1);
      int b = Math.clamp(i1, 0, sum.length - 1);
      int c = Math.clamp(j0, 0, sum[0].length - 1);
      int d = Math.clamp(j1, 0, sum[0].length - 1);
      int inside = (b - a) * (d - c);
      return (all - inside + sum[b][d] - sum[a][d] - sum[b][c] + sum[a][c]) * CELL * CELL;
    }
  }

  private final KicadParts board;
  private final Map<String, Integer> nets = new LinkedHashMap<>();
  private final Taken[] taken = new Taken[2];

  /** {@link #taken} and the room for the traces of the parts that stay. */
  private final Taken[] roomy = new Taken[2];

  /** {@link #taken} and {@link #roomy} for a part with signal nets: also what lies under a chip that stays, on the other side. */
  private final Taken[] takenSignal = new Taken[2];

  private final Taken[] roomySignal = new Taken[2];

  private final List<Part> stay;

  /** mm between the pads of two parts: {@link #GAP}, or more where the project asks it. */
  private final double apart;

  /** {@link #taken} with no more than the clearances kept from the edge and the parts that stay. */
  private final Taken[] bare = new Taken[2];

  /** {@link #bare} without the text on copper, on which a body may lie. */
  private final Taken[] hard = new Taken[2];

  private final double free;

  /** [side]: the parts that stay, the closed areas and all past the edge, as they are; and what pads keep clear of: the stays' pads, the copper of no part and the edge, each with its clearance. */
  private final PreparedGeometry[] things = new PreparedGeometry[2];

  private final PreparedGeometry[] kept = new PreparedGeometry[2];

  private final Pairs pairs;

  /** The small capacitors that are not one part with their chip, and which pin each is for; and of a chip that is one part with its own, that part. */
  private final Map<Part, Decoupling.For> meant = new java.util.IdentityHashMap<>();

  private final Map<Part, Part> whole = new java.util.IdentityHashMap<>();

  /** Whether to give up where a part does not find a place by its box: by the shapes as they are takes long for a chip and its capacitors as one. */
  private boolean easily;

  /** Of the parts that stay: {x0, y0, x1, y1} of each net's pads; null: none. */
  private final double[][] fixed;

  private Placer(KicadParts board, List<Part> stay, List<Part> move, Pairs pairs) {
    this.board = board;
    this.pairs = pairs;
    apart = Math.max(GAP, board.clearance);
    this.stay = stay;
    Map<String, Integer> count = new LinkedHashMap<>();
    for (List<Part> l : List.of(stay, move)) {
      for (Part p : l) {
        for (PadAt a : p.at()) {
          if (!a.net().isEmpty() && !board.power.contains(a.net())) {
            count.merge(a.net(), 1, Integer::sum);
          }
        }
      }
    }
    count.forEach((n, k) -> {
      if (k > 1) {
        nets.put(n, nets.size());
      }
    });
    fixed = new double[nets.size()][];
    for (Part p : stay) {
      for (PadAt a : p.at()) {
        Integer n = nets.get(a.net());
        if (n != null) {
          fixed[n] = with(fixed[n], a.x(), a.y());
        }
      }
    }
    Envelope e = board.outline.getEnvelopeInternal();
    for (int side = 0; side < 2; side++) {
      taken[side] = map(side, EDGE, true, p -> GAP, false);
      takenSignal[side] = map(side, EDGE, true, p -> GAP, true);
      bare[side] = map(side, Math.max(GAP, board.edgeClearance), true, p -> 0.0, false);
      hard[side] = map(side, 0.0, false, p -> 0.0, false);
      List<Geometry> all = new ArrayList<>(board.closed.get(side));
      List<Geometry> pads = new ArrayList<>();
      Envelope past = new Envelope(e);
      past.expandBy(2.0 * Math.max(e.getWidth(), e.getHeight()));
      all.add(Geo.F.toGeometry(past).difference(board.outline));
      pads.add(Geo.F.toGeometry(past).difference(board.outline.buffer(-Math.max(GAP, board.edgeClearance))));
      for (Part p : stay) {
        if (p.body() != null && p.back() == (side == 1)) {
          all.add(p.yard() ? p.body() : p.body().buffer(GAP));
        }
        for (PadAt a : p.at()) {
          if (a.on(side)) {
            all.add(a.box());
            pads.add(a.box().buffer(Math.max(apart, a.clearance())));
          }
        }
      }
      for (Geometry g : board.copper.get(side)) {
        pads.add(g.buffer(apart)); // (a body may lie on text where there is no other place, a pad may not)
      }
      things[side] = PreparedGeometryFactory.prepare(Geo.union(all));
      kept[side] = PreparedGeometryFactory.prepare(Geo.union(pads));
    }
    double most = 0;
    for (Taken m : taken) {
      most = Math.max(most, e.getArea() - m.in(e.getMinX(), e.getMinY(), e.getMaxX(), e.getMaxY()));
    }
    free = most;
  }

  /** mm of room round a part for its traces, {@code scale} times {@link #PIN_ROOM} a signal pin; a chip {@link #CHIP_ROOM} at least. */
  private double room(Part p, double scale) {
    double room = pinRoom(p, scale);
    return chips && chip(p, nets) ? Math.max(room, CHIP_ROOM) : room;
  }

  private double pinRoom(Part p, double scale) {
    long pins = p.at().stream().filter(a -> nets.containsKey(a.net())).count();
    return GAP + Math.min(MOST_ROOM, scale * PIN_ROOM * pins);
  }

  /** Whether a part is a chip ({@link #CHIP_PINS}). */
  private static boolean chip(Part p, Map<String, Integer> nets) {
    int pins = 0;
    for (PadAt a : p.at()) {
      if (nets.containsKey(a.net())) {
        if (a.on(p.back() ? 0 : 1)) {
          return false;
        }
        pins++;
      }
    }
    return pins >= CHIP_PINS;
  }

  /** {@link PinOne#first} of a part that stays; -1: no chip, or it stands askew. */
  private static int firstOf(Part p) {
    return PinOne.is(p) && Math.abs(p.rotation() - 90.0 * Math.round(p.rotation() / 90.0)) < 0.5 ? PinOne.first(p, 0.0) : -1;
  }

  /** mm: what it costs that a chip lies in another direction than the others. */
  private static double price(Part p, Map<String, Integer> nets) {
    return Math.max(ASKEW_LEAST, ASKEW * across(p, nets));
  }

  /** mm: what the pads of a part on signal nets are moved by a turn, all together, the mean of the three turns: about the most a turn can make its nets longer. */
  private static double across(Part p, Map<String, Integer> nets) {
    Envelope e = new Envelope();
    p.at().forEach(a -> e.expandToInclude(a.x(), a.y()));
    double sum = 0;
    for (PadAt a : p.at()) {
      if (nets.containsKey(a.net())) {
        double x = a.x() - e.centre().x;
        double y = a.y() - e.centre().y;
        for (int r = 1; r < 4; r++) {
          double[] to = turn(x, y, r);
          sum += (Math.abs(to[0] - x) + Math.abs(to[1] - y)) / 3.0;
        }
      }
    }
    return sum;
  }

  /** mm between the nearest two pads of a part that have a net. */
  private static double pitch(Part p) {
    List<PadAt> l = p.at().stream().filter(a -> !a.net().isEmpty() && !a.number().isEmpty()).toList();
    double least = Double.POSITIVE_INFINITY;
    for (int i = 0; i < l.size(); i++) {
      for (int j = 0; j < i; j++) {
        double d = Math.hypot(l.get(i).x() - l.get(j).x(), l.get(i).y() - l.get(j).y());
        if (d > 0.05 && d < least) {
          least = d;
        }
      }
    }
    return least;
  }

  /**
   * Where the vias of the chips' signal pads come ({@link #VIA_REACH}), by the side of the board they come out on,
   * the chips of the first {@code n} blocks of an arrangement and those that stay; null: there is no chip.
   */
  private Taken[] vias(Arrangement a, int n) {
    if (!chips) {
      return null;
    }
    Envelope e = board.outline.getEnvelopeInternal();
    boolean[][][] cell = new boolean[2][(int) Math.ceil(e.getWidth() / CELL)][(int) Math.ceil(e.getHeight() / CELL)];
    boolean any = false;
    for (Part p : stay) {
      if (p.body() != null && chip(p, nets)) {
        any = true;
        double keep = VIA_REACH * pitch(p) + VIA_ROOM;
        for (PadAt q : p.at()) {
          if (nets.containsKey(q.net())) {
            mark(cell[p.back() ? 0 : 1], e, Geo.point(q.x(), q.y()).buffer(keep), true);
          }
        }
      }
    }
    for (int b = 0; b < n; b++) {
      Block k = a.blocks[b];
      if (!a.off[b] && k.chip) {
        any = true;
        double keep = VIA_REACH * pitch(k.part) + VIA_ROOM;
        for (double[] q : k.pad[a.r[b]]) {
          mark(cell[1 - k.side], e, Geo.point(a.x[b] + q[0], a.y[b] + q[1]).buffer(keep), true);
        }
      }
    }
    return any ? new Taken[] {new Taken(cell[0], e.getMinX(), e.getMinY()), new Taken(cell[1], e.getMinX(), e.getMinY())} : null;
  }

  /**
   * What the edge, the closed areas, the {@code texts} on copper and the parts that stay take, each part with {@code gap} round it;
   * with {@code under} also the bodies of the chips on the other side.
   */
  private Taken map(int side, double edge, boolean texts, java.util.function.ToDoubleFunction<Part> gap, boolean under) {
    Envelope e = board.outline.getEnvelopeInternal();
    int w = (int) Math.ceil(e.getWidth() / CELL);
    int h = (int) Math.ceil(e.getHeight() / CELL);
    boolean[][] cell = new boolean[w][h];
    for (boolean[] c : cell) {
      Arrays.fill(c, true);
    }
    mark(cell, e, board.outline.buffer(-edge), false);
    for (Geometry g : board.closed.get(side)) {
      mark(cell, e, g, true);
    }
    for (Geometry g : texts ? board.copper.get(side) : List.<Geometry>of()) {
      mark(cell, e, g.buffer(apart / 2.0), true); // (the other half is round the pad that comes there)
    }
    for (Part p : stay) {
      if (under && p.body() != null && p.back() != (side == 1) && chip(p, nets)) {
        mark(cell, e, p.body(), true);
      }
      if (p.body() != null && p.back() == (side == 1)) {
        mark(cell, e, p.body().buffer(Math.max(gap.applyAsDouble(p), p.yard() ? 0.0 : GAP)), true);
      }
      for (PadAt a : p.at()) {
        if (a.on(side)) {
          // (a cell counts by its middle: what asks more than others' clearance gets the half of one too)
          double own = a.clearance() > apart ? a.clearance() + CELL * Math.sqrt(0.5) : apart;
          mark(cell, e, a.box().buffer(own - apart / 2.0), true);
        }
      }
    }
    return new Taken(cell, e.getMinX(), e.getMinY());
  }

  private static void mark(boolean[][] cell, Envelope at, Geometry g, boolean as) {
    if (g.isEmpty()) {
      return;
    }
    var in = new org.locationtech.jts.algorithm.locate.IndexedPointInAreaLocator(g);
    Envelope e = g.getEnvelopeInternal();
    int i0 = Math.max(0, (int) ((e.getMinX() - at.getMinX()) / CELL));
    int j0 = Math.max(0, (int) ((e.getMinY() - at.getMinY()) / CELL));
    int i1 = Math.min(cell.length, (int) ((e.getMaxX() - at.getMinX()) / CELL) + 1);
    int j1 = Math.min(cell[0].length, (int) ((e.getMaxY() - at.getMinY()) / CELL) + 1);
    for (int i = i0; i < i1; i++) {
      for (int j = j0; j < j1; j++) {
        var c =
            new org.locationtech.jts.geom.Coordinate(at.getMinX() + (i + 0.5) * CELL, at.getMinY() + (j + 0.5) * CELL);
        if (in.locate(c) != org.locationtech.jts.geom.Location.EXTERIOR) {
          cell[i][j] = as;
        }
      }
    }
  }

  /** x, y turned counterclockwise by {@code r} quarters. */
  private static double[] turn(double x, double y, int r) {
    return switch (r) {
      case 0 -> new double[] {x, y};
      case 1 -> new double[] {-y, x};
      case 2 -> new double[] {-x, -y};
      default -> new double[] {y, -x};
    };
  }

  private static double[] with(double[] box, double x, double y) {
    if (box == null) {
      return new double[] {x, y, x, y};
    }
    box[0] = Math.min(box[0], x);
    box[1] = Math.min(box[1], y);
    box[2] = Math.max(box[2], x);
    box[3] = Math.max(box[3], y);
    return box;
  }

  /** One arrangement of the blocks. */
  private final class Arrangement {
    final Block[] blocks;
    final double[] x;
    final double[] y;
    final int[] r;

    /** Not on the board (yet): it does not count. */
    final boolean[] off;

    /** Of twins: each lies in the other's place. */
    final boolean[] other;

    /** The pairs with two ends or more, and of each block those it is on. */
    final List<List<End>> pairs;

    final int[][] pairsOf;

    /** Of each block, and last of the parts that stay, the room before the pads its pairs leave by. */
    final List<List<Front>> fronts = new ArrayList<>();

    /** Those of {@link #fronts} that have any. */
    final int[] leaving;

    /** [net]: the pads on it, as block and pad index by turns. */
    final int[][] on;

    final double[] length;

    /** The direction the chips are to lie in ({@link PinOne}); -1: none. And of each block the turn for it; -1: any. */
    final int way;

    final int[] right;

    Arrangement(Block[] blocks, int way) {
      this.blocks = blocks;
      this.way = way;
      right = Arrays.stream(blocks).mapToInt(b -> b.right(way)).toArray();
      x = new double[blocks.length];
      y = new double[blocks.length];
      r = new int[blocks.length];
      off = new boolean[blocks.length];
      other = new boolean[blocks.length];
      pairs = ends(blocks);
      pairsOf = new int[blocks.length][];
      for (int b = 0; b < blocks.length; b++) {
        int k = b;
        pairsOf[b] = IntStream.range(0, pairs.size()).filter(i -> pairs.get(i).stream().anyMatch(e -> e.block == k)).toArray();
      }
      for (int b = 0; b <= blocks.length; b++) {
        fronts.add(new ArrayList<>());
      }
      for (int k = 0; k < pairs.size(); k++) {
        for (End d : pairs.get(k)) {
          Front f = front(blocks, d, k);
          if (f != null) {
            fronts.get(d.block < 0 ? blocks.length : d.block).add(f);
          }
        }
      }
      leaving = IntStream.rangeClosed(0, blocks.length).filter(b -> !fronts.get(b).isEmpty()).toArray();
      List<List<Integer>> at = new ArrayList<>();
      for (int i = 0; i < nets.size(); i++) {
        at.add(new ArrayList<>());
      }
      for (int b = 0; b < blocks.length; b++) {
        for (int p = 0; p < blocks[b].net.length; p++) {
          at.get(blocks[b].net[p]).add(b);
          at.get(blocks[b].net[p]).add(p);
        }
      }
      on = at.stream().map(l -> l.stream().mapToInt(i -> i).toArray()).toArray(int[][]::new);
      length = new double[on.length];
    }

    double lengthOf(int net) {
      double x0 = Double.POSITIVE_INFINITY;
      double y0 = Double.POSITIVE_INFINITY;
      double x1 = Double.NEGATIVE_INFINITY;
      double y1 = Double.NEGATIVE_INFINITY;
      double[] f = fixed[net];
      if (f != null) {
        x0 = f[0];
        y0 = f[1];
        x1 = f[2];
        y1 = f[3];
      }
      int[] pads = on[net];
      for (int i = 0; i < pads.length; i += 2) {
        int b = pads[i];
        if (off[b]) {
          continue;
        }
        double[] p = at(b, pads[i + 1]);
        double px = x[b] + p[0];
        double py = y[b] + p[1];
        x0 = Math.min(x0, px);
        y0 = Math.min(y0, py);
        x1 = Math.max(x1, px);
        y1 = Math.max(y1, py);
      }
      return x1 < x0 ? 0.0 : x1 - x0 + y1 - y0;
    }

    /** A pad of a block, about its middle. */
    private double[] at(int b, int pad) {
      return (other[b] ? blocks[b].exchanged : blocks[b].pad)[r[b]][pad];
    }

    /**
     * What the ends of a pair cost for not facing each other: its two traces leave a part side by side, across
     * the line from its P to its N pad and away from its middle, and arrive so, P and N the same way round.
     */
    double facing(int pair) {
      List<End> l = pairs.get(pair);
      int n = l.size();
      // {x, y of the middle between P and N; the way from P to N; the way out of the part}
      double[][] e = new double[n][];
      for (int i = 0; i < n; i++) {
        End d = l.get(i);
        if (d.block >= 0 && off[d.block]) {
          continue;
        }
        double bx = d.block < 0 ? d.x : x[d.block];
        double by = d.block < 0 ? d.y : y[d.block];
        double[] p = d.block < 0 ? d.p : at(d.block, d.pi);
        double[] q = d.block < 0 ? d.n : at(d.block, d.ni);
        double mx = (p[0] + q[0]) / 2.0;
        double my = (p[1] + q[1]) / 2.0;
        double w = Math.max(1e-9, Math.hypot(q[0] - p[0], q[1] - p[1]));
        double o = Math.max(1e-9, Math.hypot(mx, my));
        e[i] = new double[] {bx + mx, by + my, (q[0] - p[0]) / w, (q[1] - p[1]) / w, mx / o, my / o};
      }
      // (each end but the first joined to the nearest before it: seldom more than two)
      double sum = 0;
      boolean[] in = new boolean[n];
      int first = 0;
      while (first < n && e[first] == null) {
        first++;
      }
      if (first == n) {
        return 0.0;
      }
      in[first] = true;
      while (true) {
        double near = Double.POSITIVE_INFINITY;
        int a = -1;
        int b = -1;
        for (int i = 0; i < n; i++) {
          for (int j = 0; in[i] && j < n; j++) {
            if (!in[j] && e[j] != null) {
              double d = Math.hypot(e[i][0] - e[j][0], e[i][1] - e[j][1]);
              if (d < near) {
                near = d;
                a = i;
                b = j;
              }
            }
          }
        }
        if (a < 0) {
          return sum;
        }
        in[b] = true;
        double dx = e[b][0] - e[a][0];
        double dy = e[b][1] - e[a][1];
        sum +=
            ASIDE
                    * (Math.abs(dx * e[a][2] + dy * e[a][3])
                        + Math.abs(dx * e[b][2] + dy * e[b][3])
                        + Math.max(0.0, -(dx * e[a][4] + dy * e[a][5]))
                        + Math.max(0.0, dx * e[b][4] + dy * e[b][5]))
                + TWIST * (1.0 - e[a][2] * e[b][2] - e[a][3] * e[b][3]);
      }
    }

    /**
     * What it costs that parts lie before the pads a pair leaves another by: those of this block before others',
     * and others before its own. A part that is on the pair itself is what it goes to, and is not in its way.
     */
    double inFront(int b) {
      double sum = 0;
      for (int c : leaving) {
        if (c != b && (c == blocks.length || !off[c])) {
          sum += before(c, b);
        }
      }
      for (int c = 0; !fronts.get(b).isEmpty() && c < blocks.length; c++) {
        if (c != b && !off[c]) {
          sum += before(b, c);
        }
      }
      return INFRONT * sum;
    }

    /** mm2 of block b's box in the room before the pads of a. */
    private double before(int a, int b) {
      List<Front> l = fronts.get(a);
      double sum = 0;
      for (int i = 0; i < l.size(); i++) {
        Front f = l.get(i);
        if (f.side != blocks[b].side || Arrays.binarySearch(pairsOf[b], f.pair) >= 0) {
          continue;
        }
        double ax = a == blocks.length ? 0 : x[a];
        double ay = a == blocks.length ? 0 : y[a];
        double[] q = f.box[a == blocks.length ? 0 : r[a]];
        double[] h = blocks[b].half[r[b]];
        sum += common(ax + q[0], ay + q[1], ax + q[2], ay + q[3], x[b] - h[0], y[b] - h[1], x[b] + h[0], y[b] + h[1], 0.0);
      }
      return sum;
    }

    /** What it costs that block {@code b} lies in another direction than the chips are to. */
    double askew(int b) {
      return right[b] < 0 || r[b] == right[b] ? 0.0 : blocks[b].askew;
    }

    double total() {
      double sum = staysAskew(way);
      for (int b = 0; b < blocks.length; b++) {
        sum += off[b] ? 0.0 : askew(b) + inFront(b) / 2.0;
      }
      for (int k = 0; k < pairs.size(); k++) {
        sum += facing(k);
      }
      for (int n = 0; n < on.length; n++) {
        length[n] = lengthOf(n);
        sum += length[n];
      }
      return sum;
    }

    /** The lengths of the nets of a block (and of another; -1: none) as they are now. */
    double around(int a, int b) {
      double sum = askew(a) + inFront(a) + (b < 0 ? 0.0 : askew(b) + inFront(b));
      for (int n : blocks[a].distinct()) {
        sum += lengthOf(n);
      }
      if (b >= 0) {
        for (int n : blocks[b].distinct()) {
          if (Arrays.binarySearch(blocks[a].distinct(), n) < 0) {
            sum += lengthOf(n);
          }
        }
      }
      for (int k : pairsOf[a]) {
        sum += facing(k);
      }
      if (b >= 0) {
        for (int k : pairsOf[b]) {
          if (Arrays.binarySearch(pairsOf[a], k) < 0) {
            sum += facing(k);
          }
        }
      }
      return sum;
    }

    /** mm2 of block {@code b} on what is taken, and on the other blocks, both with {@code room} of their own. */
    double overlap(int b, double room, int skip) {
      Block k = blocks[b];
      double hw = k.half[r[b]][0];
      double hh = k.half[r[b]][1];
      double g = k.room * room;
      Taken[] map = room > 0 ? roomySignal : taken;
      double sum = map[k.side].in(x[b] - hw, y[b] - hh, x[b] + hw, y[b] + hh);
      double[] t = k.through[r[b]];
      if (t != null) {
        sum += map[1 - k.side].in(x[b] + t[0], y[b] + t[1], x[b] + t[2], y[b] + t[3]);
      }
      for (int c = 0; c < blocks.length; c++) {
        if (c == b || c == skip || off[c]) {
          continue;
        }
        Block o = blocks[c];
        double far = Math.max(g, o.room * room);
        double[] oh = o.half[r[c]];
        if (o.side == k.side) {
          sum += common(x[b] - hw, y[b] - hh, x[b] + hw, y[b] + hh, x[c] - oh[0], y[c] - oh[1], x[c] + oh[0], y[c] + oh[1], far);
        } else {
          double[] ot = o.through[r[c]];
          if (t != null) {
            sum += common(x[b] + t[0], y[b] + t[1], x[b] + t[2], y[b] + t[3], x[c] - oh[0], y[c] - oh[1], x[c] + oh[0], y[c] + oh[1], GAP);
          }
          if (ot != null) {
            sum += common(x[b] - hw, y[b] - hh, x[b] + hw, y[b] + hh, x[c] + ot[0], y[c] + ot[1], x[c] + ot[2], y[c] + ot[3], GAP);
          }
          sum += room > 0 ? under(b, c) : 0.0;
        }
      }
      return sum;
    }

    /** mm2 that one of two blocks lies under the other, a chip, on the other side of the board, both with signal nets. */
    double under(int b, int c) {
      Block k = blocks[b];
      Block o = blocks[c];
      if (!chips || k.side == o.side || !(k.chip || o.chip) || k.net.length == 0 || o.net.length == 0) {
        return 0.0;
      }
      double[] h = k.half[r[b]];
      double[] oh = o.half[r[c]];
      return common(x[b] - h[0], y[b] - h[1], x[b] + h[0], y[b] + h[1], x[c] - oh[0], y[c] - oh[1], x[c] + oh[0], y[c] + oh[1], 0.0);
    }

    /** Whether block {@code b} lies free: {@link #overlap} is nothing, told as soon as it is not. */
    boolean free(int b, double room, Taken[] map) {
      if (!clear(b, map)) {
        return false;
      }
      for (int c = 0; c < blocks.length; c++) {
        if (c != b && !off[c] && meet(b, c, room)) {
          return false;
        }
      }
      return true;
    }

    /** Whether no pad of block {@code b} lies where a chip's vias come ({@link #vias}). */
    boolean offVias(int b, Taken[] vias) {
      Block k = blocks[b];
      Geometry g = k.pads[r[b]][k.side];
      for (int i = 0; i < g.getNumGeometries(); i++) {
        Envelope e = g.getGeometryN(i).getEnvelopeInternal();
        if (!e.isNull() && vias[k.side].in(x[b] + e.getMinX(), y[b] + e.getMinY(), x[b] + e.getMaxX(), y[b] + e.getMaxY()) > 0) {
          return false;
        }
      }
      return true;
    }

    /** Whether block {@code b} lies on nothing that is taken. */
    boolean clear(int b, Taken[] map) {
      Block k = blocks[b];
      double[] h = k.half[r[b]];
      if (map[k.side].in(x[b] - h[0], y[b] - h[1], x[b] + h[0], y[b] + h[1]) > 0) {
        return false;
      }
      double[] t = k.through[r[b]];
      return t == null || map[1 - k.side].in(x[b] + t[0], y[b] + t[1], x[b] + t[2], y[b] + t[3]) == 0;
    }

    /** Whether block {@code b} lies free of all that stays, by the shapes as they are and not their boxes. */
    boolean clearExactly(int b) {
      Block k = blocks[b];
      double[] h = k.half[r[b]];
      // (what the box may have in it beside the body, and a cell all round: more is surely on something)
      double spare = k.area() - k.part.body().getArea() + 4.0 * CELL * (h[0] + h[1]);
      if (hard[k.side].in(x[b] - h[0], y[b] - h[1], x[b] + h[0], y[b] + h[1]) > spare + 2.0 * GAP * 4.0 * (h[0] + h[1])) {
        return false;
      }
      for (int s = 0; s < 2; s++) {
        if (things[s].intersects(at(b, k.shape[r[b]][s])) || kept[s].intersects(at(b, k.pads[r[b]][s]))) {
          return false;
        }
      }
      return true;
    }

    private Geometry at(int b, Geometry g) {
      return AffineTransformation.translationInstance(x[b], y[b]).transform(g);
    }

    /** Whether block {@code b} lies free of the other blocks, by the shapes as they are. */
    boolean freeOfOthers(int b) {
      for (int c = 0; c < blocks.length; c++) {
        if (c == b || off[c] || !meet(b, c, 0.0)) {
          continue;
        }
        for (int s = 0; s < 2; s++) {
          if (at(b, blocks[b].shape[r[b]][s]).intersects(at(c, blocks[c].shape[r[c]][s]))
              || at(b, blocks[b].pads[r[b]][s]).isWithinDistance(at(c, blocks[c].pads[r[c]][s]), apart - 2.0 * HAIR)
                  && !blocks[b].pads[r[b]][s].isEmpty()
                  && !blocks[c].pads[r[c]][s].isEmpty()) {
            return false;
          }
        }
      }
      return true;
    }

    /** Whether two blocks, each with {@code room} of its own, are in each other's way; with room also one under the other, a chip ({@link #under}). */
    boolean meet(int b, int c, double room) {
      Block k = blocks[b];
      Block o = blocks[c];
      double[] h = k.half[r[b]];
      double[] oh = o.half[r[c]];
      double dx = Math.abs(x[c] - x[b]) - oh[0] - h[0];
      double dy = Math.abs(y[c] - y[b]) - oh[1] - h[1];
      double own = Math.max(k.room, o.room) * room;
      double far = Math.max(own, GAP);
      if (dx >= far || dy >= far) {
        return false;
      }
      double ax = x[b] - h[0];
      double ay = y[b] - h[1];
      double bx = x[b] + h[0];
      double by = y[b] + h[1];
      if (o.side == k.side) {
        return common(ax, ay, bx, by, x[c] - oh[0], y[c] - oh[1], x[c] + oh[0], y[c] + oh[1], own) > 0;
      }
      double[] t = k.through[r[b]];
      double[] ot = o.through[r[c]];
      return t != null
              && common(x[b] + t[0], y[b] + t[1], x[b] + t[2], y[b] + t[3], x[c] - oh[0], y[c] - oh[1], x[c] + oh[0], y[c] + oh[1], GAP) > 0
          || ot != null && common(ax, ay, bx, by, x[c] + ot[0], y[c] + ot[1], x[c] + ot[2], y[c] + ot[3], GAP) > 0
          || room > 0 && under(b, c) > 0;
    }

    /** Puts block {@code b} with its middle near x, y, its origin on the grid. */
    void put(int b, double px, double py, int turn) {
      double[] m = blocks[b].middle[turn];
      x[b] = Math.round((px - m[0]) / GRID) * GRID + m[0];
      y[b] = Math.round((py - m[1]) / GRID) * GRID + m[1];
      r[b] = turn;
    }
  }

  /**
   * One end of a pair: a part, or twins, with a pad on each of its nets. {@code block} -1: a part that stays, its
   * middle at x, y and its pads {@code p}, {@code n} about that; else the pads are the block's {@code pi}, {@code ni}.
   */
  private record End(int block, int pi, int ni, double x, double y, double[] p, double[] n, double[] half, int side) {}

  /** The room before the two pads of a pair, on one side of the board: [turn]{x0, y0, x1, y1} about the part's middle, or as it lies. */
  private record Front(int pair, int side, double[][] box) {}

  /** null: the pads lie too deep in their part (a ball array) for the pair to leave it on their own layer. */
  private Front front(Block[] blocks, End d, int pair) {
    double[] half;
    double[] p = d.p;
    double[] n = d.n;
    int side;
    if (d.block < 0) {
      half = d.half;
      side = d.side;
    } else {
      Block b = blocks[d.block];
      half = b.half[0];
      p = b.pad[0][d.pi];
      n = b.pad[0][d.ni];
      side = b.side;
    }
    double mx = (p[0] + n[0]) / 2.0;
    double my = (p[1] + n[1]) / 2.0;
    double wide = Math.max(Math.abs(p[0] - n[0]), Math.abs(p[1] - n[1])) / 2.0 + GAP;
    double toX = half[0] - Math.abs(mx);
    double toY = half[1] - Math.abs(my);
    if (Math.min(toX, toY) > BEFORE) {
      return null;
    }
    double[] box;
    if (toX < toY) {
      double s = mx < 0 ? -1.0 : 1.0;
      box = new double[] {s * half[0], my - wide, s * (half[0] + BEFORE), my + wide};
    } else {
      double s = my < 0 ? -1.0 : 1.0;
      box = new double[] {mx - wide, s * half[1], mx + wide, s * (half[1] + BEFORE)};
    }
    double[][] out = new double[4][];
    for (int r = 0; r < 4; r++) {
      double[] a = turn(box[0], box[1], r);
      double[] b = turn(box[2], box[3], r);
      out[r] = new double[] {Math.min(a[0], b[0]) + d.x, Math.min(a[1], b[1]) + d.y, Math.max(a[0], b[0]) + d.x, Math.max(a[1], b[1]) + d.y};
    }
    return new Front(pair, side, out);
  }

  /** The ends of each pair that has two or more. */
  private List<List<End>> ends(Block[] blocks) {
    List<List<End>> out = new ArrayList<>();
    for (Pairs.Two k : pairs.among(nets.keySet())) {
      List<End> l = new ArrayList<>();
      for (Part s : stay) {
        int[] two = closest(s.at(), k.p(), k.n());
        if (two != null && s.body() != null) {
          double mx = s.body().getEnvelopeInternal().centre().x;
          double my = s.body().getEnvelopeInternal().centre().y;
          PadAt p = s.at().get(two[0]);
          PadAt n = s.at().get(two[1]);
          l.add(new End(-1, 0, 0, mx, my, new double[] {p.x() - mx, p.y() - my}, new double[] {n.x() - mx, n.y() - my},
                  new double[] {s.body().getEnvelopeInternal().getWidth() / 2.0, s.body().getEnvelopeInternal().getHeight() / 2.0}, s.back() ? 1 : 0));
        }
      }
      for (int b = 0; b < blocks.length; b++) {
        int[] two = closest(blocks[b].on, k.p(), k.n());
        if (two != null) {
          l.add(new End(b, two[0], two[1], 0, 0, null, null, null, 0));
        }
      }
      if (l.size() > 1) {
        out.add(l);
      }
    }
    return out;
  }

  /** The pads on these two nets nearest each other; null: not both are there. */
  private static int[] closest(List<PadAt> pads, String p, String n) {
    double near = Double.POSITIVE_INFINITY;
    int[] out = null;
    for (int i = 0; i < pads.size(); i++) {
      for (int j = 0; pads.get(i).net().equals(p) && j < pads.size(); j++) {
        double d = Math.hypot(pads.get(i).x() - pads.get(j).x(), pads.get(i).y() - pads.get(j).y());
        if (pads.get(j).net().equals(n) && d < near) {
          near = d;
          out = new int[] {i, j};
        }
      }
    }
    return out;
  }

  private static double common(
      double ax, double ay, double bx, double by, double cx, double cy, double dx, double dy, double far) {
    double w = Math.min(bx, dx) - Math.max(ax, cx) + far;
    double h = Math.min(by, dy) - Math.max(ay, cy) + far;
    return w > 1e-9 && h > 1e-9 ? w * h : 0.0;
  }

  /** mm: the length of the signal nets with every part where it is now. */
  public static double lengthNow(KicadParts board) {
    double sum = 0;
    for (double[] f : new Placer(board, board.parts, List.of(), Pairs.KNOWN).fixed) {
      sum += f == null ? 0.0 : f[2] - f[0] + f[3] - f[1];
    }
    return sum;
  }

  /** Places the parts {@code set} says are to be placed. */
  public static Result place(KicadParts board, InitialSet set) {
    return place(board, set, Pairs.KNOWN);
  }

  /** Places them, with these differential pairs. */
  public static Result place(KicadParts board, InitialSet set, Pairs pairs) {
    Result r = place(board, set, pairs, true);
    // (a chip and its capacitors take more room as one part than each by itself: on a full board each goes by itself, near its pin)
    return r != null ? r : place(board, set, pairs, false);
  }

  /** {@code together}: a chip and its small capacitors as one part; null: then there is not easily room for all. */
  private static Result place(KicadParts board, InitialSet set, Pairs pairs, boolean together) {
    List<Part> stay = new ArrayList<>(set.entries.stream().filter(e -> !e.why().place && e.why() != InitialSet.Why.LEFT).map(InitialSet.Entry::part).toList());
    List<Part> move = new ArrayList<>(set.toPlace());
    double apart = Math.max(GAP, board.clearance);
    List<Placed> there = new ArrayList<>();
    List<Decoupling.Group> groups = new ArrayList<>();
    List<Decoupling.For> its = group(board, stay, move, pairs, apart, together, there, groups);
    List<Twins> twins = Twins.of(board, move, apart, pairs);
    for (Twins t : twins) {
      move.set(move.indexOf(t.first()), t.both());
      move.remove(t.second());
    }
    Placer p = new Placer(board, stay, move, pairs);
    its.forEach(f -> p.meant.put(f.cap(), f));
    groups.forEach(g -> p.whole.put(g.chip(), g.all()));
    p.easily = !groups.isEmpty() || !there.isEmpty();
    List<Part> feed = new ArrayList<>();
    List<Part> none = new ArrayList<>();
    List<Block> blocks = new ArrayList<>();
    for (Part part : move) {
      Block b = new Block(part, p.nets, p.apart, twins.stream().filter(t -> t.both() == part).findFirst().orElse(null));
      if (b.net.length > 0) {
        blocks.add(b);
      } else if (part.at().stream().anyMatch(a -> board.power.contains(a.net()))) {
        feed.add(part);
      } else {
        none.add(part);
      }
    }
    // the largest first, by which the last step keeps their places
    blocks.sort(Comparator.comparingDouble((Block b) -> -b.area()).thenComparing(b -> b.part.reference()));
    Result r = p.run(blocks, feed, none);
    if (r == null) {
      return null;
    }
    return its.isEmpty() ? r : apart(r, there, groups, its);
  }

  /**
   * The small capacitors of {@code move}, each with a chip: {@code there}, those that get a place beside one that stays (they stay
   * there from now on), and {@code groups}, each chip that is moved as one part with its own, in the chip's place in {@code move}.
   * Returned is which chip each is for. Those on the other side of the board than their chip, those for which there was no place, and
   * without {@code together} all, stay in {@code move}.
   */
  private static List<Decoupling.For> group(KicadParts board, List<Part> stay, List<Part> move, Pairs pairs, double apart, boolean together, List<Placed> there, List<Decoupling.Group> groups) {
    List<Part> caps = move.stream().filter(p -> Decoupling.small(p, board)).toList();
    if (caps.isEmpty()) {
      return List.of();
    }
    Placer as = new Placer(board, List.copyOf(stay), move, pairs);
    List<Part> chips = Stream.concat(stay.stream(), move.stream()).filter(p -> p.body() != null && PinOne.active(p)).toList();
    List<Decoupling.For> all = Decoupling.assign(chips, caps, stay.stream().filter(p -> Decoupling.small(p, board)).toList(), board);
    if (!together) {
      return all;
    }
    for (Part chip : chips) {
      List<Decoupling.For> its = all.stream().filter(f -> f.chip() == chip && f.cap().back() == chip.back()).toList();
      if (its.isEmpty()) {
        continue;
      }
      if (move.stream().anyMatch(p -> p == chip)) {
        Decoupling.Group g = Decoupling.group(chip, its, apart);
        if (g != null) {
          groups.add(g);
          move.replaceAll(p -> p == chip ? g.all() : p);
          g.caps().forEach(c -> move.removeIf(p -> p == c.part()));
        }
        continue;
      }
      List<Part> beside = there.stream().map(Decoupling::where).filter(p -> p.back() == chip.back()).toList();
      for (Placed c : Decoupling.beside(chip, its, apart, p -> as.clearOfStays(p) && beside.stream().noneMatch(o -> Decoupling.meet(p, o, apart)))) {
        there.add(c);
        stay.add(Decoupling.where(c));
        move.removeIf(p -> p == c.part());
      }
    }
    return all;
  }

  /** Whether a part may lie where it is, for all that stays. */
  private boolean clearOfStays(Part p) {
    int side = p.back() ? 1 : 0;
    return !things[side].intersects(p.body().buffer(-HAIR))
        && p.at().stream().allMatch(a -> (!a.on(0) || !kept[0].intersects(a.box().buffer(-HAIR))) && (!a.on(1) || !kept[1].intersects(a.box().buffer(-HAIR))));
  }

  /** A result with each chip and its capacitors by themselves again. */
  private static Result apart(Result r, List<Placed> there, List<Decoupling.Group> groups, List<Decoupling.For> its) {
    Map<Part, Decoupling.Group> of = new java.util.IdentityHashMap<>();
    groups.forEach(g -> of.put(g.all(), g));
    java.util.function.Function<Part, Part> alone = p -> of.containsKey(p) ? of.get(p).chip() : p;
    List<Placed> placed = new ArrayList<>();
    for (Placed p : r.placed) {
      Decoupling.Group g = of.get(p.part());
      placed.addAll(g == null ? List.of(p) : g.places(p));
    }
    placed.addAll(there);
    Map<Part, Part> at = new java.util.IdentityHashMap<>();
    placed.forEach(p -> at.put(p.part(), Decoupling.where(p)));
    List<Part> beside = new ArrayList<>();
    List<Part> further = new ArrayList<>();
    for (Decoupling.For f : its) {
      Part chip = at.getOrDefault(f.chip(), f.chip());
      if (at.containsKey(f.cap()) && r.noRoom.stream().noneMatch(p -> p == f.chip())) {
        (Decoupling.serves(at.get(f.cap()), chip, f.pin().net()) ? beside : further).add(f.cap());
      }
    }
    List<Part> noRoom = r.noRoom.stream().flatMap(p -> of.containsKey(p) ? of.get(p).parts().stream() : Stream.of(p)).toList();
    Chips c = r.chips == null ? null : new Chips(r.chips.corner, r.chips.so, r.chips.placed.stream().map(alone).toList(), r.chips.stayed);
    return new Result(placed, noRoom, r.noNets, r.length, r.full, c, beside, further);
  }

  /** mm: the length of the signal nets with these parts and those that stay. */
  private double length(List<Placed> placed) {
    double[][] box = new double[nets.size()][];
    for (int n = 0; n < box.length; n++) {
      box[n] = fixed[n] == null ? null : fixed[n].clone();
    }
    for (Placed p : placed) {
      for (double[] pad : Twins.pads(p)) {
        Integer n = nets.get(p.part().at().get((int) pad[2]).net());
        if (n != null) {
          box[n] = with(box[n], pad[0], pad[1]);
        }
      }
    }
    double sum = 0;
    for (double[] b : box) {
      sum += b == null ? 0.0 : b[2] - b[0] + b[3] - b[1];
    }
    return sum;
  }

  /** null: {@link #easily}, and there is not. */
  private Result run(List<Block> signal, List<Part> feed, List<Part> none) {
    List<Block> feeders = new ArrayList<>(feed.stream().map(f -> new Block(f, nets, apart, null)).toList());
    feeders.sort(Comparator.comparingDouble((Block b) -> -b.area()).thenComparing(b -> b.part.reference()));
    Block[] blocks = Stream.concat(signal.stream(), feeders.stream()).toArray(Block[]::new);
    int n = signal.size();
    Arrangement best = arranged(signal, feeders, blocks);
    if (easily && missing(best, n) > 0) {
      return null;
    }
    if (missing(best, n) > 0) {
      // (the chips' room and what is kept from under them may cost a part its place on a full board: then without)
      chips = false;
      Arrangement plain = arranged(signal, feeders, blocks);
      if (missing(plain, n) < missing(best, n)) {
        best = plain;
      } else {
        chips = true;
        room(signal, feeders);
      }
    }
    beside(best, n, none);
    boolean[] off = best.off;
    if (easily && IntStream.range(n, blocks.length).anyMatch(b -> off[b] && !none.contains(blocks[b].part))) {
      return null;
    }
    List<Placed> placed = new ArrayList<>();
    List<Part> noRoom = new ArrayList<>();
    for (int b = 0; b < blocks.length; b++) {
      Part part = blocks[b].part;
      if (best.off[b]) {
        if (!none.contains(part)) {
          noRoom.addAll(blocks[b].twins == null ? List.of(part) : List.of(blocks[b].twins.first(), blocks[b].twins.second()));
        }
      } else {
        double[] m = blocks[b].middle[best.r[b]];
        Placed p = new Placed(part, best.x[b] - m[0], best.y[b] - m[1], part.rotation() + blocks[b].straight + 90.0 * best.r[b]);
        placed.addAll(blocks[b].twins == null ? List.of(p) : blocks[b].twins.places(p, best.other[b]));
      }
    }
    return new Result(placed, noRoom, none, length(placed), full, chips(best), List.of(), List.of());
  }

  private Chips chips(Arrangement a) {
    if (a.way < 0) {
      return null;
    }
    int so = 0;
    List<Part> placed = new ArrayList<>();
    for (int b = 0; b < a.blocks.length; b++) {
      if (a.right[b] >= 0 && !a.off[b]) {
        if (a.r[b] == a.right[b]) {
          so++;
        } else {
          placed.add(a.blocks[b].part);
        }
      }
    }
    List<Part> stayed = new ArrayList<>();
    for (Part p : stay) {
      if (PinOne.is(p) && PinOne.first(p, 0.0) >= 0) {
        int first = firstOf(p);
        if (first >= 0 && PinOne.turned(first, a.way, p.back()) == 0) {
          so++;
        } else {
          stayed.add(p);
        }
      }
    }
    return new Chips(PinOne.CORNER.get(a.way), so, placed, stayed);
  }

  /** What the chips that stay cost for lying otherwise than in direction {@code way}, as {@link Arrangement#askew}. */
  private double staysAskew(int way) {
    double sum = 0;
    for (Part p : way < 0 ? List.<Part>of() : stay) {
      int first = firstOf(p);
      if (first >= 0 && PinOne.turned(first, way, p.back()) != 0) {
        sum += price(p, nets);
      }
    }
    return sum;
  }

  /**
   * The best arrangement of the signal blocks from {@link #STARTS} starts, with the room for traces the board has; the chips
   * in the direction that is best from the first of these.
   */
  private Arrangement arranged(List<Block> signal, List<Block> feeders, Block[] blocks) {
    room(signal, feeders);
    int n = signal.size();
    Comparator<Arrangement> best = Comparator.comparingDouble((Arrangement a) -> missing(a, n)).thenComparingDouble(Arrangement::total);
    // (one chip alone has no other to lie like)
    if (signal.stream().filter(b -> b.first >= 0).count() + stay.stream().filter(p -> firstOf(p) >= 0).count() < 2) {
      return started(blocks, n, 0, STARTS, -1).stream().min(best).orElseThrow();
    }
    // the first start in each direction the chips may lie in, the others in the best of these
    Arrangement first =
        IntStream.range(0, PinOne.CORNER.size()).parallel().mapToObj(w -> started(blocks, n, 0, 1, w).get(0)).toList().stream().min(best).orElseThrow();
    if (easily && missing(first, n) > 0) {
      return first;
    }
    return Stream.concat(Stream.of(first), started(blocks, n, 1, STARTS, first.way).stream()).min(best).orElseThrow();
  }

  /** The arrangements from the starts {@code from} to {@code to}, the chips in direction {@code way}. */
  private List<Arrangement> started(Block[] blocks, int n, int from, int to, int way) {
    return IntStream.range(from, to).parallel().mapToObj(s -> anneal(blocks, n, new SplittableRandom(20261224L + s), way)).toList();
  }

  /** mm2 of the parts without a place: a large one missing is worse than some small ones. */
  private static double missing(Arrangement a, int n) {
    double sum = 0;
    for (int b = 0; b < n; b++) {
      sum += a.off[b] ? a.blocks[b].area() : 0.0;
    }
    return sum;
  }

  /** How full the board is ({@link Result#full}). */
  private double full;

  /** Each block's room for its traces, made smaller where the board would be too full with it. */
  private void room(List<Block> signal, List<Block> feeders) {
    full = free > 0 ? needed(signal, feeders, 1.0, false) / free : Double.POSITIVE_INFINITY;
    double scale = WIDEST;
    for (int i = 0; i < 40; i++) {
      double s = scale;
      if (needed(signal, feeders, s, true) <= FULL * free || i == 39) {
        for (int side = 0; side < 2; side++) {
          roomy[side] = map(side, EDGE, true, p -> room(p, s), false);
          roomySignal[side] = chips ? map(side, EDGE, true, p -> room(p, s), true) : roomy[side];
        }
        return;
      }
      scale *= 0.85;
    }
  }

  /**
   * mm2 the blocks and the room of the parts that stay take, the fuller side of the two, with the room at
   * {@code scale}, {@code chips}: and that of a chip not below {@link #CHIP_ROOM}; each block's room is set to it.
   */
  private double needed(List<Block> signal, List<Block> feeders, double scale, boolean chips) {
    double[] need = new double[2];
    for (List<Block> l : List.of(signal, feeders)) {
      for (Block b : l) {
        b.room = chips ? room(b.part, scale) : pinRoom(b.part, scale);
        need[b.side] += (2.0 * b.half[0][0] + b.room) * (2.0 * b.half[0][1] + b.room);
      }
    }
    double kept = 0;
    for (Part p : stay) {
      kept += p.body() == null ? 0.0 : p.body().buffer(chips ? room(p, scale) : pinRoom(p, scale)).getArea() - p.body().getArea();
    }
    return Math.max(need[0], need[1]) + kept;
  }

  private Arrangement anneal(Block[] blocks, int n, SplittableRandom random, int way) {
    Arrangement a = new Arrangement(blocks, way);
    for (int b = n; b < blocks.length; b++) {
      a.off[b] = true;
      a.r[b] = Math.max(0, a.right[b]);
    }
    Envelope e = board.outline.getEnvelopeInternal();
    for (int b = 0; b < n; b++) {
      a.x[b] = e.getMinX() + random.nextDouble() * e.getWidth();
      a.y[b] = e.getMinY() + random.nextDouble() * e.getHeight();
      a.r[b] = random.nextInt(4);
      if (a.right[b] >= 0) {
        a.r[b] = a.right[b];
      }
    }
    if (n == 0) {
      return a;
    }
    double size = Math.max(e.getWidth(), e.getHeight());
    double each = a.total() / n;
    int rounds = 120;
    int moves = (int) Math.clamp(n * 60L, 3000L, 40000L);
    for (int round = 0; round < rounds; round++) {
      double at = (double) round / (rounds - 1);
      double heat = 0.5 * each * Math.pow(0.0005, at);
      double reach = size * Math.pow(0.004, at);
      double price = 0.3 * Math.pow(100.0, at);
      for (int m = 0; m < moves; m++) {
        int b = random.nextInt(n);
        int c = -1;
        double bx = a.x[b];
        double by = a.y[b];
        int br = a.r[b];
        boolean bo = a.other[b];
        double kind = random.nextDouble();
        if (kind < 0.15 && n > 1) {
          c = random.nextInt(n);
          if (c == b) {
            continue;
          }
        }
        double before = a.around(b, c) + price * (a.overlap(b, 1.0, c) + (c < 0 ? 0 : a.overlap(c, 1.0, b)));
        double cx = 0;
        double cy = 0;
        if (c >= 0) {
          cx = a.x[c];
          cy = a.y[c];
          before += price * pair(a, b, c);
          a.x[b] = cx;
          a.y[b] = cy;
          a.x[c] = bx;
          a.y[c] = by;
        } else {
          if (kind < 0.4) {
            a.r[b] = a.askew(b) > 0 && random.nextBoolean() ? a.right[b] : (br + 1 + random.nextInt(3)) % 4;
          }
          if (a.blocks[b].twins != null && random.nextInt(4) == 0) {
            a.other[b] = !bo;
          }
          if (kind >= 0.3) {
            a.x[b] = Math.clamp(bx + (2.0 * random.nextDouble() - 1.0) * reach, e.getMinX(), e.getMaxX());
            a.y[b] = Math.clamp(by + (2.0 * random.nextDouble() - 1.0) * reach, e.getMinY(), e.getMaxY());
          }
        }
        double after = a.around(b, c) + price * (a.overlap(b, 1.0, c) + (c < 0 ? 0 : a.overlap(c, 1.0, b) + pair(a, b, c)));
        if (after > before && random.nextDouble() >= Math.exp((before - after) / heat)) {
          a.x[b] = bx;
          a.y[b] = by;
          a.r[b] = br;
          a.other[b] = bo;
          if (c >= 0) {
            a.x[c] = cx;
            a.y[c] = cy;
          }
        }
      }
    }
    settle(a, n);
    return a;
  }

  /** The overlap of two blocks, which {@link Arrangement#overlap} was told to skip. */
  private static double pair(Arrangement a, int b, int c) {
    Block k = a.blocks[b];
    Block o = a.blocks[c];
    if (k.side != o.side) {
      return a.under(b, c);
    }
    double[] h = k.half[a.r[b]];
    double[] g = o.half[a.r[c]];
    return common(
        a.x[b] - h[0], a.y[b] - h[1], a.x[b] + h[0], a.y[b] + h[1], a.x[c] - g[0], a.y[c] - g[1], a.x[c] + g[0],
        a.y[c] + g[1], Math.max(k.room, o.room));
  }

  /** Each block, the largest first, to the nearest place where it fits; then all of them shorter where they can. */
  private void settle(Arrangement a, int n) {
    for (int b = 0; b < n; b++) {
      a.off[b] = true;
    }
    double[] wx = Arrays.copyOf(a.x, n);
    double[] wy = Arrays.copyOf(a.y, n);
    TreeSet<Integer> left = new TreeSet<>();
    for (int b = 0; b < n; b++) {
      a.off[b] = false;
      if (!fit(a, b, wx[b], wy[b], null, null)) {
        a.off[b] = true;
        left.add(b);
      }
    }
    push(a, left, wx, wy);
    for (int pass = 0; pass < 6; pass++) {
      for (int b = 0; b < n; b++) {
        if (a.off[b]) {
          continue;
        }
        if (a.blocks[b].twins != null) {
          double was = a.around(b, -1);
          a.other[b] = !a.other[b];
          if (a.around(b, -1) >= was - 1e-6) {
            a.other[b] = !a.other[b];
          }
        }
        double step = pass < 3 ? 1.0 : 0.3;
        double bx = a.x[b];
        double by = a.y[b];
        int br = a.r[b];
        double most = a.around(b, -1);
        double[] to = {bx, by, br};
        double slack = a.overlap(b, 1.0, -1);
        for (int t = 0; t < 4; t++) {
          for (int i = -3; i <= 3; i++) {
            for (int j = -3; j <= 3; j++) {
              a.put(b, bx + i * step, by + j * step, t);
              double l = a.around(b, -1);
              if (l < most - 1e-6 && a.overlap(b, 0.0, -1) == 0.0 && a.overlap(b, 1.0, -1) <= slack + 1e-9) {
                most = l;
                to = new double[] {a.x[b], a.y[b], t};
              }
            }
          }
        }
        a.x[b] = to[0];
        a.y[b] = to[1];
        a.r[b] = (int) to[2];
      }
    }
  }

  /**
   * Finds places for the blocks {@code left} without one by taking others away: each, the largest first, takes the
   * place where the least is in its way, and what was there looks for another. A block taken away before costs
   * more to take away again. Kept is the arrangement with the least missing.
   */
  private void push(Arrangement a, TreeSet<Integer> left, double[] wx, double[] wy) {
    int n = wx.length;
    int[] times = new int[n];
    double least = missing(a, n);
    double[] kx = Arrays.copyOf(a.x, n);
    double[] ky = Arrays.copyOf(a.y, n);
    int[] kr = Arrays.copyOf(a.r, n);
    boolean[] kept = Arrays.copyOf(a.off, n);
    for (int turn = 0; turn < (easily ? EASY_PUSHES : PUSHES) && least > 0 && !left.isEmpty(); turn++) {
      int b = left.pollFirst();
      a.off[b] = false;
      if (!fit(a, b, wx[b], wy[b], null, null)) {
        List<Integer> away = cheapest(a, b, wx[b], wy[b], times);
        if (away == null) {
          a.off[b] = true; // (no place for it on this board, whatever is taken away)
          continue;
        }
        for (int c : away) {
          a.off[c] = true;
          times[c]++;
          left.add(c);
        }
      }
      double now = missing(a, n);
      if (now < least - 1e-9) {
        least = now;
        System.arraycopy(a.x, 0, kx, 0, n);
        System.arraycopy(a.y, 0, ky, 0, n);
        System.arraycopy(a.r, 0, kr, 0, n);
        System.arraycopy(a.off, 0, kept, 0, n);
      }
    }
    System.arraycopy(kx, 0, a.x, 0, n);
    System.arraycopy(ky, 0, a.y, 0, n);
    System.arraycopy(kr, 0, a.r, 0, n);
    System.arraycopy(kept, 0, a.off, 0, n);
    // (those that were waiting for their turn when this was the best)
    for (int b = 0; b < n; b++) {
      if (a.off[b]) {
        a.off[b] = false;
        a.off[b] = !fit(a, b, wx[b], wy[b], null, null);
      }
    }
  }

  /** Puts block {@code b} where the blocks in its way cost least, and returns them; null: what stays leaves it no place. */
  private List<Integer> cheapest(Arrangement a, int b, double px, double py, int[] times) {
    Envelope e = board.outline.getEnvelopeInternal();
    double size = Math.max(e.getWidth(), e.getHeight());
    double best = Double.POSITIVE_INFINITY;
    double[] to = null;
    for (double[] at : places(b, a)) {
      a.x[b] = at[0];
      a.y[b] = at[1];
      a.r[b] = (int) at[2];
      // (at most a tenth of its own area for a place at the far end of the board)
      double cost = 0.1 * a.blocks[b].area() * Math.hypot(at[0] - px, at[1] - py) / size + (a.askew(b) > 0 ? a.blocks[b].area() : 0.0);
      for (int c = 0; c < times.length && cost < best; c++) {
        if (c != b && !a.off[c] && a.meet(b, c, 0.0)) {
          cost += a.blocks[c].area() * (1.0 + times[c]);
        }
      }
      if (cost < best) {
        best = cost;
        to = at;
      }
    }
    if (to == null) {
      return null;
    }
    a.x[b] = to[0];
    a.y[b] = to[1];
    a.r[b] = (int) to[2];
    List<Integer> away = new ArrayList<>();
    for (int c = 0; c < times.length; c++) {
      if (c != b && !a.off[c] && a.meet(b, c, 0.0)) {
        away.add(c);
      }
    }
    return away;
  }

  /**
   * Puts block {@code b} at the free place nearest px, py: with its room for traces, or less of it, within 10 mm
   * (and then not under a chip), else without it, else with its body up to the edge and to the parts that stay, else by the shapes as they are. With {@code pull} (a pad's place about the middle, for each turn) that pad is brought near it.
   * With {@code vias} ({@link #vias}) its pads keep off them, but in the last of these.
   */
  private boolean fit(Arrangement a, int b, double px, double py, double[][] pull, Taken[] vias) {
    int was = a.r[b];
    if (a.right[b] >= 0) {
      if (fit(a, b, px, py, pull, vias, true)) {
        return true;
      }
      a.r[b] = was;
    }
    return fit(a, b, px, py, pull, vias, false);
  }

  /** The same; {@code lain}: only in the direction of the chips, or as it lies. */
  private boolean fit(Arrangement a, int b, double px, double py, double[][] pull, Taken[] vias, boolean lain) {
    int was = a.r[b];
    double size = Math.max(board.outline.getEnvelopeInternal().getWidth(), board.outline.getEnvelopeInternal().getHeight());
    for (int pass = 0; pass < 4; pass++) {
      double room = pass == 0 ? 1.0 : pass == 1 ? 0.4 : 0.0;
      // (a part with signal nets keeps out from under a chip while it has its room, a capacitor need not)
      Taken[] map = pass == 0 ? (pull == null ? roomySignal : roomy) : pass == 1 && pull == null && chips ? takenSignal : pass < 3 ? taken : bare;
      double step = 0.5;
      double far = room > 0 ? Math.min(10.0, size) : size;
      for (int ring = 0; ring * step <= far; ring++) {
        double best = Double.POSITIVE_INFINITY;
        double[] to = null;
        for (int i = -ring; i <= ring; i++) {
          for (int j = -ring; j <= ring; j += Math.abs(i) == ring ? 1 : 2 * ring) {
            for (int t = 0; t < 4; t++) {
              int turn = (was + t) % 4;
              if (lain && turn != was && turn != a.right[b]) {
                continue;
              }
              double ox = pull == null ? 0.0 : pull[turn][0];
              double oy = pull == null ? 0.0 : pull[turn][1];
              a.put(b, px + i * step - ox, py + j * step - oy, turn);
              // (up against the others the cells are too coarse to tell)
              if (a.free(b, room, map) && (pass < 3 ? vias == null || a.offVias(b, vias) : a.clearExactly(b))) {
                double cost = a.around(b, -1) + (pull == null ? 0.0 : Math.hypot(i, j) * step);
                if (cost < best - 1e-9) {
                  best = cost;
                  to = new double[] {a.x[b], a.y[b], turn};
                }
              }
            }
          }
        }
        if (to != null) {
          a.x[b] = to[0];
          a.y[b] = to[1];
          a.r[b] = (int) to[2];
          return true;
        }
      }
    }
    if (easily) {
      return false;
    }
    double near = Double.POSITIVE_INFINITY;
    double[] to = null;
    for (double[] at : places(b, a)) {
      int turn = (int) at[2];
      if (lain && turn != was && turn != a.right[b]) {
        continue;
      }
      double d = Math.hypot(at[0] - px + (pull == null ? 0.0 : pull[turn][0]), at[1] - py + (pull == null ? 0.0 : pull[turn][1]));
      if (d < near) {
        a.x[b] = at[0];
        a.y[b] = at[1];
        a.r[b] = turn;
        if (a.freeOfOthers(b)) {
          near = d;
          to = at;
        }
      }
    }
    if (to == null) {
      return false;
    }
    a.x[b] = to[0];
    a.y[b] = to[1];
    a.r[b] = (int) to[2];
    return true;
  }

  /** {@link Block#places} of a block, which do not depend on the other blocks: looked for once, for all arrangements. */
  private List<double[]> places(int b, Arrangement a) {
    Block k = a.blocks[b];
    synchronized (k) {
      if (k.places == null) {
        Arrangement alone = new Arrangement(new Block[] {k}, -1);
        Envelope e = board.outline.getEnvelopeInternal();
        List<double[]> l = new ArrayList<>();
        for (double x = e.getMinX(); x <= e.getMaxX(); x += FINE) {
          for (double y = e.getMinY(); y <= e.getMaxY(); y += FINE) {
            for (int t = 0; t < 4; t++) {
              alone.put(0, x, y, t);
              if (alone.clearExactly(0)) {
                l.add(new double[] {alone.x[0], alone.y[0], t});
              }
            }
          }
        }
        k.places = l;
      }
      return k.places;
    }
  }

  /**
   * The parts on power nets only, from {@code n} on: each beside a pin on its supply, of the part with the
   * fewest such neighbours for its pins, one of its own schematic sheet first; not where the vias of a chip's
   * signal pads come ({@link #VIA_REACH}). A small capacitor that has its pin already ({@link #meant}) goes there. A try, no more.
   */
  private void beside(Arrangement a, int n, List<Part> none) {
    record Pin(Part of, int pad, String part, String sheet, String net, double x, double y) {}
    List<Pin> pins = new ArrayList<>();
    for (Part p : stay) {
      if (p.pads() > 2) {
        for (int i = 0; i < p.at().size(); i++) {
          PadAt q = p.at().get(i);
          if (board.power.contains(q.net()) && !q.number().isEmpty()) {
            pins.add(new Pin(p, i, p.reference(), p.sheet(), q.net(), q.x(), q.y()));
          }
        }
      }
    }
    for (int b = 0; b < n; b++) {
      Part p = a.blocks[b].part;
      if (!a.off[b] && p.pads() > 2) {
        for (int i = 0; i < p.at().size(); i++) {
          PadAt q = p.at().get(i);
          if (board.power.contains(q.net()) && !q.number().isEmpty()) {
            double[] at = a.blocks[b].about(q);
            at = turn(at[0], at[1], a.r[b]);
            pins.add(new Pin(p, i, p.reference(), p.sheet(), q.net(), a.x[b] + at[0], a.y[b] + at[1]));
          }
        }
      }
    }
    Map<String, Integer> size = new HashMap<>();
    Map<String, Integer> perPart = new HashMap<>();
    for (Pin p : pins) {
      size.merge(p.net, 1, Integer::sum);
      perPart.merge(p.part + "\0" + p.net, 1, Integer::sum);
    }
    Map<String, Integer> served = new HashMap<>();
    Map<Pin, Integer> used = new HashMap<>();
    Taken[] vias = vias(a, n);
    for (int b = n; b < a.blocks.length; b++) {
      Part part = a.blocks[b].part;
      // (the supply is the net with the fewest pins: the other is the ground)
      PadAt pad =
          part.at().stream()
              .filter(q -> size.containsKey(q.net()))
              .min(Comparator.comparingInt(q -> size.get(q.net())))
              .orElse(null);
      if (pad == null) {
        none.add(part); // (its supply is on no part on the board)
        continue;
      }
      Decoupling.For its = meant.get(part);
      Part chip = its == null ? null : whole.getOrDefault(its.chip(), its.chip());
      int pin = its == null ? -1 : its.chip().at().indexOf(its.pin());
      Pin own = its == null ? null : pins.stream().filter(p -> p.of == chip && p.pad == pin).findFirst().orElse(null);
      Pin to = own != null ? own :
          pins.stream()
              .filter(p -> p.net.equals(pad.net()))
              .min(
                  Comparator.comparingInt((Pin p) -> p.sheet.equals(part.sheet()) ? 0 : 1)
                      .thenComparingInt(p -> served.containsKey(p.part + "\0" + p.net) ? 1 : 0)
                      .thenComparingDouble(
                          p -> {
                            String k = p.part + "\0" + p.net;
                            return (served.getOrDefault(k, 0) + 1.0) / perPart.get(k);
                          })
                      .thenComparingInt(p -> used.getOrDefault(p, 0)))
              .orElseThrow();
      double[] at = a.blocks[b].about(pad);
      double[][] pull = new double[4][];
      for (int t = 0; t < 4; t++) {
        pull[t] = turn(at[0], at[1], t);
      }
      a.off[b] = false;
      if (fit(a, b, to.x, to.y, pull, vias)) {
        served.merge(to.part + "\0" + to.net, 1, Integer::sum);
        used.merge(to, 1, Integer::sum);
      } else {
        a.off[b] = true;
      }
    }
  }
}
