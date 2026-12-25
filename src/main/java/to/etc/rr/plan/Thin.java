package to.etc.rr.plan;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.locationtech.jts.algorithm.locate.IndexedPointInAreaLocator;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Location;
import org.locationtech.jts.geom.Point;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pair;
import to.etc.rr.board.Pour;
import to.etc.rr.geom.Geo;
import to.etc.rr.io.Ses;
import to.etc.rr.util.Num;

/**
 * Where the traces of a wide net are narrower than its class asks (MF2, T66): each such run by itself, with
 * its place, what it carries, and what hangs on it. A class's width is a default to the CAD tool, not a rule: its
 * check does not tell of it. Read from the finished routing, which is left as it is.
 *
 * <p>Told are the runs that join what the net's copper of full width does not (two narrow ways side by side are both
 * told), and of those that end at a pad with nothing else at it only the ones narrower than that pad would let them be. The ways to the balls of an area array are not
 * told here ({@code Router}'s line on the power balls has them).
 */
public final class Thin {
  private Thin() {}

  /** mm: a width less than this under the class's is none. */
  private static final double SLACK = 0.01;

  /** mm: a shorter run is not told. */
  private static final double LEAST = 0.3;

  /** mm: a trace no more than this under the width of the pad it ends at is as wide as the pad lets it be. */
  private static final double PAD = 0.03;

  /** How many runs of a net are said one by one. */
  private static final int SAID = 4;

  /** A straight piece of a trace as drawn; {@code wire} the trace it is of, whose pieces come in order. */
  public record Piece(int net, int layer, int wire, double width, double[] a, double[] b) {}

  /**
   * A run of a trace narrower than its class: its least width, length, resistance and the current that warms it by 10 C;
   * its ends; {@code left} and {@code right} the pads joined through it alone, on its two sides (the smaller
   * number first; 0, 0: another narrow way joins them too); {@code one} the pad at its end that no copper of full
   * width reaches (null: none); {@code sole} the pad that is all there is on one side of it (null: more).
   */
  public record Run(
      int net, int layer, double asked, double width, double length, double ohms, double amps, double[] from, double[] to, int left, int right,
      Pad one, Pad sole) {}

  /** The pieces of what is written to a session, as {@link Ses} draws them (teardrops apart). */
  public static List<Piece> pieces(Ses.Routed r, Board board) {
    List<Piece> out = new ArrayList<>();
    for (int w : new TreeSet<>(r.polylines().keySet())) {
      Integer net = r.wireNet().get(w);
      Integer layer = r.wireLayer().get(w);
      if (net == null || layer == null) {
        continue;
      }
      double cap = r.wireCap().getOrDefault(w, Double.POSITIVE_INFINITY);
      Double own = r.wireWidth().get(w);
      int as = r.widthNet().getOrDefault(w, net);
      List<double[]> line = board.rules.split(Map.of(w, r.polylines().get(w)), layer).get(w);
      for (int k = 0; k + 1 < line.size(); k++) {
        double[] a = line.get(k);
        double[] b = line.get(k + 1);
        double width =
            own != null
                ? own
                : board.rules.local()
                    ? board.rules.drawnIn(as, layer, board.rules.maskAt((a[0] + b[0]) / 2.0, (a[1] + b[1]) / 2.0, layer))
                    : board.rules.drawn(as);
        out.add(new Piece(net, layer, w, own != null ? width : Math.min(width, cap), a, b));
      }
    }
    return out;
  }

  /** The narrow runs of {@code board} (as read), of each net those that more than one pad hangs on first, then by resistance. */
  public static List<Run> of(Board board, List<Piece> pieces, List<Pad> vias) {
    Set<Integer> paired = new HashSet<>();
    for (Pair p : board.pairs) {
      paired.add(p.p());
      paired.add(p.n());
    }
    Map<Integer, List<Piece>> byNet = new TreeMap<>();
    for (Piece p : pieces) {
      if (!paired.contains(p.net()) && board.rules.width(p.net()) > board.rules.traceWidth + SLACK) {
        byNet.computeIfAbsent(p.net(), k -> new ArrayList<>()).add(p);
      }
    }
    Set<Integer> balls = Context.arrayBalls(board).keySet();
    List<Run> out = new ArrayList<>();
    for (var e : byNet.entrySet()) {
      out.addAll(new Net(board, e.getKey(), e.getValue(), vias, balls).runs());
    }
    return out;
  }

  /**
   * How wide each narrow piece need be at most for what hangs on it (T16, the user's definition of T7), by its wire and its
   * place in {@link #pieces}: 0 where it is the way to parts that draw little and nothing else (it may stay as it is),
   * the pad's width where to one ball of an area array; the others are not told (the class's width). A piece that lies
   * within a pad or a via goes with the one next to it.
   */
  public static Map<Integer, Map<Integer, Double>> enough(Board board, List<Piece> pieces, List<Pad> vias) {
    Map<Integer, List<Piece>> byNet = new TreeMap<>();
    Map<Piece, Integer> place = new java.util.IdentityHashMap<>();
    int wire = Integer.MIN_VALUE;
    int k = 0;
    for (Piece p : pieces) {
      k = p.wire() == wire ? k + 1 : 0;
      wire = p.wire();
      place.put(p, k);
      if (board.rules.width(p.net()) > board.rules.traceWidth + SLACK) {
        byNet.computeIfAbsent(p.net(), x -> new ArrayList<>()).add(p);
      }
    }
    Map<Integer, Draws> draws = Draws.of(board);
    Map<Integer, Map<Integer, Double>> out = new TreeMap<>();
    for (var e : byNet.entrySet()) {
      Net net = new Net(board, e.getKey(), e.getValue(), vias, Set.of());
      for (int from = 0; from < net.ends.length; ) { // (wire by wire)
        int to = from + 1;
        while (to < net.ends.length && net.pieces.get(to).wire() == net.pieces.get(from).wire()) {
          to++;
        }
        double[] most = new double[to - from];
        for (int i = from; i < to; i++) {
          most[i - from] = !net.thin(i) ? Double.POSITIVE_INFINITY : net.inOne(net.ends[i][0], net.ends[i][1]) ? Double.NaN : net.enough(i, draws);
        }
        for (int i = 1; i < most.length; i++) {
          most[i] = Double.isNaN(most[i]) ? most[i - 1] : most[i];
        }
        for (int i = most.length - 1; i >= 0; i--) {
          most[i] = !Double.isNaN(most[i]) ? most[i] : i + 1 < most.length ? most[i + 1] : 0.0; // (wholly in its pad: it is wide there)
          if (most[i] < Double.POSITIVE_INFINITY) {
            Piece p = net.pieces.get(from + i);
            out.computeIfAbsent(p.wire(), x -> new TreeMap<>()).put(place.get(p), most[i]);
          }
        }
        from = to;
      }
    }
    return out;
  }

  /**
   * The vias that a main path of a wide net goes through (T4), each with the traces (wires) of it that leave it: those
   * that are not only the way to parts that draw little or to one ball of an area array ({@link #enough}). True where
   * all of the net's current goes through that trace: it is the way to a part the current passes ({@link Draws#ALL}).
   */
  public static Map<Integer, Map<Integer, Boolean>> main(Board board, List<Piece> pieces, List<Pad> vias) {
    Map<Integer, List<Piece>> byNet = new TreeMap<>();
    for (Piece p : pieces) {
      if (board.rules.width(p.net()) > board.rules.traceWidth + SLACK) {
        byNet.computeIfAbsent(p.net(), x -> new ArrayList<>()).add(p);
      }
    }
    Map<Integer, Draws> draws = Draws.of(board);
    Map<Integer, Map<Integer, Boolean>> out = new TreeMap<>();
    for (var e : byNet.entrySet()) {
      if (vias.stream().noneMatch(v -> v.netId == e.getKey())) {
        continue;
      }
      Net net = new Net(board, e.getKey(), e.getValue(), vias, Set.of());
      Map<Integer, Set<Integer>> on = new java.util.HashMap<>(); // (a joint -> the vias it lies on)
      for (int[] f : net.fixed) {
        if (f[0] >= net.pads.size() && f[1] < net.pads.size() && net.pads.get(f[1]).isVia) {
          on.computeIfAbsent(f[0], x -> new TreeSet<>()).add(f[1]);
        }
      }
      for (int i = 0; i < net.ends.length; i++) { // (the pieces that leave a via: one within it says nothing of where it goes)
        Set<Integer> a = on.getOrDefault(net.ends[i][0], Set.of());
        Set<Integer> b = on.getOrDefault(net.ends[i][1], Set.of());
        for (int s = 0; s < 2; s++) {
          for (int v : s == 0 ? a : b) {
            if (!(s == 0 ? b : a).contains(v) && net.enough(i, draws) == Double.POSITIVE_INFINITY) {
              out.computeIfAbsent(net.pads.get(v).padId, x -> new TreeMap<>()).merge(net.pieces.get(i).wire(), net.all(i, draws), Boolean::logicalOr);
            }
          }
        }
      }
    }
    return out;
  }

  /** One net's copper: its nodes the joints of its traces, its pads and vias, and its pours. */
  private static final class Net {
    final double asked;
    final int net;
    final boolean[] outer;
    final List<Piece> pieces;
    final int[][] ends; // (per piece, the nodes at its ends)
    final List<Pad> pads = new ArrayList<>();
    final Set<Integer> balls;
    final List<int[]> fixed = new ArrayList<>(); // (joined whatever run is taken out)
    int nodes;
    int pours; // (how many: their nodes come after the pads')
    int[] wide; // (the groups that hang together without any narrow piece)

    Net(Board board, int net, List<Piece> pieces, List<Pad> vias, Set<Integer> balls) {
      this.net = net;
      this.pieces = pieces;
      this.balls = balls;
      asked = board.rules.width(net);
      outer = new boolean[board.layers.size()];
      outer[0] = true;
      outer[outer.length - 1] = true;
      for (Collection<Pad> from : List.of(board.pads, vias)) {
        for (Pad p : from) {
          if (p.netId == net) {
            pads.add(p);
          }
        }
      }
      List<Pour> pours = new ArrayList<>();
      List<IndexedPointInAreaLocator> within = new ArrayList<>();
      // (those of a single pad too: the CAD tool fills them, and with we.pours.join a trace may end in one)
      for (List<Pour> from : List.of(board.pours, board.loosePours)) {
        for (Pour p : from) {
          if (p.net() == net && !p.outline().isEmpty()) {
            pours.add(p);
            within.add(new IndexedPointInAreaLocator(p.outline()));
          }
        }
      }
      int first = pads.size();
      this.pours = pours.size();
      nodes = first + this.pours;
      for (int i = 0; i < first; i++) {
        Pad p = pads.get(i);
        double[] c = p.centre();
        for (int k = 0; k < pours.size(); k++) {
          Pour q = pours.get(k);
          if ((p.layers == null || p.layers.contains(q.layer())) && q.joins(p)
              && within.get(k).locate(new Coordinate(c[0], c[1])) != Location.EXTERIOR) {
            fixed.add(new int[] {i, first + k});
          }
        }
        for (int j = 0; j < i; j++) {
          Pad q = pads.get(j);
          if (meet(p, q) && p.shape.getEnvelopeInternal().intersects(q.shape.getEnvelopeInternal()) && p.shape.intersects(q.shape)) {
            fixed.add(new int[] {i, j});
          }
        }
      }
      Map<List<Long>, Integer> joint = new java.util.HashMap<>();
      ends = new int[pieces.size()][];
      for (int i = 0; i < ends.length; i++) {
        Piece p = pieces.get(i);
        ends[i] = new int[2];
        for (int s = 0; s < 2; s++) {
          double[] at = s == 0 ? p.a() : p.b();
          List<Long> key = List.of((long) p.layer(), Math.round(at[0] * 1e4), Math.round(at[1] * 1e4));
          Integer had = joint.get(key);
          if (had == null) {
            had = nodes++;
            joint.put(key, had);
            Coordinate c = new Coordinate(at[0], at[1]);
            Point point = Geo.F.createPoint(c);
            for (int k = 0; k < first; k++) {
              Pad q = pads.get(k);
              Envelope box = q.shape.getEnvelopeInternal();
              if ((q.layers == null || q.layers.contains(p.layer())) && box.distance(point.getEnvelopeInternal()) < 1e-3
                  && q.shape.distance(point) < 1e-3) {
                fixed.add(new int[] {had, k});
              }
            }
            for (int k = 0; k < pours.size(); k++) {
              if (pours.get(k).layer() == p.layer() && within.get(k).locate(c) != Location.EXTERIOR) {
                fixed.add(new int[] {had, first + k});
              }
            }
          }
          ends[i][s] = had;
        }
      }
      wide = joined(i -> !thin(i));
    }

    /** {@link Thin#enough} for the piece {@code i}. */
    double enough(int i, Map<Integer, Draws> draws) {
      int[] group = joined(k -> k != i);
      int a = root(group, ends[i][0]);
      int b = root(group, ends[i][1]);
      if (a == b) {
        return Double.POSITIVE_INFINITY; // (a second way round)
      }
      double most = Double.POSITIVE_INFINITY;
      for (int side : new int[] {a, b}) {
        List<Pad> at = new ArrayList<>();
        for (int k = 0; k < pads.size(); k++) {
          if (!pads.get(k).isVia && root(group, k) == side) {
            at.add(pads.get(k));
          }
        }
        Draws d = at.isEmpty() ? Draws.MUCH : Draws.most(at, draws); // (no pad: an end the connection was not made from, or copper not known here)
        if (d == Draws.LITTLE) {
          return 0.0;
        }
        if (d == Draws.BALL && at.size() == 1) {
          most = Math.min(most, narrow(at.get(0)));
        }
      }
      return most;
    }

    /** Whether the piece {@code i} is the only way to a part that all of the net's current goes through (on the side with fewer pads). */
    boolean all(int i, Map<Integer, Draws> draws) {
      int[] group = joined(k -> k != i);
      int a = root(group, ends[i][0]);
      int b = root(group, ends[i][1]);
      if (a == b) {
        return false;
      }
      List<Pad> at = new ArrayList<>();
      List<Pad> to = new ArrayList<>();
      for (int k = 0; k < pads.size(); k++) {
        int g = root(group, k);
        if (!pads.get(k).isVia && (g == a || g == b)) {
          (g == a ? at : to).add(pads.get(k));
        }
      }
      return Draws.most(at.size() <= to.size() ? at : to, draws) == Draws.ALL;
    }

    private static boolean meet(Pad p, Pad q) {
      if (p.layers == null || q.layers == null) {
        return true;
      }
      for (int l : p.layers) {
        if (q.layers.contains(l)) {
          return true;
        }
      }
      return false;
    }

    List<Run> runs() {
      // (a narrow stretch of one trace, cut where a pad or a via of the net stands on it)
      Set<Integer> atPad = new HashSet<>();
      for (int[] f : fixed) {
        if (f[1] < pads.size() && f[0] >= pads.size()) {
          atPad.add(f[0]);
        }
      }
      List<Run> out = new ArrayList<>();
      for (int i = 0; i < ends.length; ) {
        if (!thin(i)) {
          i++;
          continue;
        }
        int k = i + 1;
        while (k < ends.length && thin(k) && pieces.get(k).wire() == pieces.get(i).wire() && !(atPad.contains(ends[k][0]) && !inOne(ends[i][0], ends[k][0]))) {
          k++;
        }
        Run r = run(i, k);
        if (r != null) {
          out.add(r);
        }
        i = k;
      }
      out.sort(Comparator.comparing((Run r) -> r.sole() != null).thenComparingDouble(r -> -r.ohms()));
      return out;
    }

    /** Whether the two joints lie in one pad: a trace that sets off inside its pad is not cut there. */
    private boolean inOne(int a, int b) {
      Set<Integer> of = new HashSet<>();
      for (int[] f : fixed) {
        if (f[0] == a && f[1] < pads.size()) {
          of.add(f[1]);
        }
      }
      for (int[] f : fixed) {
        if (f[0] == b && of.contains(f[1])) {
          return true;
        }
      }
      return false;
    }

    private boolean thin(int i) {
      return pieces.get(i).width() < asked - SLACK;
    }

    private Run run(int from, int to) {
      double length = 0.0;
      double ohms = 0.0;
      double width = Double.POSITIVE_INFINITY;
      for (int i = from; i < to; i++) {
        Piece p = pieces.get(i);
        double l = Geo.hypot(p.b()[0] - p.a()[0], p.b()[1] - p.a()[1]);
        length += l;
        ohms += Carry.ohms(l, p.width());
        width = Math.min(width, p.width());
      }
      if (length < LEAST) {
        return null;
      }
      int s = ends[from][0];
      int e = ends[to - 1][1];
      if (root(wide, s) == root(wide, e)) {
        return null; // (copper of full width joins the same)
      }
      Pad one = null;
      double pad = asked;
      for (int end : new int[] {s, e}) {
        Pad p = alone(root(wide, end));
        if (p != null && balls.contains(p.padId)) {
          return null;
        }
        if (p != null && narrow(p) < pad || p != null && one == null) {
          one = p;
          pad = Math.min(asked, narrow(p));
        }
      }
      if (one != null && width >= pad - PAD) {
        return null;
      }
      int[] group = joined(i -> i < from || i >= to);
      int[] n = {0, 0};
      Pad[] last = {null, null};
      int a = root(group, s);
      int b = root(group, e);
      for (int i = 0; i < pads.size(); i++) {
        int g = root(group, i);
        if (!pads.get(i).isVia) {
          if (g == a || g == b) {
            n[g == a ? 0 : 1]++;
            last[g == a ? 0 : 1] = pads.get(i);
          }
        }
      }
      if (a != b && (n[0] == 0 || n[1] == 0)) {
        return null; // (leads to no pad)
      }
      Piece p = pieces.get(from);
      return new Run(
          net, p.layer(), asked, width, length, ohms, Carry.amps(width, outer[p.layer()]), p.a(), pieces.get(to - 1).b(),
          a == b ? 0 : Math.min(n[0], n[1]), a == b ? 0 : Math.max(n[0], n[1]), one,
          a == b ? null : n[0] == 1 ? last[0] : n[1] == 1 ? last[1] : null);
    }

    /** The groups of the copper that hangs together with the pieces {@code with} takes. */
    private int[] joined(java.util.function.IntPredicate with) {
      int[] group = new int[nodes];
      for (int i = 0; i < nodes; i++) {
        group[i] = i;
      }
      for (int[] f : fixed) {
        group[root(group, f[0])] = root(group, f[1]);
      }
      for (int i = 0; i < ends.length; i++) {
        if (with.test(i)) {
          group[root(group, ends[i][0])] = root(group, ends[i][1]);
        }
      }
      return group;
    }

    /** The pad of a group of {@link #wide} that is nothing but that pad, no trace at it; null for any other group. */
    private Pad alone(int g) {
      Pad one = null;
      for (int i = 0; i < pads.size() + pours; i++) {
        if (root(wide, i) == g) {
          if (one != null || i >= pads.size() || pads.get(i).isVia) {
            return null;
          }
          one = pads.get(i);
        }
      }
      for (int i = 0; i < ends.length; i++) {
        if (!thin(i) && root(wide, ends[i][0]) == g) {
          return null; // (a trace of full width reaches it)
        }
      }
      return one;
    }

    private static int root(int[] group, int i) {
      while (group[i] != i) {
        group[i] = group[group[i]];
        i = group[i];
      }
      return i;
    }
  }

  /** The narrow side of a pad (mm). */
  private static double narrow(Pad p) {
    Coordinate[] c = org.locationtech.jts.algorithm.MinimumDiameter.getMinimumRectangle(p.shape).getCoordinates();
    return c.length < 5 ? 0.0 : Math.min(c[0].distance(c[1]), c[1].distance(c[2]));
  }

  /** A run in words. */
  public static String said(Run r, Board board) {
    String where = " on " + board.layers.get(r.layer()) + " at (" + at(r.from()) + ")";
    String way =
        r.right() == 0
            ? "beside another narrow way" + (r.one() == null ? "" : ", at " + r.one().name)
            : r.sole() != null
                ? "the only way to " + r.sole().name
                : "the only way between " + r.left() + " pads and " + r.right() + (r.one() == null ? "" : ", at " + r.one().name);
    return Num.g(r.width()) + " mm wide for " + Carry.said(r.length(), r.ohms(), r.amps()) + "," + where + ", " + way;
  }

  /** The runs by net, in the order they are given in. */
  public static Map<Integer, List<Run>> byNet(List<Run> all) {
    Map<Integer, List<Run>> out = new TreeMap<>();
    for (Run r : all) {
      out.computeIfAbsent(r.net(), k -> new ArrayList<>()).add(r);
    }
    return out;
  }

  /** The line of one net's runs: the first {@code most} by themselves, the others counted. */
  public static String line(List<Run> runs, Board board, int most) {
    List<String> parts = new ArrayList<>();
    double rest = 0.0;
    for (Run r : runs) {
      if (parts.size() < most) {
        parts.add(said(r, board));
      } else {
        rest += r.length();
      }
    }
    int net = runs.get(0).net();
    int more = runs.size() - parts.size();
    return board.netNames.getOrDefault(net, "net " + net) + ", " + Num.g(runs.get(0).asked()) + " mm by its class: " + String.join("; ", parts)
        + (more == 0 ? "" : "; and " + more + " more, " + String.format(Locale.ROOT, "%.1f", rest) + " mm together");
  }

  /** The lines of a log: one a net. */
  public static List<String> lines(List<Run> all, Board board) {
    List<String> out = new ArrayList<>();
    for (List<Run> runs : byNet(all).values()) {
      out.add(line(runs, board, SAID));
    }
    return out;
  }

  /** The heading over the {@link #lines}. */
  public static String heading() {
    return "narrower than the net's class asks, where no copper of that width joins the same (resistance, and the current that warms it by 10 C,"
        + " for copper of 35 um; all of them in the notes)";
  }

  private static String at(double[] p) {
    return Num.fixed(p[0], 2) + ", " + Num.fixed(p[1], 2);
  }
}
