package to.etc.rr.place;

import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Envelope;
import to.etc.rr.geom.Geo;
import to.etc.rr.io.KicadParts.PadAt;
import to.etc.rr.io.KicadParts.Part;

/**
 * Which way a chip lies: by the corner its pin 1 is in, seen from the side of the board the chip is on.
 * A designer lays the chips of a board in one direction, pin 1 of all in the same corner, for whoever
 * solders, checks and measures them; the placing does too ({@link Placer}).
 *
 * <p>The corner says the direction too: chips are numbered against the clock, so of two chips with pin 1
 * top left the rows of pins run the same way. The directions are numbered 0 to 3: pin 1 top left, bottom left,
 * bottom right, top right, each a quarter turn against the clock from the one before.
 */
final class PinOne {
  private PinOne() {}

  static final List<String> CORNER = List.of("top left", "bottom left", "bottom right", "top right");

  /** A chip by its reference; and what is laid like one if it has {@link #PINS}: resistor networks, transistor arrays. */
  private static final Pattern CHIP = Pattern.compile("(U|IC)\\d.*");

  private static final Pattern LIKE = Pattern.compile("(RN|RP|Q)\\d.*");

  /** A chip by its package, whatever it is called (a connector or a switch has none of these). */
  private static final Pattern PACKAGE =
      Pattern.compile("(.*:)?(P?DIP|CERDIP|SO|SOJ|SOIC|[A-Z]*SOP|T?SOT|SC-70|[A-Z]*QFN|[A-Z]*DFN|[A-Z]*SON|[A-Z]*QFP|[A-Z]*BGA|[A-Z]*CSP|PLCC)[-_]?\\d.*");

  private static final int PINS = 5;

  /** A pin 1 so near the middle of a side (of half the part's size) is in no corner. */
  private static final double MIDDLE = 0.2;

  /** Whether a part is one that is laid in the board's direction. */
  static boolean is(Part p) {
    Set<String> pins = p.at().stream().map(PadAt::number).filter(n -> !n.isEmpty()).collect(Collectors.toSet());
    return pins.size() >= 3 && CHIP.matcher(p.reference()).matches()
        || pins.size() >= PINS && (LIKE.matcher(p.reference()).matches() || PACKAGE.matcher(p.footprint()).matches());
  }

  /** Whether it is one that a supply feeds: no resistor network or transistors. */
  static boolean active(Part p) {
    return is(p) && !LIKE.matcher(p.reference()).matches();
  }

  /**
   * The quarter turn, after {@code straight} degrees, that brings a part's pin 1 top left; -1: it has no pin 1.
   * Where pin 1 is in no corner (a PLCC, a single row) KiCad's angle says it: 0 is the direction of a chip with pin 1 top left.
   */
  static int first(Part p, double straight) {
    PadAt one = p.at().stream().filter(a -> a.number().equals("1") || a.number().equals("A1")).findFirst().orElse(null);
    if (one == null) {
      return -1;
    }
    Envelope e = new Envelope();
    for (PadAt a : p.at()) {
      if (!a.number().isEmpty()) {
        e.expandToInclude(at(p, a, straight));
      }
    }
    Coordinate c = at(p, one, straight);
    double u = (c.x - e.centre().x) * (p.back() ? -1.0 : 1.0);
    double v = c.y - e.centre().y;
    int now;
    if (Math.abs(u) > MIDDLE * e.getWidth() / 2.0 && Math.abs(v) > MIDDLE * e.getHeight() / 2.0) {
      now = u < 0 ? (v > 0 ? 0 : 1) : v < 0 ? 2 : 3;
    } else {
      int quarters = (int) Math.round((p.rotation() + straight) / 90.0);
      now = Math.floorMod(p.back() ? 2 - quarters : quarters, 4);
    }
    // (on the back a turn against the clock is one with it, seen from there)
    return p.back() ? now : (4 - now) % 4;
  }

  /** The quarter turn for direction {@code way} of a part whose {@link #first} is this. */
  static int turned(int first, int way, boolean back) {
    return Math.floorMod(back ? first - way : first + way, 4);
  }

  private static Coordinate at(Part p, PadAt a, double straight) {
    return Geo.rotate(Geo.point(a.x(), a.y()), straight, p.x(), p.y()).getCoordinate();
  }
}
