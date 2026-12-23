package to.etc.rr.io;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import to.etc.rr.board.Board;
import to.etc.rr.board.Locals;

/**
 * What a {@code .kicad_dru} asks of the things the router has one value for: the clearance to the
 * board's edge and to holes, the distance between holes, and the size of a net's vias (T48).
 *
 * <p>As for the clearances, the last rule that holds counts, and it takes the place of the project's
 * value, whether it asks more or less (KiCad 10.0.9, asked). Where a rule holds only for some items,
 * in some places or on some layers, or its condition cannot be told, the router keeps the most that
 * may be asked anywhere, and says so.
 */
public final class Limits {
  static final String EDGE = "edge_clearance";
  static final String HOLE = "hole_clearance";
  static final String HOLES = "hole_to_hole";
  static final String DRILL = "hole_size";
  static final String RING = "annular_width";
  static final String VIA = "via_diameter";

  /** The constraints read here. */
  static final Set<String> KINDS = Set.of(EDGE, HOLE, HOLES, DRILL, RING, VIA);

  /** One constraint of a rule: its least and greatest value in mm (NaN: not given). */
  private record Need(String rule, String kind, Locals.Cond cond, Set<Integer> layers, double min, double max) {}

  /**
   * What is asked: the least and the most over everything that was looked at, and the rules that hold
   * for any of it (none: the board's own value).
   */
  public record Asked(double least, double most, Set<String> rules) {
    public boolean varies() {
      return most > least + 1e-9;
    }
  }

  private final Board board;
  private final Locals l;
  private final List<Need> needs = new ArrayList<>();

  /** One net of each kind the conditions tell apart, and no net. */
  private final List<Integer> nets = new ArrayList<>();

  /** What of the rules is not used, for the user. */
  final List<String> problems = new ArrayList<>();

  /** {@code l}: the board's nets and layers as the conditions name them (its areas are filled here). */
  private Limits(Board board, Locals l) {
    this.board = board;
    this.l = l;
  }

  /** The limits the rules set, or null where they set none. */
  static Limits of(Board board, Locals l, List<Dru.Rule> rules, java.util.function.Function<Dru.Expr, Locals.Cond> compile) {
    Limits out = new Limits(board, l);
    for (Dru.Rule r : rules) {
      if (r.severity().equals("ignore") || r.constraints().keySet().stream().noneMatch(KINDS::contains)) {
        continue;
      }
      Locals.Cond cond;
      String unknown;
      try {
        Dru.Expr e = Dru.parseCondition(r.condition());
        unknown = Dru.unknown(e);
        cond = compile.apply(e);
      } catch (to.etc.rr.board.BadInput e) {
        throw e;
      } catch (IllegalArgumentException e) {
        List<String> kinds = new ArrayList<>(r.constraints().keySet());
        kinds.retainAll(KINDS);
        out.problems.add("custom rule '" + r.name() + "' (" + String.join(", ", kinds) + ") is not used: " + e.getMessage());
        continue;
      }
      for (var c : r.constraints().entrySet()) {
        Dru.Limits v = c.getValue();
        if (KINDS.contains(c.getKey()) && !(Double.isNaN(v.min()) && Double.isNaN(v.max()))) {
          out.needs.add(new Need(r.name(), c.getKey(), cond, Kicad.layersOf(r, l), v.min(), v.max()));
          if (!unknown.isEmpty()) {
            out.problems.add(
                "custom rule '" + r.name() + "' (" + c.getKey() + "): " + unknown
                    + "; the router keeps to it wherever it may hold");
          }
        }
      }
    }
    if (out.needs.isEmpty() && out.problems.isEmpty()) {
      return null;
    }
    Map<String, Integer> seen = new LinkedHashMap<>();
    for (int net : board.netNames.keySet()) {
      seen.putIfAbsent(l.signature(board.rules, net), net);
    }
    out.nets.addAll(seen.values());
    out.nets.add(-1);
    return out;
  }

  /** Whether any rule asks this. */
  boolean has(String kind) {
    return needs.stream().anyMatch(n -> n.kind().equals(kind));
  }

  /** An item of a net somewhere on a layer: in none of the areas for certain, perhaps in any. */
  private static Locals.Side somewhere(int net, int kind, int layer) {
    return new Locals.Side(net, kind, layer, 0L, 0L, -1L);
  }

  /**
   * The value of {@code kind} for items of the kinds {@code as} of {@code of} (null: any net) against
   * those of the kinds {@code bs} (null: a constraint on one item alone); {@code base} where no rule
   * holds.
   */
  private Asked ask(String kind, double base, List<Integer> of, int[] as, int[] bs) {
    double least = Double.POSITIVE_INFINITY;
    double most = Double.NEGATIVE_INFINITY;
    Set<String> held = new LinkedHashSet<>();
    List<Need> mine = new ArrayList<>();
    for (Need n : needs) {
      if (n.kind().equals(kind) && !Double.isNaN(n.min())) {
        mine.add(0, n); // (the last first)
      }
    }
    for (int layer = 0; layer < board.layers.size(); layer++) {
      for (int netA : of == null ? nets : of) {
        for (int a : as) {
          Locals.Side one = somewhere(netA, a, layer);
          List<Locals.Side> others = new ArrayList<>();
          if (bs == null) {
            others.add(Locals.NONE);
          } else {
            for (int netB : nets) {
              for (int b : bs) {
                others.add(somewhere(netB, b, layer));
              }
            }
          }
          for (Locals.Side other : others) {
            double end = base;
            for (Need n : mine) {
              if (n.layers() != null && !n.layers().contains(layer)) {
                continue;
              }
              int v = n.cond().eval(l, one, other);
              if (v != 1 && bs != null) {
                int w = n.cond().eval(l, other, one);
                v = w == 1 ? 1 : Math.max(v, w);
              }
              if (v == 0) {
                continue;
              }
              held.add(n.rule());
              if (v == 1) {
                end = n.min();
                break;
              }
              least = Math.min(least, n.min());
              most = Math.max(most, n.min());
            }
            least = Math.min(least, end);
            most = Math.max(most, end);
          }
        }
      }
    }
    return new Asked(least, most, held);
  }

  /** The clearance of traces and vias to the board's edge. */
  public Asked edge(double base) {
    return ask(EDGE, base, null, new int[] {Locals.TRACK, Locals.VIA}, new int[] {Locals.OTHER});
  }

  /** Whether any rule asks a clearance to the board's edge. */
  public boolean hasEdge() {
    return has(EDGE);
  }

  /** What copper keeps from a via's hole. */
  Asked viaHole(double base) {
    return ask(HOLE, base, null, new int[] {Locals.VIA}, new int[] {Locals.TRACK, Locals.VIA, Locals.PAD, Locals.OTHER});
  }

  /** What traces and vias keep from a pad's hole. */
  Asked padHole(double base) {
    return ask(HOLE, base, null, new int[] {Locals.PAD}, new int[] {Locals.TRACK, Locals.VIA});
  }

  /** The distance between a via's hole and another. */
  Asked holes(double base) {
    return ask(HOLES, base, null, new int[] {Locals.VIA}, new int[] {Locals.VIA, Locals.PAD});
  }

  /** The least value of {@code kind} (the drill, the ring, the diameter) of the vias of {@code net}. */
  Asked via(String kind, int net, double base) {
    return ask(kind, base, List.of(net), new int[] {Locals.VIA}, null);
  }

  /** The rules whose greatest value a via of {@code net} of this size is over. */
  Set<String> over(int net, double diameter, double drill) {
    Set<String> out = new LinkedHashSet<>();
    for (String kind : List.of(DRILL, RING, VIA)) {
      double size = kind.equals(DRILL) ? drill : kind.equals(VIA) ? diameter : (diameter - drill) / 2.0;
      for (int layer = 0; layer < board.layers.size(); layer++) {
        for (int i = needs.size() - 1; i >= 0; i--) {
          Need n = needs.get(i);
          if (!n.kind().equals(kind) || (n.layers() != null && !n.layers().contains(layer))) {
            continue;
          }
          int v = n.cond().eval(l, somewhere(net, Locals.VIA, layer), Locals.NONE);
          if (v != 0 && !Double.isNaN(n.max()) && size > n.max() + 1e-9) {
            out.add("'" + n.rule() + "' (" + kind + ")");
          }
          if (v == 1) {
            break;
          }
        }
      }
    }
    return out;
  }
}
