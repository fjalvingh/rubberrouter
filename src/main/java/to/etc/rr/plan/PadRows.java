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
      List<Row> out = along(pads, new double[] {Math.cos(angle + turn), Math.sin(angle + turn)});
      if (out != null) {
        return out;
      }
    }
    return null;
  }

  /** The two rows along {@code u}, or null. */
  private static List<Row> along(List<Pad> pads, double[] u) {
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
    if (rows.size() != 2 || rest > 4) {
      return null;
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
