package to.etc.rr.topo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import to.etc.rr.util.IntList;

/**
 * Topological state: ordered wires per gate, corner counts per triangle.
 */
public final class TopoState {
  public final PlanarMap map;

  /** Per edge, wire ids ordered from endpoint u to endpoint v. */
  public List<IntList> gateOrder;

  /**
   * Per triangle, the count of wires cutting off each local corner: {@code corner[3*t+k]}.
   */
  public int[] corner;

  /** Per edge, the number of wires on it (the size of {@code gateOrder.get(e)}). */
  public int[] count;

  public Map<Integer, List<Step>> wirePath = new LinkedHashMap<>();

  /**
   * Capacity in units of the base pitch, un-floored: width / pitch + 1. A base-width wire weighs 1,
   * a wider one 1 + extra width / pitch, so "load + weight &lt;= cap" is the floor(w / (t + s)) + 1
   * rule of 6.3 for uniform wires and stays correct for mixed widths. It is an estimate; DRC
   * feedback may lower it, so the working copy lives here.
   *
   * <p>Where local rules make a net narrower than its class (a neck), a wire puts on a gate what
   * its trace takes there, not its whole weight: {@link #on}.
   */
  public double[] cap;

  public double[] load;
  public Map<Integer, Double> weight = new HashMap<>();

  /**
   * Wires of one net side by side on a gate are one trace there: they take the room of one.
   * The net of each wire (-1: of no net; kept when the wire is taken out), and the wires of each
   * net that are in.
   */
  public Map<Integer, Integer> net = new HashMap<>();

  public Map<Integer, Set<Integer>> byNet = new HashMap<>();

  public double[] hist;

  /** Counts the times a wire has come or gone: what was worked out from the wires holds while it stands. */
  public long epoch;

  /** Per gate: {@code epoch} when a wire last came or went there. */
  public long[] stamp;

  /** Caches other modules attach to the state, each by its name. */
  public final Map<String, Object> attached = new LinkedHashMap<>();

  /**
   * Notes of what changes to the map did to the state ({@code Sites.journal}). null until
   * asked for: only then are notes kept.
   */
  public List<Sites.Note> journal;

  /** With {@link PlanarMap#TRACK}: wires put in since they were last checked. */
  public Set<Integer> fresh = new HashSet<>();

  public TopoState(PlanarMap planarMap) {
    this.map = planarMap;
    int ne = planarMap.numEdges;
    int nt = planarMap.numTriangles;
    gateOrder = new ArrayList<>(ne);
    for (int e = 0; e < ne; e++) {
      gateOrder.add(new IntList(2));
    }
    corner = new int[3 * nt];
    count = new int[ne];
    cap = new double[ne];
    for (int e = 0; e < ne; e++) {
      cap[e] = capOf(e);
    }
    load = new double[ne];
    hist = new double[ne];
    stamp = new long[ne];
  }

  private TopoState(PlanarMap planarMap, boolean empty) {
    this.map = planarMap;
  }

  /**
   * A fully independent copy, bound to {@code mapCopy} (a {@link PlanarMap#copy} of this state's
   * map). Caches ({@link #attached}) are not copied.
   */
  public TopoState copy(PlanarMap mapCopy) {
    TopoState s = new TopoState(mapCopy, true);
    s.gateOrder = new ArrayList<>(gateOrder.size());
    for (IntList row : gateOrder) {
      s.gateOrder.add(new IntList(row));
    }
    s.corner = corner.clone();
    s.count = count.clone();
    s.wirePath = new LinkedHashMap<>();
    for (var e : wirePath.entrySet()) {
      s.wirePath.put(e.getKey(), new ArrayList<>(e.getValue()));
    }
    s.cap = cap.clone();
    s.load = load.clone();
    s.weight = new HashMap<>(weight);
    s.net = new HashMap<>(net);
    s.byNet = new HashMap<>();
    for (var e : byNet.entrySet()) {
      s.byNet.put(e.getKey(), new TreeSet<>(e.getValue()));
    }
    s.hist = hist.clone();
    s.held = held;
    s.epoch = epoch;
    s.stamp = stamp.clone();
    s.journal = journal == null ? null : new ArrayList<>(journal); // (notes are not changed once made)
    return s;
  }

  /**
   * A gate held narrowed: its ends, where its middle is, and the most it may hold. The place because the numbers of gates and vertices are
   * used again: a via put elsewhere may get those of one that went, and its gates are other gaps.
   */
  public record Held(int u, int v, double x, double y, double most) {
    public boolean sameGate(Held h) {
      return u == h.u && v == h.v && x == h.x && y == h.y;
    }

    /** Is gate {@code e} of the map, as it is now, this one? */
    public boolean is(PlanarMap pmap, int e) {
      return u == pmap.edgeV[2 * e] && v == pmap.edgeV[2 * e + 1] && x == pmap.edgeMid[2 * e] && y == pmap.edgeMid[2 * e + 1];
    }
  }

  /**
   * The gates the repair holds narrowed, by number (null: none), {@code Context.holdNarrowed}. Never changed once set, only replaced:
   * copies share it. {@link Sites#setCapacity} gives a gate no more than this while it is the same gate.
   */
  public Map<Integer, Held> held;

  private double capOf(int e) {
    return map.edgeKind[e] == PlanarMap.WALL_EDGE ? 0.0 : map.capacity(e, map.edgeWidth[e]);
  }

  /**
   * Brings every table up to the map's present size (the map has gained room for via sites; it
   * never shrinks). New gates and triangles start empty.
   */
  public void resize() {
    int first = gateOrder.size();
    int edges = map.numEdges - first;
    int tris = map.numTriangles - corner.length / 3;
    if (edges > 0) {
      for (int e = 0; e < edges; e++) {
        gateOrder.add(new IntList(2));
      }
      cap = Arrays.copyOf(cap, map.numEdges);
      for (int e = first; e < map.numEdges; e++) {
        cap[e] = capOf(e);
      }
      load = Arrays.copyOf(load, map.numEdges);
      hist = Arrays.copyOf(hist, map.numEdges);
      count = Arrays.copyOf(count, map.numEdges);
      stamp = Arrays.copyOf(stamp, map.numEdges);
    }
    if (tris > 0) {
      corner = Arrays.copyOf(corner, 3 * map.numTriangles);
    }
  }

  public int usage(int edgeId) {
    return gateOrder.get(edgeId).size();
  }

  public int cornerCount(int t, int k) {
    return corner[3 * t + k];
  }

  public int netOf(int wire) {
    return net.getOrDefault(wire, -1);
  }

  /**
   * The load on a gate, from the wires on it: every run of neighbours of one net counts once, as
   * its widest wire. A run at an end of the gate that is a via of its own net counts nothing: there
   * it is the via's copper, inside the room the via keeps clear; of a wide one what does not fit in
   * that room counts ({@link #besideOwnVia}). A wide wire beside a corner of a pad
   * it ends on keeps its extra width from the gate's other side only ({@link #spared}).
   */
  public double tally(int edgeId) {
    IntList row = gateOrder.get(edgeId);
    List<Double> runs = new ArrayList<>();
    int last = -1;
    for (int i = 0; i < row.size(); i++) {
      int w = row.get(i);
      int n = netOf(w);
      if (n < 0 || n != last) {
        runs.add(0.0);
      }
      runs.set(runs.size() - 1, Math.max(runs.get(runs.size() - 1), map.on(edgeId, weight.get(w), n)));
      last = n;
    }
    Map<Integer, Site> vias = map.siteOfVertex;
    if (!vias.isEmpty() && !runs.isEmpty()) {
      int u = map.edgeU(edgeId);
      int v = map.edgeVv(edgeId);
      Site sv = vias.get(v);
      Site su = vias.get(u);
      boolean atV = sv != null && sv.net >= 0 && sv.net == netOf(row.at(-1));
      boolean atU = su != null && su.net >= 0 && su.net == netOf(row.get(0)) && !(atV && runs.size() == 1);
      if (atV) {
        runs.set(runs.size() - 1, besideOwnVia(map, edgeId, runs.get(runs.size() - 1), Sites.keepOf(map, sv)));
      }
      if (atU) {
        runs.set(0, besideOwnVia(map, edgeId, runs.get(0), Sites.keepOf(map, su)));
      }
    }
    if (!runs.isEmpty()) {
      double u = spared(edgeId, row.get(0), map.edgeU(edgeId));
      if (u > 0.0) {
        runs.set(0, Math.max(0.0, runs.get(0) - u));
      }
      double v = spared(edgeId, row.at(-1), map.edgeVv(edgeId));
      if (v > 0.0) {
        runs.set(runs.size() - 1, Math.max(0.0, runs.get(runs.size() - 1) - v));
      }
    }
    double sum = 0.0;
    for (double r : runs) {
      sum += r;
    }
    return sum;
  }

  /**
   * What a run that puts {@code on} on a gate counts beside a via of its own net at the gate's end, whose keep-off is
   * {@code keep}. The run may lie on the via as far as its middle, so it needs nothing of the gate beyond the room the via
   * keeps clear, as long as it fits in that: a wide wire keeps the half of its extra width from what is on its other side
   * there too. Counted as nothing a via was put in between a wide trace of its net and a plane's via, where the trace, on
   * the far side of the new via, had no way left (T110: the mainboard's SD_3V3 at C1603, 2027-01-01).
   */
  static double besideOwnVia(PlanarMap map, int edgeId, double on, double keep) {
    return on > 1.0 ? Math.max(0.0, 1.0 + (on - 1.0) / 2.0 - (map.capacity(edgeId, keep) - map.capacity(edgeId, 0.0))) : 0.0;
  }

  /**
   * By how much gate e of {@code load} is over {@code cap} with a wire of {@code net} that puts {@code on} on it at place
   * {@code p} of its {@code n}, where that lies against a via of the net and not against a wire of it ({@code ride}: the
   * places beside the net's copper, {@link #beside}); 0 where it has room or is at no such place.
   */
  static double overAtOwnVia(PlanarMap map, int e, int p, int n, long ride, int net, double on, double load, double cap) {
    double over = 0.0;
    for (int end = 0; end < 2; end++) {
      if (p != (end == 0 ? 0 : n) || n > 0 && (ride >> (end == 0 ? 1 : n - 1) & 1L) != 0L) {
        continue;
      }
      Site at = map.siteOfVertex.get(map.edgeV[2 * e + end]);
      if (at == null || at.net != net || net < 0) {
        continue;
      }
      double left = besideOwnVia(map, e, on, Sites.keepOf(map, at));
      if (left > 0.0) {
        over = Math.max(over, load + left - cap);
      }
    }
    return over;
  }

  /**
   * What wire {@code w}, the outermost on its side of the gate, needs less of it because the gate's
   * end {@code v} is a corner of a pad the wire ends on. The map's copper is grown for a trace of
   * the base width; a wider one keeps the half of its extra width besides from every corner, but
   * not from its own pad's ({@code Relax.keep}: it is not held away from them). Counted in full it
   * closed gaps that had room (T106: three pairs fit between two rows of pins, and the third was
   * refused because the second ended on the pins at the gap's edge). A trace of the base width is
   * spared nothing. At a via of its net the whole run counts nothing ({@link #tally}).
   */
  double spared(int edgeId, int w, int v) {
    double full = weight.getOrDefault(w, 1.0);
    if (full <= 1.0 || map.edgeKind[edgeId] != PlanarMap.GATE) {
      return 0.0;
    }
    return spared(map.on(edgeId, full, netOf(w)), endsAt(w, v));
  }

  /** {@link #spared(int, int, int)} for a wire that puts {@code on} on the gate; {@code own}: the corner is its own pad's. */
  static double spared(double on, boolean own) {
    return own && on > 1.0 ? (on - 1.0) / 2.0 : 0.0;
  }

  /** Whether vertex {@code v} is a corner of a pad of the board that the wire starts or ends on. */
  private boolean endsAt(int w, int v) {
    List<Step> path = wirePath.get(w);
    return path != null
        && !path.isEmpty()
        && (map.cornerOf(map.edgeOwner[path.get(0).edge()], v)
            || map.cornerOf(map.edgeOwner[path.get(path.size() - 1).edge()], v));
  }

  /** Whether the wire at place {@code i} of the gate is an outermost one that is spared something there. */
  private boolean sparedAt(int edgeId, IntList row, int i) {
    return i == 0 && !row.isEmpty() && spared(edgeId, row.get(0), map.edgeU(edgeId)) > 0.0
        || i == row.size() - 1 && i >= 0 && spared(edgeId, row.at(-1), map.edgeVv(edgeId)) > 0.0;
  }

  /**
   * What the first {@code cnt} wires of an edge, counted from its end {@code a}, will put on a gate from that corner to a new
   * via of {@code net} ({@link #tally} of that gate, which carries exactly the wires that cut the corner): a run of one net
   * counts once, one of the via's net beside the via, or of the net of the via that stands at the corner beside that, only
   * what does not fit in the via's keep-off ({@link #besideOwnVia}; {@code keep}: the new via's).
   * -1: they are all of {@code net} and so is the corner's copper, so the gate is never over capacity ({@link #ownGap}).
   */
  public double tallyCut(int edgeId, int a, int cnt, int net, double keep) {
    IntList row = gateOrder.get(edgeId);
    int n = row.size();
    boolean fromU = a == map.edgeU(edgeId);
    Site at = map.siteOfVertex.get(a);
    int own = at == null ? -1 : at.net;
    double sum = 0.0;
    double run = 0.0;
    double less = 0.0;
    int last = -1;
    boolean first = true;
    boolean mine = net >= 0 && map.vertexNets()[a] == net;
    for (int i = 0; i < Math.min(cnt, n); i++) {
      int w = row.get(fromU ? i : n - 1 - i);
      int its = netOf(w);
      if (i > 0 && (its < 0 || its != last)) {
        sum += first && own >= 0 && own == last ? besideOwnVia(map, edgeId, run, Sites.keepOf(map, at)) : first ? Math.max(0.0, run - less) : run;
        first = false;
        run = 0.0;
      }
      run = Math.max(run, map.on(edgeId, weight.get(w), its));
      if (i == 0) {
        less = spared(edgeId, w, a);
      }
      last = its;
      mine &= its == net;
    }
    if (mine) {
      return -1.0;
    }
    // (the run beside the via)
    if (net >= 0 && last == net) {
      double left = besideOwnVia(map, edgeId, run, keep);
      sum += first ? Math.max(0.0, left - less) : left;
    } else if (first && own >= 0 && own == last) {
      sum += besideOwnVia(map, edgeId, run, Sites.keepOf(map, at));
    } else {
      sum += first ? Math.max(0.0, run - less) : run;
    }
    return sum;
  }

  /**
   * Gate -> the places on it that are beside copper of {@code net} (bit p set): a wire put in at
   * place p has a wire of the net as its neighbour, or lies against a via of the net.
   */
  public Map<Integer, Long> beside(int netId) {
    Map<Integer, Long> places = new LinkedHashMap<>();
    for (int w : byNet.getOrDefault(netId, Set.of())) {
      for (Step s : wirePath.get(w)) {
        int p = gateOrder.get(s.edge()).index(w);
        places.merge(s.edge(), 3L << p, (a, b) -> a | b);
      }
    }
    for (Site site : map.sites.values()) {
      if (site.net == netId) {
        for (int e : site.spokes) {
          for (int end = 0; end < 2; end++) {
            int v = map.edgeV[2 * e + end];
            if (site.hasVertex(v)) {
              long bit = 1L << (end == 1 ? gateOrder.get(e).size() : 0);
              places.merge(e, bit, (a, b) -> a | b);
            }
          }
        }
      }
    }
    return places;
  }

  /** Whether every wire on the gate is of {@code net} (so too if there is none). */
  private boolean only(int edgeId, int net) {
    IntList row = gateOrder.get(edgeId);
    for (int i = 0; i < row.size(); i++) {
      if (netOf(row.get(i)) != net) {
        return false;
      }
    }
    return true;
  }

  /**
   * Whether the gate lies between two pads of one net and holds wires of that net only ({@code
   * PlanarMap.gapNet}): they keep no clearance from either side, so they have room however wide
   * they are.
   */
  private boolean ownGap(int edgeId) {
    if (load[edgeId] <= cap[edgeId] + 1e-9) {
      return false; // (not asked: it is not over)
    }
    int net = map.gapNet(edgeId);
    return net >= 0 && only(edgeId, net);
  }

  /**
   * Whether the edge is a pad's own edge with nothing on it but wires of one net: they all end in
   * (or go on through) the pad's copper, and the load counts the wires of a net there as one, so a
   * pad edge lets its net's traces leave the pad however wide they are, and however many (a power
   * net's pad joined by several of its connections; the user's T1: MPU_3V3 at C1602-2 and J1603
   * stayed over-full in every round of every variant while one wire alone was let through).
   */
  private boolean ownPadEdge(int edgeId) {
    if (map.edgeKind[edgeId] != PlanarMap.TERMINAL) {
      return false;
    }
    IntList row = gateOrder.get(edgeId);
    return row.size() <= 1 || only(edgeId, netOf(row.get(0)));
  }

  /** Whole base-width wires by which the gate is over capacity. */
  public int overflow(int edgeId) {
    if (ownPadEdge(edgeId)) {
      return 0; // a pad edge always lets its net's traces leave its own pad, however wide
    }
    if (ownGap(edgeId)) {
      return 0;
    }
    return Math.max(0, (int) Math.ceil(load[edgeId] - cap[edgeId] - 1e-9));
  }

  public List<Integer> overflowedGates() {
    List<Integer> out = new ArrayList<>();
    for (int e = 0; e < load.length; e++) {
      if (load[e] > cap[e] + 1e-9
          && !ownPadEdge(e)
          && !ownGap(e)) {
        out.add(e);
      }
    }
    return out;
  }

  /** What a wire of weight {@code w} and of {@code net} puts on the edge ({@link PlanarMap#on}). */
  public double on(int edgeId, double w, int net) {
    return map.on(edgeId, w, net);
  }

  /** Whether one more wire of this weight and net fits on the edge. */
  public boolean fits(int edgeId, double w, int net) {
    if (map.edgeKind[edgeId] == PlanarMap.TERMINAL
        && (gateOrder.get(edgeId).isEmpty() || (net >= 0 && only(edgeId, net)))) {
      return true; // its pad's edge, with nothing there but wires of the net (ownPadEdge)
    }
    if (net >= 0 && map.gapNet(edgeId) == net && only(edgeId, net)) {
      return true; // between two pads of its net, with nothing there but wires of the net
    }
    return load[edgeId] + map.on(edgeId, w, net) <= cap[edgeId] + 1e-9;
  }

  /** No further base-width wire fits (after adding {@code extra} load). */
  public boolean full(int edgeId, double extra) {
    return cap[edgeId] - load[edgeId] - extra < 1.0 - 1e-9;
  }

  public boolean full(int edgeId) {
    return full(edgeId, 0.0);
  }

  public void insert(int wireId, List<Step> steps) {
    insert(wireId, steps, 1.0, null);
  }

  /**
   * {@code netId} null: the net this wire had when it was last in (or none). A path that crosses a gate twice
   * or names a place a gate does not have (it was worked out on another state than this) is refused, and
   * nothing is changed (review 3, C12).
   */
  public void insert(int wireId, List<Step> steps, double w, Integer netId) {
    if (wirePath.containsKey(wireId)) {
      throw new IllegalArgumentException("wire " + wireId + " already exists");
    }
    Set<Integer> gates = new HashSet<>();
    for (Step s : steps) {
      if (!gates.add(s.edge())) {
        throw new IllegalArgumentException("a path must never cross the same gate twice");
      }
      if (s.slot() < 0 || s.slot() > gateOrder.get(s.edge()).size()) {
        throw new IllegalArgumentException(
            "wire " + wireId + ": place " + s.slot() + " on edge " + s.edge() + ", which holds " + gateOrder.get(s.edge()).size());
      }
    }
    if (PlanarMap.TRACK) {
      fresh.add(wireId);
    }
    epoch++;
    if (netId != null) {
      net.put(wireId, netId);
    }
    weight.put(wireId, w);
    int mine = netOf(wireId);
    if (mine >= 0) {
      byNet.computeIfAbsent(mine, k -> new TreeSet<>()).add(wireId);
    }
    wirePath.put(wireId, new ArrayList<>(steps)); // (first: a gate's tally asks where its wires end)
    // Slots come from one pre-insertion snapshot; gates are distinct, so the inserts are
    // independent of each other.
    Map<Integer, Site> vias = map.siteOfVertex;
    for (Step s : steps) {
      int edgeId = s.edge();
      int slot = s.slot();
      IntList row = gateOrder.get(edgeId);
      // (the wire it takes the place of beside a corner: what that was spared there it is no longer)
      boolean wasSpared = slot == 0 && sparedAt(edgeId, row, 0) || slot == row.size() && sparedAt(edgeId, row, slot - 1);
      row.insert(slot, wireId);
      map.roomGoneAt(edgeId);
      map.roomGone(s.tri());
      stamp[edgeId] = epoch;
      // Its two neighbours: beside one of its own net it joins that run; between two of one net it
      // splits theirs in two (`remove` has the converse); at a via, the via decides.
      int a = slot > 0 ? netOf(row.get(slot - 1)) : -1;
      int b = slot + 1 < row.size() ? netOf(row.get(slot + 1)) : -1;
      if ((mine >= 0 && (a == mine || b == mine))
          || (a >= 0 && a == b)
          || (!vias.isEmpty()
              && (vias.containsKey(map.edgeU(edgeId)) || vias.containsKey(map.edgeVv(edgeId))))
          || wasSpared
          || sparedAt(edgeId, row, slot)) {
        load[edgeId] = tally(edgeId);
      } else {
        load[edgeId] += map.on(edgeId, w, mine);
      }
      count[edgeId]++;
      if (s.tri() >= 0) {
        corner[3 * s.tri() + s.corner()]++;
      }
    }
  }

  /**
   * What is wrong with the state, or null: every wire's steps run through the triangles between
   * their gates, and every gate holds exactly the wires whose paths cross it. (A check for tests
   * and for {@code -Dwe.check=true}; it walks everything.)
   */
  public String inconsistency() {
    for (int w : wirePath.keySet()) {
      String wrong = inconsistency(w);
      if (wrong != null) {
        return wrong;
      }
    }
    return gatesWrong();
  }

  /** What is wrong with wire {@code w}'s path against the map and the gates, or null. */
  public String inconsistency(int w) {
    List<Step> steps = wirePath.get(w);
    if (steps == null) {
      return "wire " + w + " has no path";
    }
    for (int k = 0; k < steps.size(); k++) {
      Step s = steps.get(k);
      if (s.edge() >= 0 && s.edge() < gateOrder.size() && gateOrder.get(s.edge()).indexOf(w) < 0) {
        return "wire " + w + " step " + k + ": edge " + s.edge() + " does not hold it";
      }
    }
    String wrong = pathWrong(steps);
    return wrong == null ? null : "wire " + w + " " + wrong;
  }

  /**
   * What is wrong with {@code steps} as a path on the map, or null: each step's triangle has the
   * edge crossed before it and its own.
   */
  public String pathWrong(List<Step> steps) {
    for (int k = 0; k < steps.size(); k++) {
      Step s = steps.get(k);
      if (s.edge() < 0 || s.edge() >= map.numEdges) {
        return "step " + k + ": no edge " + s.edge();
      }
      if (k == 0) {
        continue;
      }
      int t = s.tri();
      if (t < 0 || t >= map.numTriangles) {
        return "step " + k + ": no triangle " + t;
      }
      int before = steps.get(k - 1).edge();
      boolean in = false;
      boolean out = false;
      for (int i = 0; i < 3; i++) {
        in |= map.triE[3 * t + i] == before;
        out |= map.triE[3 * t + i] == s.edge();
      }
      if (!in || !out) {
        return "step " + k + ": triangle " + t + " lacks edge " + (in ? s.edge() : before);
      }
    }
    return null;
  }

  private String gatesWrong() {
    for (int e = 0; e < gateOrder.size(); e++) {
      IntList row = gateOrder.get(e);
      for (int i = 0; i < row.size(); i++) {
        List<Step> steps = wirePath.get(row.get(i));
        boolean found = false;
        if (steps != null) {
          for (Step s : steps) {
            found |= s.edge() == e;
          }
        }
        if (!found) {
          return "edge " + e + " holds wire " + row.get(i) + " whose path does not cross it";
        }
      }
    }
    return null;
  }

  public void remove(int wireId) {
    epoch++;
    int mine = netOf(wireId);
    Set<Integer> mates = byNet.get(mine);
    if (mates != null) {
      mates.remove(wireId);
    }
    double w = weight.get(wireId);
    Map<Integer, Site> vias = map.siteOfVertex;
    List<Step> path = wirePath.get(wireId);
    boolean[] spared = new boolean[path.size()]; // (while its path and its weight are still known)
    for (int k = 0; k < spared.length; k++) {
      IntList row = gateOrder.get(path.get(k).edge());
      spared[k] = w > 1.0 && sparedAt(path.get(k).edge(), row, row.index(wireId));
    }
    wirePath.remove(wireId);
    int k = 0;
    for (Step s : path) {
      boolean wasSpared = spared[k++];
      int edgeId = s.edge();
      IntList row = gateOrder.get(edgeId);
      int i = row.index(wireId);
      row.removeAt(i);
      map.roomGoneAt(edgeId);
      map.roomGone(s.tri());
      stamp[edgeId] = epoch;
      // Its two neighbours now meet. Only if one of them is of its net, or they are of one net
      // themselves, or the gate is at a via, is there a run to count again.
      int a = i > 0 ? netOf(row.get(i - 1)) : -1;
      int b = i < row.size() ? netOf(row.get(i)) : -1;
      if (row.isEmpty()) {
        load[edgeId] = 0.0;
      } else if ((mine >= 0 && (a == mine || b == mine))
          || (a >= 0 && a == b)
          || (!vias.isEmpty()
              && (vias.containsKey(map.edgeU(edgeId)) || vias.containsKey(map.edgeVv(edgeId))))
          || wasSpared
          || i == 0 && sparedAt(edgeId, row, 0)
          || i == row.size() && sparedAt(edgeId, row, i - 1)) {
        load[edgeId] = tally(edgeId);
      } else {
        load[edgeId] -= map.on(edgeId, w, mine);
      }
      count[edgeId]--;
      if (s.tri() >= 0) {
        corner[3 * s.tri() + s.corner()]--;
      }
    }
    weight.remove(wireId);
  }

  /** What {@link #snapshot} takes and {@link #restore} puts back. */
  public record Snapshot(
      List<int[]> order,
      int[] corner,
      Map<Integer, List<Step>> paths,
      double[] load,
      Map<Integer, Double> weight,
      Map<Integer, Integer> nets) {}

  public Snapshot snapshot() {
    // The nets go too: a snapshot is also restored elsewhere (a raced variant's parent, a routing
    // gone on from), whose state has never seen these wires.
    List<int[]> order = new ArrayList<>(gateOrder.size());
    for (IntList row : gateOrder) {
      order.add(row.toArray());
    }
    Map<Integer, List<Step>> paths = new LinkedHashMap<>();
    Map<Integer, Integer> nets = new LinkedHashMap<>();
    for (var e : wirePath.entrySet()) {
      paths.put(e.getKey(), List.copyOf(e.getValue()));
      Integer n = net.get(e.getKey());
      if (n != null) {
        nets.put(e.getKey(), n);
      }
    }
    return new Snapshot(order, corner.clone(), paths, load.clone(), new HashMap<>(weight), nets);
  }

  public void restore(Snapshot snap) {
    map.roomGoneEverywhere();
    net.putAll(snap.nets());
    epoch++;
    stamp = new long[snap.order().size()];
    Arrays.fill(stamp, epoch);
    load = snap.load().clone();
    weight = new HashMap<>(snap.weight());
    count = new int[snap.order().size()];
    gateOrder = new ArrayList<>(snap.order().size());
    for (int e = 0; e < snap.order().size(); e++) {
      int[] row = snap.order().get(e);
      gateOrder.add(IntList.of(row));
      count[e] = row.length;
    }
    corner = snap.corner().clone();
    wirePath = new LinkedHashMap<>();
    for (var e : snap.paths().entrySet()) {
      wirePath.put(e.getKey(), new ArrayList<>(e.getValue()));
    }
    byNet = new HashMap<>();
    for (int w : wirePath.keySet()) {
      int n = netOf(w);
      if (n >= 0) {
        byNet.computeIfAbsent(n, k -> new TreeSet<>()).add(w);
      }
    }
  }

  public boolean checkInvariants() {
    return invariantErrors(1).isEmpty();
  }

  /**
   * The invariant: around every corner the two adjacent edges agree on the nested wires, and every
   * wire on an edge cuts one of its two end corners.
   */
  public List<String> invariantErrors(int limit) {
    List<String> errors = new ArrayList<>();
    PlanarMap m = map;
    for (int t = 0; t < m.numTriangles; t++) {
      for (int k = 0; k < 3; k++) {
        int a = m.triE[3 * t + (k + 1) % 3];
        int b = m.triE[3 * t + (k + 2) % 3];
        int v = m.triV[3 * t + k];
        int c = corner[3 * t + k];
        if (!near(a, v, c).equals(near(b, v, c))) {
          errors.add("triangle " + t + " corner " + k + ": edges " + a + " and " + b + " disagree");
        }
        int opposite = m.triE[3 * t + k];
        if (usage(opposite) != corner[3 * t + (k + 1) % 3] + corner[3 * t + (k + 2) % 3]) {
          errors.add("triangle " + t + ": usage of edge " + opposite + " != corner counts at its ends");
        }
        if (errors.size() >= limit) {
          return errors;
        }
      }
    }
    return errors;
  }

  public List<String> invariantErrors() {
    return invariantErrors(20);
  }

  /**
   * The first {@code cnt} wires of an edge, counted from its end {@code cornerV}.
   */
  public List<Integer> near(int edgeId, int cornerV, int cnt) {
    IntList order = gateOrder.get(edgeId);
    List<Integer> out = new ArrayList<>();
    int n = order.size();
    int take = Math.max(0, Math.min(cnt, n));
    if (cornerV == map.edgeU(edgeId)) {
      for (int i = 0; i < take; i++) {
        out.add(order.get(i));
      }
    } else {
      for (int i = 0; i < take; i++) {
        out.add(order.get(n - 1 - i));
      }
    }
    return out;
  }
}
