package to.etc.rr;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pair;
import to.etc.rr.board.Pour;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;
import to.etc.rr.plan.Fanout;
import to.etc.rr.plan.Planes;
import to.etc.rr.plan.Stitch;
import to.etc.rr.plan.Thin;
import to.etc.rr.realize.LastCheck;

/**
 * T4 ({@code we.planes.mainVias}, the default since 2026-12-25): as many vias as its width asks where a main path of a wide net goes into a
 * plane or changes layer, when the board is finished.
 *
 * <p>{@link Stitch} does that while the board is drawn, but it needs copper to put them in, and the ends of the wide traces
 * are narrow then. Asked again after {@link Widen} there is copper. Only on the main paths ({@link Thin#main}): a pull-up
 * needs no second via. Nothing moves; vias are added where they fit.
 *
 * <p>Checked as a whole ({@link LastCheck}): an added via that breaks a rule is taken out, and one in a plane it parts.
 */
public final class MainVias {
  private MainVias() {}

  /** On unless {@code -Dwe.planes.mainVias=false}. */
  public static final boolean ON = !"false".equals(System.getProperty("we.planes.mainVias"));

  /** {@code r}, the routing of {@code given} (the board as read), with the vias; {@code r} itself where none is added. */
  static RoutingResult apply(Board given, RoutingResult r) {
    long t0 = System.nanoTime();
    LastTry.Drawn was =
        new LastTry.Drawn(r.board, r.polylines, r.wireNet, r.wireLayer, r.wireCap, r.wireWidth, r.widthNet, r.vias, r.teardrops);
    List<Stitch.Place> places = new ArrayList<>();
    String[] said = {""};
    LastTry.Drawn is = added(given, was, places, said);
    double took = (System.nanoTime() - t0) / 1e9;
    System.err.println(String.format(Locale.ROOT, "main vias: %.1f s", took));
    r.stats.mainVias = said[0]; // (the statistics are shared by every result made of this one)
    warn(r, places);
    if (is == was) {
      return r;
    }
    RoutingResult res = r.redrawn(is.board(), r.polylines, r.wireNet, r.wireLayer, is.vias(), r.teardrops);
    res.wireCap = r.wireCap;
    res.wireWidth = r.wireWidth;
    res.widthNet = r.widthNet;
    res.wirePads = r.wirePads;
    res.stats.vias = is.vias().size();
    res.stats.timeTotal += took;
    if (Router.PLANES) {
      Map<Integer, Double> caps = new LinkedHashMap<>(r.wireCap);
      caps.putAll(r.wireWidth);
      res.planes = List.copyOf(Planes.count(given, res.board, r.polylines, r.wireNet, r.wireLayer, caps));
    }
    return res;
  }

  /** {@code r} with the vias, checked; {@code r} itself where none is added. */
  public static LastTry.Drawn added(Board given, LastTry.Drawn r) {
    return added(given, r, new ArrayList<>(), new String[1]);
  }

  /**
   * The same; every place looked at is put into {@code places}, with the vias that stayed ({@link Stitch.Place#kept}), and
   * what was done into {@code said[0]} ("" for nothing).
   */
  public static LastTry.Drawn added(Board given, LastTry.Drawn r, List<Stitch.Place> places, String[] said) {
    said[0] = "";
    Board full = r.board().shallowCopy();
    Rules rules = r.board().rules;
    if (rules.local()) { // (without the narrowing the router made: the traces have their widths by now)
      full.rules = rules.copy();
      full.rules.locals = rules.locals.copy();
      full.rules.locals.ends.clear();
      full.rules.locals.necks.clear();
    }
    int next = 0;
    Set<Integer> in = new HashSet<>();
    for (Pad p : full.pads) {
      in.add(p.padId);
    }
    full.pads = new ArrayList<>(full.pads);
    for (Pad v : r.vias()) {
      if (in.add(v.padId)) {
        full.pads.add(v);
      }
    }
    for (int p : in) {
      next = Math.max(next, p + 1);
    }
    Map<Integer, Double> widths = new LinkedHashMap<>();
    Map<Integer, List<double[]>> lines = new LinkedHashMap<>();
    Map<Integer, Map<Integer, Boolean>> main = Thin.main(given, Thin.pieces(r, r.board()), r.vias());
    for (Pair p : given.pairs) {
      for (Pad v : r.vias()) {
        if (v.netId == p.p() || v.netId == p.n()) {
          main.remove(v.padId);
        }
      }
    }
    List<Fanout.Shape> shapes = new ArrayList<>();
    for (var e : r.polylines().entrySet()) {
      int w = e.getKey();
      Integer layer = r.wireLayer().get(w);
      Integer net = r.wireNet().get(w);
      if (layer == null || net == null || e.getValue().size() < 2) {
        continue;
      }
      lines.put(w, e.getValue());
      Double own = r.wireWidth().get(w);
      double cap = r.wireCap().getOrDefault(w, Double.POSITIVE_INFINITY);
      if (own != null) {
        widths.put(w, own);
      } else {
        // (the least it has anywhere: it may be cut where areas begin)
        double least = Double.POSITIVE_INFINITY;
        for (double[] p : e.getValue()) {
          least = Math.min(least, rules.cappedIn(r.widthNet().getOrDefault(w, net), layer, rules.local() ? rules.maskAt(p[0], p[1], layer) : 0L, cap));
        }
        widths.put(w, least);
      }
      for (List<double[]> poly : r.teardrops().getOrDefault(w, List.of())) {
        if (poly.size() >= 5) {
          shapes.add(new Fanout.Shape(Geo.buffer(Geo.polygon(poly.subList(0, 5)), 0.0), net, layer));
        }
      }
    }
    Stitch.Result st = Stitch.stitch(full, lines, r.wireNet(), r.wireLayer(), widths, main, shapes, r.vias(), next);
    if (!st.said().isEmpty()) {
      System.err.println("main vias: " + st.said());
    }
    List<Pad> more = new ArrayList<>(st.vias());
    if (more.isEmpty()) {
      places.addAll(st.places());
      said[0] = st.said();
      return r;
    }
    List<LastCheck.Fault> had = LastCheck.faults(given, r);
    Map<Integer, Integer> open = LastCheck.open(given, r);
    List<Pour> pours = new ArrayList<>(given.pours);
    pours.addAll(given.loosePours);
    while (!more.isEmpty()) {
      LastTry.Drawn t = with(r, more);
      Set<Pad> out = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
      List<LastCheck.Fault> fresh = LastCheck.fresh(had, LastCheck.faults(given, t));
      for (LastCheck.Fault f : fresh) {
        System.err.println("main vias: broken by one: " + f.said(given));
        for (Pad v : more) { // (the nearest of its nets)
          if ((v.netId == f.a() || v.netId == f.b()) && Geo.hypot(v.centre()[0] - f.at()[0], v.centre()[1] - f.at()[1]) < 2.0 * v.radius + rules.widestAny()) {
            out.add(v);
          }
        }
      }
      for (int net : LastCheck.parted(open, LastCheck.open(given, t))) {
        System.err.println("main vias: parted by them: the plane of " + given.netNames.getOrDefault(net, "net " + net));
        for (Pad v : more) {
          if (v.netId != net && pours.stream().anyMatch(p -> p.net() == net && p.outline().contains(Geo.point(v.centre()[0], v.centre()[1])))) {
            out.add(v);
          }
        }
      }
      if (out.isEmpty()) {
        System.err.println("main vias: " + more.size() + " added");
        return told(places, said, st, fresh.isEmpty() ? more : List.of(), fresh.isEmpty() ? t : r);
      }
      more.removeIf(out::contains);
    }
    return told(places, said, st, List.of(), r);
  }

  /** {@code drawn}, with the places and the sentence of {@code st} told as they are with {@code stay} of its vias kept. */
  private static LastTry.Drawn told(List<Stitch.Place> places, String[] said, Stitch.Result st, List<Pad> stay, LastTry.Drawn drawn) {
    for (Stitch.Place p : st.places()) {
      places.add(p.kept(stay));
    }
    int out = st.vias().size() - stay.size();
    said[0] = st.said() + (out == 0 ? "" : "; " + out + " of the vias taken out again: they broke a rule or parted a plane");
    return drawn;
  }

  /** The most pads named for a place, and the most things in its way. */
  private static final int NAMED = 4;

  /**
   * The places of {@code places} left with fewer vias than their width asks, each as a remark of the topic "viasShort"
   * on {@code r} (for the report's warning and the notes), and the report's line for them all ({@link
   * RoutingResult.Stats#viasShort}). A remark of that topic that {@code r} has at one of {@code places} is replaced: the
   * place was counted anew.
   */
  static void warn(RoutingResult r, List<Stitch.Place> places) {
    List<RoutingResult.Remark> remarks = new ArrayList<>();
    for (RoutingResult.Remark m : r.stats.remarks) {
      if (!m.topic().equals("viasShort") || places.stream().noneMatch(p -> Geo.hypot(p.x() - m.x(), p.y() - m.y()) < 1e-6)) {
        remarks.add(m);
      }
    }
    for (Stitch.Place p : places) {
      if (p.got() < p.want()) {
        remarks.add(remark(r.board, p));
      }
    }
    r.stats.remarks = List.copyOf(remarks);
    count(r.stats);
  }

  /** The report's line for the places left short, from the remarks {@code stats} has of them. */
  static void count(RoutingResult.Stats stats) {
    long n = stats.remarks.stream().filter(m -> m.topic().equals("viasShort")).count();
    stats.viasShort =
        n == 0
            ? ""
            : n + (n == 1 ? " place has" : " places have") + " fewer vias than the width of " + (n == 1 ? "its" : "their")
                + " trace asks: add vias by hand, or give the place more room and route again";
  }

  /** The remark on a place left short. */
  static RoutingResult.Remark remark(Board board, Stitch.Place p) {
    String net = board.netNames.getOrDefault(p.net(), "net " + p.net());
    Map<Integer, Pad> byId = new java.util.HashMap<>();
    for (Pad q : board.pads) {
      byId.put(q.padId, q);
    }
    List<String> names = new ArrayList<>();
    List<Integer> pads = new ArrayList<>();
    for (int id : p.pads()) {
      Pad q = byId.get(id);
      if (q != null && q.name != null && !q.name.isEmpty()) {
        pads.add(id);
        names.add(q.name);
      }
    }
    String at = "(" + to.etc.rr.util.Num.fixed(p.x(), 2) + ", " + to.etc.rr.util.Num.fixed(p.y(), 2) + ")"; // (the board's own coordinates, as the other notes have them)
    String where =
        names.isEmpty()
            ? ""
            : " at " + String.join(", ", names.subList(0, Math.min(NAMED, names.size()))) + (names.size() > NAMED ? " and " + (names.size() - NAMED) + " more" : "");
    List<String> by = new ArrayList<>();
    for (Stitch.InWay w : p.ways()) {
      String s = w.what().said(board.netNames) + (w.layer() >= 0 && w.layer() < board.layers.size() ? " on " + board.layers.get(w.layer()) : "");
      if (by.size() < NAMED && !by.contains(s)) {
        by.add(s);
      }
    }
    String why =
        (p.taken() > 0 ? p.taken() + " more fitted and " + (p.taken() == 1 ? "was" : "were") + " taken out again (a rule broken or a plane parted); " : "")
            + (!p.inCopper()
                ? "its own copper has no place for another there"
                : by.isEmpty() ? "no room beside it" : "no room beside it (" + String.join(", ", by) + ")");
    String title =
        net + where + " " + at + ": " + p.got() + (p.got() == 1 ? " via" : " vias") + " where "
            + (Double.isInfinite(p.width()) ? "its planes ask " : "its " + to.etc.rr.util.Num.g(p.width()) + " mm width asks ") + p.want() + "; " + why;
    return new RoutingResult.Remark(
        "viasShort",
        "warning",
        net,
        pads,
        List.of(),
        p.x(),
        p.y(),
        title,
        title + ". The change of layer here carries less than the trace does. Add vias by hand, or give the place more room and route again");
  }

  private static LastTry.Drawn with(LastTry.Drawn r, List<Pad> more) {
    Board board = r.board().shallowCopy();
    board.pads = new ArrayList<>(board.pads);
    board.pads.addAll(more);
    List<Pad> vias = new ArrayList<>(r.vias());
    vias.addAll(more);
    return new LastTry.Drawn(
        board, r.polylines(), r.wireNet(), r.wireLayer(), r.wireCap(), r.wireWidth(), r.widthNet(), vias, r.teardrops());
  }
}
