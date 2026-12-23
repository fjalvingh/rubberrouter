package to.etc.rr.board;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A differential pair: two nets that carry one signal. They are known by their names: the names
 * differ only in a trailing {@code _P}/{@code _N} or {@code +}/{@code -} (case as written). KiCad's
 * own rule takes more names than that ({@link #kicads}); those are pairs here only where the user
 * names them ({@code SetUp.pairNames}). A net with no partner is no pair.
 *
 * <p>What the input says of how a pair is to be drawn is here too, in mm as written (the routing
 * margin not in it) and NaN where it says nothing. A DSN gives the names only; the gap, the width
 * and the skew limit come from the KiCad project and custom rules beside it ({@code io.Kicad}).
 *
 * <p>The router does not route a pair as one yet: its two nets are routed as any two are, and what
 * became of them is reported after the routing ({@code plan.Pairs}).
 *
 * @param name the name the two share, without the ending
 * @param p the net of the positive side ({@code _P}, {@code +})
 * @param n the net of the negative side ({@code _N}, {@code -})
 * @param gap between the two traces where they run as a pair
 * @param width of each trace where they run as a pair
 * @param skew the most the lengths of the two nets may differ
 * @param areaGap rule area (by name) -> the gap inside it, where a rule sets another there (the
 *     neck-down at fine-pitch pins), in the order the rules name them
 */
public record Pair(
    String name, int p, int n, double gap, double width, double skew, Map<String, Double> areaGap) {
  /** The endings of the two names of a pair: positive, negative. */
  static final String[][] ENDINGS = {{"_P", "_N"}, {"+", "-"}};

  /**
   * mm: the skew limit of a pair whose input gives none: the stricter of the omnibone mainboard's
   * two (PCIe 0.13, Ethernet 0.15; the user, 2026-12-03). Taken with a warning.
   */
  public static final double DEFAULT_SKEW = 0.13;

  /** The most the lengths of the two nets may differ: the input's limit, else {@link #DEFAULT_SKEW}. */
  public double skewLimit() {
    return Double.isNaN(skew) ? DEFAULT_SKEW : skew;
  }

  /** Whether the input gives no skew limit, so that {@link #DEFAULT_SKEW} stands for it. */
  public boolean skewDefault() {
    return Double.isNaN(skew);
  }

  /**
   * The ending of a net's name by KiCad's rule: from the end, digits and underscores are passed over,
   * and then a {@code P}, {@code N}, {@code +} or {@code -} is the side ({@code SRXP00}, {@code
   * CLK_P0}, {@code USB_DN}). Where that character stands, or -1 for a name without one.
   */
  public static int side(String name) {
    for (int i = name.length() - 1; i >= 0; i--) {
      char c = name.charAt(i);
      if ((c >= '0' && c <= '9') || c == '_') {
        continue;
      }
      return "PN+-".indexOf(c) >= 0 ? i : -1;
    }
    return -1;
  }

  /**
   * The pairs KiCad sees among these nets (id -> name): {@link #side} the one apart, the rest the same.
   * Wider than {@link #named}: a board's {@code GP0} and {@code GN0}, or its supplies {@code +15} and
   * {@code -15}, are pairs to it. Each is known by both its names.
   */
  public static List<Pair> kicads(Map<Integer, String> names) {
    Map<String, Integer> ids = new HashMap<>();
    for (var e : names.entrySet()) {
      ids.putIfAbsent(e.getValue(), e.getKey());
    }
    List<Pair> out = new ArrayList<>();
    for (var e : names.entrySet()) {
      String name = e.getValue();
      int at = side(name);
      if (at < 0 || (name.charAt(at) != 'P' && name.charAt(at) != '+') || !ids.get(name).equals(e.getKey())) {
        continue;
      }
      String other = name.substring(0, at) + (name.charAt(at) == 'P' ? 'N' : '-') + name.substring(at + 1);
      if (ids.containsKey(other)) {
        out.add(new Pair(name + "/" + other, e.getKey(), ids.get(other)));
      }
    }
    return out;
  }

  /** A pair of which only the names are known. */
  public Pair(String name, int p, int n) {
    this(name, p, n, Double.NaN, Double.NaN, Double.NaN, Map.of());
  }

  /**
   * The pairs among these nets (id -> name), in the order their positive nets appear. A name that
   * is nothing but an ending is no pair's.
   */
  public static List<Pair> named(Map<Integer, String> names) {
    Map<String, Integer> ids = new HashMap<>();
    for (var e : names.entrySet()) {
      ids.putIfAbsent(e.getValue(), e.getKey());
    }
    List<Pair> out = new ArrayList<>();
    for (var e : names.entrySet()) {
      String name = e.getValue();
      for (String[] ending : ENDINGS) {
        if (!name.endsWith(ending[0]) || name.length() == ending[0].length()) {
          continue;
        }
        String base = name.substring(0, name.length() - ending[0].length());
        Integer other = ids.get(base + ending[1]);
        if (other != null && ids.get(name).equals(e.getKey())) {
          out.add(new Pair(base, e.getKey(), other));
        }
        break;
      }
    }
    // Two pairs of one name (CPArti's /USB/USB_D+ and -, and /USB/USB_D_P and _N) are known by
    // their endings too, as /USB/USB_D+/- and /USB/USB_D_P/_N: a pair is looked up by its name.
    Map<String, Integer> times = new HashMap<>();
    for (Pair p : out) {
      times.merge(p.name(), 1, Integer::sum);
    }
    for (int i = 0; i < out.size(); i++) {
      Pair p = out.get(i);
      if (times.get(p.name()) > 1) {
        String ending = names.get(p.p()).substring(p.name().length());
        String other = names.get(p.n()).substring(p.name().length());
        out.set(i, new Pair(p.name() + ending + "/" + other, p.p(), p.n()));
      }
    }
    return out;
  }
}
