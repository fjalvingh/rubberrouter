package to.etc.rr.plan;

import java.util.Collection;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import to.etc.rr.board.Board;
import to.etc.rr.board.Component;
import to.etc.rr.board.Pad;

/**
 * What the pins of a part may draw from a wide net, as far as its reference and value tell: whether a narrow trace to it
 * is right (T7, T16). A resistor of 100 ohm or more, a capacitor under 4.7 uF, a test point and a part that is not
 * fitted draw little. Whatever is not known to is taken to draw much.
 */
public enum Draws {
  /** Next to nothing. */
  LITTLE,
  /** What one ball of an area array draws: such a part spreads its current over many. */
  BALL,
  /** Much, as far as is known. */
  MUCH,
  /** All that the net carries: a part the current goes through (a fuse, a coil, a bead, a shunt). */
  ALL;

  /** Ohm: a resistor of at least this draws little. */
  static final double OHMS = 100.0;

  /** Microfarad: a capacitor of less than this draws little. */
  static final double MICROFARADS = 4.7;

  private static final Pattern PREFIX = Pattern.compile("[A-Za-z_]*");
  private static final Pattern BETWEEN = Pattern.compile("(\\d+)([RkMm])(\\d+)");
  private static final Pattern AFTER = Pattern.compile("(\\d*\\.?\\d+)([RkMm]?)");
  private static final Pattern BEFORE = Pattern.compile("R(\\d+)");
  private static final Pattern FARADS = Pattern.compile("\\s*(\\d*\\.?\\d+)\\s*([pnuµμm])(\\d*).*");

  /** By pad number; a pad that is no part's is not in it. */
  static Map<Integer, Draws> of(Board board) {
    Map<Integer, Draws> out = new HashMap<>();
    for (Component c : board.components) {
      Draws d = of(c.reference, c.value);
      for (int p : c.pads) {
        out.put(p, d);
      }
    }
    for (int p : Context.arrayBalls(board).keySet()) {
      out.merge(p, BALL, (a, b) -> a == LITTLE ? a : b);
    }
    return out;
  }

  /** The most of what the pads draw: LITTLE where there is none. */
  static Draws most(Collection<Pad> pads, Map<Integer, Draws> of) {
    Draws most = LITTLE;
    for (Pad p : pads) {
      Draws d = of.getOrDefault(p.padId, MUCH);
      most = d.compareTo(most) > 0 ? d : most;
    }
    return most;
  }

  /** The part {@code reference} of {@code value}. */
  public static Draws of(String reference, String value) {
    Matcher m = PREFIX.matcher(reference == null ? "" : reference);
    String prefix = m.lookingAt() ? m.group().toUpperCase(Locale.ROOT) : "";
    String v = value == null ? "" : value;
    if (v.toUpperCase(Locale.ROOT).contains("DNP")) {
      return LITTLE;
    }
    return switch (prefix) {
      case "TP", "NT" -> LITTLE;
      case "R", "RN" -> ohms(v) >= OHMS ? LITTLE : ohms(v) < OHMS ? ALL : MUCH; // (a value it cannot read: MUCH)
      case "C" -> microfarads(v) < MICROFARADS ? LITTLE : MUCH;
      case "F", "L", "FB" -> ALL;
      default -> MUCH;
    };
  }

  /** 4.7k, 4k7, 10K, 470, 1M, 10m (milli), 0R, R010, 100R 1%; NaN for anything else. */
  static double ohms(String value) {
    String t = value.trim().split("[\\s/]+")[0].replaceAll("(?i)meg", "M").replaceAll("(?i)ohms?|[Ωωr]", "R").replace('K', 'k').replaceAll("(?<=[kmM])R$", "");
    Matcher m = BETWEEN.matcher(t);
    if (m.matches()) {
      return Double.parseDouble(m.group(1) + "." + m.group(3)) * times(m.group(2));
    }
    m = AFTER.matcher(t);
    if (m.matches()) {
      return Double.parseDouble(m.group(1)) * times(m.group(2));
    }
    m = BEFORE.matcher(t);
    return m.matches() ? Double.parseDouble("0." + m.group(1)) : Double.NaN;
  }

  private static double times(String unit) {
    return switch (unit) {
      case "k" -> 1e3;
      case "M" -> 1e6;
      case "m" -> 1e-3;
      default -> 1.0;
    };
  }

  /** 100n, 1u 50V, 4u7, 22uF, 1.2n; NaN for anything else. */
  static double microfarads(String value) {
    Matcher m = FARADS.matcher(value);
    if (!m.matches()) {
      return Double.NaN;
    }
    double v = Double.parseDouble(m.group(1) + (m.group(3).isEmpty() ? "" : "." + m.group(3)));
    return v * switch (m.group(2)) {
      case "p" -> 1e-6;
      case "n" -> 1e-3;
      case "m" -> 1e3;
      default -> 1.0;
    };
  }
}
