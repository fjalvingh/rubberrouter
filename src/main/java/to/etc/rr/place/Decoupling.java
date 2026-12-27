package to.etc.rr.place;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import to.etc.rr.geom.Geo;
import to.etc.rr.io.KicadParts;
import to.etc.rr.io.KicadParts.PadAt;
import to.etc.rr.io.KicadParts.Part;
import to.etc.rr.place.Placer.Placed;

/**
 * The small capacitors over a supply, each beside a chip (the user, 2026-12-27: "Small value capacitors (usually
 * 100nF) over power should be moved next to each chip"). Every supply of every chip gets one while there are, the
 * chips with the most pins first, then the chips with the most supply pins for those they have. Such a capacitor
 * and its chip are one part to the placing ({@link Group}), so nothing comes between them; one on the other side of the
 * board comes under its chip, when the chip has its place.
 */
final class Decoupling {
  private Decoupling() {}

  /** Farad: a capacitor of more is no small one: it serves a part of the board, not a chip. */
  private static final double SMALL = 1.05e-6;

  /** Farad: what a chip's own capacitor usually is. */
  private static final double USUAL = 1e-7;

  private static final Pattern VALUE = Pattern.compile("(?<![\\d.,])(\\d+)(?:[.,](\\d+))?\\s*([pnuµμ])(?:F|(\\d+))?(?![A-Za-z\\d])");

  /** mm: a capacitor so near a chip's supply pin is beside it; one on the board is that chip's already. */
  private static final double SERVES = 5.0;

  /** mm: how far from its pin a place is looked for, the steps, and what is kept between the courtyards. */
  private static final double REACH = 8.0;

  private static final double STEP = 0.1;

  private static final double BETWEEN = 0.05;

  /** mm it costs to lie before a signal pin of the chip, within so many mm of it; and a mm between the ground pads, for one between the supply's. */
  private static final double BEFORE_PIN = 1.0;

  private static final double WAY_OUT = 1.5;

  private static final double GROUND = 0.2;

  /** The same for each mm2 by which it makes the box round the chip and its capacitors larger: that is room the board loses. */
  private static final double GROWS = 0.1;

  /** A capacitor, the chip it is for and the pin of the chip's supply. */
  record For(Part cap, Part chip, PadAt pin) {}

  /** A chip and its capacitors as one part: {@code all}, unturned, its origin the chip's. */
  record Group(Part all, Part chip, List<Placed> caps) {
    /** The chip and its capacitors, where {@link #all} is placed. */
    List<Placed> places(Placed p) {
      List<Placed> out = new ArrayList<>(List.of(new Placed(chip, p.x(), p.y(), p.rotation())));
      double r = Math.toRadians(p.rotation());
      for (Placed c : caps) {
        double x = c.x() - all.x();
        double y = c.y() - all.y();
        out.add(new Placed(c.part(), p.x() + x * Math.cos(r) - y * Math.sin(r), p.y() + x * Math.sin(r) + y * Math.cos(r), c.rotation() + p.rotation()));
      }
      return out;
    }

    List<Part> parts() {
      List<Part> out = new ArrayList<>(List.of(chip));
      caps.forEach(c -> out.add(c.part()));
      return out;
    }
  }

  /** Farad, of a value such as 100nF, 0.1u, 4n7, C_100n_0402; NaN: it says none. */
  static double farad(String value) {
    Matcher m = VALUE.matcher(value.replace('_', ' '));
    if (!m.find()) {
      return Double.NaN;
    }
    String after = m.group(2) != null ? m.group(2) : m.group(4) != null ? m.group(4) : "0";
    double scale = m.group(3).equals("p") ? 1e-12 : m.group(3).equals("n") ? 1e-9 : 1e-6;
    return Double.parseDouble(m.group(1) + "." + after) * scale;
  }

  /** Whether a part is a small capacitor between a supply and the ground, or two supplies. */
  static boolean small(Part p, KicadParts board) {
    return p.reference().matches("C\\d.*")
        && p.body() != null
        && p.at().size() == 2
        && !p.at().get(0).net().equals(p.at().get(1).net())
        && p.at().stream().allMatch(a -> board.power.contains(a.net()) || board.supply.contains(a.net()))
        && p.at().stream().anyMatch(a -> board.power.contains(a.net()))
        && farad(p.value()) <= SMALL;
  }

  /** The pad of a capacitor on its supply: the one that is on no ground, or else on the net with the fewest pads. */
  private static PadAt supply(Part cap, Map<String, Integer> size, KicadParts board) {
    PadAt a = cap.at().get(0);
    PadAt b = cap.at().get(1);
    if (board.ground.contains(a.net()) != board.ground.contains(b.net())) {
      return board.ground.contains(a.net()) ? b : a;
    }
    return size.getOrDefault(a.net(), 0) <= size.getOrDefault(b.net(), 0) ? a : b;
  }

  /** Which chip each of {@code caps} is for, of the {@code chips}; those of {@code there} have their place. A capacitor on no chip's supply is left out. */
  static List<For> assign(List<Part> chips, List<Part> caps, List<Part> there, KicadParts board) {
    Map<String, Integer> size = new HashMap<>();
    for (Part p : board.parts) {
      p.at().forEach(a -> size.merge(a.net(), 1, Integer::sum));
    }
    record Need(Part chip, String net, List<PadAt> pins, List<PadAt> used) {}
    List<Need> needs = new ArrayList<>();
    for (Part c : chips.stream().sorted(Comparator.comparingInt((Part p) -> -p.pads()).thenComparing(Part::reference)).toList()) {
      Map<String, List<PadAt>> at = new TreeMap<>();
      c.at().stream().filter(a -> !a.number().isEmpty() && (board.power.contains(a.net()) || board.supply.contains(a.net()))).forEach(a -> at.computeIfAbsent(a.net(), n -> new ArrayList<>()).add(a));
      at.forEach((n, l) -> needs.add(new Need(c, n, l, new ArrayList<>())));
    }
    for (Part c : there) {
      PadAt s = supply(c, size, board);
      Need near = null;
      double least = SERVES;
      for (Need n : needs) {
        for (PadAt q : n.net.equals(s.net()) ? n.pins : List.<PadAt>of()) {
          double d = Geo.hypot(q.x() - s.x(), q.y() - s.y());
          if (d < least) {
            least = d;
            near = n;
          }
        }
      }
      if (near != null) {
        near.used.add(near.pins.get(near.used.size() % near.pins.size()));
      }
    }
    List<Part> left = new ArrayList<>(caps);
    left.sort(Comparator.comparingInt((Part p) -> p.reference().length()).thenComparing(Part::reference));
    List<For> out = new ArrayList<>();
    // one for each supply of each chip: first those drawn on the chip's own sheet, and of these first one on its side, then the nearest to 100 nF
    for (boolean sheet : new boolean[] {true, false}) {
      for (Need n : needs) {
        Part c = !n.used.isEmpty() ? null : left.stream().filter(p -> supply(p, size, board).net().equals(n.net) && (!sheet || p.sheet().equals(n.chip.sheet())))
            .min(Comparator.comparingInt((Part p) -> p.back() == n.chip.back() ? 0 : 1).thenComparingDouble(p -> Math.abs(Math.log(farad(p.value()) / USUAL)))).orElse(null);
        if (c != null) {
          left.remove(c);
          out.add(new For(c, n.chip, next(n.pins, n.used)));
        }
      }
    }
    for (Part c : left) {
      String net = supply(c, size, board).net();
      needs.stream()
          .filter(n -> n.net.equals(net))
          .min(Comparator.comparingInt((Need n) -> n.chip.sheet().equals(c.sheet()) ? 0 : 1).thenComparingDouble(n -> (n.used.size() + 1.0) / n.pins.size()))
          .ifPresent(n -> out.add(new For(c, n.chip, next(n.pins, n.used))));
    }
    return out;
  }

  /** Of a chip's pins on a supply the one with the fewest capacitors, the farthest from those that have one; it is marked used. */
  private static PadAt next(List<PadAt> pins, List<PadAt> used) {
    PadAt best = null;
    double most = Double.NEGATIVE_INFINITY;
    for (PadAt p : pins) {
      double far = 1000.0;
      for (PadAt u : used) {
        far = u == p ? far - 1000.0 : Math.min(far, Geo.hypot(u.x() - p.x(), u.y() - p.y()));
      }
      if (far > most + 1e-6) {
        most = far;
        best = p;
      }
    }
    used.add(best);
    return best;
  }

  /**
   * A place for each capacitor beside its chip, on the chip's side of the board: with the chip as it lies; {@code free} says
   * whether a part may lie where it is. A capacitor without a place is left out.
   */
  static List<Placed> beside(Part chip, List<For> caps, double apart, Predicate<Part> free) {
    // (worked out with the chip unturned, so that equal chips have theirs in the same place)
    Part flat = moved(chip, -chip.rotation(), chip.x(), chip.y());
    Envelope body = flat.body().getEnvelopeInternal();
    List<Envelope> ways = waysOut(flat);
    List<Part> lying = new ArrayList<>(List.of(flat));
    List<Placed> out = new ArrayList<>();
    record Try(double cost, double x, double y, int turn) {}
    Envelope whole = new Envelope(body);
    for (For f : caps) {
      PadAt pin = flat.at().get(chip.at().indexOf(f.pin));
      int own = f.cap.at().get(0).net().equals(f.pin.net()) ? 0 : 1;
      String ground = f.cap.at().get(1 - own).net();
      List<PadAt> grounds = flat.at().stream().filter(a -> a.net().equals(ground)).toList();
      List<Try> tries = new ArrayList<>();
      Part[] turned = new Part[4];
      for (int t = 0; t < 4; t++) {
        Part c = moved(f.cap, 90.0 * t - f.cap.rotation(), 0.0, 0.0);
        turned[t] = c;
        Envelope at = c.body().getEnvelopeInternal();
        PadAt s = c.at().get(own);
        PadAt g = c.at().get(1 - own);
        int n = (int) Math.round(REACH / STEP);
        for (int i = -n; i <= n; i++) {
          for (int j = -n; j <= n; j++) {
            double x = Math.round((pin.x() - s.x()) / STEP + i) * STEP;
            double y = Math.round((pin.y() - s.y()) / STEP + j) * STEP;
            Envelope e = new Envelope(at.getMinX() + x, at.getMaxX() + x, at.getMinY() + y, at.getMaxY() + y);
            double cost = Geo.hypot(s.x() + x - pin.x(), s.y() + y - pin.y());
            if (cost > REACH || body.contains(e)) {
              continue;
            }
            double near = REACH;
            for (PadAt q : grounds) {
              near = Math.min(near, Geo.hypot(g.x() + x - q.x(), g.y() + y - q.y()));
            }
            cost += GROUND * near;
            for (Envelope w : ways) {
              cost += w.intersects(e) ? BEFORE_PIN : 0.0;
            }
            Envelope wide = new Envelope(whole);
            wide.expandToInclude(e);
            cost += GROWS * (wide.getArea() - whole.getArea());
            tries.add(new Try(cost, x, y, t));
          }
        }
      }
      tries.sort(Comparator.comparingDouble(Try::cost).thenComparingInt(Try::turn).thenComparingDouble(Try::x).thenComparingDouble(Try::y));
      for (Try t : tries) {
        Part c = moved(turned[t.turn], 0.0, t.x, t.y);
        if (lying.stream().noneMatch(o -> meet(c, o, apart))) {
          double r = Math.toRadians(chip.rotation());
          double dx = t.x - chip.x();
          double dy = t.y - chip.y();
          Placed p = new Placed(f.cap, chip.x() + dx * Math.cos(r) - dy * Math.sin(r), chip.y() + dx * Math.sin(r) + dy * Math.cos(r), 90.0 * t.turn + chip.rotation());
          if (free.test(where(p))) {
            lying.add(c);
            whole.expandToInclude(c.body().getEnvelopeInternal());
            out.add(p);
            break;
          }
        }
      }
    }
    return out;
  }

  /** Whether a capacitor lies by a pin of its chip on {@code supply} ({@link #SERVES} between the pads); both where they are. */
  static boolean serves(Part cap, Part chip, String supply) {
    return cap.at().stream()
        .filter(a -> a.net().equals(supply))
        .anyMatch(a -> chip.at().stream().anyMatch(q -> q.net().equals(supply) && !q.number().isEmpty() && q.box().distance(a.box()) <= SERVES));
  }

  /** A chip and the capacitors for it as one part; null: none has a place. */
  static Group group(Part chip, List<For> caps, double apart) {
    Part flat = moved(chip, -chip.rotation(), chip.x(), chip.y());
    List<For> on = new ArrayList<>();
    for (For f : caps) {
      on.add(new For(f.cap, flat, flat.at().get(chip.at().indexOf(f.pin))));
    }
    List<Placed> at = beside(flat, on, apart, p -> true);
    if (at.isEmpty()) {
      return null;
    }
    List<Geometry> bodies = new ArrayList<>(List.of(flat.body()));
    List<PadAt> pads = new ArrayList<>(flat.at());
    for (Placed p : at) {
      Part c = where(p);
      bodies.add(c.body());
      for (PadAt a : c.at()) {
        pads.add(new PadAt(a.net(), a.x(), a.y(), a.box(), a.front(), a.back(), a.clearance(), "")); // (no pin of the chip)
      }
    }
    boolean yards = chip.yard() && at.stream().allMatch(p -> p.part().yard());
    Part all = new Part(chip.reference(), chip.value(), chip.footprint(), chip.sheet(), chip.back(), false, flat.x(), flat.y(), 0.0, chip.pads(), Geo.union(bodies), yards, pads);
    return new Group(all, chip, at);
  }

  /** What is kept free, if it can be, before each signal pin at the edge of a chip. */
  private static List<Envelope> waysOut(Part chip) {
    Envelope e = new Envelope();
    List<PadAt> pins = chip.at().stream().filter(a -> !a.number().isEmpty()).toList();
    pins.forEach(a -> e.expandToInclude(a.box().getEnvelopeInternal()));
    Map<String, Integer> size = new HashMap<>();
    pins.forEach(a -> size.merge(a.net(), 1, Integer::sum));
    List<Envelope> out = new ArrayList<>();
    for (PadAt a : pins) {
      Envelope b = a.box().getEnvelopeInternal();
      double[] to = {b.getMinX() - e.getMinX(), e.getMaxX() - b.getMaxX(), b.getMinY() - e.getMinY(), e.getMaxY() - b.getMaxY()};
      int side = 0;
      for (int i = 1; i < 4; i++) {
        // (a pin in the corner leaves the way its pad is long)
        boolean along = (i < 2) == b.getWidth() >= b.getHeight();
        if (to[i] < to[side] - 1e-6 || to[i] < to[side] + 0.3 && along && (side < 2) != (i < 2)) {
          side = i;
        }
      }
      if (a.net().isEmpty() || to[side] > WAY_OUT) {
        continue;
      }
      out.add(switch (side) {
        case 0 -> new Envelope(b.getMinX() - WAY_OUT, b.getMinX(), b.getMinY(), b.getMaxY());
        case 1 -> new Envelope(b.getMaxX(), b.getMaxX() + WAY_OUT, b.getMinY(), b.getMaxY());
        case 2 -> new Envelope(b.getMinX(), b.getMaxX(), b.getMinY() - WAY_OUT, b.getMinY());
        default -> new Envelope(b.getMinX(), b.getMaxX(), b.getMaxY(), b.getMaxY() + WAY_OUT);
      });
    }
    return out;
  }

  /** Whether two parts on one side of the board are in each other's way. */
  static boolean meet(Part a, Part b, double apart) {
    double between = a.yard() && b.yard() ? BETWEEN : Placer.GAP;
    if (a.body().getEnvelopeInternal().distance(b.body().getEnvelopeInternal()) < between && a.body().isWithinDistance(b.body(), between - 1e-6)) {
      return true;
    }
    for (PadAt p : a.at()) {
      for (PadAt q : b.at()) {
        if (p.box().getEnvelopeInternal().distance(q.box().getEnvelopeInternal()) < apart - 1e-6 && p.box().isWithinDistance(q.box(), apart - 1e-6)) {
          return true;
        }
      }
    }
    return false;
  }

  /** A placed part as one that lies there. */
  static Part where(Placed p) {
    return moved(p.part(), p.rotation() - p.part().rotation(), p.x(), p.y());
  }

  /** A part turned by {@code turn} degrees with its origin at x, y. */
  static Part moved(Part p, double turn, double x, double y) {
    List<PadAt> at = new ArrayList<>();
    for (PadAt a : p.at()) {
      Coordinate c = moved(Geo.point(a.x(), a.y()), p, turn, x, y).getCoordinate();
      at.add(new PadAt(a.net(), c.x, c.y, moved(a.box(), p, turn, x, y), a.front(), a.back(), a.clearance(), a.number()));
    }
    return new Part(p.reference(), p.value(), p.footprint(), p.sheet(), p.back(), p.locked(), x, y, p.rotation() + turn, p.pads(), moved(p.body(), p, turn, x, y), p.yard(), at);
  }

  private static Geometry moved(Geometry g, Part p, double turn, double x, double y) {
    return Geo.translate(turn == 0.0 ? g : Geo.rotate(g, turn, p.x(), p.y()), x - p.x(), y - p.y());
  }
}
