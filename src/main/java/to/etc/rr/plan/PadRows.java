package to.etc.rr.plan;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import to.etc.rr.board.Pad;

/**
 * The two rows of a part's pads: a connector of two rows on one layer (Glasgow's J6, a 2 x 30 at
 * 0.5 mm; the mainboard's J1603 and J1604, 2 x 50). Used by {@link PairNets#farRow}: a pair whose
 * pads stand in the row away from its other end starts in the channel between the rows.
 */
public final class PadRows {
  private PadRows() {}

  /** The pads of one row in their order along it, their layer, and the direction along the row. */
  record Row(List<Pad> pads, int layer, double[] u) {}

  /**
   * The two rows of a part's pads, or null where they are not two parallel rows of four pads or
   * more, each on one layer (four pads more beside them, mounting pads, allowed). The rows lie
   * along the main axis of the pads' centres or square to it; a row is the pads within 0.05 mm of one
   * line along it.
   */
  static List<Row> rows(List<Pad> pads) {
    return all(pads, false);
  }

  /**
   * The rows of a part that is several connectors of two rows in one footprint (a compute module's two
   * connectors of 2 x 50, cm5io's Module1), two by two: rows 0 and 1 are the first connector's, 2 and 3 the
   * next one's. As {@link #rows}, but for the number of rows: an even one, the two of a connector at most
   * half as far apart as they are from the next connector's. (The rows of a ball grid are all as far
   * apart, so that is none.) A part of just two rows gives those; null where it is neither.
   */
  static List<Row> twoByTwo(List<Pad> pads) {
    return all(pads, true);
  }

  private static List<Row> all(List<Pad> pads, boolean more) {
    if (pads.size() < 8) {
      return null;
    }
    double mx = 0;
    double my = 0;
    for (Pad q : pads) {
      double[] c = q.centre();
      mx += c[0];
      my += c[1];
    }
    mx /= pads.size();
    my /= pads.size();
    double cxx = 0;
    double cyy = 0;
    double cxy = 0;
    for (Pad q : pads) {
      double[] c = q.centre();
      cxx += (c[0] - mx) * (c[0] - mx);
      cyy += (c[1] - my) * (c[1] - my);
      cxy += (c[0] - mx) * (c[1] - my);
    }
    double angle = 0.5 * Math.atan2(2 * cxy, cxx - cyy);
    // (the main axis of the centres, or the one square to it: a short part whose rows lie far apart, U58
    // on Glasgow, 2 mm long and 4.3 mm apart, has its main axis across them)
    for (double turn : new double[] {0.0, Math.PI / 2.0}) {
      List<Row> out = along(pads, new double[] {Math.cos(angle + turn), Math.sin(angle + turn)}, more);
      if (out != null) {
        return out;
      }
    }
    return null;
  }

  /** The two rows along {@code u}, or with {@code more} the rows two by two, or null. */
  private static List<Row> along(List<Pad> pads, double[] u, boolean more) {
    List<Pad> sorted = new ArrayList<>(pads);
    sorted.sort((a, b) -> Double.compare(across(a, u), across(b, u)));
    List<List<Pad>> groups = new ArrayList<>();
    double last = Double.NaN;
    for (Pad q : sorted) {
      double w = across(q, u);
      if (groups.isEmpty() || Math.abs(w - last) > 0.05) {
        groups.add(new ArrayList<>());
      }
      groups.get(groups.size() - 1).add(q);
      last = w;
    }
    List<List<Pad>> rows = new ArrayList<>();
    int rest = 0;
    for (List<Pad> g : groups) {
      if (g.size() >= 4) {
        rows.add(g);
      } else {
        rest += g.size();
      }
    }
    if (rest > 4 || (more ? rows.isEmpty() || rows.size() % 2 != 0 : rows.size() != 2)) {
      return null;
    }
    for (int k = 2; k < rows.size(); k += 2) { // (from one connector to the next)
      double gap = across(rows.get(k).get(0), u) - across(rows.get(k - 1).get(0), u);
      double before = across(rows.get(k - 1).get(0), u) - across(rows.get(k - 2).get(0), u);
      double after = across(rows.get(k + 1).get(0), u) - across(rows.get(k).get(0), u);
      if (gap < 2.0 * Math.max(before, after)) {
        return null;
      }
    }
    List<Row> out = new ArrayList<>();
    for (List<Pad> g : rows) {
      Set<Integer> l = g.get(0).layers;
      if (l == null || l.size() != 1) {
        return null;
      }
      for (Pad q : g) {
        if (!l.equals(q.layers)) {
          return null;
        }
      }
      g.sort((a, b) -> Double.compare(along(a, u), along(b, u)));
      out.add(new Row(List.copyOf(g), l.iterator().next(), u));
    }
    return out;
  }

  private static double along(Pad q, double[] u) {
    double[] c = q.centre();
    return c[0] * u[0] + c[1] * u[1];
  }

  private static double across(Pad q, double[] u) {
    double[] c = q.centre();
    return -c[0] * u[1] + c[1] * u[0];
  }
}
