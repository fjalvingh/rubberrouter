package to.etc.rr.io;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import to.etc.rr.util.Num;

/**
 * KiCad's custom design rules (a {@code .kicad_dru} file): the rules as written, and the part of
 * their condition language the router understands.
 *
 * <p>A rule is {@code (rule "name" (layer ...) (condition "...") (constraint kind (min v) (opt v)
 * (max v)) (severity ...))}. {@code clearance} and {@code track_width} are kept to item by item and
 * place by place ({@code board.Locals}); {@code edge_clearance}, {@code hole_clearance}, {@code
 * hole_to_hole}, {@code hole_size}, {@code annular_width} and {@code via_diameter} set the one value
 * the router has for each ({@code io.Limits}); {@code diff_pair_gap} and {@code skew} are read for the
 * differential pairs ({@code board.Pair}); the others are left to KiCad's own check, and said so. A
 * value needs its unit, as KiCad reads it: without one the constraint does nothing.
 *
 * <p>The conditions understood are {@code &&}, {@code ||}, {@code !} and brackets over
 * {@code A}/{@code B}{@code .intersectsArea('name')}, {@code .enclosedByArea}, {@code
 * .intersectsCourtyard('ref')} (also its Front and Back forms, and the older {@code inside...}
 * names), {@code .hasNetclass('class')}, {@code .memberOfFootprint('ref')} (its pads), {@code
 * .inDiffPair('name')}, {@code AB.isCoupledDiffPair()}, {@code .isPlated()}, {@code .isMicroVia()},
 * {@code .isBlindBuriedVia()}, and comparisons {@code ==}/{@code !=} of {@code .Type}, {@code
 * .NetClass}, {@code .NetName} and {@code .Layer} with a string (wildcards {@code *} and {@code ?},
 * case ignored). Any other function or comparison is {@link Unknown}: neither true nor false, so that
 * a clearance is kept wherever the rule may hold.
 */
public final class Dru {
  private Dru() {}

  /** The constraint that forbids kinds of copper; what it forbids is in {@link Rule#flags}. */
  static final String DISALLOW = "disallow";

  /**
   * One rule as written: its layers (null: every one), condition ("" for none) and constraints.
   * {@code flags}: the words a constraint has besides its values, each as {@code kind word} ({@code
   * skew within_diff_pairs}).
   */
  public record Rule(
      String name,
      List<String> layers,
      String condition,
      Map<String, Limits> constraints,
      String severity,
      List<String> unitless,
      List<String> flags) {}

  /** The constraint on the angle between two joined pieces of track: in degrees, with or without the unit. */
  static final String ANGLE = "track_angle";

  /** Constraints whose value is a number of things: it has no unit, and KiCad takes it so. */
  private static final Set<String> COUNTS = Set.of("min_resolved_spokes", "via_count");

  /** A constraint's values in mm, those of {@link #ANGLE} in degrees (NaN: not given). */
  public record Limits(double min, double opt, double max) {}

  /** The rules of a {@code .kicad_dru} text, in file order. */
  public static List<Rule> parse(String text) {
    StringBuilder kept = new StringBuilder("(dru\n");
    for (String line : text.split("\n", -1)) {
      if (!line.strip().startsWith("#")) {
        kept.append(line).append('\n');
      }
    }
    kept.append(")\n");
    List<Object> root = Dsn.parseSexpr(kept.toString());
    List<Rule> out = new ArrayList<>();
    for (Object o : root.subList(1, root.size())) {
      if (!(o instanceof List<?> l) || l.isEmpty() || !"rule".equals(l.get(0))) {
        continue;
      }
      List<Object> item = Dsn.asList(l);
      String name = item.size() > 1 && item.get(1) instanceof String s ? s : "";
      List<String> layers = null;
      String condition = "";
      String severity = "";
      Map<String, Limits> constraints = new LinkedHashMap<>();
      List<String> unitless = new ArrayList<>();
      List<String> flags = new ArrayList<>();
      for (Object x : item.subList(Math.min(2, item.size()), item.size())) {
        if (!(x instanceof List<?> xl) || xl.isEmpty()) {
          continue;
        }
        List<Object> node = Dsn.asList(xl);
        String head = Dsn.str(node.get(0));
        switch (head) {
          case "layer" -> {
            layers = new ArrayList<>();
            for (Object v : node.subList(1, node.size())) {
              if (v instanceof String s) {
                layers.add(s);
              }
            }
          }
          case "condition" -> condition = node.size() > 1 ? Dsn.str(node.get(1)) : "";
          case "severity" -> severity = node.size() > 1 ? Dsn.str(node.get(1)) : "";
          case "constraint" -> {
            if (node.size() < 2) {
              break;
            }
            String kind = Dsn.str(node.get(1));
            double[] v = {Double.NaN, Double.NaN, Double.NaN};
            for (Object y : node.subList(2, node.size())) {
              if (y instanceof List<?> yl && yl.size() > 1) {
                int at =
                    switch (Dsn.str(yl.get(0))) {
                      case "min" -> 0;
                      case "opt" -> 1;
                      case "max" -> 2;
                      default -> -1;
                    };
                if (at >= 0) {
                  double mm = kind.equals(ANGLE) ? degrees(Dsn.str(yl.get(1))) : millimetres(Dsn.str(yl.get(1)));
                  if (Double.isNaN(mm) && !COUNTS.contains(kind)) {
                    unitless.add(kind + " " + yl.get(0) + " " + yl.get(1));
                  }
                  v[at] = mm;
                }
              } else if (y instanceof List<?> yl
                  && yl.size() == 1
                  && yl.get(0) instanceof String word) {
                flags.add(kind + " " + word);
              } else if (kind.equals(DISALLOW)) {
                flags.add(kind + " " + Dsn.str(y)); // (what it forbids: bare words)
              }
            }
            constraints.put(kind, new Limits(v[0], v[1], v[2]));
          }
          default -> {}
        }
      }
      out.add(new Rule(name, layers, condition, constraints, severity, unitless, flags));
    }
    return out;
  }

  /** "90" or "90deg" in degrees; NaN for anything else. */
  private static double degrees(String text) {
    String t = text.strip();
    try {
      return Double.parseDouble(t.endsWith("deg") ? t.substring(0, t.length() - 3).strip() : t);
    } catch (NumberFormatException e) {
      return Double.NaN;
    }
  }

  /** A length with its unit in mm; NaN without a unit (KiCad then ignores it) or not a length. */
  static double millimetres(String text) {
    String t = text.strip().toLowerCase(Locale.ROOT);
    String[][] units = {{"mm", "1"}, {"um", "0.001"}, {"mil", "0.0254"}, {"in", "25.4"}};
    for (String[] u : units) {
      if (t.endsWith(u[0])) {
        String number = t.substring(0, t.length() - u[0].length()).strip();
        try {
          return Num.parse(number) * Double.parseDouble(u[1]);
        } catch (RuntimeException e) {
          return Double.NaN;
        }
      }
    }
    return Double.NaN;
  }

  // -- conditions ------------------------------------------------------------------------

  /** A parsed condition. */
  public sealed interface Expr permits And, Or, Not, Call, Compare, Literal, Unknown {}

  public record And(Expr left, Expr right) implements Expr {}

  public record Or(Expr left, Expr right) implements Expr {}

  public record Not(Expr inner) implements Expr {}

  /** {@code A.intersectsArea('name')}: side 'A' or 'B', the function (as written), its argument. */
  public record Call(char side, String function, String argument) implements Expr {}

  /** {@code A.Type == 'Track'}: side, property, equal (else not equal), the value. */
  public record Compare(char side, String property, boolean equal, String value) implements Expr {}

  public record Literal(boolean value) implements Expr {}

  /**
   * A part of a condition the router cannot tell: {@code why} says what of it. {@code below} is the width (mm) of
   * {@code A.Width < below}, NaN for anything else ({@link #widthFloor}).
   */
  public record Unknown(String why, double below) implements Expr {
    public Unknown(String why) {
      this(why, Double.NaN);
    }
  }

  /** The functions understood (lower case) -> what they test. */
  public static final Map<String, String> FUNCTIONS =
      Map.ofEntries(
          Map.entry("intersectsarea", "area"),
          Map.entry("insidearea", "area"),
          Map.entry("enclosedbyarea", "enclosed"),
          Map.entry("intersectscourtyard", "courtyard"),
          Map.entry("insidecourtyard", "courtyard"),
          Map.entry("intersectsfrontcourtyard", "front"),
          Map.entry("insidefrontcourtyard", "front"),
          Map.entry("intersectsbackcourtyard", "back"),
          Map.entry("insidebackcourtyard", "back"),
          Map.entry("hasnetclass", "class"),
          Map.entry("memberoffootprint", "member"),
          Map.entry("indiffpair", "pair"),
          Map.entry("iscoupleddiffpair", "coupled"),
          Map.entry("isplated", "plated"),
          Map.entry("ismicrovia", "never"),
          Map.entry("isblindburiedvia", "never"));

  /** The properties understood (lower case). */
  public static final List<String> PROPERTIES = List.of("type", "netclass", "netname", "layer");

  /**
   * The condition {@code text} ("" is always true). Throws IllegalArgumentException, saying what,
   * for one that is no condition at all (KiCad then uses none of the file's rules); a function or a
   * comparison the router does not know is an {@link Unknown} in it ({@link #unknown}).
   */
  public static Expr parseCondition(String text) {
    if (text.isBlank()) {
      return new Literal(true);
    }
    Parser p = new Parser(text);
    Expr e = p.or();
    p.skip();
    if (p.at < text.length()) {
      throw new IllegalArgumentException("not understood from '" + text.substring(p.at) + "'");
    }
    return e;
  }

  /**
   * T123: the width under which a rule of a least track width bites, for a condition that says so itself
   * ({@code A.NetClass == 'Power' && A.Width < 1.6mm} with {@code track_width (min 1.6mm)}: "a track of this class
   * narrower than 1.6 is an error"). The term is one of the condition's top-level {@code &&} parts; NaN if there is
   * none. A track at least that wide is not asked anything by the rule, a narrower one breaks it wherever the rule's
   * least width is not under it: the rule is a least width of the smaller of the two, without the term
   * ({@link #withoutWidthFloor}).
   */
  public static double widthFloor(Expr e) {
    return switch (e) {
      case Unknown u -> u.below();
      case And a -> {
        double l = widthFloor(a.left());
        yield Double.isNaN(l) ? widthFloor(a.right()) : l;
      }
      default -> Double.NaN;
    };
  }

  /** {@code e} with its first top-level {@code A.Width < value} taken as true ({@link #widthFloor}). */
  public static Expr withoutWidthFloor(Expr e) {
    return switch (e) {
      case Unknown u when !Double.isNaN(u.below()) -> new Literal(true);
      case And a when !Double.isNaN(widthFloor(a.left())) -> new And(withoutWidthFloor(a.left()), a.right());
      case And a -> new And(a.left(), withoutWidthFloor(a.right()));
      default -> e;
    };
  }

  /** What of a condition the router cannot tell ("" for nothing). */
  public static String unknown(Expr e) {
    return switch (e) {
      case Unknown u -> u.why();
      case Not n -> unknown(n.inner());
      case And a -> join(unknown(a.left()), unknown(a.right()));
      case Or o -> join(unknown(o.left()), unknown(o.right()));
      default -> "";
    };
  }

  private static String join(String a, String b) {
    return a.isEmpty() || a.equals(b) ? b : b.isEmpty() ? a : a + ", " + b;
  }

  private static final class Parser {
    final String s;
    int at;

    Parser(String s) {
      this.s = s;
    }

    void skip() {
      while (at < s.length() && Character.isWhitespace(s.charAt(at))) {
        at++;
      }
    }

    boolean eat(String token) {
      skip();
      if (s.startsWith(token, at)) {
        at += token.length();
        return true;
      }
      return false;
    }

    Expr or() {
      Expr e = and();
      while (eat("||")) {
        e = new Or(e, and());
      }
      return e;
    }

    Expr and() {
      Expr e = unary();
      while (eat("&&")) {
        e = new And(e, unary());
      }
      return e;
    }

    Expr unary() {
      skip();
      if (s.startsWith("!=", at)) {
        throw new IllegalArgumentException("'!=' without a left side");
      }
      if (eat("!")) {
        return new Not(unary());
      }
      if (eat("(")) {
        Expr e = or();
        if (!eat(")")) {
          throw new IllegalArgumentException("a '(' is not closed");
        }
        return e;
      }
      return term();
    }

    String word() {
      skip();
      int start = at;
      while (at < s.length() && (Character.isLetterOrDigit(s.charAt(at)) || s.charAt(at) == '_')) {
        at++;
      }
      return s.substring(start, at);
    }

    String string() {
      skip();
      if (at >= s.length() || (s.charAt(at) != '\'' && s.charAt(at) != '"')) {
        throw new IllegalArgumentException("a string was expected at '" + s.substring(at) + "'");
      }
      char q = s.charAt(at);
      int end = s.indexOf(q, at + 1);
      if (end < 0) {
        throw new IllegalArgumentException("a string is not closed");
      }
      String v = s.substring(at + 1, end);
      at = end + 1;
      return v;
    }

    /** The next operand of a comparison, passed over: a name, a string, or a number with its unit. */
    void operand() {
      skip();
      if (at < s.length() && (s.charAt(at) == '\'' || s.charAt(at) == '"')) {
        string();
        return;
      }
      int start = at;
      while (at < s.length() && (Character.isLetterOrDigit(s.charAt(at)) || "_.+-".indexOf(s.charAt(at)) >= 0)) {
        at++;
      }
      if (at == start) {
        throw new IllegalArgumentException("a value was expected at '" + s.substring(at) + "'");
      }
    }

    /** One of {@code == != <= >= < >}, or null. */
    String comparison() {
      for (String c : new String[] {"==", "!=", "<=", ">=", "<", ">"}) {
        if (eat(c)) {
          return c;
        }
      }
      return null;
    }

    Expr term() {
      String first = word();
      if (first.equalsIgnoreCase("true") || first.equalsIgnoreCase("false")) {
        return new Literal(first.equalsIgnoreCase("true"));
      }
      if (first.equals("L")) { // (the layer the rule is asked for)
        if (comparison() == null) {
          throw new IllegalArgumentException("L needs a comparison");
        }
        operand();
        return new Unknown("the variable L is not supported");
      }
      if (!(first.equals("A") || first.equals("B") || first.equals("AB")) || !eat(".")) {
        throw new IllegalArgumentException("not understood: '" + first + "'");
      }
      char side = first.charAt(0);
      String name = word();
      String lower = name.toLowerCase(Locale.ROOT);
      if (eat("(")) {
        List<String> args = new ArrayList<>();
        while (!eat(")")) {
          if (!args.isEmpty() && !eat(",")) {
            throw new IllegalArgumentException(name + "( is not closed");
          }
          args.add(string());
        }
        String what = FUNCTIONS.get(lower);
        boolean bare = what != null && List.of("coupled", "plated", "never").contains(what);
        if (what != null && args.size() != (bare ? 0 : 1)) {
          throw new IllegalArgumentException(name + "( takes " + (bare ? "no argument" : "one argument"));
        }
        if (what == null || (first.equals("AB") && !what.equals("coupled"))) {
          return new Unknown("the function " + name + "() is not supported");
        }
        if (what.equals("member") && args.get(0).startsWith("${")) {
          return new Unknown("the function " + name + "() is not supported for a class of parts");
        }
        return new Call(side, name, bare ? "" : args.get(0));
      }
      String how = comparison();
      if (how == null) {
        throw new IllegalArgumentException(name + " needs a comparison and a value");
      }
      skip();
      boolean text = at < s.length() && (s.charAt(at) == '\'' || s.charAt(at) == '"');
      if (!PROPERTIES.contains(lower) || !text || !(how.equals("==") || how.equals("!="))) {
        int from = at;
        operand();
        if (lower.equals("width") && side == 'A' && how.equals("<") && !text) {
          return new Unknown("the property " + name + " is not supported", millimetres(s.substring(from, at).strip()));
        }
        return new Unknown(
            PROPERTIES.contains(lower)
                ? "the property " + name + " is compared with a string by == or != only"
                : "the property " + name + " is not supported");
      }
      return new Compare(side, name, how.equals("=="), string());
    }
  }

  /**
   * Whether a net of class {@code named} has the class {@code pattern} ({@code hasNetclass}): a net
   * of several classes carries them as one name joined by commas ("Power,Default"), and has each
   * of them.
   */
  public static boolean hasClass(String pattern, String named) {
    if (matches(pattern, named)) {
      return true;
    }
    if (named.indexOf(',') >= 0) {
      for (String part : named.split(",")) {
        if (matches(pattern, part.strip())) {
          return true;
        }
      }
    }
    return false;
  }

  /** {@code value} matches {@code pattern} ({@code *} any run, {@code ?} one character), case ignored. */
  public static boolean matches(String pattern, String value) {
    String p = pattern.toLowerCase(Locale.ROOT);
    String v = value.toLowerCase(Locale.ROOT);
    int pi = 0;
    int vi = 0;
    int star = -1;
    int mark = 0;
    while (vi < v.length()) {
      if (pi < p.length() && (p.charAt(pi) == '?' || p.charAt(pi) == v.charAt(vi))) {
        pi++;
        vi++;
      } else if (pi < p.length() && p.charAt(pi) == '*') {
        star = pi++;
        mark = vi;
      } else if (star >= 0) {
        pi = star + 1;
        vi = ++mark;
      } else {
        return false;
      }
    }
    while (pi < p.length() && p.charAt(pi) == '*') {
      pi++;
    }
    return pi == p.length();
  }
}
