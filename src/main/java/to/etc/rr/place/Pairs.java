package to.etc.rr.place;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import to.etc.rr.board.Pair;
import to.etc.rr.io.KicadParts;
import to.etc.rr.io.KicadParts.PadAt;
import to.etc.rr.io.KicadParts.Part;
import to.etc.rr.io.PairNames;

/**
 * The differential pairs of a placement: those the router knows by their names ({@link Pair#named}), and
 * those {@code --pair-names} names of the others that KiCad sees ({@link PairNames}).
 */
public final class Pairs {
  /** The two nets of a pair. */
  record Two(String p, String n) {}

  /** Only the pairs the router knows by their names. */
  static final Pairs KNOWN = new Pairs(List.of(), new PairNames(List.of(), List.of(), List.of()), Map.of());

  private final List<Two> more;
  private final PairNames chosen;
  private final Map<Integer, String> names;

  private Pairs(List<Two> more, PairNames chosen, Map<Integer, String> names) {
    this.more = more;
    this.chosen = chosen;
    this.names = names;
  }

  /** With those of the board that {@code patterns} names; a supply is no pair's net ({@code +15}, {@code -15}). */
  static Pairs of(KicadParts board, String patterns) {
    Set<String> nets = new LinkedHashSet<>();
    for (Part p : board.parts) {
      for (PadAt a : p.at()) {
        if (!a.net().isEmpty() && !board.power.contains(a.net())) {
          nets.add(a.net());
        }
      }
    }
    Map<Integer, String> names = numbered(nets);
    PairNames c = PairNames.of(patterns, PairNames.others(names, Pair.named(names)), names);
    return new Pairs(c.taken().stream().map(p -> new Two(names.get(p.p()), names.get(p.n()))).toList(), c, names);
  }

  /** The pairs of which both nets are among these. */
  List<Two> among(Collection<String> nets) {
    Map<Integer, String> n = numbered(nets);
    List<Two> out = new ArrayList<>();
    for (Pair k : Pair.named(n)) {
      out.add(new Two(n.get(k.p()), n.get(k.n())));
    }
    for (Two t : more) {
      if (nets.contains(t.p()) && nets.contains(t.n())) {
        out.add(t);
      }
    }
    return out;
  }

  /** What is to be told of the names; {@code all}: every pair passed over by its name, else the first few. */
  List<String> told(boolean all) {
    List<String> out = new ArrayList<>();
    if (!chosen.taken().isEmpty()) {
      out.add("pairs, named: " + chosen.taken().size() + " ("
              + String.join(", ", chosen.taken().stream().map(p -> PairNames.said(p, names)).toList()) + ")");
    }
    for (String p : chosen.none()) {
      out.add("note: no two signal nets that KiCad pairs by name, and the router does not already, are named " + p);
    }
    String left = chosen.leftLine(names, "placed", all ? Integer.MAX_VALUE : 8);
    if (!left.isEmpty()) {
      out.add(left + " (--pair-names names those that are)");
    }
    return out;
  }

  private static Map<Integer, String> numbered(Collection<String> nets) {
    Map<Integer, String> out = new LinkedHashMap<>();
    for (String n : nets) {
      out.put(out.size(), n);
    }
    return out;
  }
}
