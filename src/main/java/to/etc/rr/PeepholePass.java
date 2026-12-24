package to.etc.rr;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import to.etc.rr.board.Board;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pair;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;
import to.etc.rr.plan.Options;
import to.etc.rr.plan.Planes;
import to.etc.rr.realize.LastCheck;
import to.etc.rr.realize.Peephole;
import to.etc.rr.realize.Relax;
import to.etc.rr.realize.Teardrop;

/**
 * The finished routing tidied ({@link Peephole}; {@code -Dwe.tidy}): the last thing done to a
 * result, after every stage, on all of its copper at once.
 *
 * <p>The traces of the differential pairs stay as they are, wire by wire, with their teardrops:
 * their lengths were made equal. Every other trace is given to the pass and comes back as the runs
 * it made of them, under wire numbers of their own; their teardrops are made again, as the routing
 * makes them (none for the stub of a dog-bone or of a plane's via, none for a trace held to a width).
 */
public final class PeepholePass {
  private PeepholePass() {}

  /** How often the pass is made again without what broke a rule or parted a plane, before it is given up. */
  static final int AGAIN = 3;

  /**
   * {@code r}, the routing of {@code given} (the board as read), tidied, and what came of it checked
   * ({@link LastCheck}: the pass keeps to the rules by its own measure, this is another). Where a rule
   * is broken that was not before, the pass is made again with the nets there left as they were; where
   * a net's plane is parted, with every run left on its layer, and then with the nets that may have
   * done it left alone. {@code r} itself where that does not help.
   */
  static RoutingResult apply(Board given, RoutingResult r, Options options) {
    return guarded(given, r, (leave, hops) -> tidied(given, r, options, leave, hops));
  }

  /**
   * The pass on the nets {@code nets} only, after it was made on the whole routing ({@link LastTry}: they have
   * traces it has not seen). What was said of the other nets' vias on pads stands.
   */
  static RoutingResult only(Board given, RoutingResult r, Options options, Set<Integer> nets) {
    Set<Integer> others = new HashSet<>(r.wireNet.values());
    for (Pad v : r.vias) {
      others.add(v.netId);
    }
    others.removeAll(nets);
    Set<String> names = new HashSet<>();
    nets.forEach(n -> names.add(r.board.netNames.getOrDefault(n, "net " + n)));
    List<RoutingResult.Remark> said = r.stats.remarks;
    r.stats.remarks = List.of();
    r.stats.viasOnPads = "";
    RoutingResult res =
        guarded(
            given,
            r,
            (leave, hops) -> {
              Set<Integer> not = new HashSet<>(others);
              not.addAll(leave);
              return tidied(given, r, options, not, hops);
            });
    List<RoutingResult.Remark> all = new ArrayList<>();
    for (RoutingResult.Remark m : said) {
      if (!m.topic().equals("viaOnPad") || !names.contains(m.net())) {
        all.add(m);
      }
    }
    for (RoutingResult.Remark m : res.stats.remarks) {
      if (names.contains(m.net())) {
        all.add(m);
      }
    }
    res.stats.remarks = List.copyOf(all);
    return res;
  }

  /** One pass: the nets to leave as they are, and whether a run may be laid on another layer. */
  interface Pass {
    RoutingResult make(Set<Integer> leave, boolean hops);
  }

  static RoutingResult guarded(Board given, RoutingResult r, Pass pass) {
    List<LastCheck.Fault> had = LastCheck.faults(given, r);
    Map<Integer, Integer> open = LastCheck.open(given, r);
    int vias = r.stats.vias; // (the statistics are shared by every result made of this one)
    double copper = r.stats.copper;
    List<RoutingResult.Remark> remarks = r.stats.remarks;
    String onPads = r.stats.viasOnPads;
    Set<Integer> leave = new java.util.TreeSet<>();
    boolean hops = true;
    for (int i = 0; i <= AGAIN; i++) {
      RoutingResult t = pass.make(leave, hops);
      List<LastCheck.Fault> fresh = LastCheck.fresh(had, LastCheck.faults(given, t));
      Set<Integer> parted = LastCheck.parted(open, LastCheck.open(given, t));
      if (fresh.isEmpty() && parted.isEmpty()) {
        return t;
      }
      for (LastCheck.Fault f : fresh) {
        System.err.println("tidy: broken by the pass: " + f.said(given));
        leave.add(f.a());
        if (f.b() >= 0) {
          leave.add(f.b());
        }
      }
      if (!parted.isEmpty()) {
        System.err.println("tidy: parted by the pass: the plane of " + String.join(", ", parted.stream().map(n -> given.netNames.getOrDefault(n, "net " + n)).toList()));
        if (!hops) {
          leave.addAll(in(given, r, parted));
        }
        hops = false;
      }
      r.stats.vias = vias;
      r.stats.copper = copper;
      r.stats.remarks = remarks;
      r.stats.viasOnPads = onPads;
    }
    System.err.println("tidy: WARNING: the routing is left as it was, the pass breaks a rule or parts a plane each time");
    warn(r, onPads(r));
    return r;
  }

  /** The nets with a trace where a pour of {@code nets} is, on its layer, and those nets themselves. */
  private static Set<Integer> in(Board given, RoutingResult r, Set<Integer> nets) {
    Set<Integer> out = new HashSet<>(nets);
    List<to.etc.rr.board.Pour> pours = new ArrayList<>(given.pours);
    pours.addAll(given.loosePours);
    for (var e : r.polylines.entrySet()) {
      Integer layer = r.wireLayer.get(e.getKey());
      Integer net = r.wireNet.get(e.getKey());
      if (layer == null || net == null || e.getValue().size() < 2 || out.contains(net)) {
        continue;
      }
      for (var p : pours) {
        if (nets.contains(p.net()) && p.layer() == layer && p.outline().intersects(Geo.line(e.getValue()))) {
          out.add(net);
          break;
        }
      }
    }
    return out;
  }

  private static RoutingResult tidied(Board given, RoutingResult r, Options options, Set<Integer> leave, boolean hops) {
    long t0 = System.nanoTime();
    Board work = r.board;
    Rules rules = work.rules;
    Set<Integer> not = new HashSet<>(leave);
    for (Pair p : given.pairs) {
      not.add(p.p());
      not.add(p.n());
    }
    // (the wires that stay: a pair's, and one with no layer or no length, which the pass cannot take)
    Set<Integer> stay = new HashSet<>();
    List<Peephole.Trace> traces = new ArrayList<>();
    for (var e : r.polylines.entrySet()) {
      int w = e.getKey();
      Integer net = r.wireNet.get(w);
      Integer layer = r.wireLayer.get(w);
      if (net == null || layer == null || e.getValue().size() < 2) {
        stay.add(w);
        continue;
      }
      if (not.contains(net)) {
        stay.add(w);
      }
      traces.add(trace(r, rules, w, net, layer, e.getValue()));
    }
    // The board the pass works on: the pads themselves, and the vias it is given apart. What else
    // the routing has among its pads (what stands for a ball: a dog-bone's stub, the end of a way
    // out; a via it ended up not using) is drawn as a trace or not at all: no trace ends on it, but
    // the routing kept every other net clear of it, and so does the pass. The teardrops of the
    // wires that stay are copper to keep clear of too.
    Set<Integer> used = new HashSet<>();
    for (Pad v : r.vias) {
      used.add(v.padId);
    }
    Board bare = work.shallowCopy();
    bare.pads = new ArrayList<>();
    bare.obstacles = new ArrayList<>(work.obstacles);
    for (Pad p : work.pads) {
      if (!p.isVia && p.boneOf < 0) {
        bare.pads.add(p);
      } else if (!p.isVia || !used.contains(p.padId)) {
        Obstacle o = new Obstacle(p.shape, p.netId, p.layers);
        o.clearance = p.clearance;
        bare.obstacles.add(o);
      }
    }
    for (int w : stay) {
      Integer layer = r.wireLayer.get(w);
      for (List<double[]> poly : layer == null ? List.<List<double[]>>of() : r.teardrops.getOrDefault(w, List.of())) {
        if (poly.size() >= 5) {
          for (var shape : Geo.polygons(Geo.buffer(Geo.polygon(poly.subList(0, 5)), 0.0))) {
            bare.obstacles.add(new Obstacle(shape, r.wireNet.get(w), Set.of(layer)));
          }
        }
      }
    }
    Peephole.Result p = Peephole.tidy(given, bare, traces, r.vias, not, hops);

    // The board after: the vias the routing used as the pass left them, everything else of it as it was.
    Set<Integer> were = used;
    Board out = work.shallowCopy();
    out.pads = new ArrayList<>();
    for (Pad q : work.pads) {
      if (!(q.isVia && were.contains(q.padId))) {
        out.pads.add(q);
      }
    }
    Set<Integer> inBoard = new HashSet<>();
    for (Pad q : work.pads) {
      inBoard.add(q.padId);
    }
    for (Pad v : p.vias()) {
      if (inBoard.contains(v.padId)) { // (a pair's via laid first is copper of the board already, not a pad of it)
        out.pads.add(v);
      }
    }
    Board with = out.shallowCopy(); // (every via a pad, to make the teardrops and to tell a stub)
    with.pads = new ArrayList<>(out.pads);
    for (Pad v : p.vias()) {
      if (!inBoard.contains(v.padId)) {
        with.pads.add(v);
      }
    }

    Map<Integer, List<double[]>> lines = new LinkedHashMap<>();
    Map<Integer, Integer> wireNet = new LinkedHashMap<>();
    Map<Integer, Integer> wireLayer = new LinkedHashMap<>();
    Map<Integer, Double> caps = new LinkedHashMap<>();
    Map<Integer, Double> widths = new LinkedHashMap<>();
    Map<Integer, Integer> widthNet = new LinkedHashMap<>();
    Map<Integer, int[]> wirePads = new LinkedHashMap<>();
    Map<Integer, int[]> ends = new LinkedHashMap<>();
    int next = 0;
    for (int w : r.polylines.keySet()) {
      next = Math.max(next, w + 1);
    }
    for (int w : r.connections.keySet()) {
      next = Math.max(next, w + 1);
    }
    for (var e : r.polylines.entrySet()) {
      int w = e.getKey();
      if (!stay.contains(w)) {
        continue;
      }
      lines.put(w, e.getValue());
      copy(r.wireNet, wireNet, w);
      copy(r.wireLayer, wireLayer, w);
      copy(r.wireCap, caps, w);
      copy(r.wireWidth, widths, w);
      copy(r.widthNet, widthNet, w);
      copy(r.wirePads, wirePads, w);
    }
    double was = 0.0;
    double is = 0.0;
    for (Peephole.Trace t : traces) {
      was += not.contains(t.net()) ? 0.0 : Relax.polylineLength(t.points());
    }
    for (int i = 0; i < p.traces().size(); i++) {
      Peephole.Trace t = p.traces().get(i);
      if (not.contains(t.net())) {
        continue; // (as it was, above)
      }
      is += Relax.polylineLength(t.points());
      if (t.widths() == null) {
        int w = next++;
        lines.put(w, t.points());
        wireNet.put(w, t.net());
        wireLayer.put(w, t.layer());
        boolean capped = t.cap() < Double.POSITIVE_INFINITY;
        if (capped) {
          caps.put(w, t.cap());
        }
        int[] at = p.ends().get(i).clone();
        // (a pad whose middle lies in a keepout is joined at its anchor: that end is on the pad too)
        Map<Integer, double[]> anchors = t.layer() < r.layers.size() ? r.layers.get(t.layer()).pmap.padAnchor : Map.of();
        for (int k = 0; k < 2 && !anchors.isEmpty(); k++) {
          double[] e = t.points().get(k == 0 ? 0 : t.points().size() - 1);
          for (var an : anchors.entrySet()) {
            if (at[k] < 0 && Math.hypot(an.getValue()[0] - e[0], an.getValue()[1] - e[1]) < 1e-6) {
              at[k] = an.getKey();
            }
          }
        }
        if (!capped && !stub(t, at, with)) {
          ends.put(w, at);
        }
        if (at[0] >= 0 && at[1] >= 0) {
          wirePads.put(w, at);
        }
        continue;
      }
      for (int from = 0; from < t.widths().length; ) { // (a wire for each stretch of one width)
        int to = from + 1;
        while (to < t.widths().length && Math.abs(t.widths()[to] - t.widths()[from]) < 1e-9) {
          to++;
        }
        int w = next++;
        lines.put(w, new ArrayList<>(t.points().subList(from, to + 1)));
        wireNet.put(w, t.net());
        wireLayer.put(w, t.layer());
        widths.put(w, t.widths()[from]);
        from = to;
      }
    }
    Map<Integer, List<List<double[]>>> drops = new LinkedHashMap<>();
    if (options.teardrops) {
      for (int l = 0; l < work.layers.size(); l++) {
        Map<Integer, List<double[]>> here = new LinkedHashMap<>();
        Map<Integer, int[]> at = new LinkedHashMap<>();
        for (var e : lines.entrySet()) {
          if (wireLayer.get(e.getKey()) != null && wireLayer.get(e.getKey()) == l) { // (those that stay too: a teardrop keeps clear of them)
            here.put(e.getKey(), e.getValue());
            at.put(e.getKey(), ends.getOrDefault(e.getKey(), new int[] {-1, -1}));
          }
        }
        if (!here.isEmpty()) {
          Map<Integer, double[]> anchors = l < r.layers.size() ? r.layers.get(l).pmap.padAnchor : Map.of();
          drops.putAll(
              Teardrop.teardrops(
                  with, here, wireNet, at, l, options.teardropMaxLength, options.teardropMaxWidth, options.teardropBreathing, anchors));
        }
      }
    }
    for (int w : stay) {
      List<List<double[]>> d = r.teardrops.get(w);
      if (d != null) {
        drops.put(w, d);
      } else {
        drops.remove(w);
      }
    }
    RoutingResult res = r.redrawn(out, lines, wireNet, wireLayer, List.copyOf(p.vias()), drops);
    warn(res, p.onPads());
    res.wireCap = caps;
    res.wireWidth = widths;
    res.widthNet = widthNet;
    res.wirePads = wirePads;
    res.stats.vias = p.vias().size();
    res.stats.copper = Math.max(0.0, res.stats.copper - (was - is));
    if (Router.PLANES) {
      res.planes = List.copyOf(Planes.count(given, out, lines, wireNet, wireLayer, caps));
    }
    double took = (System.nanoTime() - t0) / 1e9;
    res.stats.timeTotal += took;
    for (String s : p.said()) {
      System.err.println("tidy: " + s);
    }
    System.err.println(String.format(Locale.ROOT, "tidy: the pass took %.1f s", took));
    return res;
  }

  /**
   * The vias of {@code r} that stand on a pad of their own net, where the routing was not tidied
   * as a whole: none was tried to be moved.
   */
  static List<Peephole.OnPad> onPads(RoutingResult r) {
    List<Pad> pads = new ArrayList<>();
    for (Pad p : r.board.pads) {
      if (!p.isVia && p.boneOf < 0) {
        pads.add(p);
      }
    }
    return Peephole.onPads(pads, r.vias, r.board.layers.size(), Map.of());
  }

  /**
   * The warning of the vias left on a pad of their own net ({@code left}): legal only where such
   * vias are filled and capped, so each is named, with why it is there, in the report's line
   * ({@link RoutingResult.Stats#viasOnPads}) and in a remark of its own for the notes.
   */
  static void warn(RoutingResult r, List<Peephole.OnPad> left) {
    if (left.isEmpty()) {
      return;
    }
    List<RoutingResult.Remark> remarks = new ArrayList<>(r.stats.remarks);
    for (Peephole.OnPad o : left) {
      String net = r.board.netNames.getOrDefault(o.via().netId, "net " + o.via().netId);
      String pad = o.pad().name == null || o.pad().name.isEmpty() ? "a pad" : o.pad().name;
      double[] c = o.via().centre();
      String at = "(" + to.etc.rr.util.Num.fixed(c[0], 2) + ", " + to.etc.rr.util.Num.fixed(c[1], 2) + ")"; // (the board's own coordinates, as the other notes have them)
      remarks.add(
          new RoutingResult.Remark(
              "viaOnPad",
              "warning",
              net,
              List.of(o.pad().padId),
              List.of(),
              c[0],
              c[1],
              net + ": a via on " + pad + " at " + at + (o.why().isEmpty() ? "" : " (" + o.why() + ")"),
              "A via of " + net + " stands on " + pad + ", a pad of its own net, at " + at
                  + (o.why().isEmpty() ? "" : ". It was not moved off the pad: " + o.why())
                  + ". Solder runs off into a via on a pad unless the via is filled and capped: have the board made so, or move the via by hand"));
    }
    r.stats.remarks = List.copyOf(remarks);
    int n = left.size();
    r.stats.viasOnPads = n + (n == 1 ? " via stands" : " vias stand") + " on a pad of " + (n == 1 ? "its" : "their") + " own net: "
        + (n == 1 ? "it needs" : "they need") + " filling and capping, or moving by hand";
  }

  /** The wire as the pass takes it: as wide as its net is where it lies, held to its cap; or a width a segment where it is drawn otherwise. */
  private static Peephole.Trace trace(RoutingResult r, Rules rules, int w, int net, int layer, List<double[]> pts) {
    double cap = r.wireCap.getOrDefault(w, Double.POSITIVE_INFINITY);
    Double own = r.wireWidth.get(w);
    int as = r.widthNet.getOrDefault(w, net); // (the net it is drawn as)
    if (own == null && as == net) {
      return new Peephole.Trace(net, layer, rules.split(Map.of(0, pts), layer).get(0), cap, null);
    }
    List<double[]> line = own != null ? pts : rules.split(Map.of(0, pts), layer).get(0);
    double[] widths = new double[line.size() - 1];
    for (int k = 0; k + 1 < line.size(); k++) {
      double[] a = line.get(k);
      double[] b = line.get(k + 1);
      long mask = rules.local() ? rules.maskAt((a[0] + b[0]) / 2.0, (a[1] + b[1]) / 2.0, layer) : 0L;
      widths[k] = own != null ? own : rules.cappedIn(as, layer, mask, cap);
    }
    return new Peephole.Trace(net, layer, line, Double.POSITIVE_INFINITY, widths);
  }

  /**
   * Whether {@code t} is the stub of a dog-bone or of a plane's via: one straight piece from a pad
   * to a via ({@code ends}, the two it ends on, among the pads of {@code with}). The routing makes
   * its teardrops before it adds those, so they have none.
   */
  public static boolean stub(Peephole.Trace t, int[] ends, Board with) {
    int vias = 0;
    int pads = 0;
    for (Pad p : with.pads) {
      if (p.padId == ends[0] || p.padId == ends[1]) {
        vias += p.isVia ? 1 : 0;
        pads += p.isVia ? 0 : 1;
      }
    }
    double[] a = t.points().get(0);
    double[] b = t.points().get(t.points().size() - 1);
    double far = Math.hypot(a[0] - b[0], a[1] - b[1]);
    return vias == 1 && pads == 1 && far < 3.0 && Relax.polylineLength(t.points()) < far + 1e-6;
  }

  private static <V> void copy(Map<Integer, V> from, Map<Integer, V> to, int w) {
    V v = from.get(w);
    if (v != null) {
      to.put(w, v);
    }
  }
}
