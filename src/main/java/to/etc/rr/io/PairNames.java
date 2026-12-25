package to.etc.rr.io;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import to.etc.rr.board.Pair;

/**
 * Which of the pairs that only KiCad sees by their names ({@link Pair#kicads}) are taken as pairs too:
 * those that {@code --pair-names} names, for the routing and for the placing alike.
 *
 * @param taken the pairs named, in the order of the patterns
 * @param left the others, not taken as pairs
 * @param none the patterns that fit no such pair
 */
public record PairNames(List<Pair> taken, List<Pair> left, List<String> none) {
  /** The pairs KiCad sees among these nets (id -> name) that have no net in a pair of {@code known}. */
  public static List<Pair> others(Map<Integer, String> names, List<Pair> known) {
    Set<Integer> paired = new HashSet<>();
    for (Pair p : known) {
      paired.add(p.p());
      paired.add(p.n());
    }
    List<Pair> out = new ArrayList<>();
    for (Pair p : Pair.kicads(names)) {
      if (!paired.contains(p.p()) && !paired.contains(p.n())) {
        out.add(p);
      }
    }
    return out;
  }

  /**
   * Takes from {@code others} the pairs named by {@code patterns}: names with {@code *} and {@code ?},
   * separated by commas; one that fits either net takes the two.
   */
  public static PairNames of(String patterns, List<Pair> others, Map<Integer, String> names) {
    List<Pair> left = new ArrayList<>(others);
    List<Pair> taken = new ArrayList<>();
    List<String> none = new ArrayList<>();
    for (String pattern : patterns.split(",")) {
      String p = pattern.strip();
      if (p.isEmpty()) {
        continue;
      }
      List<Pair> fit = new ArrayList<>();
      for (Pair pair : left) {
        if (Dru.matches(p, names.get(pair.p())) || Dru.matches(p, names.get(pair.n()))) {
          fit.add(pair);
        }
      }
      if (fit.isEmpty()) {
        none.add(p);
      }
      left.removeAll(fit);
      taken.addAll(fit);
    }
    return new PairNames(taken, left, none);
  }

  /**
   * The line on the pairs left ("" for none): "2 pairs of nets are differential pairs to KiCad by the
   * names alone, and not routed as such: ...".
   *
   * @param done what is not done with them as a pair: "routed", "placed"
   * @param most how many are named at most
   */
  public String leftLine(Map<Integer, String> names, String done, int most) {
    if (left.isEmpty()) {
      return "";
    }
    return left.size()
        + (left.size() == 1 ? " pair of nets is a differential pair" : " pairs of nets are differential pairs")
        + " to KiCad by the names alone, and not "
        + done
        + (left.size() == 1 ? " as one: " : " as such: ")
        + String.join(", ", left.stream().limit(most).map(p -> said(p, names)).toList())
        + (left.size() > most ? " and " + (left.size() - most) + " more" : "");
  }

  /** "SRXP00 and SRXN00". */
  public static String said(Pair p, Map<Integer, String> names) {
    return names.get(p.p()) + " and " + names.get(p.n());
  }
}
