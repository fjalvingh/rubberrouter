package to.etc.rr.plan;

import java.util.Locale;

/**
 * What a piece of trace carries: its resistance, and the current that warms it by 10 C (IPC-2221). For copper of
 * {@link #THICK} mm (1 oz), which no input tells: a board of other copper is to be reckoned again.
 */
public final class Carry {
  private Carry() {}

  /** mm: the copper's thickness taken. */
  public static final double THICK = 0.035;

  /** Copper's resistivity at 20 C, ohm mm. */
  static final double RHO = 1.72e-5;

  /** Ohm, of {@code length} mm of trace {@code width} mm wide. */
  public static double ohms(double length, double width) {
    return RHO * length / (width * THICK);
  }

  /**
   * Ampere at a rise of 10 C, of a trace {@code width} mm wide: 0.048 dT^0.44 A^0.725 with A in square mils on
   * an outer layer, half of it on an inner one.
   */
  public static double amps(double width, boolean outer) {
    double mils2 = width * THICK / (0.0254 * 0.0254);
    return (outer ? 0.048 : 0.024) * Math.pow(10.0, 0.44) * Math.pow(mils2, 0.725);
  }

  /** A run in words: "13.0 mm, 39 milliohm, 0.65 A". */
  public static String said(double length, double ohms, double amps) {
    return String.format(Locale.ROOT, "%.1f mm, %.0f milliohm, %.2f A", length, ohms * 1000.0, amps);
  }
}
