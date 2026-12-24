package to.etc.rr.place;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import to.etc.rr.board.Pair;
import to.etc.rr.geom.Geo;
import to.etc.rr.io.KicadParts;
import to.etc.rr.io.KicadParts.PadAt;
import to.etc.rr.io.KicadParts.Part;
import to.etc.rr.place.Placer.Placed;

/**
 * Two equal parts of two pads, one on each net of a differential pair (its series resistors, its coupling
 * capacitors), placed as one: side by side and turned alike, so that the pair passes them with its two traces
 * together and as long as each other. Placed each for itself they lay up to 35 mm apart on the boards measured,
 * the designers' 1 to 2 mm.
 *
 * @param both the two as one part, the first where it is and the second beside it
 * @param first the part on the positive net
 * @param second the one on the negative net
 * @param dx of the second's origin from the first's, as {@code both} stands
 * @param dy likewise
 * @param turn degrees the second is turned by to lie like the first
 * @param sx from the first's place to the second's
 * @param sy likewise
 */
record Twins(Part both, Part first, Part second, double dx, double dy, double turn, double sx, double sy) {
  /** mm between two courtyards that lie side by side, and the grid their distance is on. */
  private static final double BETWEEN = 0.02;

  private static final double GRID = 0.1;

  /** The twins among the parts to place, each part in one of them at most; {@code apart}: mm between pads. */
  static List<Twins> of(KicadParts board, List<Part> move, double apart) {
    Map<String, List<Part>> on = new LinkedHashMap<>();
    Map<Integer, String> names = new LinkedHashMap<>();
    Set<String> seen = new HashSet<>();
    for (Part p : board.parts) {
      for (PadAt a : p.at()) {
        if (!a.net().isEmpty() && seen.add(a.net())) {
          names.put(names.size(), a.net());
        }
      }
    }
    Map<String, String> partner = new HashMap<>();
    List<Pair> pairs = Pair.named(names);
    for (Pair k : pairs) {
      partner.put(names.get(k.p()), names.get(k.n()));
      partner.put(names.get(k.n()), names.get(k.p()));
    }
    for (Part p : move) {
      List<PadAt> pads = pads(p);
      if (p.pads() == 2 && p.body() != null && pads.size() == 2 && !pads.get(0).net().equals(pads.get(1).net())) {
        pads.forEach(a -> on.computeIfAbsent(a.net(), n -> new ArrayList<>()).add(p));
      }
    }
    List<Twins> out = new ArrayList<>();
    Set<Part> used = new HashSet<>();
    for (Pair k : pairs) {
      String p = names.get(k.p());
      String n = names.get(k.n());
      if (board.power.contains(p) || board.power.contains(n)) {
        continue;
      }
      record Match(Part a, Part b, int unlike, int far) {}
      List<Match> found = new ArrayList<>();
      for (Part a : on.getOrDefault(p, List.of())) {
        for (Part b : on.getOrDefault(n, List.of())) {
          if (a.footprint().equals(b.footprint()) && a.value().equals(b.value()) && a.back() == b.back()) {
            String u = other(a, p).net();
            String v = other(b, n).net();
            if (!u.equals(n) && !v.equals(p)) {
              found.add(new Match(a, b, v.equals(partner.get(u)) ? 0 : u.equals(v) ? 1 : 2, Math.abs(number(a) - number(b))));
            }
          }
        }
      }
      found.sort(Comparator.comparingInt(Match::unlike).thenComparingInt(Match::far).thenComparing(m -> m.a().reference()));
      for (Match m : found) {
        if (!used.contains(m.a()) && !used.contains(m.b())) {
          used.add(m.a());
          used.add(m.b());
          out.add(make(m.a(), p, m.b(), n, apart));
        }
      }
    }
    return out;
  }

  private static List<PadAt> pads(Part p) {
    // (its text and drawings on copper come after its pads, and have no net)
    return p.at().stream().filter(a -> !a.net().isEmpty()).toList();
  }

  private static PadAt on(Part p, String net) {
    return pads(p).stream().filter(a -> a.net().equals(net)).findFirst().orElseThrow();
  }

  private static PadAt other(Part p, String net) {
    return pads(p).stream().filter(a -> !a.net().equals(net)).findFirst().orElseThrow();
  }

  /** The number of a reference: 12 of R12. */
  private static int number(Part p) {
    String digits = p.reference().replaceAll("\\D", "");
    return digits.isEmpty() || digits.length() > 8 ? 0 : Integer.parseInt(digits);
  }

  private static Twins make(Part a, String p, Part b, String n, double apart) {
    PadAt pa = on(a, p);
    PadAt qa = other(a, p);
    PadAt pb = on(b, n);
    PadAt qb = other(b, n);
    double l = Geo.hypot(qa.x() - pa.x(), qa.y() - pa.y());
    double ux = (qa.x() - pa.x()) / l;
    double uy = (qa.y() - pa.y()) / l;
    double turn = a.rotation() - b.rotation();
    double r = Math.toRadians(turn);
    double vx = (qb.x() - pb.x()) * Math.cos(r) - (qb.y() - pb.y()) * Math.sin(r);
    double vy = (qb.x() - pb.x()) * Math.sin(r) + (qb.y() - pb.y()) * Math.cos(r);
    if (vx * ux + vy * uy < 0) {
      turn += 180.0; // (the pair comes in at the other pad of this one)
    }
    // the second on the first, then aside by the width of the two
    Geometry at = Geo.rotate(Geo.point(pb.x(), pb.y()), turn, b.x(), b.y());
    double ox = pa.x() - at.getCoordinate().x;
    double oy = pa.y() - at.getCoordinate().y;
    double wide = reach(a.body(), -uy, ux) + reach(moved(b.body(), b, turn, ox, oy), uy, -ux) + (a.yard() ? BETWEEN : 2.0 * Placer.GAP);
    double most = Double.NEGATIVE_INFINITY;
    for (PadAt q : a.at()) {
      most = Math.max(most, reach(q.box(), -uy, ux));
    }
    double least = Double.NEGATIVE_INFINITY;
    for (PadAt q : b.at()) {
      least = Math.max(least, reach(moved(q.box(), b, turn, ox, oy), uy, -ux));
    }
    double pads = most + least + apart;
    double step = Math.ceil(Math.max(wide, pads) / GRID - 1e-6) * GRID;
    double sx = -uy * step;
    double sy = ux * step;
    List<PadAt> all = new ArrayList<>(a.at());
    for (PadAt q : b.at()) {
      Coordinate c = moved(Geo.point(q.x(), q.y()), b, turn, ox + sx, oy + sy).getCoordinate();
      all.add(new PadAt(q.net(), c.x, c.y, moved(q.box(), b, turn, ox + sx, oy + sy), q.front(), q.back(), q.clearance()));
    }
    Geometry body = Geo.union(List.of(a.body(), moved(b.body(), b, turn, ox + sx, oy + sy))).convexHull();
    // (two pads, as each has: no chip, beside which the capacitors of a supply go)
    Part both =
        new Part(
            a.reference() + "+" + b.reference(), a.value(), a.footprint(), a.sheet(), a.back(), false, a.x(), a.y(), a.rotation(), 2, body, a.yard(), all);
    return new Twins(both, a, b, b.x() + ox + sx - a.x(), b.y() + oy + sy - a.y(), turn, sx, sy);
  }

  private static Geometry moved(Geometry g, Part p, double turn, double dx, double dy) {
    return Geo.translate(Geo.rotate(g, turn, p.x(), p.y()), dx, dy);
  }

  /** How far a shape goes in a direction, from 0, 0. */
  private static double reach(Geometry g, double ux, double uy) {
    double most = Double.NEGATIVE_INFINITY;
    for (Coordinate c : g.getCoordinates()) {
      most = Math.max(most, c.x * ux + c.y * uy);
    }
    return most;
  }

  /** The two parts, where {@link #both} is placed; {@code exchanged}: each in the other's place. */
  List<Placed> places(Placed p, boolean exchanged) {
    double r = Math.toRadians(p.rotation() - both.rotation());
    double cos = Math.cos(r);
    double sin = Math.sin(r);
    double ax = exchanged ? sx : 0.0;
    double ay = exchanged ? sy : 0.0;
    double bx = dx - ax;
    double by = dy - ay;
    return List.of(
        new Placed(first, p.x() + ax * cos - ay * sin, p.y() + ax * sin + ay * cos, p.rotation()),
        new Placed(second, p.x() + bx * cos - by * sin, p.y() + bx * sin + by * cos, second.rotation() + turn + p.rotation() - both.rotation()));
  }

  /** {x, y, index} of a placed part's pads. */
  static List<double[]> pads(Placed p) {
    double r = Math.toRadians(p.rotation() - p.part().rotation());
    double cos = Math.cos(r);
    double sin = Math.sin(r);
    List<double[]> out = new ArrayList<>();
    for (PadAt a : p.part().at()) {
      double x = a.x() - p.part().x();
      double y = a.y() - p.part().y();
      out.add(new double[] {p.x() + x * cos - y * sin, p.y() + x * sin + y * cos, out.size()});
    }
    return out;
  }
}
