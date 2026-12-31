package to.etc.rr;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pair;
import to.etc.rr.plan.Diagnosis;
import to.etc.rr.plan.PairNets;
import to.etc.rr.viz.PairPicture;

/**
 * Where the trouble of a differential pair is that could not be laid (T102), for the one who lays it by hand: the place, the
 * pads, what may be done about it, and a picture. {@code net}: the net the pair was routed as, by name ("" if it was not).
 * {@code pads}: the names of its pads, those the reason names first. {@code layer} (-1: none), {@code x}, {@code y}: the gap with no
 * room for it that tells most ({@link #worst}), or the middle of the pads that cannot be brought together (NaN: no place known). {@code said}: the whole reason, as in
 * {@link RoutingResult#pairsFailed}. {@code picture}: an SVG, or null if it could not be drawn.
 */
public record PairTrouble(
    Pair pair, String net, List<String> pads, int layer, double x, double y, String said, String advice, String picture) {

  /**
   * The gap of {@code o} that tells most: one too narrow for it even when empty, else one that traces lie on, else the first; one
   * beside its own pads only where there is no other of the kind. Null where it has none.
   */
  public static Diagnosis.Tight worst(Diagnosis.Open o) {
    Diagnosis.Tight best = null;
    int most = -1;
    for (Diagnosis.Tight t : o.tight()) {
      boolean own = t.a() != null && t.a().net() == o.net() || t.b() != null && t.b().net() == o.net();
      int tells = (own ? 0 : 3) + (t.narrow() ? 2 : t.wires().isEmpty() ? 0 : 1);
      if (tells > most) {
        most = tells;
        best = t;
      }
    }
    return best;
  }

  /** The trouble of {@code p} in {@code first}, the routing of the pairs alone. {@code reason}: why it was not laid, in words. */
  static PairTrouble of(Board board, RoutingResult first, Pair p, Map<Integer, List<String>> padNames, String reason, String said) {
    PairNets.Laid l = first.pairLaid.get(p.name());
    int wide = l == null ? -1 : l.net();
    List<Diagnosis.Open> open = new ArrayList<>();
    for (Diagnosis.Open o : first.why) {
      if (!o.planePad() && (o.net() == wide && wide >= 0 || o.net() == p.p() || o.net() == p.n())) {
        open.add(o);
      }
    }
    boolean lead = false; // (the pair has its way, and one of its two traces does not get from there to a pad of its own)
    if (open.isEmpty()) {
      for (Diagnosis.Open o : first.why) {
        if (!o.planePad() && o.net() >= 0 && pairOf(first, o.net()) == p) {
          open.add(o);
          lead = true;
        }
      }
      open.sort(java.util.Comparator.comparing((Diagnosis.Open o) -> o.tight().isEmpty())); // (one with a place first)
    }
    Set<String> names = new LinkedHashSet<>();
    List<Pad> named = new ArrayList<>();
    List<Pad> all = new ArrayList<>();
    for (Pad q : board.pads) {
      if ((q.netId == p.p() || q.netId == p.n()) && !q.isVia && q.boneOf < 0) {
        all.add(q);
        if (names(reason, q.name)) {
          named.add(q);
          names.add(q.name);
        }
      }
    }
    names.addAll(padNames.getOrDefault(p.p(), List.of()));
    names.addAll(padNames.getOrDefault(p.n(), List.of()));
    int layer = -1;
    double x = Double.NaN;
    double y = Double.NaN;
    for (Diagnosis.Open o : open) {
      if (!o.tight().isEmpty()) {
        Diagnosis.Tight t = worst(o);
        layer = t.layer();
        x = t.x();
        y = t.y();
        break;
      } else if (o.layer() >= 0) {
        layer = o.layer();
        x = o.x();
        y = o.y();
        break;
      }
    }
    if (Double.isNaN(x)) {
      List<Pad> of = named.isEmpty() ? all : named;
      double sx = 0.0;
      double sy = 0.0;
      for (Pad q : of) {
        sx += q.centre()[0];
        sy += q.centre()[1];
      }
      if (!of.isEmpty()) {
        x = sx / of.size();
        y = sy / of.size();
      }
    }
    String picture = null;
    try {
      picture = Double.isNaN(x) ? null : PairPicture.draw(board, first, p, wide, all, named, open, lead, reason, layer, x, y);
    } catch (RuntimeException | LinkageError e) { // (a picture that cannot be drawn must not cost the routing)
      picture = null;
      synchronized (System.err) {
        System.err.println("the picture of " + p.name() + ", which was not laid, could not be drawn:");
        e.printStackTrace();
      }
    }
    return new PairTrouble(
        p, wide < 0 ? "" : first.board.netNames.getOrDefault(wide, ""), List.copyOf(names), layer, x, y, said, (oneLayer(board, p) + advice(first, p, wide, lead ? List.of() : open, named)).trim(), picture);
  }

  /** Whether {@code text} names the pad {@code name}, as a word of its own ("U1-A1" is not in "U1-A14"). */
  static boolean names(String text, String name) {
    for (int i = text.indexOf(name); i >= 0; i = text.indexOf(name, i + 1)) {
      int end = i + name.length();
      if ((i == 0 || !Character.isLetterOrDigit(text.charAt(i - 1))) && (end == text.length() || !Character.isLetterOrDigit(text.charAt(end)))) {
        return true;
      }
    }
    return false;
  }

  /**
   * What a rule of the board has to do with it: the one layer it leaves to the pair ({@code Rules.netClosed}), where there are more for
   * traces. Such a pair cannot go round what is in its way by a via, which a pair that starts deep under a chip mostly needs (T67). ""
   * if no rule does so.
   */
  static String oneLayer(Board board, Pair p) {
    List<String> left = new ArrayList<>();
    boolean closed = false;
    for (int l = 0; l < board.layers.size(); l++) {
      if (board.traces(l, p.p()) && board.traces(l, p.n())) {
        left.add(board.layers.get(l));
      } else {
        closed |= board.traces(l);
      }
    }
    return closed && left.size() == 1
        ? "A rule of the board keeps this pair on " + left.get(0) + ", so it cannot get past what is in its way there by a via: allow it another layer, or lay it by hand. "
        : "";
  }

  /** What the user can do about it, in a sentence or two. */
  private static String advice(RoutingResult first, Pair p, int wide, List<Diagnosis.Open> open, List<Pad> named) {
    Set<String> others = new LinkedHashSet<>();
    int narrow = 0;
    int tight = 0;
    for (Diagnosis.Open o : open) {
      for (Diagnosis.Tight t : o.tight()) {
        tight++;
        narrow += t.narrow() ? 1 : 0;
      }
      for (Diagnosis.Blocker b : o.blockers()) {
        if (b.kind() == Diagnosis.Kind.WIRE && b.net() != wide && b.net() != p.p() && b.net() != p.n()) {
          Pair q = pairOf(first, b.net());
          if (q != null && q.name().equals(p.name())) {
            continue; // (its own trace to its pads)
          }
          others.add(q == null ? first.board.netNames.getOrDefault(b.net(), String.valueOf(b.net())) : q.name());
        }
      }
    }
    String then = " Lay it by hand, lock it, and route again.";
    if (open.isEmpty()) {
      return (named.size() >= 2 ? "Its two traces cannot start or end side by side there: bring those pads together, or lay the pair by hand up to them." : "")
          + (named.size() >= 2 ? " Lock what you laid and route again." : then.trim());
    }
    List<String> few = new ArrayList<>(others).subList(0, Math.min(3, others.size()));
    String by = String.join(", ", few) + (others.size() > few.size() ? " and others" : "");
    if (narrow > 0) {
      return (narrow == tight ? tight == 1 ? "The gap on its way is" : "The gaps on its way are" : narrow == 1 ? "One of the gaps on its way is" : narrow + " of the gaps on its way are")
          + " too narrow for the pair even when empty: move the parts there apart, or allow a narrower pair there (a rule area)."
          + (narrow < tight && !few.isEmpty() ? " The others are taken by " + by + "." : "") + then;
    }
    if (!others.isEmpty()) {
      return "The way is taken by " + by
          + ": lay this pair by hand first, lock it, and the router lays the others round it.";
    }
    return then.trim();
  }

  /**
   * The pair that {@code net} is of: one of its two nets, the net it was routed as, or one made for its traces from there to its
   * pads ({@code PairNets.join}: the side's name with "(to a)" or "(to b)" after it); null if none.
   */
  public static Pair pairOf(RoutingResult first, int net) {
    String name = first.board.netNames.getOrDefault(net, "");
    String side = name.endsWith(" (to a)") || name.endsWith(" (to b)") ? name.substring(0, name.length() - " (to a)".length()) : null;
    for (Pair q : first.board.pairs) {
      PairNets.Laid l = first.pairLaid.get(q.name());
      if (net >= 0 && (q.p() == net || q.n() == net || l != null && l.net() == net)
          || side != null && (side.equals(first.board.netNames.get(q.p())) || side.equals(first.board.netNames.get(q.n())))) {
        return q;
      }
    }
    return null;
  }
}
