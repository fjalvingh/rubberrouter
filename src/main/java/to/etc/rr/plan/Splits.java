package to.etc.rr.plan;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import org.locationtech.jts.algorithm.locate.IndexedPointInAreaLocator;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Location;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pair;
import to.etc.rr.board.Pour;
import to.etc.rr.util.Num;

/**
 * Where a differential pair runs over the edge of the plane beside its layer: from one net's copper to
 * another's, or over none. There its return current has no straight way. The router does not keep a pair
 * from it; it says where it is.
 *
 * <p>The plane beside a layer: the next layer up or down that is a power plane, or that pours cover for
 * more than half of the board. Of the pours their outlines are taken, as the board file draws them (one
 * less the area another of higher priority takes): not the holes round vias, nor what traces cut from a
 * pour.
 */
public final class Splits {
  private Splits() {}

  /** mm: how far apart a trace is looked at. */
  private static final double STEP = 0.1;

  /** mm: a shorter way over no copper, from a pour back to the same one, is not told. */
  private static final double LEAST = 0.5;

  /** mm: the two nets of a pair leave a plane at one place when no farther apart than this. */
  private static final double SAME = 3.0;

  /**
   * A trace of {@code net} on {@code layer} that goes from over {@code from}'s copper to over {@code to}'s
   * on the plane layer {@code plane} (nets; -1: no copper), and where.
   */
  public record Crossing(int net, int layer, int plane, int from, int to, double[] at) {}

  /** What a pair crosses: P's crossings and N's. */
  public record Crossed(Pair pair, List<Crossing> p, List<Crossing> n) {}

  private record Region(int net, IndexedPointInAreaLocator area) {}

  /** The pairs of {@code board} (as read, with all its pours) that cross an edge, in the board's order. */
  public static List<Crossed> of(
      Board board, Map<Integer, List<double[]>> lines, Map<Integer, Integer> wireNet, Map<Integer, Integer> wireLayer) {
    List<Crossed> out = new ArrayList<>();
    if (board.pairs.isEmpty()) {
      return out;
    }
    List<List<Region>> regions = new ArrayList<>(); // (per layer: null where it is no plane)
    for (int l = 0; l < board.layers.size(); l++) {
      regions.add(regions(board, l));
    }
    for (Pair pair : board.pairs) {
      List<Crossing> p = of(regions, pair.p(), lines, wireNet, wireLayer);
      List<Crossing> n = of(regions, pair.n(), lines, wireNet, wireLayer);
      if (!p.isEmpty() || !n.isEmpty()) {
        out.add(new Crossed(pair, p, n));
      }
    }
    return out;
  }

  private static List<Region> regions(Board board, int layer) {
    double area = 0.0;
    List<Region> out = new ArrayList<>();
    for (Pour pour : board.pours) {
      if (pour.layer() == layer && !pour.outline().isEmpty()) {
        area += pour.outline().getArea();
        out.add(new Region(pour.net(), new IndexedPointInAreaLocator(pour.outline())));
      }
    }
    return !out.isEmpty() && (!board.traces(layer) || area > 0.5 * board.outline.getArea()) ? out : null;
  }

  private static List<Crossing> of(
      List<List<Region>> regions, int net, Map<Integer, List<double[]>> lines, Map<Integer, Integer> wireNet, Map<Integer, Integer> wireLayer) {
    List<Crossing> out = new ArrayList<>();
    for (int w : new TreeSet<>(lines.keySet())) {
      Integer layer = wireLayer.get(w);
      if (layer == null || !Integer.valueOf(net).equals(wireNet.get(w))) {
        continue;
      }
      for (int plane : new int[] {layer - 1, layer + 1}) {
        if (plane >= 0 && plane < regions.size() && regions.get(plane) != null) {
          along(regions.get(plane), net, layer, plane, lines.get(w), out);
        }
      }
    }
    return out;
  }

  private static void along(List<Region> regions, int net, int layer, int plane, List<double[]> line, List<Crossing> out) {
    int over = -2; // (the net it was over last; -2: over none yet)
    double bare = 0.0; // (mm since then over none)
    double[] edge = line.get(0); // (where that began)
    for (int k = 0; k + 1 < line.size(); k++) {
      double[] a = line.get(k);
      double[] b = line.get(k + 1);
      double len = Math.hypot(b[0] - a[0], b[1] - a[1]);
      int n = Math.max(1, (int) Math.ceil(len / STEP));
      for (int i = 0; i < n; i++) {
        double t = (i + 0.5) / n;
        double[] at = {a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t};
        int here = net(regions, at);
        if (here < 0) {
          if (bare == 0.0) {
            edge = at;
          }
          bare += len / n;
          continue;
        }
        if (over >= 0 && here != over) {
          out.add(new Crossing(net, layer, plane, over, here, bare > 0.0 ? edge : at));
        } else if (bare >= LEAST) {
          out.add(new Crossing(net, layer, plane, over >= 0 ? over : -1, over >= 0 ? -1 : here, over >= 0 ? edge : at));
        }
        over = here;
        bare = 0.0;
      }
    }
    if (bare >= LEAST) {
      out.add(new Crossing(net, layer, plane, over >= 0 ? over : -1, -1, edge));
    }
  }

  private static int net(List<Region> regions, double[] at) {
    for (Region r : regions) {
      if (r.area().locate(new Coordinate(at[0], at[1])) != Location.EXTERIOR) {
        return r.net();
      }
    }
    return -1;
  }

  /** A line for a pair: how often it crosses, and each place once, with the net where only one of the two does. */
  public static String said(Crossed c, Board board) {
    List<String> places = new ArrayList<>();
    List<Crossing> left = new ArrayList<>(c.n());
    for (Crossing p : c.p()) {
      Crossing with = null;
      for (Crossing n : left) {
        if (n.plane() == p.plane() && Math.hypot(n.at()[0] - p.at()[0], n.at()[1] - p.at()[1]) <= SAME) {
          with = n;
          break;
        }
      }
      left.remove(with);
      places.add(place(p, board) + (with == null ? " (P only)" : ""));
    }
    for (Crossing n : left) {
      places.add(place(n, board) + " (N only)");
    }
    return c.pair().name() + ": over the edge of a plane at " + places.size() + (places.size() == 1 ? " place: " : " places: ")
        + String.join("; ", places);
  }

  private static String place(Crossing c, Board board) {
    String plane = board.layers.get(c.plane());
    String what =
        c.from() < 0 && c.to() < 0
            ? "over no copper of " + plane
            : c.to() < 0
                ? "off " + name(board, c.from()) + " on " + plane + ", over no copper"
                : c.from() < 0
                    ? "from no copper onto " + name(board, c.to()) + " on " + plane
                    : "from " + name(board, c.from()) + " to " + name(board, c.to()) + " on " + plane;
    return what + ", on " + board.layers.get(c.layer()) + " at (" + Num.fixed(c.at()[0], 2) + ", " + Num.fixed(c.at()[1], 2) + ")";
  }

  private static String name(Board board, int net) {
    return board.netNames.getOrDefault(net, "net " + net);
  }

  /** The heading over the lines of {@link #said}. */
  public static String heading(List<Crossed> all) {
    int n = all.size();
    return n + (n == 1 ? " pair runs" : " pairs run")
        + " over the edge of the plane beside " + (n == 1 ? "its" : "their") + " layer, where the return current has no straight way";
  }
}
