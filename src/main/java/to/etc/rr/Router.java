package to.etc.rr;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import org.locationtech.jts.geom.Geometry;
import to.etc.rr.board.Board;
import to.etc.rr.board.Component;
import to.etc.rr.board.Locals;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pour;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;
import to.etc.rr.geom.Exits;
import to.etc.rr.geom.Spatial;
import to.etc.rr.io.Kicad;
import to.etc.rr.plan.Carry;
import to.etc.rr.plan.Breakout;
import to.etc.rr.plan.PairNets;
import to.etc.rr.plan.Candidates;
import to.etc.rr.plan.Candidates.Candidate;
import to.etc.rr.plan.Checkpoint;
import to.etc.rr.plan.Commit;
import to.etc.rr.plan.Connection;
import to.etc.rr.plan.Context;
import to.etc.rr.plan.Diagnosis;
import to.etc.rr.plan.Dogbone;
import to.etc.rr.plan.Escape;
import to.etc.rr.plan.Events;
import to.etc.rr.plan.Fanout;
import to.etc.rr.plan.Layer;
import to.etc.rr.plan.Options;
import to.etc.rr.plan.Pairs;
import to.etc.rr.plan.Progress;
import to.etc.rr.plan.Ripup;
import to.etc.rr.plan.Select;
import to.etc.rr.plan.Slide;
import to.etc.rr.plan.Stitch;
import to.etc.rr.plan.ViaBlame;
import to.etc.rr.realize.Drc;
import to.etc.rr.realize.Exact;
import to.etc.rr.realize.Relax;
import to.etc.rr.realize.Relax.Realized;
import to.etc.rr.realize.Smooth;
import to.etc.rr.realize.Teardrop;
import to.etc.rr.realize.Terminals;
import to.etc.rr.realize.Tidy;
import to.etc.rr.topo.CostParams;
import to.etc.rr.topo.Kernel;
import to.etc.rr.topo.PlanarMap;
import to.etc.rr.topo.Runs;
import to.etc.rr.topo.Runs.GatePath;
import to.etc.rr.topo.Site;
import to.etc.rr.topo.Sites;
import to.etc.rr.topo.TopoState;
import to.etc.rr.util.Num;


/**
 * The whole pipeline: setup, global selection, regret-order commit, negotiated rip-up, refinement,
 * realisation with DRC feedback, and via insertion for connections that no single layer can
 * complete.
 */
public final class Router {
  /**
   * T68 ({@code -Dwe.pairs.leadsFree}, the default since 2026-12-30, the user; {@code =false} is the way back): while the pairs are laid first, the leads from a pair's port to
   * its pads do not pay for the lines of the other nets they cross ({@code pairs.others}). That price keeps the long
   * way of a pair out of the other nets' way; a lead is a few millimetres among the pins of its own part, where every
   * way crosses the neighbours' lines, and the price there sends it round instead (the mainboard's ETH_TRD0 at J1601:
   * P's lead 10.9 mm round a pad where 3.8 mm between the two rows of pads would do).
   */
  static final boolean LEADS_FREE = Boolean.parseBoolean(System.getProperty("we.pairs.leadsFree", "true"));

  /**
   * Settings of the raced variants: (search weighting, growth of the price of an over-full gate per
   * round). Variant 0 is the plain configuration. No two are alike: the seed by itself changes
   * nothing (measured, 22), so a variant that repeats another's settings repeats its routing.
   */
  public static final double[][] VARIANTS = {
    {1.0, 1.5},
    {1.5, 1.5},
    {1.25, 1.5},
    {1.75, 1.5},
    {1.0, 1.8},
    {2.0, 1.5},
    {1.5, 1.8},
    {1.25, 1.8}
  };

  /** The default of {@link Options#heat}. */
  public static final int HEAT = 4;

  /** Times the routing is settled after repair before it is left as repair had it. */
  public static final int SETTLE_AGAIN = 3;

  private Router() {}

  /** Builds the map of one layer of a board ({@code planar_map.build}). */
  @FunctionalInterface
  public interface MapBuilder {
    PlanarMap build(Board board, int layer);
  }

  /**
   * The arguments of {@link #routeBoard}. {@code stop}: set it to stop the routing; {@link
   * #routeBoard} then throws {@link Parallel.Stopped} at the next report. {@code maps}: how a
   * layer's map is built (a test can give maps built from a triangulation of its own).
   */
  public static final class Args {
    public CostParams params;
    public Options options;
    public long seed;
    // 8 (was 4, 2026-11-26): with penalise narrowing only gates the wires take room on, rounds 5 to 8 take
    // the last violations away and open nothing (level 71 against 77 open; notes/08-drawing.md 10.4).
    public int drcRounds = Integer.getInteger("we.t1.drcRounds", 8);
    public boolean dropViolators = true;
    public Integer workers;
    public Progress progress;
    public Events events;
    public Kept resume;

    /** Checkpoints of the run's routings, to go on from where it stopped ({@link Checkpoint}); null: none. */
    public Checkpoint.Run checkpoints;

    public Parallel.StopFlag stop;
    public MapBuilder maps = PlanarMap::build;

    /**
     * T8, step 4: the other nets' lines, priced on the gates they cross at {@code othersEach} median
     * pad pitches a line ({@link to.etc.rr.topo.Others}); null: none. Given to the pairs laid first.
     */
    public List<to.etc.rr.plan.OtherLines.Line> others;

    public double othersEach;

    /** Whether this is the pairs laid alone first ({@code CostParams.alone}). */
    public boolean alone;

    /**
     * A line for each variant that failed in any routing of the run (the pairs' stage lays them
     * several times over): shared by the arguments copied for a stage, emptied by {@link
     * Router#routeBoard(Board, Args)}, which hands it on in {@link RoutingResult.Stats#dropped}.
     */
    List<String> dropped = new ArrayList<>();

    /**
     * Cost parameters to set by name ({@link CostParams#set}) on top of {@code params}, or of the
     * defaults for the board when {@code params} is null (a perturbed run of the bench).
     */
    public Map<String, Number> overrides = Map.of();

    public Args params(CostParams v) {
      params = v;
      return this;
    }

    public Args options(Options v) {
      options = v;
      return this;
    }

    public Args seed(long v) {
      seed = v;
      return this;
    }

    public Args drcRounds(int v) {
      drcRounds = v;
      return this;
    }

    public Args dropViolators(boolean v) {
      dropViolators = v;
      return this;
    }

    public Args workers(Integer v) {
      workers = v;
      return this;
    }

    public Args progress(Progress v) {
      progress = v;
      return this;
    }

    public Args events(Events v) {
      events = v;
      return this;
    }

    public Args resume(Kept v) {
      resume = v;
      return this;
    }

    public Args stop(Parallel.StopFlag v) {
      stop = v;
      return this;
    }

    public Args maps(MapBuilder v) {
      maps = v;
      return this;
    }

    public Args overrides(Map<String, Number> v) {
      overrides = v;
      return this;
    }
  }

  public static Args args() {
    return new Args();
  }

  /**
   * How good a routing is, least best: connections open, violations, the vias its wires go through,
   * then copper (a shared trunk once).
   *
   * <p>Vias before copper: the raced variants differ in copper by hundreds of millimetres and in
   * vias by a handful, so a via priced as the length of trace it is worth ({@link Ripup#viaWorth},
   * 2.4 mm) left the choice to copper and the via count where it fell. Measured over perturbed
   * runs with every variant raced (2026-11), choosing on vias first takes ALU from 10 vias to 7,
   * RAM Selector Tree from 115 to 99, blinkSP1 from 43 to 39, with copper no longer than the first
   * complete variant's.
   */
  public record Key(int open, int violations, int vias, double copper) implements Comparable<Key> {
    @Override
    public int compareTo(Key o) {
      if (open != o.open) {
        return Integer.compare(open, o.open);
      }
      if (violations != o.violations) {
        return Integer.compare(violations, o.violations);
      }
      if (vias != o.vias) {
        return Integer.compare(vias, o.vias);
      }
      return Double.compare(copper, o.copper);
    }

    /** Nothing open and nothing violated. */
    public boolean complete() {
      return open == 0 && violations == 0;
    }
  }

  /** A connection's marks of earlier failure. */
  public record Flags(int fails, boolean dead) {}

  /**
   * The routing as it stands, to be taken up again on another copy of the maps ({@link #adopt}): by
   * the parent of a raced variant, or by a later run ({@code Args.resume}). Nothing in it is
   * changed once it is made.
   */
  public static final class Kept {
    public Key key;
    public Context.Snapshot snapshot;
    public List<double[]> caps;
    public List<double[]> hists;
    public double pres;
    public Map<Integer, Flags> flags;
    public int rounds;
    public Map<Integer, List<double[]>> lines;
    public List<Drc.Violation> violations;
    public Map<Integer, Integer> wireNet;
    public List<List<Sites.LogEntry>> logs;

    /** The connections taken off for a rule their trace broke ({@code Context.broke}). */
    public Map<Integer, Drc.Violation> broke = Map.of();

    /** The maps it was made on, as built ({@link #print}); null for a raced variant's. */
    public List<String> maps;

    /** The joins of plane nets that are connections in it ({@code Context.joined}). */
    public List<Integer> joined = List.of();

    /** T10's trial: the stubs of plane pads that are connections in it ({@code plan.PlaneStubs}). */
    public List<Connection> stubs = List.of();
  }

  public static RoutingResult routeBoard(Board board) {
    return routeBoard(board, new Args());
  }

  /** T24: the count of the plane nets' groups after the routing (on; {@code -Dwe.planes.count=false} off). */
  static final boolean PLANES = !"false".equals(System.getProperty("we.planes.count"));

  /**
   * Routes the board.
   *
   * <p>{@code resume}: the {@code kept} of an earlier result for this board with these rules. The
   * routing goes on from there instead of from nothing: what is open is negotiated for again,
   * everything is settled and drawn again, and the outcome replaces the earlier one only if it is
   * better (fewer open, then fewer violations, then less trace); otherwise the earlier one is
   * returned as it was. IllegalArgumentException if the board or its rules are not the ones that
   * routing was made for.
   *
   * <p>{@code workers}: threads to use (null = all cores, 1 = none besides this one); the result
   * does not depend on it. {@code progress}: optional sink (phase, done, total), called as the work
   * advances. {@code events}: optional sink of maps, for live front ends: progress, snapshots of
   * the routing as it grows, and the result of the pass, from every raced variant (see {@link
   * Session} for the event types).
   */
  public static RoutingResult routeBoard(Board board, Args a) {
    // pads only a via on the pad itself can join, and no word on whether such vias are made: the run ends here
    to.etc.rr.plan.InPad.check(board, a.options != null ? a.options : new Options());
    a.dropped.clear();
    RoutingResult routed = routeAll(board, a);
    RoutingResult r = to.etc.rr.realize.LastCheck.oneRun(() -> finished(board, a, routed));
    r.stats.dropped = List.copyOf(a.dropped);
    return r;
  }

  /** The passes made once, on the routing that is kept, after all its stages. */
  private static RoutingResult finished(Board board, Args a, RoutingResult r) {
    Options options = a.options != null ? a.options : new Options();
    // T35: the finished routing tidied, all of its copper at once (PeepholePass, -Dwe.tidy)
    if (options.tidy && options.tidyPass && !r.stopped) {
      r = PeepholePass.apply(board, r, options);
    } else if (!r.stopped) {
      PeepholePass.warn(r, PeepholePass.onPads(r));
    }
    // T17: what is open, tried once more round the finished copper (LastTry, -Dwe.lastTry)
    if (LastTry.ON) {
      r = LastTry.apply(board, r, a, options);
    }
    // T38: a pad short of spokes gets traces into its fill (SpokeTraces, -Dwe.planes.spokeTraces)
    if (SpokeTraces.ON && !r.stopped) {
      r = SpokeTraces.apply(board, r);
    }
    // T16: the wide nets' narrowed ends made as wide as there is room for (Widen, -Dwe.widen); the last, so that it sees all the copper
    if (Widen.ON && !r.stopped) {
      r = Widen.apply(board, r);
    }
    // T4: more vias where a main path goes into a plane or changes layer (MainVias; -Dwe.planes.mainVias=false: not)
    if (MainVias.ON && options.stitch && !r.stopped) {
      r = MainVias.apply(board, r);
    }
    // T69: a trace that meets a pour of its net by a touch goes on into it (PourEnds; -Dwe.pours.overlap=false goes back)
    if (PourEnds.ON && !r.stopped) {
      r = PourEnds.apply(board, r);
    }
    dropJoined(board, r);
    return r;
  }

  /**
   * Takes out of the plane pads left without a via ({@code Stats.planeLeft}, and their lines in {@code why}) those the
   * routing has joined all the same: a pad in one group, by the count of the plane nets ({@link
   * to.etc.rr.plan.Planes#count}), with a pad of its net that is not left, which its plane reaches or which has its
   * via. A net with one small pour and pads all over the board is a plane net whose pads far from the pour have "no
   * copper of the plane within reach"; the joins of the plane net ({@link #joinPlanes}) reach them with traces. They
   * stayed in the list, so a board said "9 pads of a plane net are not reached by its plane ... (join them in KiCad)"
   * beside a count of the same net with one pad cut off, which is what was open. What is said changes, the copper does
   * not; without the count ({@code -Dwe.planes.count=false}, a run stopped) the list stays as the fan-out left it.
   */
  static void dropJoined(Board given, RoutingResult r) {
    if (r.stats.planeLeft.isEmpty() || r.planes == null || r.planes.isEmpty()) {
      return;
    }
    Set<Integer> left = new HashSet<>(r.stats.planeLeft);
    Set<Integer> joined = new HashSet<>();
    for (to.etc.rr.plan.Planes.Count c : r.planes) {
      Set<Integer> held = new HashSet<>(); // (the groups with a pad that is in its plane)
      for (Pad p : given.pads) {
        Integer g = p.netId == c.net() && !p.isVia && !left.contains(p.padId) ? c.groupOf().get(p.padId) : null;
        if (g != null) {
          held.add(g);
        }
      }
      for (int id : left) {
        Integer g = c.groupOf().get(id);
        if (g != null && held.contains(g)) {
          joined.add(id);
        }
      }
    }
    if (joined.isEmpty()) {
      return;
    }
    r.stats.planeLeft = r.stats.planeLeft.stream().filter(id -> !joined.contains(id)).toList();
    r.why = r.why.stream().filter(o -> !(o.planePad() && joined.contains(o.src()))).toList();
  }

  private static RoutingResult routeAll(Board board, Args a) {
    // T8: the pairs laid alone first and kept, then the rest (PairsFirst, -Dwe.pairs.alone)
    if (PairsFirst.applies(board, a.options != null ? a.options : new Options())) {
      if (a.resume != null) {
        throw new IllegalArgumentException(
            "a routing whose pairs were laid first cannot be gone on from yet: route the board again");
      }
      return PairsFirst.route(board, a);
    }
    RoutingResult best = routeBoard(board, a, Set.of());
    if (!PairNets.AGAIN || a.resume != null) {
      return best;
    }
    // The pairs that stayed open as one wide net, as two loose nets each in a routing of its own
    // (PairNets.AGAIN): at most AGAIN_PASSES (2) times more, while a routing leaves fewer open than
    // the best before.
    Set<String> apart = new java.util.TreeSet<>();
    RoutingResult last = best;
    for (int pass = 0; pass < PairNets.AGAIN_PASSES && !apart.containsAll(last.lostPairs); pass++) {
      apart.addAll(last.lostPairs);
      if (Boolean.getBoolean("we.pairs.debug")) {
        System.out.println("pairs routed again as loose nets: " + String.join(", ", apart));
      }
      last = routeBoard(board, a, apart);
      if (last.unrouted.size() >= best.unrouted.size()) {
        break;
      }
      best = last;
    }
    return best;
  }

  /** One routing of {@code board}, without the pairs routed again as loose nets ({@link PairsFirst}'s stages). */
  static RoutingResult routeOnce(Board board, Args a) {
    return routeBoard(board, a, Set.of());
  }

  private static RoutingResult routeBoard(Board board, Args a, Set<String> apart) {
    long t0 = System.nanoTime();
    if (a.events != null) {
      Map<String, Object> e = new LinkedHashMap<>(); // (one run is several routings: the estimate of the time left starts anew with each)
      e.put("type", "stage");
      e.put("stage", a.alone ? "pairs" : "nets");
      a.events.send(e);
    }
    final Board given = board; // (as read: every pour, also those the routing does not count on)
    Options options = a.options != null ? a.options : new Options();
    Integer workers = a.workers;
    if (!options.planes && !board.powerLayers.isEmpty()) {
      board = board.shallowCopy();
      board.powerLayers = new java.util.LinkedHashSet<>();
    }
    String poured = "";
    List<RoutingResult.Remark> remarks = new ArrayList<>(); // (the report's remarks one by one: stats.remarks)
    if (options.sortPours && (!board.pours.isEmpty() || !board.loosePours.isEmpty())) {
      to.etc.rr.plan.Pours.Sorted sorted = to.etc.rr.plan.Pours.sort(board);
      board = sorted.board();
      poured = sorted.said();
      remarks.addAll(sorted.remarks());
    }
    // T8: each differential pair that can be is routed as one net of its own (plan.PairNets, -Dwe.pairs)
    PairNets.Joined joinedPairs =
        options.pairs ? PairNets.join(board, PairNets.LOOSE, apart, Parallel.inside() ? 1 : workers == null ? Parallel.cpuCount() : workers) : null;
    if (joinedPairs != null) {
      board = joinedPairs.board();
    }
    String necked = "";
    List<EndNarrowed> endsNarrowed = List.of();
    String endsSaid = "";
    Map<Integer, Double> toNeck = Map.of(); // (ENDS_TO_NECK: the pads left to their part's neck, each with the width of its end)
    String branched = "";
    if (options.narrow) {
      Necked n = neck(board);
      board = n.board();
      necked = n.said();
      remarks.addAll(n.remarks());
      if (options.ends) {
        toNeck = ENDS_TO_NECK ? leftToNeck(board) : Map.of();
        Necked e = ends(board, ENDS_SHARED, toNeck.keySet(), null);
        board = e.board();
        endsNarrowed = e.ends();
        endsSaid = e.said();
        necked = necked.isEmpty() ? e.said() : e.said().isEmpty() ? necked : necked + "; " + e.said();
      }
    }
    // where the board's owner asked for it, a via on every small pad (plan.InPad.first)
    to.etc.rr.plan.InPad.First onPads = options.vias ? to.etc.rr.plan.InPad.first(board) : new to.etc.rr.plan.InPad.First(board, List.of(), List.of(), "");
    board = onPads.board();
    // the ways out of the area arrays for the balls shut in on their own layer (plan.Breakout)
    Dogbone.Result broken = new Dogbone.Result(board, List.of(), "");
    if (options.breakout) {
      broken =
          Breakout.place(
              board, options.dogbone && options.vias ? options.dogboneDepth : Integer.MAX_VALUE);
      board = broken.board();
    }
    Dogbone.Result boned = new Dogbone.Result(board, List.of(), "");
    if (options.dogbone && options.vias) {
      boned = Dogbone.place(board, options.dogboneDepth);
      board = boned.board();
    }
    if (!onPads.routed().isEmpty()) {
      List<Dogbone.Bone> all = new ArrayList<>(onPads.routed());
      all.addAll(boned.bones());
      boned = new Dogbone.Result(board, all, boned.said().isEmpty() ? onPads.said() : onPads.said() + "; " + boned.said());
    }
    // the ways out on the far layer from the dog-bones' vias (plan.Breakout.back)
    Dogbone.Result backed = new Dogbone.Result(board, List.of(), "");
    if (options.breakout && options.breakoutBack && !boned.bones().isEmpty()) {
      backed = Breakout.back(board);
      board = backed.board();
    }
    // a via inside each pad that no trace can leave on its layer (plan.InPad)
    if (options.vias) {
      Dogbone.Result padded = to.etc.rr.plan.InPad.place(board);
      if (!padded.bones().isEmpty()) {
        List<Dogbone.Bone> all = new ArrayList<>(boned.bones());
        all.addAll(padded.bones());
        boned = new Dogbone.Result(padded.board(), all, boned.said().isEmpty() ? padded.said() : boned.said() + "; " + padded.said());
        board = padded.board();
      }
    }
    // the vias down to the planes, while the board is empty (plan.Fanout.before)
    Dogbone.Result planedFirst = new Dogbone.Result(board, List.of(), "");
    List<Diagnosis.Open> whyFirst = new ArrayList<>(); // (the plane pads with no place on the empty board)
    Set<Integer> toHave = new HashSet<>();
    if (options.fanout && options.fanoutFirst && !board.pours.isEmpty()) {
      planedFirst = Fanout.before(board, whyFirst);
      board = planedFirst.board();
    } else if (options.fanout && to.etc.rr.plan.PlaneStubs.on && !board.pours.isEmpty()) {
      // T10's trial: no via is placed now, but a pad with no place for one on the empty board
      // will have none later either, and gets its trace as it does with the vias first. A pad that
      // has a place there stands for the via it is to get: a trace may end on it.
      Set<String> first = to.etc.rr.plan.PlaneStubs.first();
      if (!first.isEmpty()) { // (the pads named get their via now, as all do without the trial)
        Set<Integer> skip = new HashSet<>();
        for (Pad p : Fanout.lonely(board)) {
          if (!first.contains(p.name)) {
            skip.add(p.padId);
          }
        }
        planedFirst = Fanout.before(board, null, skip);
        board = planedFirst.board();
      }
      for (Dogbone.Bone bone : Fanout.before(board, whyFirst).bones()) {
        if (bone.via() >= 0) {
          toHave.add(bone.ball());
        }
      }
    }
    if (!onPads.plane().isEmpty()) {
      List<Dogbone.Bone> all = new ArrayList<>(onPads.plane());
      all.addAll(planedFirst.bones());
      planedFirst = new Dogbone.Result(board, all, planedFirst.said());
    }
    // the plane pads that got none: a trace each to a via of its net that stands in the plane
    List<Context.NetPair> branches = List.of();
    if (options.branches && !whyFirst.isEmpty()) {
      Branched b = branches(board, whyFirst, toHave);
      board = b.board();
      branches = b.pairs();
    }
    // T24, step two (-Dwe.planes.join): connections of the plane nets that wait until the routing
    // shows a group of the net's pads cut off (joinPlanes)
    List<Context.NetPair> joins = options.planeJoin ? planeJoins(board, given) : List.of();
    if (!joins.isEmpty()) {
      Set<Integer> routedToo = new java.util.LinkedHashSet<>(board.branchNets);
      for (Context.NetPair np : joins) {
        routedToo.add(np.net());
      }
      board = board.shallowCopy();
      board.branchNets = routedToo;
    }
    List<Layer> layers = layers(board, workers, a.maps);
    Context.Decomposed d = Context.decompose(board, layers);
    String powered = "";
    Map<Integer, Integer> fed = Context.powerBalls(board);
    if (!fed.isEmpty()) {
      List<String> parts = new ArrayList<>();
      for (var e : fed.entrySet()) {
        parts.add(board.netNames.getOrDefault(e.getKey(), "net " + e.getKey()) + " (" + e.getValue() + ")");
      }
      powered = "power balls each joined from outside their array, not ball to ball: " + String.join(", ", parts);
    }
    // T7: a part whose pads no trace reaches at the default width, necked inside its courtyard
    if (options.narrow && NECK_SHUT && !d.buried().isEmpty()) {
      NeckedShut n = neckShut(board, layers, d.buried(), workers, a.maps);
      if (!n.said().isEmpty()) {
        board = n.board();
        layers = n.layers();
        d = Context.decompose(board, layers);
        necked = necked.isEmpty() ? n.said() : necked + "; " + n.said();
        remarks.addAll(n.remarks());
      }
    }
    // (ENDS_TO_NECK) the pads left to their part's neck that no neck narrows enough: their end areas after all
    Set<Integer> back = toNeck.isEmpty() ? Set.of() : notNecked(board, toNeck);
    if (!back.isEmpty()) {
      Necked e = ends(board, ENDS_SHARED, Set.of(), back);
      if (!e.said().isEmpty()) {
        board = e.board();
        layers = layers(board, workers, a.maps);
        d = Context.decompose(board, layers);
        List<EndNarrowed> all = new ArrayList<>(endsNarrowed);
        all.addAll(e.ends());
        endsNarrowed = List.copyOf(all);
        String said = endsSaid(all);
        necked = endsSaid.isEmpty() ? (necked.isEmpty() ? said : necked + "; " + said) : necked.replace(endsSaid, said);
      }
    }
    Map<Integer, Double> narrowed = new LinkedHashMap<>();
    if (options.narrow && options.narrowNets && !d.buried().isEmpty()) {
      Reached r = reach(board, layers, d.buried(), workers, a.maps);
      board = r.board();
      layers = r.layers();
      narrowed = r.narrowed();
      if (!narrowed.isEmpty()) {
        d = Context.decompose(board, layers);
      }
    }
    // a pad no trace can leave, joined by a straight trace to one of its net beside it (-Dwe.bridge=false off)
    List<Exits.Bridge> bridged = List.of();
    Set<Integer> bridgePads = new HashSet<>(); // (the bridges as pads of the routed board: no pads of the board itself)
    if (Exits.BRIDGE && (!d.buried().isEmpty() || Exits.BRIDGE_MERGED)) {
      bridged = d.buried().isEmpty() ? new ArrayList<>() : new ArrayList<>(Exits.bridges(board, d.buried()));
      if (Exits.BRIDGE_MERGED) { // pads of a net whose grown shapes meet, though a trace can leave them
        for (Layer l : layers) {
          if (board.traces(l.index)) {
            bridged.addAll(Exits.bridgesMerged(board, l.index, l.pmap, bridged));
          }
        }
      }
      if (!bridged.isEmpty()) {
        Board bb = board.shallowCopy();
        bb.pads = new ArrayList<>(board.pads);
        int id = -1;
        for (Pad p : board.pads) {
          id = Math.max(id, p.padId);
        }
        for (Exits.Bridge br : bridged) {
          Geometry g = Geo.stroke(br.line(), br.width() / 2.0);
          org.locationtech.jts.geom.Polygon shape =
              g instanceof org.locationtech.jts.geom.Polygon poly ? poly : (org.locationtech.jts.geom.Polygon) g.convexHull();
          bb.pads.add(new Pad(++id, br.net(), shape, "bridge", new java.util.LinkedHashSet<>(List.of(br.layer()))));
          bridgePads.add(id);
        }
        board = bb;
        layers = layers(board, workers, a.maps);
        d = Context.decompose(board, layers);
      }
    }
    List<Context.NetPair> pairs = d.pairs();
    if (!branches.isEmpty()) {
      pairs = new ArrayList<>(pairs);
      pairs.addAll(branches); // (last: the connections of the routed nets keep their numbers)
    }
    List<Integer> buried = d.buried();
    CostParams runParams =
        a.params != null ? a.params.copy() : CostParams.forMap(layers.get(0).pmap, a.overrides);
    runParams.alone = a.alone;
    if (a.params != null) {
      for (var e : a.overrides.entrySet()) {
        runParams.set(e.getKey(), e.getValue());
      }
    }
    Progress outer = a.progress;
    Progress progress =
        outer == null
            ? null
            : (phase, done, total) -> outer.report("pass 1: " + phase, done, total);
    planeLayers(board, given, layers);
    if (a.others != null && a.othersEach > 0.0) {
      double each = a.othersEach * to.etc.rr.topo.Costs.medianPadPitch(layers.get(0).pmap);
      for (Layer l : layers) {
        List<double[]> on = new ArrayList<>();
        for (to.etc.rr.plan.OtherLines.Line line : a.others) {
          if (line.on(l.index)) {
            on.add(new double[] {line.ax(), line.ay(), line.bx(), line.by()});
          }
        }
        l.pmap.others = on.isEmpty() ? null : new to.etc.rr.topo.Others(on, each);
        if (l.pmap.others != null && LEADS_FREE && joinedPairs != null) {
          // (the nets made for the leads: from each port to the pads of its side, PairNets.join)
          l.pmap.others.free = Set.copyOf(joinedPairs.realNet().keySet());
        }
      }
    }
    Context ctx =
        new Context(board, layers, pairs, runParams, options, a.seed, workers, progress, a.events);
    ctx.stop = a.stop;
    ctx.fats = joinedPairs != null ? joinedPairs.fats() : List.of();
    ctx.given = given;
    if (!joins.isEmpty()) {
      ctx.reserve(joins);
    }
    List<String> maps = new ArrayList<>(); // (as built: before any via is put into them)
    for (Layer layer : layers) {
      maps.add(print(layer.pmap));
    }
    Kept resume = a.resume;
    if (resume != null) {
      if (!resume.maps.equals(maps)) {
        throw new IllegalArgumentException(
            "the board or its rules have changed since that routing was made: it cannot be gone on"
                + " from (route it from nothing: Restart)");
      }
      adopt(ctx, resume);
    }
    if (a.checkpoints != null && resume == null) {
      ctx.checkpoint = a.checkpoints.next(maps); // (each routing of the run counted, whether it uses them or not)
    }
    Portfolio raced = routePortfolio(ctx, a.drcRounds, a.dropViolators, resume != null);
    a.dropped.addAll(raced.dropped());
    Realized got = raced.realized();
    Map<Integer, List<double[]>> lines = new LinkedHashMap<>(got.polylines());
    List<Drc.Violation> violations = new ArrayList<>(got.violations());
    Map<Integer, Integer> wireNet = new LinkedHashMap<>(got.wireNet());
    Boolean better = null;
    if (resume != null) {
      better = key(ctx, lines, violations).compareTo(resume.key) < 0;
      if (!better) { // no gain: the earlier routing, exactly
        adopt(ctx, resume);
        lines = new LinkedHashMap<>(resume.lines);
        violations = new ArrayList<>(resume.violations);
        wireNet = new LinkedHashMap<>(resume.wireNet);
      }
    }
    // (before corners are rounded: that is drawing, and done again)
    Kept routing = keep(ctx, lines, violations, wireNet, maps);
    // Why what is open is open (plan.Diagnosis): read from the states as they are, changing nothing.
    List<Diagnosis.Open> whyOpen = Diagnosis.connections(ctx);
    // T1 experiment (-Dwe.t1.viaBlame): whether the routed vias at the ends of the open connections'
    // tight gates keep them out; tried on copies of the routing, which is not touched.
    List<String> viaBlame = List.of();
    if (ViaBlame.ON) {
      viaBlame = ViaBlame.lines(ctx, ViaBlame.measure(ctx, whyOpen));
      for (String line : viaBlame) {
        System.err.println(line);
      }
    }
    // The way out of an area array for what stays open (plan.Escape): drawn, and counted as open.
    List<Escape.Made> escapes = new ArrayList<>();
    List<Escape.Left> stuck = new ArrayList<>();
    if (options.escape && options.vias && !ctx.unrouted.isEmpty()) {
      Realized out = escape(ctx, new Realized(lines, violations, wireNet), escapes, stuck);
      if (!escapes.isEmpty()) {
        lines = new LinkedHashMap<>(out.polylines());
        violations = new ArrayList<>(out.violations());
        wireNet = new LinkedHashMap<>(out.wireNet());
      }
    }
    Board work =
        ctx.boardWithVias(); // the input board is not modified: the vias are pads of a copy
    Set<Integer> viaPads = new HashSet<>();
    for (Pad p : work.pads) {
      if (p.isVia && p.boneOf < 0) { // (a dog-bone's via is its ball's end, not a dead end)
        viaPads.add(p.padId);
      }
    }
    for (Escape.Made m : escapes) {
      viaPads.remove(m.via()); // (where routing by hand starts, not a dead end)
    }
    viaPads.removeAll(to.etc.rr.plan.PlaneStubs.vias(ctx)); // (T10's trial: a stub ends on its via, in the plane)
    List<Dogbone.Bone> stubs = new ArrayList<>(broken.bones());
    stubs.addAll(boned.bones());
    stubs.addAll(backed.bones());
    Set<Integer> loops = redundant(ctx, lines, viaPads, stubs);
    Map<Integer, List<double[]>> kept = new LinkedHashMap<>();
    for (var e : lines.entrySet()) { // (not a piece of no length)
      if (!loops.contains(e.getKey()) && Relax.polylineLength(e.getValue()) > 1e-9) {
        kept.put(e.getKey(), e.getValue());
      }
    }
    lines = kept;
    List<Drc.Violation> left = new ArrayList<>();
    for (Drc.Violation v : violations) {
      boolean hit = false;
      for (int w : v.wires) {
        hit |= loops.contains(w);
      }
      if (!hit) {
        left.add(v);
      }
    }
    violations = left;
    if (a.events != null) {
      ctx.variant = -1; // the outcome of the pass, whichever variant it came from
      ctx.emitSnapshot(true, lines);
      Map<String, Object> e = new LinkedHashMap<>();
      e.put("type", "pass");
      e.put("pass", 1);
      e.put("open", ctx.unrouted.size());
      e.put("connections", pairs.size());
      e.put("vias", (int) work.pads.stream().filter(p -> p.isVia).count());
      a.events.send(e);
    }
    long tRoute = System.nanoTime();

    Map<Integer, Integer> wireLayer = new LinkedHashMap<>();
    for (var e : ctx.conns.entrySet()) {
      if (e.getValue().layer != null && lines.containsKey(e.getKey())) {
        wireLayer.put(e.getKey(), e.getValue().layer);
      }
    }
    Set<Integer> used = new HashSet<>();
    for (int w : wireLayer.keySet()) {
      used.add(ctx.conns.get(w).src);
      used.add(ctx.conns.get(w).dst);
    }
    // A dog-bone of a plane net joins its ball to the plane; one of a routed net is kept if a
    // trace ends at it, or a connection left open does (where routing by hand starts), else left
    // off the board.
    Set<Integer> openAt = new HashSet<>();
    for (int w : ctx.unrouted) {
      openAt.add(ctx.conns.get(w).src);
      openAt.add(ctx.conns.get(w).dst);
    }
    used.addAll(openAt);
    // (what one kept starts from; tidied, a ball its trace reached another way keeps none)
    Set<Integer> startsAt = options.tidy ? new HashSet<>(openAt) : used;
    List<Dogbone.Bone> bones = new ArrayList<>();
    Set<Integer> dropped = new HashSet<>();
    // (the ways out from the vias first: a dog-bone whose via one of them starts from is used by it)
    List<Dogbone.Bone> placed = new ArrayList<>(backed.bones());
    placed.addAll(broken.bones());
    placed.addAll(boned.bones());
    placed.addAll(planedFirst.bones());
    // (a dog-bone's via that touches a pad of its net in use is in use too: the decomposition took
    // the two for one piece of copper, and joined the pad, not the via)
    Map<Integer, Pad> byIdW = new HashMap<>();
    for (Pad p : work.pads) {
      byIdW.put(p.padId, p);
    }
    Map<Integer, List<Pad>> usedOfNet = new HashMap<>();
    for (int id : used) {
      Pad p = byIdW.get(id);
      if (p != null) {
        usedOfNet.computeIfAbsent(p.netId, k -> new ArrayList<>()).add(p);
      }
    }
    for (Dogbone.Bone b : placed) {
      boolean touching = false;
      Pad via = byIdW.get(b.via());
      if (via != null && !used.contains(b.via())) {
        for (Pad q : usedOfNet.getOrDefault(b.net(), List.of())) {
          if (q.padId != b.via() && (q.layers == null || via.layers == null || !java.util.Collections.disjoint(q.layers, via.layers))
              && q.shape.intersects(via.shape)) {
            touching = true;
            break;
          }
        }
      }
      if (board.planeNets.contains(b.net())
          || used.contains(b.via())
          || used.contains(b.stub())
          || startsAt.contains(b.ball())
          || touching) {
        bones.add(b);
        used.add(b.ball()); // (what it starts from is in use)
        startsAt.add(b.ball());
      } else {
        dropped.add(b.stub());
        dropped.add(b.via());
      }
    }
    if (!dropped.isEmpty()) {
      List<Pad> pads = new ArrayList<>();
      for (Pad p : work.pads) {
        if (dropped.contains(p.padId)) {
          continue;
        }
        if (p.boned >= 0 && dropped.contains(p.boned)) {
          // (its way out went with the rest, so the ball names it no longer: no pad of the result
          // refers to one that is not on it. A copy: the board that was routed is not changed.)
          p = p.copy();
          p.boned = -1;
          byIdW.put(p.padId, p);
        }
        pads.add(p);
      }
      work.pads = pads;
    }
    Map<Integer, Integer> endAt = new HashMap<>(); // (a trace pulled straight to its ball: the pad it ended at -> the ball)
    if (options.tidy) {
      int idle = idleVias(ctx, work, bones, lines, wireLayer, wireNet, used, openAt, byIdW);
      Set<Integer> leads = joinedPairs != null ? joinedPairs.realNet().keySet() : Set.of(); // (PairNets.split pulls those)
      int pulled = pullHooks(ctx, work, bones, lines, wireLayer, wireNet, openAt, leads, byIdW, endAt);
      System.err.println("tidy: " + idle + " dog-bone vias used on one layer left out, " + pulled + " hooks at ways out pulled straight (not counted: those of the pairs)");
    }
    Set<Integer> keptVias = new HashSet<>(used);
    for (Dogbone.Bone b : bones) {
      keptVias.add(b.via());
    }
    List<Pad> vias = new ArrayList<>();
    for (Pad p : work.pads) {
      if (p.isVia && keptVias.contains(p.padId)) {
        vias.add(p);
      }
    }
    int[] smoothed = {0, 0};
    if (options.smooth) {
      List<Integer> tasks = new ArrayList<>();
      for (Layer layer : ctx.layers) {
        tasks.add(layer.index);
      }
      Map<Integer, List<double[]>> all = lines;
      Map<Integer, Integer> nets = wireNet;
      Map<Integer, Integer> on = wireLayer;
      for (Smooth.Result r :
          Parallel.run(
              (b, i) -> smoothTask(b, nets, onLayer(all, on, i), i),
              work,
              tasks,
              workers,
              2,
              null)) {
        lines.putAll(r.polylines());
        smoothed[0] += r.rounded();
        smoothed[1] += r.kept();
      }
    }
    if (Exact.ON) { // T18: exact against the board's own rules, the last micrometres mended
      List<Integer> tasks = new ArrayList<>();
      for (Layer layer : ctx.layers) {
        tasks.add(layer.index);
      }
      Map<Integer, List<double[]>> all = lines;
      Map<Integer, Integer> nets = wireNet;
      Map<Integer, Integer> on = wireLayer;
      int[] mended = {0, 0, 0};
      for (Exact.Result r :
          Parallel.run((b, i) -> Exact.mend(b, onLayer(all, on, i), nets, i), work, tasks, workers, 2, null)) {
        lines.putAll(r.polylines());
        mended[0] += r.kept();
        mended[1] += r.refused();
        mended[2] += r.left();
      }
      System.err.println("exact: " + mended[0] + " pushes kept, " + mended[1] + " refused, " + mended[2] + " violations of the rules themselves left");
    }
    Map<Integer, List<List<double[]>>> drops = new LinkedHashMap<>();
    if (options.teardrops) {
      List<Integer> tasks = new ArrayList<>();
      for (Layer layer : ctx.layers) {
        tasks.add(layer.index);
      }
      Map<Integer, List<double[]>> all = lines;
      Map<Integer, Integer> nets = wireNet;
      Map<Integer, Integer> on = wireLayer;
      for (Map<Integer, List<List<double[]>>> found :
          Parallel.run(
              (b, i) -> {
                Map<Integer, List<double[]>> onLayer = onLayer(all, on, i);
                Map<Integer, int[]> ends = new LinkedHashMap<>();
                for (int w : onLayer.keySet()) {
                  int src = ctx.conns.get(w).src;
                  int dst = ctx.conns.get(w).dst;
                  ends.put(w, new int[] {endAt.getOrDefault(src, src), endAt.getOrDefault(dst, dst)});
                }
                return Teardrop.teardrops(
                    b,
                    onLayer,
                    nets,
                    ends,
                    i,
                    options.teardropMaxLength,
                    options.teardropMaxWidth,
                    options.teardropBreathing,
                    ctx.layers.get(i).pmap.padAnchor);
              },
              work,
              tasks,
              workers,
              2,
              null)) {
        drops.putAll(found);
      }
    }
    Map<Integer, Double> wireCap = new LinkedHashMap<>();
    if (!bones.isEmpty()) { // the stubs, as traces
      int w = -1;
      for (int k : ctx.conns.keySet()) {
        w = Math.max(w, k);
      }
      for (int k : lines.keySet()) {
        w = Math.max(w, k);
      }
      w += 1;
      for (Dogbone.Bone b : bones) {
        List<double[]> drawn = CUT_BONES && byIdW.containsKey(b.via()) && !byIdW.get(b.via()).isVia ? cutBone(b, ctx, lines, used) : b.line();
        if (drawn.size() < 2) {
          continue; // (its routes join it at the ball: none of it leads anywhere)
        }
        lines.put(w, drawn);
        wireNet.put(w, b.net());
        wireLayer.put(w, b.layer());
        if (b.cap() < Double.POSITIVE_INFINITY) {
          wireCap.put(w, b.cap());
        }
        w++;
      }
    }
    if (!bridged.isEmpty()) { // the bridges, as traces
      int w = -1;
      for (int k : ctx.conns.keySet()) {
        w = Math.max(w, k);
      }
      for (int k : lines.keySet()) {
        w = Math.max(w, k);
      }
      w += 1;
      for (Exits.Bridge br : bridged) {
        lines.put(w, br.line());
        wireNet.put(w, br.net());
        wireLayer.put(w, br.layer());
        w++;
      }
    }
    // more vias where a trace wider than its via changes layer (plan.Stitch): drawn among
    // everything routed, before the plane vias, which keep clear of them
    String stitched = "";
    if (options.stitch && options.vias) {
      List<Fanout.Shape> shapes = new ArrayList<>();
      for (var e : drops.entrySet()) {
        int w = e.getKey();
        if (!wireLayer.containsKey(w)) {
          continue;
        }
        for (List<double[]> poly : e.getValue()) {
          shapes.add(new Fanout.Shape(Geo.buffer(Geo.polygon(poly.subList(0, 5)), 0.0), wireNet.get(w), wireLayer.get(w)));
        }
      }
      int next = 0;
      for (Pad p : work.pads) {
        next = Math.max(next, p.padId + 1);
      }
      Stitch.Result st = Stitch.stitch(work, lines, wireNet, wireLayer, shapes, vias, next);
      if (!st.vias().isEmpty()) {
        List<Pad> pads = new ArrayList<>(work.pads);
        pads.addAll(st.vias());
        work.pads = pads;
        vias = new ArrayList<>(vias);
        vias.addAll(st.vias());
      }
      stitched = st.said();
      for (Stitch.Place p : st.places()) { // (a place left short: told as a warning, MainVias.warn; counted anew there when the board is finished)
        if (p.got() < p.want()) {
          remarks.add(MainVias.remark(work, p));
        }
      }
      Map<Integer, List<Pad>> byNet = new java.util.TreeMap<>();
      for (Pad v : st.vias()) {
        byNet.computeIfAbsent(v.netId, k -> new ArrayList<>()).add(v);
      }
      for (var e : byNet.entrySet()) {
        String name = work.netNames.getOrDefault(e.getKey(), "net " + e.getKey());
        int k = e.getValue().size();
        double[] at = e.getValue().get(0).centre();
        remarks.add(
            new RoutingResult.Remark(
                "stitched",
                "info",
                name,
                List.of(),
                List.of(),
                at[0],
                at[1],
                name + ": " + k + (k == 1 ? " via" : " vias") + " added where its trace changes layer",
                name
                    + "'s trace is wider than its via; where it changes layer "
                    + (k == 1 ? "a via was" : k + " vias were")
                    + " added beside the one it has, so that the change of layer carries what the trace does"));
      }
    }
    List<Pad> planed = List.of();
    List<Pad> unplaned = List.of();
    List<Diagnosis.Open> whyPlane = List.of();
    if (options.fanout && !work.pours.isEmpty()) {
      // vias down to the planes, among everything routed (plan.Fanout)
      List<Fanout.Shape> shapes = new ArrayList<>();
      for (var e : drops.entrySet()) {
        int w = e.getKey();
        if (!wireLayer.containsKey(w)) {
          continue;
        }
        for (List<double[]> poly : e.getValue()) {
          Geometry shape = Geo.buffer(Geo.polygon(poly.subList(0, 5)), 0.0);
          shapes.add(new Fanout.Shape(shape, wireNet.get(w), wireLayer.get(w)));
        }
      }
      List<Map<Integer, double[]>> anchors = new ArrayList<>();
      for (Layer layer : ctx.layers) {
        anchors.add(layer.pmap.padAnchor);
      }
      // (a pad with a branch is that connection's business: joined if it is routed, and listed
      // with what is open if not; it had no place for a via on the empty board, and has none now)
      Set<Integer> joined = new HashSet<>(to.etc.rr.plan.PlaneStubs.served(ctx)); // (T10's trial: they have their via)
      List<String> names = new ArrayList<>();
      Map<String, List<Integer>> branchPads = new java.util.TreeMap<>(); // (net -> its pads joined so)
      Set<Integer> beside = new HashSet<>(); // (the pads whose branch could not be laid: joined to the pad beside them, if that can be)
      for (Context.NetPair np : branches) {
        joined.add(np.a());
        beside.add(np.a());
        for (Connection c : ctx.conns.values()) {
          if (c.parent == null && c.netId == np.net() && c.src == np.a() && c.dst == np.b() && c.routed()) {
            beside.remove(np.a());
            for (Pad p : work.pads) {
              if (p.padId == np.a()) {
                names.add(p.name);
                branchPads.computeIfAbsent(work.netNames.getOrDefault(p.netId, "net " + p.netId), k -> new ArrayList<>()).add(p.padId);
              }
            }
          }
        }
      }
      if (!branches.isEmpty()) {
        branched =
            names.size()
                + " of "
                + branches.size()
                + " plane pads with no place for a via are joined to their plane by a trace"
                + (names.isEmpty() ? "" : ": " + String.join(", ", names));
        branchPads.forEach(
            (net, ids) ->
                remarks.add(
                    RoutingResult.Remark.of(
                        "branched",
                        "info",
                        net,
                        ids,
                        List.of(),
                        net + ": " + ids.size() + (ids.size() == 1 ? " pad" : " pads") + " joined to the plane by a trace",
                        (ids.size() == 1 ? "This pad" : "These pads")
                            + " of "
                            + net
                            + " had no place for a via down to the plane, so "
                            + (ids.size() == 1 ? "it is" : "each is")
                            + " joined to the plane by a trace to a via or pad of the net elsewhere")));
      }
      joined.removeAll(beside);
      Fanout.Result f = Fanout.fanout(work, lines, wireNet, wireLayer, shapes, anchors, joined, beside);
      planed = f.vias();
      // (a bridge lies on two pads of the board, and is joined as they are: if they are not, they are told of themselves)
      unplaned = f.left().stream().filter(p -> !bridgePads.contains(p.padId)).toList();
      // (a pad with no place on the empty board: what was in its way there is why, not the traces)
      Map<Integer, Diagnosis.Open> first = new HashMap<>();
      for (Diagnosis.Open o : whyFirst) {
        first.put(o.src(), o);
      }
      whyPlane = new ArrayList<>();
      for (Diagnosis.Open o : f.why()) {
        if (!bridgePads.contains(o.src())) {
          whyPlane.add(first.getOrDefault(o.src(), o));
        }
      }
      List<Pad> pads = new ArrayList<>(work.pads);
      pads.addAll(planed);
      work.pads = pads;
      vias = new ArrayList<>(vias);
      vias.addAll(planed);
      int w = -1;
      for (int k : ctx.conns.keySet()) {
        w = Math.max(w, k);
      }
      for (int k : lines.keySet()) {
        w = Math.max(w, k);
      }
      w += 1;
      for (Fanout.Trace t : f.traces()) {
        lines.put(w, t.points());
        wireNet.put(w, t.net());
        wireLayer.put(w, t.layer());
        wireCap.put(w, t.cap());
        w++;
      }
    }

    for (Layer layer : ctx.layers) {
      if (!layer.state.checkInvariants()) {
        throw new AssertionError("topological invariant broken");
      }
    }
    List<Diagnosis.Open> why = new ArrayList<>(whyOpen);
    why.addAll(whyPlane);
    long tEnd = System.nanoTime();
    List<Integer> routed = new ArrayList<>();
    for (int w : wireLayer.keySet()) {
      if (ctx.conns.containsKey(w)) {
        routed.add(w);
      }
    }
    Collections.sort(routed);
    double air = 0.0;
    double length = 0.0;
    for (int w : routed) {
      air += ctx.conns.get(w).airLen;
      length += Relax.polylineLength(lines.get(w));
    }
    double copper = 0.0; // shared trunks once
    for (Layer layer : ctx.layers) {
      List<List<double[]>> on = new ArrayList<>();
      for (int w : routed) {
        if (wireLayer.get(w) == layer.index) {
          on.add(lines.get(w));
        }
      }
      copper += Relax.copperLength(on);
    }
    // A pad no trace can reach under the rules (packed closer than the clearance
    // allows, outside the board, inside a keepout) leaves its connections open too.
    int unreachable = unreachable(board, buried);
    // (a join of a plane net that was wanted is a connection like any other: routed, or open)
    int total = pairs.size() + ctx.joined.size() + unreachable;
    int done = pairs.size() + ctx.joined.size() - ctx.unrouted.size();
    RoutingResult.Stats stats = new RoutingResult.Stats();
    stats.connections = total;
    stats.routed = done;
    stats.completion = total != 0 ? (double) done / total : 1.0;
    stats.wires = routed.size();
    stats.vias = vias.size();
    stats.length = length;
    stats.copper = copper;
    stats.airwireLength = air;
    stats.lengthRatio = air != 0.0 ? length / air : Double.NaN;
    stats.ripupRounds = ctx.rounds;
    stats.cornersRounded = smoothed[0];
    stats.cornersLeftSharp = smoothed[1];
    stats.viaSites = ctx.layers.get(0).pmap.sites.size();
    // (a way out's end or a dog-bone's via stands for its ball, and may be gone from the board the
    // result has when it came to nothing: the ball is named)
    List<Integer> named = new ArrayList<>();
    for (int bp : buried) {
      Pad q = board.pad(bp);
      int id = q != null && q.boneOf >= 0 ? q.boneOf : bp;
      if (!named.contains(id)) {
        named.add(id);
      }
    }
    stats.buriedPads = List.copyOf(named);
    stats.narrowed = narrowed;
    stats.necked = necked;
    stats.endsNarrowed = endsNarrowed;
    stats.paired = joinedPairs != null ? joinedPairs.said() : "";
    stats.poured = poured;
    // (and how much of each such net is drawn narrower than its class: inside the part, where no
    // trace of its width fits; copper there, a pour or a plane area, is the board's to give)
    if (!fed.isEmpty()) {
      List<String> thin = new ArrayList<>();
      Map<Integer, String> thinOf = new HashMap<>(); // (net -> how much of it is thin, for its remark)
      for (int n : fed.keySet()) {
        double w = board.rules.width(n);
        double least = Double.POSITIVE_INFINITY;
        double len = 0.0;
        double[] worst = {0.0, 0.0, 0.0}; // (the narrow run of most resistance: its length, ohms, amperes)
        for (var e : lines.entrySet()) {
          Integer net = wireNet.get(e.getKey());
          Integer layer = wireLayer.get(e.getKey());
          if (net == null || net != n || layer == null) {
            continue;
          }
          List<double[]> pts = e.getValue();
          boolean face = layer == 0 || layer == board.layers.size() - 1; // (an outer layer)
          double[] run = {0.0, 0.0, Double.POSITIVE_INFINITY};
          for (int k = 0; k + 1 < pts.size(); k++) {
            double[] p = pts.get(k);
            double[] q = pts.get(k + 1);
            double here = board.rules.widthAt(n, layer, (p[0] + q[0]) / 2.0, (p[1] + q[1]) / 2.0);
            if (here < w - 1e-9) {
              double l = Geo.hypot(q[0] - p[0], q[1] - p[1]);
              len += l;
              least = Math.min(least, here);
              run = new double[] {run[0] + l, run[1] + Carry.ohms(l, here), Math.min(run[2], Carry.amps(here, face))};
              worst = run[1] > worst[1] ? run : worst;
            } else {
              run = new double[] {0.0, 0.0, Double.POSITIVE_INFINITY};
            }
          }
        }
        if (len > 0.0) {
          thinOf.put(
              n,
              String.format(Locale.ROOT, "%.1f", len)
                  + " mm of it is drawn "
                  + Num.g(least)
                  + " mm wide where its class asks "
                  + Num.g(w)
                  + " mm (inside the part to reach those balls, and at narrowed ends; the worst single run "
                  + Carry.said(worst[0], worst[1], worst[2])
                  + " at a 10 C rise, for copper of 35 um): give it copper there, a"
                  + " pour or a plane area, if it carries much");
          thin.add(
              board.netNames.getOrDefault(n, "net " + n)
                  + " "
                  + String.format(Locale.ROOT, "%.1f", len)
                  + " mm at "
                  + Num.g(least)
                  + " where its class asks "
                  + Num.g(w)
                  + " (worst run " + Carry.said(worst[0], worst[1], worst[2]) + ")");
        }
      }
      for (var e : fed.entrySet()) {
        String name = board.netNames.getOrDefault(e.getKey(), "net " + e.getKey());
        String narrow = thinOf.get(e.getKey());
        remarks.add(
            RoutingResult.Remark.of(
                "powered",
                narrow == null ? "info" : "warning",
                name,
                List.of(),
                List.of(),
                name + ": " + e.getValue() + " power balls joined from outside their array" + (narrow == null ? "" : ", partly narrow"),
                e.getValue()
                    + " balls of "
                    + name
                    + " in an area array (a BGA) are each joined by a trace from outside the array, not ball to ball"
                    + (narrow == null ? "" : ". " + narrow)));
      }
      if (!thin.isEmpty()) {
        powered +=
            "; drawn narrower than their class (inside the part to reach those balls, and at narrowed"
                + " ends; give them copper there, a pour or a plane area, if they carry much; the current is that of a 10 C"
                + " rise by IPC-2221, for copper of 35 um): "
                + String.join(", ", thin);
      }
    }
    stats.powered = powered;
    stats.stitched = stitched;
    stats.branched = branched;
    Set<Integer> dogboned = new HashSet<>(); // (the balls with a dog-bone: not a way out, not a plane via)
    for (Dogbone.Bone b : boned.bones()) {
      dogboned.add(b.ball());
    }
    int keptBones = 0;
    for (Dogbone.Bone b : bones) {
      keptBones += dogboned.contains(b.ball()) && byIdW.get(b.via()).isVia ? 1 : 0;
    }
    stats.dogbones = keptBones;
    stats.dogboned = boned.said();
    stats.brokenOut = broken.said().isEmpty() ? backed.said() : backed.said().isEmpty() ? broken.said() : broken.said() + "; " + backed.said();
    remarks.addAll(partRemarks("brokenOut", broken, board));
    remarks.addAll(partRemarks("brokenOut", backed, board));
    remarks.addAll(partRemarks("dogboned", boned, board));
    stats.remarks = List.copyOf(remarks);
    MainVias.count(stats);
    int first = 0;
    for (Pad p : work.pads) {
      first += p.isVia && p.fanout && p.boneOf >= 0 ? 1 : 0;
    }
    stats.fanout = planed.size() + first;
    stats.stubbed = to.etc.rr.plan.PlaneStubs.served(ctx).size();
    stats.planeLeft = unplaned.stream().map(p -> p.padId).toList();
    stats.unreachable = unreachable;
    for (Layer l : ctx.layers) {
      int n = 0;
      for (int li : wireLayer.values()) {
        n += li == l.index ? 1 : 0;
      }
      stats.wiresPerLayer.put(l.name, n);
    }
    stats.timeRoute = (tRoute - t0) / 1e9;
    stats.timeTotal = (tEnd - t0) / 1e9;
    for (Layer l : ctx.layers) {
      stats.triangles += l.pmap.numTriangles;
      stats.edges += l.pmap.numEdges;
    }
    stats.improved = better;
    stats.race = raced.race();
    List<Integer> open = new ArrayList<>(ctx.unrouted);
    Collections.sort(open);
    Map<Integer, Connection> drawnConns = ctx.conns;
    if (!endAt.isEmpty()) { // (those pulled straight end at their balls)
      drawnConns = new LinkedHashMap<>(ctx.conns);
      for (int w : wireLayer.keySet()) {
        Connection c = ctx.conns.get(w);
        if (c != null && (endAt.containsKey(c.src) || endAt.containsKey(c.dst))) {
          drawnConns.put(w, c.copy(endAt.getOrDefault(c.src, c.src), endAt.getOrDefault(c.dst, c.dst)));
        }
      }
    }
    RoutingResult result =
        new RoutingResult(
            work,
            ctx.layers,
            drawnConns,
            lines,
            wireNet,
            wireLayer,
            violations,
            open,
            vias,
            drops,
            stats);
    result.kept = routing;
    result.wireCap = wireCap;
    result.why = List.copyOf(why);
    result.viaBlame = viaBlame;
    result.escapes = List.copyOf(escapes);
    result.stuck = List.copyOf(stuck);
    // What became of the differential pairs (plan.Pairs): read from what was drawn, as the above.
    result.pairs =
        List.copyOf(Pairs.report(work, ctx.conns, open, buried, lines, wireNet, wireLayer, vias));
    if (joinedPairs != null) {
      result = PairNets.split(result, joinedPairs, options.tidy); // (the pairs' two nets from each wide trace)
      result.lostPairs = PairNets.lost(result, joinedPairs);
    }
    // What the routing leaves of the plane nets, as the CAD tool will count it (T24, plan.Planes).
    if (PLANES) {
      result.planes =
          List.copyOf(to.etc.rr.plan.Planes.count(given, work, lines, wireNet, wireLayer, wireCap));
    }
    return result;
  }

  private static Map<Integer, List<double[]>> onLayer(
      Map<Integer, List<double[]>> lines, Map<Integer, Integer> wireLayer, int index) {
    Map<Integer, List<double[]>> out = new LinkedHashMap<>();
    for (var e : wireLayer.entrySet()) {
      if (e.getValue() == index) {
        out.put(e.getKey(), lines.get(e.getKey()));
      }
    }
    return out;
  }

  static List<Layer> layers(Board board, Integer workers, MapBuilder maps) {
    List<Integer> idx = new ArrayList<>();
    for (int i = 0; i < board.layers.size(); i++) {
      idx.add(i);
    }
    List<PlanarMap> built = Parallel.run((b, i) -> maps.build(b, i), board, idx, workers, 2, null);
    List<Layer> out = new ArrayList<>();
    for (int i = 0; i < built.size(); i++) {
      out.add(new Layer(i, board.layers.get(i), built.get(i)));
    }
    return out;
  }

  /** What {@link #neck} gives: the board, and what was done ("" for nothing). */
  public record Necked(Board board, String said, List<EndNarrowed> ends, List<RoutingResult.Remark> remarks) {
    public Necked(Board board, String said) {
      this(board, said, List.of(), List.of());
    }

    public Necked(Board board, String said, List<EndNarrowed> ends) {
      this(board, said, ends, List.of());
    }
  }

  /**
   * A net drawn narrower at its ends ({@link #ends}): its class's width, the width it is drawn
   * near the pads it ends on, and those pads (ids), for the notes on the routing.
   */
  public record EndNarrowed(int net, double width, double to, List<Integer> pads) {}

  /** The sentence {@link #ends} says what it did with, after the count of nets. */
  public static final String ENDS_SAID = " no wider than the pads they end on";

  /** mm a neck-down leaves between two pads beyond the clearances: what drawing pads as polygons and inflating them takes. */
  static final double NECK_SLACK = 0.03;

  /**
   * Neck-downs inside fine-pitch area arrays ({@link #array}): where the pads of one are too close together for a trace
   * of the default width to pass between two of them with its clearance either side, but a trace of
   * at least the narrowest width the board allows ({@code Rules.minWidth}) would, the traces of the
   * nets that have a pad inside the part's courtyard (the part's own, or those of a part that stands
   * in it) are narrowed in there to the widest that passes (a BGA's ball field, say; a designer
   * necks down there by hand). Only those: a trace that ends in there may be narrow in there; one
   * of another net keeps its width, and so does not narrow, pass through and widen again. The gap of a part is the median of the distances from each of its pads
   * to the nearest other; the clearance is what the rules give a default trace beside its pads. The
   * rules' own minimum widths still hold (a class that may not be narrower keeps its width). Needs
   * the board's minimum width and the courtyards (a KiCad board beside the DSN); returns the board
   * as it was without them, or where no part needs it.
   */
  public static Necked neck(Board board) {
    Rules rules = board.rules;
    if (rules.minWidth == 0.0 || rules.locals == null || rules.locals.courtyards.isEmpty()) {
      return new Necked(board, "");
    }
    Map<Integer, Pad> byId = new HashMap<>();
    for (Pad p : board.pads) {
      byId.put(p.padId, p);
    }
    Locals l = rules.locals.copy();
    List<String> parts = new ArrayList<>();
    List<RoutingResult.Remark> remarks = new ArrayList<>();
    for (to.etc.rr.board.Component c : board.components) {
      Geometry[] yard = l.courtyards.get(c.reference);
      if (yard == null || c.pads.size() < 16) {
        continue;
      }
      Geometry shape = "back".equals(c.side) && yard[1] != null ? yard[1] : yard[0] != null ? yard[0] : yard[1];
      List<Pad> pads = new ArrayList<>();
      for (int id : c.pads) {
        Pad p = byId.get(id);
        if (p != null && !p.isVia) {
          pads.add(p);
        }
      }
      if (pads.size() < 16 || !array(pads)) {
        continue;
      }
      List<Geometry> shapes = new ArrayList<>();
      for (Pad p : pads) {
        shapes.add(p.shape);
      }
      Spatial.Tree tree = new Spatial.Tree(shapes);
      double[] gaps = new double[pads.size()];
      for (int i = 0; i < pads.size(); i++) {
        double best = Double.POSITIVE_INFINITY;
        for (int j : tree.dwithin(pads.get(i).shape, 2.0)) {
          if (j != i) {
            best = Math.min(best, pads.get(i).shape.distance(pads.get(j).shape));
          }
        }
        gaps[i] = best;
      }
      java.util.Arrays.sort(gaps);
      double gap = gaps[gaps.length / 2];
      if (!Double.isFinite(gap)) {
        continue;
      }
      // the clearance a default trace keeps from the part's pads, there
      double clearance = 0.0;
      for (Pad p : pads) {
        int layer = p.layers == null || p.layers.isEmpty() ? 0 : p.layers.iterator().next();
        double[] at = p.centre();
        long mask = rules.maskAt(at[0], at[1], layer);
        Locals.Side pad = Rules.side(p.netId, Locals.PAD, layer, rules.maskOf(p.shape, layer));
        clearance = Math.max(clearance, Drc.need(rules, Rules.track(Locals.NEUTRAL, layer, mask), pad, p.clearance));
      }
      double fit = gap - 2.0 * clearance - NECK_SLACK;
      if (fit >= rules.traceWidth - 1e-9 || fit < rules.minWidth - 1e-9) {
        continue;
      }
      double width = Math.max(rules.minWidth, Math.floor(fit / 0.005 + 1e-9) * 0.005);
      // the nets that end in there: with a pad of the part, or of a part that stands in its
      // courtyard (a capacitor or a net tie under a BGA)
      Set<Integer> own = new java.util.TreeSet<>();
      for (Pad p : board.pads) {
        if (p.netId >= 0 && !p.isVia && p.boneOf < 0) {
          double[] at = p.centre();
          if (shape.contains(Geo.point(at[0], at[1]))) {
            own.add(p.netId);
          }
        }
      }
      for (Pad p : pads) {
        if (p.netId >= 0) {
          own.add(p.netId);
        }
      }
      int bit = l.area("neck-down of " + c.reference, shape, null);
      l.ends.put(bit, new Locals.End(Set.copyOf(own), width, true));
      parts.add(c.reference + " to " + Num.g(width) + " mm");
      remarks.add(
          RoutingResult.Remark.of(
              "necked",
              "info",
              "",
              List.of(),
              List.of(c.reference),
              c.reference + ": traces " + Num.g(width) + " mm wide inside it",
              c.reference
                  + "'s pads stand too close together for a trace of the default width to pass between two of them"
                  + " with its clearances. Inside its courtyard the traces of the "
                  + own.size()
                  + " nets that end there are drawn "
                  + Num.g(width)
                  + " mm wide; outside it they have their own width"));
    }
    if (parts.isEmpty()) {
      return new Necked(board, "");
    }
    l.prepare(Kicad.reach(rules, l));
    Board out = board.shallowCopy();
    out.rules = rules.copy();
    out.rules.locals = l;
    return new Necked(out, "traces necked down inside " + String.join(", ", parts), List.of(), List.copyOf(remarks));
  }

  /**
   * T7, on ({@code -Dwe.neckShut=false} off): {@link #neckShut}, the neck-down inside the courtyard of a part
   * whose pads no trace reaches at the default width.
   */
  static final boolean NECK_SHUT = !"false".equals(System.getProperty("we.neckShut"));

  /**
   * T7 ({@code -Dwe.ringApart}, off): the pads of one net on a part that {@link #neckShut} necks are
   * each joined from outside the part, not to each other ({@code Board.shutParts}, {@code
   * Context.decompose}; as an array's power balls are). PCBWorld 0024: the four ground bars round a
   * microphone's signal pads, joined bar to bar across the ring's corners, left one corner for the
   * three nets inside.
   */
  static final boolean RING_APART = Boolean.getBoolean("we.ringApart");

  /** What {@link #neckShut} gives: the board, its layers and what was necked ("" nothing). */
  public record NeckedShut(Board board, List<Layer> layers, String said, List<RoutingResult.Remark> remarks) {
    public NeckedShut(Board board, List<Layer> layers, String said) {
      this(board, layers, said, List.of());
    }
  }

  /**
   * Neck-downs for the parts that have a pad no trace reaches at the default width ({@code buried}:
   * the copper beside it stands nearer than a trace and its clearances) and a courtyard: the traces
   * of the nets that have a pad inside the courtyard are narrowed in there, halfway down to the
   * narrowest trace the board allows if that reaches more of the part's pads, else down to it. Only
   * those nets, and only in there: a trace that ends in a courtyard may be narrow in it, one of
   * another net keeps its width. A part none of that helps stays as it was. (A part {@link #neck}
   * necked already is one of these only if its pads are still shut. {@link #reach}, the option
   * {@code --narrow-nets}, narrows such a net all along instead.) PCBWorld 0024: a microphone's four
   * signal pads in a ring of ground pads, the ring's corner gaps 0.566 and 0.532 mm where a 0.254 mm
   * trace with its clearances needs 0.559.
   */
  static NeckedShut neckShut(Board board, List<Layer> layers, List<Integer> buried, Integer workers, MapBuilder maps) {
    Rules rules = board.rules;
    if (rules.minWidth == 0.0 || rules.locals == null || rules.locals.courtyards.isEmpty()) {
      return new NeckedShut(board, layers, "");
    }
    Set<Integer> shut = new HashSet<>(buried);
    Board at = board;
    List<Layer> built = layers;
    List<String> parts = new ArrayList<>();
    List<RoutingResult.Remark> remarks = new ArrayList<>();
    double half = Math.floor((rules.traceWidth + rules.minWidth) / 2.0 / 0.005 + 1e-9) * 0.005;
    for (to.etc.rr.board.Component c : board.components) {
      int before = 0;
      for (int id : c.pads) {
        before += shut.contains(id) ? 1 : 0;
      }
      Geometry[] yard = rules.locals.courtyards.get(c.reference);
      if (before == 0 || yard == null) {
        continue;
      }
      Geometry shape = "back".equals(c.side) && yard[1] != null ? yard[1] : yard[0] != null ? yard[0] : yard[1];
      if (shape == null) {
        continue;
      }
      // the nets that end in there: with a pad of the part, or of a part that stands in its courtyard
      Set<Integer> own = new java.util.TreeSet<>();
      Set<Integer> mine = new HashSet<>(c.pads);
      for (Pad p : board.pads) {
        if (p.netId >= 0 && !p.isVia && p.boneOf < 0) {
          double[] xy = p.centre();
          if (mine.contains(p.padId) || shape.contains(Geo.point(xy[0], xy[1]))) {
            own.add(p.netId);
          }
        }
      }
      for (double width : new double[] {Math.max(rules.minWidth, half), rules.minWidth}) {
        if (!(width < rules.traceWidth - 1e-9) || at.rules.locals.areas.size() >= 62) {
          continue;
        }
        Locals l = at.rules.locals.copy();
        int bit = l.area("neck-down of " + c.reference + " to " + Num.g(width), shape, null);
        l.ends.put(bit, new Locals.End(Set.copyOf(own), width));
        l.prepare(Kicad.reach(at.rules, l));
        Board trial = at.shallowCopy();
        trial.rules = at.rules.copy();
        trial.rules.locals = l;
        List<Layer> tried = layers(trial, workers, maps);
        Set<Integer> still = new HashSet<>(Context.decompose(trial, tried).buried());
        int after = 0;
        for (int id : c.pads) {
          after += still.contains(id) ? 1 : 0;
        }
        if (after < before) {
          at = trial;
          if (RING_APART) {
            Set<String> refs = new java.util.TreeSet<>(at.shutParts);
            refs.add(c.reference);
            at.shutParts = refs;
            // (the pairs of its nets change with it, and with them what is buried: the maps as they are)
          }
          built = tried;
          shut = still;
          parts.add(c.reference + " to " + Num.g(width) + " mm");
          remarks.add(
              RoutingResult.Remark.of(
                  "necked",
                  "info",
                  "",
                  List.of(),
                  List.of(c.reference),
                  c.reference + ": traces " + Num.g(width) + " mm wide inside it, to reach its pads",
                  "Some of "
                      + c.reference
                      + "'s pads stand closer to other copper than a trace of the default width and its clearances"
                      + " allow. Inside its courtyard the traces of the nets that end there are drawn "
                      + Num.g(width)
                      + " mm wide, so that they reach those pads; outside it they have their own width"));
          break;
        }
      }
    }
    return parts.isEmpty()
        ? new NeckedShut(board, layers, "")
        : new NeckedShut(at, built, "traces necked down inside " + String.join(", ", parts) + " to reach its pads", List.copyOf(remarks));
  }

  /**
   * The remark on what {@code r} laid ({@code plan.Breakout}'s ways out, {@code plan.Dogbone}'s
   * vias): its line, with the parts it laid them at ({@link RoutingResult.Stats#remarks}).
   */
  static List<RoutingResult.Remark> partRemarks(String topic, Dogbone.Result r, Board board) {
    if (r.said().isEmpty()) {
      return List.of();
    }
    Map<Integer, String> refOf = new HashMap<>();
    for (to.etc.rr.board.Component c : board.components) {
      for (int id : c.pads) {
        refOf.put(id, c.reference);
      }
    }
    Set<String> parts = new java.util.TreeSet<>();
    for (Dogbone.Bone b : r.bones()) {
      String ref = refOf.get(b.ball());
      if (ref != null) {
        parts.add(ref);
      }
    }
    String line = r.said();
    String title = Character.toUpperCase(line.charAt(0)) + line.substring(1);
    int cut = title.indexOf(" (");
    return List.of(
        RoutingResult.Remark.of(topic, "info", "", List.of(), List.copyOf(parts), cut > 0 ? title.substring(0, cut) : title, line));
  }

  /**
   * On ({@code -Dwe.branches.viaEnd=false}: the earlier way): the area in which a branch stays narrow at the via it
   * goes to reaches over the foreign copper beside that via, as the area at a pad does ({@link #endZone}).
   */
  static final boolean VIA_END_ZONE = !"false".equals(System.getProperty("we.branches.viaEnd"));

  /** What {@link #branches} gives: the board, and a connection for each pad. */
  public record Branched(Board board, List<Context.NetPair> pairs) {}

  /**
   * Connections for the pads of plane nets that have no place for a via to their plane on the
   * empty board ({@code left}, from {@code Fanout.before}: no copper of the plane within reach of
   * the pad, mostly; a resistor's pad some millimetres from the plane it belongs to). Each is to
   * be joined by a trace to the nearest copper of its net that is in the plane: a via the fanout
   * placed for another pad, a dog-bone's, or a pad the plane reaches. They are routed with the
   * signals, on the layers
   * traces run on, at the width of the net's class and no wider than the pad and the via near
   * those ({@link #ends}'s areas, where the rules have areas left). The board returned names the
   * nets as routed ({@code Board.branchNets}); the input is not changed.
   *
   * <p>The area at the far end is an end's area ({@link #endZone}) at a via as at a pad: it reaches over the foreign
   * copper beside the via too. (It was the via grown by the trace's width and no more, so a 2 mm trace came to its via
   * at full width past the other pad of the capacitor the via stands beside, 1.185 mm from it where 1.201 is asked: on
   * the mainboard the branch to R1401-2 of +5V was dropped for that in 5 of 40 variants, the same fault each time.)
   */
  public static Branched branches(Board board, List<Diagnosis.Open> left) {
    return branches(board, left, Set.of());
  }

  /** As {@link #branches(Board, List)}; the pads {@code toHave} count as in their plane too (they are to get a via). */
  static Branched branches(Board board, List<Diagnosis.Open> left, Set<Integer> toHave) {
    Rules rules = board.rules;
    Map<Integer, Pad> byId = new HashMap<>();
    Map<Integer, List<Pad>> standing = new LinkedHashMap<>();
    Set<Integer> lonely = new HashSet<>();
    for (Pad p : Fanout.lonely(board)) {
      lonely.add(p.padId);
    }
    for (Pad p : board.pads) {
      byId.put(p.padId, p);
      if (!board.planeNets.contains(p.netId)) {
        continue;
      }
      // in its plane: a via the fanout placed or a dog-bone's, or a pad its plane reaches
      if (p.isVia
          ? (p.fanout || p.boneOf >= 0)
          : (p.terminal() && (!lonely.contains(p.padId) || toHave.contains(p.padId)))) {
        standing.computeIfAbsent(p.netId, k -> new ArrayList<>()).add(p);
      }
    }
    List<Context.NetPair> pairs = new ArrayList<>();
    Map<Integer, List<Geometry>> zones = new LinkedHashMap<>();
    Map<Integer, Double> least = new LinkedHashMap<>();
    for (Diagnosis.Open o : left) {
      Pad pad = byId.get(o.src());
      if (pad == null || !o.planePad() || !pad.terminal()) {
        continue;
      }
      double[] at = pad.centre();
      Pad best = null;
      double near = Double.POSITIVE_INFINITY;
      for (Pad v : standing.getOrDefault(pad.netId, List.of())) {
        double[] c = v.centre();
        double dist = Geo.hypot(c[0] - at[0], c[1] - at[1]);
        if (dist < near) {
          near = dist;
          best = v;
        }
      }
      if (best == null) {
        continue;
      }
      pairs.add(new Context.NetPair(pad.netId, pad.padId, best.padId));
      double width = rules.width(pad.netId);
      org.locationtech.jts.geom.Envelope box = pad.shape.getEnvelopeInternal();
      zones.computeIfAbsent(pad.netId, k -> new ArrayList<>()).add(endZone(board, pad, width));
      zones.get(pad.netId).add(best.isVia && !VIA_END_ZONE ? Geo.buffer(best.shape, width) : endZone(board, best, width));
      least.merge(pad.netId, endWidth(board, pad, Math.min(Math.min(box.getWidth(), box.getHeight()), rules.viaDiameter(pad.netId))), Math::min);
      if (!best.isVia) {
        org.locationtech.jts.geom.Envelope other = best.shape.getEnvelopeInternal();
        least.merge(pad.netId, endWidth(board, best, Math.min(other.getWidth(), other.getHeight())), Math::min);
      }
    }
    if (pairs.isEmpty()) {
      return new Branched(board, List.of());
    }
    Board out = board.shallowCopy();
    out.branchNets = new java.util.LinkedHashSet<>(zones.keySet());
    if (rules.minWidth != 0.0 && rules.locals != null) {
      Locals l = rules.locals.copy();
      boolean any = false;
      for (var e : zones.entrySet()) {
        int n = e.getKey();
        double to = least.get(n);
        if (l.areas.size() >= 63 || rules.width(n) < ENDS * to) {
          continue;
        }
        int bit =
            l.area(
                "branches of " + board.netNames.getOrDefault(n, "net " + n),
                org.locationtech.jts.operation.union.UnaryUnionOp.union(e.getValue()),
                null);
        l.ends.put(bit, new Locals.End(Set.of(n), to));
        any = true;
      }
      if (any) {
        l.prepare(Kicad.reach(rules, l));
        out.rules = rules.copy();
        out.rules.locals = l;
      }
    }
    return new Branched(out, pairs);
  }

  /** How much wider than the pads it ends on a trace must be for {@link #ends} to narrow it there. */
  static final double ENDS = 1.25;

  /**
   * T117 ({@code -Dwe.ends.rowFits=false} goes back): a pin of a {@link #rows row} of its net's pins keeps the trace's
   * full width only where a trace that wide, ending on the pin's own middle, keeps its clearance from the foreign copper
   * beside the row. The trace ends on one pin, not on the middle of the row: at the row's last pin half of it stands
   * out towards the next pin of the part, which is another net's (two +3V3 pins of 0.25 mm at 0.5 mm, a 0.5 mm trace:
   * 0.129 mm from the pin beside them where 0.15 is asked, the connection taken off for it on every run; the designer
   * made those ends 0.3 mm). Such a pin gets an end area as wide as fits there ({@link #rowFits}).
   */
  static final boolean ROW_FITS = !"false".equals(System.getProperty("we.ends.rowFits"));

  /**
   * T117 ({@code -Dwe.ends.onMiddle=false} goes back): a pad gets an end area also where its box is as wide as the
   * trace but a trace that wide, ending on the pad's middle, does not keep its clearance from the foreign copper
   * beside it ({@link #rowFits}); the end is as wide as fits there. {@link #ends} judges a pad by the narrower side of
   * its box, which for a pad that stands at an angle is not the pad's width: a pin 0.25 mm wide of a chip at 45 degrees
   * has a box 0.7 mm square, a 0.6 mm supply trace counted as narrower than the pad, and it ended on the pin at its
   * full width, 0.39 mm from the pin beside it where 0.5 is asked. For a pad that stands upright the two measures
   * agree, and nothing changes.
   */
  static final boolean ON_MIDDLE = !"false".equals(System.getProperty("we.ends.onMiddle"));

  /**
   * T117 ({@code -Dwe.ends.rowBeside=false} goes back): what fits on a pin's middle ({@link #rowFits}) is also what the
   * end on the pin beside it leaves, where that pin is one of a row of its own net's pins. Such a pin's end may be wider
   * than the pin, so the room beside it is not what its copper leaves: two rows of two nets side by side (0.25 mm pins
   * at 0.5 mm, 0.4 mm traces that keep 0.2) each got an end of 0.345 mm, which clears the other's pin and stands
   * 0.155 mm from the other's end; one of the two connections was taken off for it on every run. The two ends share
   * what is between the pins' middles.
   */
  static final boolean ROW_BESIDE = !"false".equals(System.getProperty("we.ends.rowBeside"));

  /** {@link #rowFits(Board, Pad, Set)} by the copper beside the pad alone. */
  static double rowFits(Board board, Pad pad) {
    return rowFits(board, pad, null);
  }

  /**
   * How wide a trace of a pad's net can be that ends on the pad's middle, by the foreign pads and other copper beside
   * the pad: twice what the nearest of them leaves between the middle and the trace's clearance from it, a step of
   * 5 um under what fits exactly (as {@link #endWidth}); infinite where nothing stands near. Of the pads in
   * {@code rowPins} (those of a row of their own net's pins, whose end may be wider than the pad; null: none) also
   * what an end as wide on that pad's middle leaves ({@link #ROW_BESIDE}).
   */
  static double rowFits(Board board, Pad pad, Set<Integer> rowPins) {
    Rules rules = board.rules;
    double[] at = pad.centre();
    org.locationtech.jts.geom.Point middle = Geo.point(at[0], at[1]);
    double far = rules.width(pad.netId) / 2.0 + rules.widestAny() + rules.margin;
    double least = Double.POSITIVE_INFINITY;
    for (int layer = 0; layer < board.layers.size(); layer++) {
      if (!pad.on(layer) || !board.traces(layer)) {
        continue;
      }
      Locals.Side trace = Rules.track(pad.netId, layer, rules.maskAt(at[0], at[1], layer));
      for (Pad q : board.padsOn(layer)) {
        if (q == pad || (q.netId >= 0 && q.netId == pad.netId)) {
          continue;
        }
        double d = q.shape.getEnvelopeInternal().distance(middle.getEnvelopeInternal());
        if (d > far) {
          continue;
        }
        Locals.Side side = Rules.side(q.netId, q.isVia ? Locals.VIA : Locals.PAD, layer, rules.maskOf(q.shape, layer));
        least = Math.min(least, 2.0 * (q.shape.distance(middle) - Drc.need(rules, trace, side, q.clearance)));
        if (ROW_BESIDE && rowPins != null && rowPins.contains(q.padId) && !q.isVia && q.netId >= 0) {
          // (an end as wide on that pin's middle: the two keep the traces' clearance between them)
          double[] c = q.centre();
          Locals.Side other = Rules.track(q.netId, layer, rules.maskAt(c[0], c[1], layer));
          double across = new org.locationtech.jts.algorithm.MinimumDiameter(q.shape).getLength();
          least = Math.min(least, q.shape.distance(middle) + across / 2.0 - Drc.need(rules, trace, other, 0.0));
        }
      }
      for (to.etc.rr.board.Obstacle o : board.obstaclesOn(layer)) {
        if ((o.netId >= 0 && o.netId == pad.netId) || o.shape.getEnvelopeInternal().distance(middle.getEnvelopeInternal()) > far) {
          continue;
        }
        Locals.Side side = Rules.side(o.netId, Locals.OTHER, layer, rules.maskOf(o.shape, layer));
        least = Math.min(least, 2.0 * (o.shape.distance(middle) - Drc.need(rules, trace, side, o.clearance)));
      }
    }
    return Double.isInfinite(least) ? least : Math.floor(least / 0.005 + 1e-9) * 0.005 - 0.005;
  }

  /**
   * The rows of a net's pins: pads of one part, of the net, on the same layers, each nearer to the
   * next than the net's trace is wide, with no other net's pad in the hull of the two (a power
   * transistor's drain pins 5 to 8). A trace ending there lies across the row as across one pad,
   * so it is as narrow as the row, not as one pin of it (the user, 2026-11-22: Q2's pins at 0.6
   * made the 2 mm trace to F1 0.6 all along). Pad id -> the row's width (the narrower side of its
   * box), for the pads of rows of two or more.
   */
  static Map<Integer, Double> rows(Board board, List<Integer> pads, Map<Integer, Pad> byId, double width) {
    Map<Integer, Integer> partOf = new HashMap<>();
    for (int c = 0; c < board.components.size(); c++) {
      for (int id : board.components.get(c).pads) {
        partOf.put(id, c);
      }
    }
    List<Pad> own = new ArrayList<>();
    for (int id : pads) {
      Pad p = byId.get(id);
      if (p != null && !p.isVia && p.boneOf < 0 && partOf.containsKey(id)) {
        own.add(p);
      }
    }
    int k = own.size();
    int[] root = new int[k];
    for (int i = 0; i < k; i++) {
      root[i] = i;
    }
    for (int i = 0; i < k; i++) {
      Pad a = own.get(i);
      for (int j = i + 1; j < k; j++) {
        Pad b = own.get(j);
        if (!partOf.get(a.padId).equals(partOf.get(b.padId))
            || !java.util.Objects.equals(a.layers, b.layers)
            || a.shape.distance(b.shape) >= width - 1e-9
            || foreignIn(board, a, a.shape.union(b.shape).convexHull())) {
          continue;
        }
        int ra = find(root, i);
        int rb = find(root, j);
        if (ra != rb) {
          root[Math.max(ra, rb)] = Math.min(ra, rb);
        }
      }
    }
    Map<Integer, List<Pad>> groups = new LinkedHashMap<>();
    for (int i = 0; i < k; i++) {
      groups.computeIfAbsent(find(root, i), x -> new ArrayList<>()).add(own.get(i));
    }
    Map<Integer, Double> out = new HashMap<>();
    for (List<Pad> g : groups.values()) {
      if (g.size() < 2) {
        continue;
      }
      org.locationtech.jts.geom.Envelope box = new org.locationtech.jts.geom.Envelope();
      for (Pad p : g) {
        box.expandToInclude(p.shape.getEnvelopeInternal());
      }
      double side = Math.min(box.getWidth(), box.getHeight());
      for (Pad p : g) {
        out.put(p.padId, side);
      }
    }
    return out;
  }

  private static int find(int[] root, int i) {
    while (root[i] != i) {
      root[i] = root[root[i]];
      i = root[i];
    }
    return i;
  }

  /** Whether another net's pad on a layer of {@code pad}'s, or an obstacle, lies in {@code area}. */
  private static boolean foreignIn(Board board, Pad pad, Geometry area) {
    org.locationtech.jts.geom.Envelope box = area.getEnvelopeInternal();
    for (int layer = 0; layer < board.layers.size(); layer++) {
      if (!pad.on(layer)) {
        continue;
      }
      for (Pad q : board.padsOn(layer)) {
        if (q.netId != pad.netId && box.intersects(q.shape.getEnvelopeInternal()) && area.intersects(q.shape)) {
          return true;
        }
      }
      for (to.etc.rr.board.Obstacle o : board.obstaclesOn(layer)) {
        if (o.netId != pad.netId && box.intersects(o.shape.getEnvelopeInternal()) && area.intersects(o.shape)) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * By how much the copper beside a pad stands nearer to it than a trace of the pad's net may come
   * to that copper there (0: none does). A pin at exactly its class's clearance from the pins
   * beside it leaves a trace as wide as itself nothing for the routing margin: the trace that
   * leaves it must be narrower than the pad by twice this.
   */
  static double pinched(Board board, Pad pad) {
    Rules rules = board.rules;
    double[] at = pad.centre();
    double far = rules.widestAny() + rules.margin;
    org.locationtech.jts.geom.Envelope box = pad.shape.getEnvelopeInternal();
    double most = 0.0;
    for (int layer = 0; layer < board.layers.size(); layer++) {
      if (!pad.on(layer) || !board.traces(layer)) {
        continue;
      }
      Locals.Side trace = Rules.track(pad.netId, layer, rules.maskAt(at[0], at[1], layer));
      for (Pad q : board.padsOn(layer)) {
        if (q == pad || (q.netId >= 0 && q.netId == pad.netId) || box.distance(q.shape.getEnvelopeInternal()) > far) {
          continue;
        }
        Locals.Side side = Rules.side(q.netId, q.isVia ? Locals.VIA : Locals.PAD, layer, rules.maskOf(q.shape, layer));
        most = Math.max(most, Drc.need(rules, trace, side, q.clearance) - pad.shape.distance(q.shape));
      }
      for (to.etc.rr.board.Obstacle o : board.obstaclesOn(layer)) {
        if ((o.netId >= 0 && o.netId == pad.netId) || box.distance(o.shape.getEnvelopeInternal()) > far) {
          continue;
        }
        Locals.Side side = Rules.side(o.netId, Locals.OTHER, layer, rules.maskOf(o.shape, layer));
        most = Math.max(most, Drc.need(rules, trace, side, o.clearance) - pad.shape.distance(o.shape));
      }
    }
    return most;
  }

  /**
   * Whether a trace {@code width} wide that ends on a pad {@code side} across needs an end area
   * whatever its width against the pad's ({@link #ENDS}): the pad is {@link #pinched}, or the trace
   * stands out of it by more than the routing margin on either side. That copper takes room beside
   * the pad that no gap counts, and the margin is all the slack a trace routed past the pad has.
   * (A 0.6 mm trace on a 0.561 mm pad stands out by 0.0195; on a 0.59 mm pad by 0.005, within a
   * margin of 0.01.)
   */
  static boolean squeezed(Board board, Pad pad, double side, double width) {
    return pinched(board, pad) > 1e-9 || (Fanout.ENDS_BESIDE && Fanout.besideEnds(board, pad) > 1e-9) || (width - side) / 2.0 > board.rules.margin + 1e-9;
  }

  /**
   * The area round a pad in which a trace {@code width} wide that ends on it stays narrow: within
   * the trace's width of the pad (where the full width begins, its round end then does not reach
   * back to the pad), and as far from the foreign copper beside the pad as the trace at its full
   * width must keep from that: else, just outside the area, the wide trace stands too near the
   * pin next to the one it left. "Beside the pad": within the trace's width of it, and the other
   * pads of those parts from one to the next while each is that near to the area so far (along a
   * row of pins, to the end of the row).
   */
  static Geometry endZone(Board board, Pad pad, double width) {
    Rules rules = board.rules;
    double keep = width / 2.0 + rules.widestAny() + 0.01;
    double beside = width + 1e-6; // (a row whose gap is the width exactly is beside the pad at every pin, however the gap was rounded)
    List<Geometry> parts = new ArrayList<>();
    parts.add(Geo.buffer(pad.shape, width));
    Map<Integer, Component> partOf = new HashMap<>();
    for (Component c : board.components) {
      for (int id : c.pads) {
        partOf.put(id, c);
      }
    }
    Set<Integer> taken = new HashSet<>();
    Set<Component> comps = new java.util.LinkedHashSet<>();
    org.locationtech.jts.geom.Envelope box = pad.shape.getEnvelopeInternal();
    List<Pad> others = new ArrayList<>(); // foreign pads on a layer of the pad's that takes traces
    for (int layer = 0; layer < board.layers.size(); layer++) {
      if (!pad.on(layer) || !board.traces(layer)) {
        continue;
      }
      for (Pad q : board.padsOn(layer)) {
        if (q != pad && !(q.netId >= 0 && q.netId == pad.netId) && !others.contains(q)) {
          others.add(q);
        }
      }
      for (to.etc.rr.board.Obstacle o : board.obstaclesOn(layer)) {
        if (!(o.netId >= 0 && o.netId == pad.netId)
            && box.distance(o.shape.getEnvelopeInternal()) < beside
            && o.shape.distance(pad.shape) < beside) {
          parts.add(Geo.buffer(o.shape, keep));
        }
      }
    }
    for (Pad q : others) {
      if (box.distance(q.shape.getEnvelopeInternal()) < beside && q.shape.distance(pad.shape) < beside) {
        parts.add(Geo.buffer(q.shape, keep));
        taken.add(q.padId);
        if (partOf.containsKey(q.padId)) {
          comps.add(partOf.get(q.padId));
        }
      }
    }
    if (parts.size() == 1) {
      return parts.get(0);
    }
    Geometry zone = org.locationtech.jts.operation.union.UnaryUnionOp.union(parts);
    // along the rows of those parts. (A pad is near the area so far when it is near one of the pieces the area is made
    // of, and only those of the round before can be new to it: measured against the whole area each round, a ring
    // round a chip of 56 pins took seconds a net.)
    List<Geometry> last = parts;
    boolean more = !comps.isEmpty();
    while (more) {
      more = false;
      List<Geometry> add = new ArrayList<>();
      for (Pad q : others) {
        if (taken.contains(q.padId) || !comps.contains(partOf.get(q.padId))) {
          continue;
        }
        org.locationtech.jts.geom.Envelope at = q.shape.getEnvelopeInternal();
        for (Geometry g : last) {
          if (g.getEnvelopeInternal().distance(at) < keep && q.shape.distance(g) < keep) {
            add.add(Geo.buffer(q.shape, keep));
            taken.add(q.padId);
            break;
          }
        }
      }
      if (!add.isEmpty()) {
        last = List.copyOf(add);
        add.add(zone);
        zone = org.locationtech.jts.operation.union.UnaryUnionOp.union(add);
        more = true;
      }
    }
    return zone;
  }

  /**
   * On ({@code -Dwe.endsLeast=false} off; the user, 2026-12-02): an end is as narrow as its pad down to the board's
   * least width, not only down to the board's own trace width. (PCBWorld 0071: every trace 2 mm, a
   * pad of 1.9 mm; the end "no wider than its pad" stayed 2 mm, 0.05 out of the pad on each side,
   * and the 2 mm trace passing the pad was drawn 0.026 to 0.035 mm too near it.)
   */
  static final boolean ENDS_LEAST = !"false".equals(System.getProperty("we.endsLeast"));

  /**
   * The width of a trace's end on a pad {@code side} across: the pad's, in steps of 5 um, not under
   * the board's trace width; less where the pad is {@link #pinched} (then down to the board's
   * minimum width, a step under what fits exactly; a pad no trace of that width leaves either
   * keeps the first).
   */
  static double endWidth(Board board, Pad pad, double side) {
    Rules rules = board.rules;
    double least = ENDS_LEAST ? rules.minWidth : Math.max(rules.traceWidth, rules.minWidth);
    double w = Math.max(least, Math.floor(side / 0.005 + 1e-9) * 0.005);
    // (copper that stays takes its shortfall from this end on its side; the end on the pad beside it gives way as much
    // as this one, so the two share theirs)
    double by = Math.max(2.0 * pinched(board, pad), Fanout.ENDS_BESIDE ? Fanout.besideEnds(board, pad) : 0.0);
    if (by > 1e-9) {
      double fit = Math.floor((side - by) / 0.005 + 1e-9) * 0.005 - 0.005;
      if (fit >= rules.minWidth - 1e-9) {
        w = Math.min(w, fit);
      }
    }
    return w;
  }

  /**
   * On ({@code -Dwe.endsAlways=false} off): {@link #ends} also on a board without local rules
   * (KiCad files with no rule area, courtyard or local clearance). There a trace wider than the pads
   * it ends on kept its width to the pad's middle, its end standing out of the pad on both sides,
   * and the traces that pass the pad at their clearance from it were drawn into that end (PCBWorld
   * 0045: a 1.07 mm trace on pads of 0.6 and 0.5 mm, its neighbours 0.23 and 0.06 mm too near).
   */
  static final boolean ENDS_ALWAYS = !"false".equals(System.getProperty("we.endsAlways"));

  /**
   * Narrower ends: a net whose trace is wider than some of its pads, or cannot leave one at its
   * width for the pads beside it ({@link #pinched}), is routed, near
   * each such pad, no wider than the narrowest of them (never under the board's own trace width,
   * nor under a minimum the rules give it there); everywhere else it keeps its width. A trace
   * that stands out of the pad it ends on takes room beside the pad that no gap counts, and what
   * is routed past the pad is drawn through its copper; a designer necks the last stretch down.
   * (Only where the trace is a quarter wider than that at least, {@link #ENDS}, or where it would
   * stand out of the pad by more than the margin, {@link #squeezed}.)
   * "Near": within the trace's own width of the pad, so that where the full width begins its
   * round end does not reach back to the pad. One area a net and layer set, while the rules have
   * areas left (the widest nets first). Needs the local rules (a KiCad board beside the DSN) and
   * the board's minimum width, as {@link #neck}; returns the board as it was without them, or
   * where no net needs it.
   */
  public static Necked ends(Board board) {
    return ends(board, ENDS_SHARED, ENDS_TO_NECK ? leftToNeck(board).keySet() : Set.of(), null);
  }

  /**
   * T78 (the default since 2026-12-26; {@code -Dwe.ends.shared=false} goes back): nets whose end areas are nearly the same share one. {@link #endZone} runs
   * an area on along the row of pins its pad stands in, so at a chip with fine pins every net of the chip gets the whole
   * ring round the chip, each its own (43 on top of each other at an upright RP2040), and every trace and pad there is
   * cut by each of them. With it an area that lies for {@link #SAME} of both in one made before it, of the same width
   * and layers, is not made: its net is added to that one, whose shape becomes the two together.
   */
  static final boolean ENDS_SHARED = !"false".equals(System.getProperty("we.ends.shared"));

  /** The part of the larger of two end areas that must lie in the other for the two to be one ({@link #ENDS_SHARED}). */
  static final double SAME = 0.9;

  /**
   * T78 (the default since 2026-12-26; {@code -Dwe.ends.toNeck=false} goes back): a part most of whose pads are only pinched is left to its neck. A pad as wide
   * as the trace, with its neighbours at the clearance exactly, gets an end area a few hundredths narrower than the
   * trace; then no pad of the part counts as shut in, and {@link #neckShut} does not neck the part inside its courtyard,
   * which gives more: the nets are narrow under the part too, where their vias stand (two rp2040-devboards with the chip
   * upright: 12 and 13 connections open with the neck, 13 and 15 with the end areas). With it the pads of a part with a
   * courtyard, {@link #NECK_SHARE} of whose pads are such, get no end area ({@link #leftToNeck}); those that no neck
   * narrows enough after all get theirs then ({@link #notNecked}).
   */
  static final boolean ENDS_TO_NECK = !"false".equals(System.getProperty("we.ends.toNeck"));

  /** The share of a part's pads that must be only pinched for the part to be left to its neck ({@link #ENDS_TO_NECK}). */
  static final double NECK_SHARE = 0.5;

  /**
   * The pads that are as wide as their net's trace or wider and that the copper beside them leaves less than that
   * ({@link #endWidth}), of the parts that have a courtyard and {@link #NECK_SHARE} of whose pads with a net are such:
   * pad -> the width of its end. For {@link #ENDS_TO_NECK}.
   */
  static Map<Integer, Double> leftToNeck(Board board) {
    Rules rules = board.rules;
    if (rules.minWidth == 0.0 || rules.locals == null || rules.locals.courtyards.isEmpty()) {
      return Map.of();
    }
    Map<Integer, Pad> byId = new HashMap<>();
    for (Pad p : board.pads) {
      byId.put(p.padId, p);
    }
    // (every pad with a net, those of the plane nets and of the nets this run leaves alone too: it is the part that is
    // judged, the same in every stage)
    Map<Integer, Double> only = new HashMap<>();
    for (Pad p : board.pads) {
      if (p.netId < 0 || p.isVia || p.boneOf >= 0) {
        continue;
      }
      double width = rules.width(p.netId);
      double near = width + 2.0 * (rules.widestAny() + rules.margin);
      org.locationtech.jts.geom.Envelope box = p.shape.getEnvelopeInternal();
      double side = Math.min(box.getWidth(), box.getHeight());
      if (side >= near || side < width - 1e-9) {
        continue; // (too large to be pinched, or narrower than the trace: an end area whatever stands beside it)
      }
      double end = endWidth(board, p, side);
      if (end < width - 1e-9) {
        only.put(p.padId, end);
      }
    }
    Map<Integer, Double> out = new LinkedHashMap<>();
    for (Component c : board.components) {
      Geometry[] yard = rules.locals.courtyards.get(c.reference);
      if (yard == null || (yard[0] == null && yard[1] == null)) {
        continue;
      }
      int pads = 0;
      List<Integer> such = new ArrayList<>();
      for (int id : c.pads) {
        Pad p = byId.get(id);
        if (p == null || p.isVia || p.netId < 0) {
          continue;
        }
        pads++;
        if (only.containsKey(id)) {
          such.add(id);
        }
      }
      if (!such.isEmpty() && such.size() >= NECK_SHARE * pads) {
        for (int id : such) {
          out.put(id, only.get(id));
        }
      }
    }
    return out;
  }

  /**
   * Of the pads {@link #leftToNeck} left out, those no area of the rules gives their net a trace as narrow as their end
   * needs: no part's neck holds the pad, or it is wider than that.
   */
  static Set<Integer> notNecked(Board board, Map<Integer, Double> left) {
    Locals l = board.rules.locals;
    Map<Integer, Pad> byId = new HashMap<>();
    for (Pad p : board.pads) {
      byId.put(p.padId, p);
    }
    Set<Integer> out = new java.util.TreeSet<>();
    for (var e : left.entrySet()) {
      Pad p = byId.get(e.getKey());
      if (p == null) {
        continue;
      }
      boolean necked = false;
      if (l != null) {
        for (var x : l.ends.entrySet()) {
          Locals.Area a = l.areas.get(x.getKey());
          if (x.getValue().nets().contains(p.netId)
              && x.getValue().width() <= e.getValue() + 1e-9
              && (a.layers == null || p.layers == null || a.layers.containsAll(p.layers))
              && a.shape.covers(p.shape)) {
            necked = true;
            break;
          }
        }
      }
      if (!necked) {
        out.add(e.getKey());
      }
    }
    return out;
  }

  /** What is said of the nets given end areas ({@link #ENDS_SAID}). */
  private static String endsSaid(List<EndNarrowed> ends) {
    Set<Integer> named = new HashSet<>();
    for (EndNarrowed e : ends) {
      named.add(e.net());
    }
    return named.size() + (named.size() == 1 ? " net ends" : " nets end") + ENDS_SAID;
  }

  /** As {@link #ends(Board)}; {@code shared}: as {@link #ENDS_SHARED} has it. */
  static Necked ends(Board board, boolean shared) {
    return ends(board, shared, Set.of(), null);
  }

  /**
   * As {@link #ends(Board)}; {@code shared}: as {@link #ENDS_SHARED} has it; no area is made for the pads {@code skip},
   * nor, where {@code only} is given, for any pad not in it.
   */
  static Necked ends(Board board, boolean shared, Set<Integer> skip, Set<Integer> only) {
    Rules rules = board.rules;
    if (rules.minWidth == 0.0 || (rules.locals == null && !ENDS_ALWAYS)) {
      return new Necked(board, "");
    }
    // (a board whose KiCad files give no rule area, courtyard or local clearance has no local rules
    // yet: the end areas are its first)
    Locals had = rules.locals == null ? new Locals() : rules.locals;
    Map<Integer, List<Integer>> nets = board.nets();
    Map<Integer, Pad> byId = new HashMap<>();
    for (Pad p : board.pads) {
      byId.put(p.padId, p);
    }
    List<Integer> wide = new ArrayList<>(nets.keySet());
    wide.sort((x, y) -> {
      int c = Double.compare(rules.width(y), rules.width(x));
      return c != 0 ? c : Integer.compare(x, y);
    });
    Locals l = had.copy();
    int done = 0;
    List<EndNarrowed> said = new ArrayList<>();
    Set<Integer> mine = new java.util.TreeSet<>(); // (the areas made here: only these take another net)
    // (per net its rows of pins; and the pins whose end may so be wider than the pin: ROW_BESIDE)
    Map<Integer, Map<Integer, Double>> rowsOf = new HashMap<>();
    Set<Integer> rowPins = new java.util.HashSet<>();
    for (int n : wide) {
      Map<Integer, Double> rows = rows(board, nets.get(n), byId, rules.width(n));
      rowsOf.put(n, rows);
      for (var r : rows.entrySet()) {
        if (rules.width(n) < ENDS * r.getValue()) {
          rowPins.add(r.getKey());
        }
      }
    }
    for (int n : wide) {
      double width = rules.width(n);
      // per set of layers: the pads of the net narrower than its trace, and the narrowest
      Map<Set<Integer>, List<Geometry>> zones = new LinkedHashMap<>();
      Map<Set<Integer>, List<Double>> ends = new LinkedHashMap<>(); // (per zone: the width of an end there)
      Map<Set<Integer>, List<Boolean>> squeezed = new LinkedHashMap<>(); // (per zone: its pad pinched)
      Map<Set<Integer>, List<Integer>> padOf = new LinkedHashMap<>(); // (per zone: its pad)
      double near = width + 2.0 * (rules.widestAny() + rules.margin);
      Map<Integer, Double> rowSide = rowsOf.get(n);
      for (int id : nets.get(n)) {
        Pad p = byId.get(id);
        if (p == null || p.isVia || p.boneOf >= 0 || skip.contains(id) || (only != null && !only.contains(id))) {
          continue;
        }
        org.locationtech.jts.geom.Envelope box = p.shape.getEnvelopeInternal();
        double side = Math.min(box.getWidth(), box.getHeight());
        if (side >= near) {
          continue; // (no neighbour takes that much from a pad)
        }
        // a pad narrower than the trace, or one its neighbours leave less than the trace's width of
        double end = endWidth(board, p, side);
        boolean narrower = side < width - 1e-9;
        // (ON_MIDDLE: the trace at its full width, ending on the pad's middle, stands too near foreign copper)
        // (not for a net whose width nothing changes, a pair joined into one: the pads of its two nets lie under its joined
        // end as foreign copper, and measured against them the pair "did not fit" on its own end; voxsense, 2027-01-02.
        // Nor for a port of a pair's end: the two stand at the pair's gap by construction, and where that is the
        // clearance each "lacked" a few um beside the other)
        double onMiddle = ON_MIDDLE && !rules.fixedWidth.contains(n) && !p.port ? rowFits(board, p, rowPins) : Double.POSITIVE_INFINITY;
        boolean over = onMiddle < width - 1e-9 && onMiddle >= rules.minWidth - 1e-9;
        if (!narrower && end >= width - 1e-9 && !over) {
          continue;
        }
        Double row = rowSide.get(id);
        if (row != null && width < ENDS * row && !(pinched(board, p) > 1e-9)) {
          double fits = ROW_FITS ? rowFits(board, p, rowPins) : Double.POSITIVE_INFINITY;
          if (fits >= width - 1e-9) {
            continue; // (a pin of a row of its net's pins, which the trace may lie across as on one pad)
          }
          // (the trace ends on this pin's middle, not on the row's: as wide as the copper beside the row lets it be there)
          end = Math.max(end, fits);
        } else if (over) {
          end = Math.min(end, onMiddle);
        }
        Set<Integer> on = p.layers == null ? Set.of() : Set.copyOf(p.layers);
        zones.computeIfAbsent(on, k -> new ArrayList<>()).add(endZone(board, p, width));
        ends.computeIfAbsent(on, k -> new ArrayList<>()).add(end);
        squeezed.computeIfAbsent(on, k -> new ArrayList<>()).add(squeezed(board, p, side, width) || over);
        padOf.computeIfAbsent(on, k -> new ArrayList<>()).add(id);
      }
      for (var e : zones.entrySet()) {
        // the areas that touch or nearly do (closer than the trace is wide) are one, at the
        // narrowest of their ends; one apart from the others has its own width (C54-1 of EXT_5V is
        // not as narrow as U10-6, 10 mm away)
        List<Geometry> zs = e.getValue();
        List<Double> es = ends.get(e.getKey());
        List<Boolean> ps = squeezed.get(e.getKey());
        int k = zs.size();
        int[] root = new int[k];
        for (int i = 0; i < k; i++) {
          root[i] = i;
        }
        for (int i = 0; i < k; i++) {
          for (int j = i + 1; j < k; j++) {
            if (zs.get(i).getEnvelopeInternal().distance(zs.get(j).getEnvelopeInternal()) < width
                && zs.get(i).distance(zs.get(j)) < width) {
              int ri = find(root, i);
              int rj = find(root, j);
              if (ri != rj) {
                root[Math.max(ri, rj)] = Math.min(ri, rj);
              }
            }
          }
        }
        Map<Integer, List<Integer>> groups = new LinkedHashMap<>();
        for (int i = 0; i < k; i++) {
          groups.computeIfAbsent(find(root, i), x -> new ArrayList<>()).add(i);
        }
        for (List<Integer> g : groups.values()) {
          if (l.areas.size() >= 62) {
            break; // (the rules' areas are bits of a long; what is left keeps its width)
          }
          double to = Double.POSITIVE_INFINITY;
          boolean pinch = false;
          List<Geometry> parts = new ArrayList<>();
          List<Integer> at = new ArrayList<>();
          for (int i : g) {
            to = Math.min(to, es.get(i));
            pinch |= ps.get(i);
            parts.add(zs.get(i));
            at.add(padOf.get(e.getKey()).get(i));
          }
          if (width < ENDS * to && !pinch) {
            continue; // (not worth an area: the trace is hardly wider than the pads, and can leave them)
          }
          Geometry shape = parts.size() == 1 ? parts.get(0) : org.locationtech.jts.operation.union.UnaryUnionOp.union(parts);
          Set<Integer> on = e.getKey().isEmpty() ? null : e.getKey();
          int same = shared ? sameEnd(l, mine, n, shape, on, to) : -1;
          if (same >= 0) {
            Locals.Area a = l.areas.get(same);
            Set<Integer> all = new java.util.TreeSet<>(l.ends.get(same).nets());
            all.add(n);
            l.areas.set(same, new Locals.Area(a.name, Geo.union(List.of(a.shape, shape)), a.layers));
            l.ends.put(same, new Locals.End(all, to));
          } else {
            int bit = l.area("ends of " + board.netNames.getOrDefault(n, "net " + n), shape, on);
            l.ends.put(bit, new Locals.End(Set.of(n), to));
            mine.add(bit);
          }
          said.add(new EndNarrowed(n, width, to, List.copyOf(at)));
          done++;
        }
      }
    }
    if (done == 0) {
      return new Necked(board, "");
    }
    l.prepare(Kicad.reach(rules, l));
    Board out = board.shallowCopy();
    out.rules = rules.copy();
    out.rules.locals = l;
    Set<Integer> named = new java.util.TreeSet<>(); // (the nets given an end here: not a part's neck)
    for (var e : l.ends.entrySet()) {
      if (!had.ends.containsKey(e.getKey())) {
        named.addAll(e.getValue().nets());
      }
    }
    return new Necked(out, named.size() + (named.size() == 1 ? " net ends" : " nets end") + ENDS_SAID, List.copyOf(said));
  }

  /**
   * The end area among {@code mine} that another net's, {@code shape}, is one with ({@link #ENDS_SHARED}): of the same
   * width and layers, and what the two have in common is {@link #SAME} of the larger; -1 for none. The first such, in the
   * order the areas were made.
   */
  private static int sameEnd(Locals l, Set<Integer> mine, int net, Geometry shape, Set<Integer> on, double to) {
    org.locationtech.jts.geom.Envelope box = shape.getEnvelopeInternal();
    double area = shape.getArea();
    for (int bit : mine) {
      Locals.Area a = l.areas.get(bit);
      Locals.End end = l.ends.get(bit);
      if (Math.abs(end.width() - to) > 1e-9
          || end.nets().contains(net) // (a net's own areas are apart on purpose: each has its width)
          || !java.util.Objects.equals(a.layers, on == null ? null : new java.util.TreeSet<>(on))
          || !a.shape.getEnvelopeInternal().intersects(box)) {
        continue;
      }
      double most = Math.max(area, a.shape.getArea());
      if (Geo.intersection(a.shape, shape).getArea() > SAME * most) {
        return bit;
      }
    }
    return -1;
  }

  /**
   * Whether the pads are an area array (a BGA's balls): of at least a quarter of them, a
   * neighbour at the array's pitch (the median distance to the nearest other, give or take a fifth)
   * on each of the four sides. A row of pins, two rows of a header or a connector's staggered rows
   * are not.
   */
  public static boolean array(List<Pad> pads) {
    int n = pads.size();
    double[][] c = new double[n][];
    for (int i = 0; i < n; i++) {
      c[i] = pads.get(i).centre();
    }
    double[] nearest = new double[n];
    for (int i = 0; i < n; i++) {
      double best = Double.POSITIVE_INFINITY;
      for (int j = 0; j < n; j++) {
        if (j != i) {
          best = Math.min(best, Math.hypot(c[j][0] - c[i][0], c[j][1] - c[i][1]));
        }
      }
      nearest[i] = best;
    }
    double[] sorted = nearest.clone();
    java.util.Arrays.sort(sorted);
    double pitch = sorted[n / 2];
    if (!(pitch > 1e-6)) {
      return false;
    }
    int inner = 0;
    for (int i = 0; i < n; i++) {
      int sides = 0;
      for (int j = 0; j < n; j++) {
        double dx = c[j][0] - c[i][0];
        double dy = c[j][1] - c[i][1];
        if (j == i || Math.hypot(dx, dy) > 1.2 * pitch) {
          continue;
        }
        // the side it is on: right, up, left, down (each a quarter turn round it)
        double a = Math.toDegrees(Math.atan2(dy, dx));
        int side = (int) Math.floor(((a + 45.0) % 360.0 + 360.0) % 360.0 / 90.0);
        sides |= 1 << side;
      }
      if (sides == 0b1111) {
        inner++;
      }
    }
    return 4 * inner >= n;
  }

  /** What {@link #reach} gives: the board, its layers, and the nets narrowed with their width. */
  public record Reached(Board board, List<Layer> layers, Map<Integer, Double> narrowed) {}

  /**
   * Narrower traces for the nets of pads no trace reaches at the net's width: a
   * fine-pitch part whose pins are closer than its class's width and clearance allow, which a
   * designer routes by hand with thinner traces. Such a net is narrowed halfway down to the
   * narrowest trace the board's rules allow ({@code Rules.minWidth}; 0, not known: nothing is
   * narrowed) if that reaches all its pads, else down to it, else routed at that less half the
   * safety margin and drawn at it (where the pins leave exactly the clearance, the margin is all
   * that is in the way). A net none of that helps keeps its width. Returns the board (a copy with
   * rules of its own, if any net was narrowed), its layers and the nets narrowed, with the width
   * they are drawn at.
   */
  public static Reached reach(
      Board board, List<Layer> layers, List<Integer> buried, Integer workers, MapBuilder maps) {
    Rules rules = board.rules;
    if (rules.minWidth == 0.0) {
      return new Reached(board, layers, Map.of());
    }
    // (never below a minimum width a custom rule may ask of the net somewhere)
    java.util.function.IntToDoubleFunction floorOf =
        n -> rules.locals == null ? rules.minWidth : Math.max(rules.minWidth, rules.locals.leastWidth(n));
    Map<Integer, Integer> netOf = new HashMap<>();
    for (Pad p : board.pads) {
      netOf.put(p.padId, p.netId);
    }
    TreeSet<Integer> left = new TreeSet<>();
    for (int p : buried) {
      if (netOf.get(p) >= 0 && !rules.fixedWidth.contains(netOf.get(p))) {
        left.add(netOf.get(p));
      }
    }
    List<Function<Integer, double[]>> steps =
        List.of(
            n -> new double[] {(rules.width(n) + floorOf.applyAsDouble(n)) / 2.0, Double.NaN},
            n -> new double[] {floorOf.applyAsDouble(n), Double.NaN},
            n -> new double[] {floorOf.applyAsDouble(n) - rules.margin, floorOf.applyAsDouble(n)});
    Board trial = board.shallowCopy();
    trial.rules = rules.copy();
    Map<Integer, double[]> done = new LinkedHashMap<>();
    List<Layer> built = null;
    for (Function<Integer, double[]> step : steps) {
      Map<Integer, double[]> tried = new LinkedHashMap<>();
      for (int n : left) {
        double[] s = step.apply(n);
        if (s[0] < rules.width(n) - 1e-9 && s[0] > 0) {
          tried.put(n, s);
        }
      }
      if (tried.isEmpty()) {
        continue;
      }
      for (var e : tried.entrySet()) {
        trial.rules.netWidth.put(e.getKey(), e.getValue()[0]);
        if (!Double.isNaN(e.getValue()[1])) {
          trial.rules.netDrawn.put(e.getKey(), e.getValue()[1]);
        }
      }
      built = layers(trial, workers, maps);
      Set<Integer> still = new HashSet<>();
      for (int p : Context.decompose(trial, built).buried()) {
        still.add(netOf.get(p));
      }
      for (var e : tried.entrySet()) {
        if (!still.contains(e.getKey())) {
          done.put(e.getKey(), e.getValue());
        }
      }
      left.removeAll(done.keySet());
      if (left.isEmpty()) {
        break;
      }
    }
    if (done.isEmpty()) {
      return new Reached(board, layers, Map.of());
    }
    if (!left.isEmpty()) { // narrowed in vain: as they were, and the maps again without them
      for (int n : left) {
        trial.rules.netWidth.remove(n);
        trial.rules.netDrawn.remove(n);
        if (rules.netWidth.containsKey(n)) {
          trial.rules.netWidth.put(n, rules.netWidth.get(n));
        }
        if (rules.netDrawn.containsKey(n)) {
          trial.rules.netDrawn.put(n, rules.netDrawn.get(n));
        }
      }
      built = layers(trial, workers, maps);
    }
    Map<Integer, Double> narrowed = new LinkedHashMap<>();
    for (int n : done.keySet()) {
      narrowed.put(n, trial.rules.drawn(n));
    }
    return new Reached(trial, built, narrowed);
  }

  /**
   * How many of the connections a net needs (one fewer than its pads) are lost with the pads {@code
   * buried}: those can be made only among the others.
   */
  static int unreachable(Board board, List<Integer> buried) {
    Set<Integer> lost = new HashSet<>(buried);
    int count = 0;
    Set<Integer> ends = new HashSet<>(); // (not a dog-boned ball or a stub: the via stands for them)
    for (Pad p : board.pads) {
      if (p.terminal()) {
        ends.add(p.padId);
      }
    }
    for (List<Integer> all : board.nets().values()) {
      List<Integer> pads = new ArrayList<>();
      for (int p : all) {
        if (ends.contains(p)) {
          pads.add(p);
        }
      }
      int gone = 0;
      for (int p : pads) {
        gone += lost.contains(p) ? 1 : 0;
      }
      if (gone > 0) {
        count += (pads.size() - 1) - Math.max(pads.size() - gone - 1, 0);
      }
    }
    return count;
  }

  /**
   * Wires that join nothing their net's other wires do not join already.
   *
   * <p>A connection may go through pads and vias its net has, and beside its net's copper it costs
   * next to nothing, so a piece of it can run from pad to pad beside a wire that joins those two
   * already, or a whole connection can join two pads other connections have joined. In the state
   * each is a wire of its own (nothing depends on anything); on the board it is a second trace. Per
   * net, the shortest wires that join its pads are kept (a spanning forest of pads and vias, wires
   * by drawn length); the rest, and wires to a via nothing else uses, are redundant.
   */
  static Set<Integer> redundant(
      Context ctx, Map<Integer, List<double[]>> lines, Set<Integer> vias) {
    return redundant(ctx, lines, vias, List.of());
  }

  /**
   * The dog-bones' vias whose traces all go on on the ball's own layer: holes that join nothing. Each
   * becomes the end of a way out (a round of the trace's width on that layer), its stub a way out as
   * any other. Not where the connection is open (routing by hand starts there), nor where copper of
   * the net on another layer touches the via. Returns how many.
   */
  static int idleVias(
      Context ctx, Board work, List<Dogbone.Bone> bones, Map<Integer, List<double[]>> lines, Map<Integer, Integer> wireLayer,
      Map<Integer, Integer> wireNet, Set<Integer> used, Set<Integer> openAt, Map<Integer, Pad> byId) {
    Set<Integer> startedFrom = new HashSet<>();
    for (Dogbone.Bone b : bones) {
      startedFrom.add(b.ball());
    }
    Map<Integer, Pad> instead = new HashMap<>();
    for (Dogbone.Bone b : bones) {
      Pad via = byId.get(b.via());
      if (via == null || !via.isVia || via.radius == null || work.planeNets.contains(b.net()) || !used.contains(b.via())
          || openAt.contains(b.via()) || openAt.contains(b.ball()) || startedFrom.contains(b.via())
          || work.pours.stream().anyMatch(p -> p.net() == b.net())) {
        continue;
      }
      double[] c = via.centre();
      boolean needed = false;
      for (var e : lines.entrySet()) {
        int w = e.getKey();
        needed |= wireNet.get(w) == b.net() && wireLayer.get(w) != b.layer()
            && Geo.line(e.getValue()).distance(Geo.point(c[0], c[1])) < via.radius;
      }
      for (Pad p : work.pads) {
        needed |= p.netId == b.net() && p.padId != via.padId && (p.layers == null || p.layers.stream().anyMatch(l -> l != b.layer()))
            && p.shape.intersects(via.shape);
      }
      if (needed) {
        continue;
      }
      double half = Math.min(work.rules.widthAt(b.net(), b.layer(), c[0], c[1]), b.cap()) / 2.0;
      Pad end = Pad.circle(via.padId, c[0], c[1], half, via.netId, via.name, Set.of(b.layer()), false);
      end.boned = via.boned;
      end.boneOf = via.boneOf;
      end.stubEnd = true;
      instead.put(via.padId, end);
    }
    if (!instead.isEmpty()) {
      List<Pad> pads = new ArrayList<>();
      for (Pad p : work.pads) {
        pads.add(instead.getOrDefault(p.padId, p));
      }
      work.pads = pads;
      byId.putAll(instead);
    }
    return instead.size();
  }

  /**
   * The hooks where a trace comes to the end of a way out and turns back there, pulled straight
   * ({@link Tidy#pulled}): the way out and the trace become one line from the ball, and the way out is
   * drawn no more ({@code endAt}: its end's pad -> the ball). Traces that run on together from there
   * (two connections of a net on one trunk) are pulled together, by the stretch they share; not where
   * anything else of the net joins the stretch left out, and only by what the rules allow.
   */
  static int pullHooks(
      Context ctx, Board work, List<Dogbone.Bone> bones, Map<Integer, List<double[]>> lines, Map<Integer, Integer> wireLayer,
      Map<Integer, Integer> wireNet, Set<Integer> openAt, Set<Integer> not, Map<Integer, Pad> byId, Map<Integer, Integer> endAt) {
    Map<Integer, List<Integer>> at = new HashMap<>(); // pad -> the traces that end there
    for (int w : wireLayer.keySet()) {
      at.computeIfAbsent(ctx.conns.get(w).src, k -> new ArrayList<>()).add(w);
      at.computeIfAbsent(ctx.conns.get(w).dst, k -> new ArrayList<>()).add(w);
    }
    Map<Integer, Drc.Fixed> fixed = new HashMap<>();
    List<Dogbone.Bone> gone = new ArrayList<>();
    for (Dogbone.Bone b : bones) {
      Pad end = byId.get(b.via());
      List<Integer> here = at.getOrDefault(b.via(), List.of());
      if (end == null || end.isVia || here.isEmpty() || at.containsKey(b.stub()) || at.containsKey(b.ball()) || not.contains(b.net())
          || openAt.contains(b.via()) || openAt.contains(b.ball()) || b.cap() < Double.POSITIVE_INFINITY || b.line().size() < 2) {
        continue;
      }
      int w = here.get(0);
      int layer = b.layer();
      double[] tail = b.line().get(b.line().size() - 1);
      List<List<double[]>> ons = new ArrayList<>(); // each trace from the way out's end on
      for (int v : here) {
        List<double[]> on = new ArrayList<>(lines.get(v));
        if (ctx.conns.get(v).src != b.via()) {
          Collections.reverse(on);
        }
        if (wireLayer.get(v) == layer && ctx.conns.get(v).src != ctx.conns.get(v).dst
            && Math.hypot(on.get(0)[0] - tail[0], on.get(0)[1] - tail[1]) <= 1e-3) {
          ons.add(on);
        }
      }
      if (ons.size() < here.size()) {
        continue; // (one on another layer, or that joins the way out elsewhere)
      }
      double share = Tidy.shared(ons);
      if (share < Tidy.STEP) {
        continue; // (they part at its end: each needs it)
      }
      List<double[]> got = Tidy.pulled(b.line(), Tidy.between(ons.get(0), 0.0, share), (piece, instead) -> {
        org.locationtech.jts.geom.LineString out = Geo.line(instead);
        double wide = work.rules.width(b.net());
        Map<Integer, List<double[]>> near = new LinkedHashMap<>();
        org.locationtech.jts.geom.Envelope box = Geo.line(piece).getEnvelopeInternal();
        box.expandBy(2.0 * work.rules.widestAny() + 2.0 * wide + 1.0);
        for (var e : lines.entrySet()) {
          if (here.contains(e.getKey()) || wireLayer.get(e.getKey()) != layer) {
            continue;
          }
          List<double[]> l = e.getValue();
          if (wireNet.get(e.getKey()) == b.net()) {
            for (double[] q : List.of(l.get(0), l.get(l.size() - 1))) {
              if (out.distance(Geo.point(q[0], q[1])) < wide) {
                return false; // (another trace of the net joins it there)
              }
            }
          } else if (Geo.line(l).getEnvelopeInternal().intersects(box)) {
            near.put(e.getKey(), l);
          }
        }
        near.put(w, piece);
        return Drc.checkFor(work, near, wireNet, layer, Set.of(w), fixed.computeIfAbsent(layer, k -> Drc.fixed(work, k))).isEmpty();
      });
      if (got == null) {
        continue;
      }
      for (int i = 0; i < here.size(); i++) {
        List<double[]> whole = new ArrayList<>(got);
        List<double[]> rest = Tidy.between(ons.get(i), share, Relax.polylineLength(ons.get(i)));
        whole.addAll(rest.subList(1, rest.size()));
        whole = Tidy.distinct(whole);
        if (ctx.conns.get(here.get(i)).src != b.via()) {
          Collections.reverse(whole);
        }
        lines.put(here.get(i), whole);
      }
      endAt.put(b.via(), b.ball());
      gone.add(b);
    }
    bones.removeAll(gone);
    return gone.size();
  }

  /** Whether a way out is cut where its routes join it ({@code -Dwe.cutBones}, on). */
  static final boolean CUT_BONES = !"false".equals(System.getProperty("we.cutBones"));

  /** Whether a way out its routes join only at the ball is left out whole ({@code -Dwe.cutBones.whole}, on). */
  static final boolean CUT_WHOLE = !"false".equals(System.getProperty("we.cutBones.whole"));

  /**
   * The line of a way out as it is drawn (not a dog-bone's: its via stays): in full, unless the
   * traces of its net end on its stub and none at its end (the round where it stops): then from the ball
   * only as far along as the farthest of them joins it. The rest would lead nowhere (mainboard,
   * PCIE_MPU_TX_P at U1-B8, its lead joining the way out from the side: 1.07 mm of it dangling).
   */
  static List<double[]> cutBone(Dogbone.Bone b, Context ctx, Map<Integer, List<double[]>> lines, Set<Integer> used) {
    List<double[]> line = b.line();
    if (line.size() < 2 || used.contains(b.via()) || !used.contains(b.stub())) {
      return line;
    }
    List<double[]> joins = new ArrayList<>();
    for (var e : ctx.conns.entrySet()) {
      Connection c = e.getValue();
      List<double[]> l = lines.get(e.getKey());
      if (l == null || l.isEmpty() || c.layer == null || c.layer != b.layer()) {
        continue;
      }
      if (c.src == b.stub()) {
        joins.add(l.get(0));
      }
      if (c.dst == b.stub()) {
        joins.add(l.get(l.size() - 1));
      }
    }
    return cutAt(line, joins);
  }

  /**
   * {@code line} from its start as far along as the farthest of {@code joins} meets it (in full if
   * none; empty if they all meet it at its start: mainboard PCIE_MPU_TX_P, the lead from its port
   * straight to U1-B8, the ball's way out 1.5 mm up the channel dangling).
   */
  static List<double[]> cutAt(List<double[]> line, List<double[]> joins) {
    double reach = -1.0;
    for (double[] q : joins) {
      reach = Math.max(reach, along(line, q));
    }
    if (reach >= 0.0 && reach < 1e-6 && CUT_WHOLE) {
      return List.of();
    }
    double total = 0.0;
    for (int i = 0; i + 1 < line.size(); i++) {
      total += Math.hypot(line.get(i + 1)[0] - line.get(i)[0], line.get(i + 1)[1] - line.get(i)[1]);
    }
    if (reach < 0.0 || reach >= total - 1e-6) {
      return line;
    }
    List<double[]> out = new ArrayList<>();
    out.add(line.get(0));
    double s = 0.0;
    for (int i = 0; i + 1 < line.size(); i++) {
      double[] a = line.get(i);
      double[] c = line.get(i + 1);
      double len = Math.hypot(c[0] - a[0], c[1] - a[1]);
      if (s + len >= reach - 1e-9) {
        double t = len < 1e-12 ? 0.0 : (reach - s) / len;
        double[] q = {a[0] + (c[0] - a[0]) * t, a[1] + (c[1] - a[1]) * t};
        if (Math.hypot(q[0] - out.get(out.size() - 1)[0], q[1] - out.get(out.size() - 1)[1]) > 1e-9) {
          out.add(q);
        }
        return out.size() < 2 ? line : out;
      }
      s += len;
      out.add(c);
    }
    return line;
  }

  /** How far along {@code line} the point of it nearest {@code q} lies. */
  private static double along(List<double[]> line, double[] q) {
    double best = Double.POSITIVE_INFINITY;
    double at = 0.0;
    double s = 0.0;
    for (int i = 0; i + 1 < line.size(); i++) {
      double[] a = line.get(i);
      double[] c = line.get(i + 1);
      double dx = c[0] - a[0];
      double dy = c[1] - a[1];
      double len2 = dx * dx + dy * dy;
      double t = len2 < 1e-18 ? 0.0 : Math.max(0.0, Math.min(1.0, ((q[0] - a[0]) * dx + (q[1] - a[1]) * dy) / len2));
      double d = Math.hypot(a[0] + dx * t - q[0], a[1] + dy * t - q[1]);
      if (d < best - 1e-12) {
        best = d;
        at = s + t * Math.sqrt(len2);
      }
      s += Math.sqrt(len2);
    }
    return at;
  }

  /** {@code bones}: the ball, stub and via of each are one piece of copper already. */
  static Set<Integer> redundant(
      Context ctx, Map<Integer, List<double[]>> lines, Set<Integer> vias, List<Dogbone.Bone> bones) {
    Map<Integer, List<Integer>> byNet = new LinkedHashMap<>();
    for (var e : ctx.conns.entrySet()) {
      Connection c = e.getValue();
      if (c.layer != null && lines.containsKey(e.getKey())) {
        byNet.computeIfAbsent(c.netId, k -> new ArrayList<>()).add(e.getKey());
      }
    }
    Set<Integer> out = new TreeSet<>();
    for (List<Integer> wires : byNet.values()) {
      Map<Integer, Integer> parent = new HashMap<>();
      Function<Integer, Integer> root =
          p0 -> {
            int p = p0;
            while (parent.computeIfAbsent(p, k -> k) != p) {
              int up = parent.get(parent.get(p));
              parent.put(p, up);
              p = up;
            }
            return p;
          };
      for (Dogbone.Bone b : bones) {
        if (b.net() == ctx.conns.get(wires.get(0)).netId) {
          parent.put(root.apply(b.ball()), root.apply(b.via()));
          if (b.stub() >= 0) { // (a via on its pad has none)
            parent.put(root.apply(b.stub()), root.apply(b.via()));
          }
        }
      }
      List<Integer> sorted = new ArrayList<>(wires);
      Map<Integer, Double> len = new HashMap<>();
      for (int w : sorted) {
        len.put(w, Relax.polylineLength(lines.get(w)));
      }
      sorted.sort(
          (x, y) -> {
            int c = Double.compare(len.get(x), len.get(y));
            return c != 0 ? c : Integer.compare(x, y);
          });
      List<Integer> kept = new ArrayList<>();
      for (int w : sorted) {
        int a = root.apply(ctx.conns.get(w).src);
        int b = root.apply(ctx.conns.get(w).dst);
        if (a == b) {
          out.add(w);
        } else {
          parent.put(a, b);
          kept.add(w);
        }
      }
      while (true) { // a via one wire ends on is that wire's dead end
        Map<Integer, List<Integer>> ends = new LinkedHashMap<>();
        for (int w : kept) {
          for (int p : new int[] {ctx.conns.get(w).src, ctx.conns.get(w).dst}) {
            ends.computeIfAbsent(p, k -> new ArrayList<>()).add(w);
          }
        }
        Set<Integer> stubs = new HashSet<>();
        for (var e : ends.entrySet()) {
          if (vias.contains(e.getKey()) && e.getValue().size() == 1) {
            stubs.add(e.getValue().get(0));
          }
        }
        if (stubs.isEmpty()) {
          break;
        }
        out.addAll(stubs);
        kept.removeIf(stubs::contains);
      }
    }
    return out;
  }

  /**
   * Names a map as it was built: a routing can only be gone on from on the same one. (A SHA-1 of
   * its vertices, triangles and edge kinds.)
   */
  public static String print(PlanarMap pmap) {
    MessageDigest digest;
    try {
      digest = MessageDigest.getInstance("SHA-1");
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
    ByteBuffer b =
        ByteBuffer.allocate(16 * pmap.numVertices + 12 * pmap.numTriangles + 4 * pmap.numEdges)
            .order(ByteOrder.LITTLE_ENDIAN);
    for (int v = 0; v < pmap.numVertices; v++) {
      b.putDouble(pmap.vx[v]);
    }
    for (int v = 0; v < pmap.numVertices; v++) {
      b.putDouble(pmap.vy[v]);
    }
    for (int i = 0; i < 3 * pmap.numTriangles; i++) {
      b.putInt(pmap.triV[i]);
    }
    for (int e = 0; e < pmap.numEdges; e++) {
      b.putInt(pmap.edgeKind[e]);
    }
    digest.update(b.array());
    return HexFormat.of().formatHex(digest.digest());
  }

  /** How good a routing is ({@link Key}). */
  static Key key(Context ctx, Map<Integer, List<double[]>> lines, List<Drc.Violation> violations) {
    double copper = 0.0;
    for (Layer layer : ctx.layers) {
      List<List<double[]>> on = new ArrayList<>();
      for (var e : lines.entrySet()) {
        Integer li = ctx.conns.get(e.getKey()).layer;
        if (li != null && li == layer.index) {
          on.add(e.getValue());
        }
      }
      copper += Relax.copperLength(on);
    }
    return new Key(
        ctx.unrouted.size(), violations.size(), viasUsed(ctx, lines), Num.round(copper, 3));
  }

  /**
   * The routing as it stands, to be taken up again on another copy of the maps ({@link #adopt}): by
   * the parent of a raced variant, or by a later run.
   */
  static Kept keep(
      Context ctx,
      Map<Integer, List<double[]>> lines,
      List<Drc.Violation> violations,
      Map<Integer, Integer> wireNet,
      List<String> maps) {
    Kept k = new Kept();
    k.key = key(ctx, lines, violations);
    k.snapshot = ctx.snapshot();
    k.caps = new ArrayList<>();
    k.hists = new ArrayList<>();
    k.logs = new ArrayList<>();
    for (Layer layer : ctx.layers) {
      k.caps.add(layer.state.cap.clone());
      k.hists.add(layer.state.hist.clone());
      k.logs.add(List.copyOf(Sites.done(Sites.log(layer.pmap)))); // (only ever done again)
    }
    k.pres = ctx.params.presFac;
    k.flags = new LinkedHashMap<>();
    for (var e : ctx.conns.entrySet()) {
      k.flags.put(e.getKey(), new Flags(e.getValue().fails, e.getValue().dead));
    }
    k.rounds = ctx.rounds;
    k.broke = Collections.unmodifiableMap(new LinkedHashMap<>(ctx.broke));
    k.lines = Collections.unmodifiableMap(new LinkedHashMap<>(lines));
    k.violations = List.copyOf(violations);
    k.wireNet = Collections.unmodifiableMap(new LinkedHashMap<>(wireNet));
    k.maps = maps;
    k.joined = List.copyOf(ctx.joined);
    List<Connection> stubs = new ArrayList<>();
    for (Connection c : ctx.conns.values()) {
      if (c.plane && c.parent == null) {
        stubs.add(c.copy());
      }
    }
    k.stubs = List.copyOf(stubs);
    return k;
  }

  /**
   * Takes up a routing kept by {@link #keep}: its via sites are made again on this copy of the
   * maps.
   */
  static void adopt(Context ctx, Kept kept) {
    for (int id : kept.joined) {
      ctx.activate(id); // (its wires are in the states that come back)
    }
    ctx.conns.values().removeIf(c -> c.plane && c.parent == null); // (this context's own stubs go with its states)
    for (Connection c : kept.stubs) {
      ctx.conns.put(c.wireId, c.copy()); // (as a join's: its wires are in the states that come back)
    }
    ctx.restore(kept.snapshot, kept.logs);
    for (int id : new ArrayList<>(ctx.joined)) {
      if (!kept.joined.contains(id)) {
        ctx.deactivate(id); // (a join of this context's own that the kept routing does not have)
      }
    }
    for (int i = 0; i < ctx.layers.size(); i++) {
      TopoState state = ctx.layers.get(i).state;
      state.cap = kept.caps.get(i).clone();
      state.hist = kept.hists.get(i).clone();
    }
    ctx.params.presFac = kept.pres;
    ctx.rounds = kept.rounds;
    ctx.broke = new LinkedHashMap<>(kept.broke);
    for (var e : kept.flags.entrySet()) {
      Connection c = ctx.conns.get(e.getKey());
      if (c != null) {
        c.fails = e.getValue().fails();
        c.dead = e.getValue().dead();
      }
    }
  }

  /**
   * What a raced variant hands back: which it is, how good its routing is, and the routing; or, of
   * a variant that failed, which it is and what it failed with.
   */
  record Outcome(Raced raced, Kept kept, int variant, RuntimeException failed) {
    Outcome(Raced raced, Kept kept) {
      this(raced, kept, raced.variant(), null);
    }

    Key key() {
      return raced.key();
    }
  }

  /**
   * One raced variant as it finished ({@link #routePortfolio}): its index into {@link #VARIANTS},
   * its key (its vias counted before {@link #redundant} takes out the wires nothing needs, and
   * without the vias to planes), the seconds it took, and what stood after each stage of its
   * routing ({@link Context#stages}), and the connections it leaves open.
   */
  public record Raced(int variant, Key key, double seconds, List<String> stages, List<Left> left) {}

  /**
   * A connection a raced variant leaves open, before the last try ({@link LastTry}): its wire, net and pads, and the rule its
   * trace broke where it was taken out for that (else null). Why each is open is only worked out for the variant kept ({@link
   * Diagnosis}).
   */
  public record Left(int wire, int net, int src, int dst, to.etc.rr.realize.Drc.Violation broke) {
    static List<Left> of(Context ctx) {
      List<Left> out = new ArrayList<>();
      for (int w : new java.util.TreeSet<>(ctx.unrouted)) {
        Connection c = ctx.conns.get(w);
        out.add(c == null ? new Left(w, -1, -1, -1, null) : new Left(w, c.netId, c.src, c.dst, ctx.broke.get(w)));
      }
      return List.copyOf(out);
    }
  }

  /**
   * What {@link #routePortfolio} gives: the routing kept, every variant raced for it, and a line
   * for each variant that failed and was left out.
   */
  record Portfolio(Realized realized, List<Raced> race, List<String> dropped) {}

  /** Vias the routing's wires go through: via pads that end a routed connection. */
  static int viasUsed(Context ctx, Map<Integer, List<double[]>> lines) {
    Set<Integer> ends = new HashSet<>();
    for (int w : lines.keySet()) {
      Connection c = ctx.conns.get(w);
      if (c != null && c.layer != null) {
        ends.add(c.src);
        ends.add(c.dst);
      }
    }
    int n = 0;
    for (Pad p : Sites.viaPads(ctx.layers.get(0).pmap, ctx.board.rules)) {
      if (ends.contains(p.padId)) {
        n++;
      }
    }
    return n;
  }

  /**
   * One routing pass, raced over several variants.
   *
   * <p>How a pass ends depends strongly on small differences early on, so the spare cores each run
   * the whole pass with a different search weighting and price growth, in heats of {@link
   * Options#heat}.
   * Each heat is raced to its end, and once one has connected everything no further heat is raced;
   * the best of all raced is kept ({@link Key}: fewest open, fewest violations, fewest vias, then
   * copper). Taking the first variant that connected everything instead kept whatever vias it
   * happened to have. Waiting for the whole heat costs the time of its slowest variant (RAM
   * Selector Tree a third more, the other boards a second or less); a cut-off by time would save
   * most of that but make the routing depend on the machine. The choice does not depend on which
   * finishes first. With {@link Options#raceAll} every heat is raced. How many are raced does not
   * depend on the machine either: {@link Options#portfolio}, or all of {@link #VARIANTS} ({@link
   * Options#FAST_VARIANTS} when fast); a heat is the same variants whatever the workers, of which
   * as many run at once as there are workers.
   *
   * <p>A variant that fails with an exception is left out, with a line in {@link
   * Portfolio#dropped}, and the others go on: the same input fails the same way every time, so the
   * routing kept is still the same on every run, and a fault in one variant does not cost the
   * hours of the others. Only when every variant raced has failed does the run fail, with the
   * failure of the first of them. An {@link Error} (memory that ran out) is not such a failure: it
   * ends the run at once.
   *
   * <p>Each variant works on a copy of the context ({@link Context#copy}); the sinks of progress
   * and events are shared, so only the plain variant reports progress, and live events come from
   * all of them.
   */
  static Portfolio routePortfolio(
      Context ctx, int drcRounds, boolean dropViolators, boolean resumed) {
    int count = ctx.options.portfolio;
    if (count <= 0) {
      // The same on every machine: which variants are raced decides the routing kept, so it must
      // not follow the cores. The workers decide only how many of a heat run at once (below).
      count = ctx.options.fast ? Math.min(VARIANTS.length, Options.FAST_VARIANTS) : VARIANTS.length;
    }
    int workers = Math.max(1, ctx.workers == null ? Parallel.cpuCount() : ctx.workers);
    if (count == 1 || Parallel.inside()) {
      Realized one = routeOnce(ctx, drcRounds, dropViolators, resumed);
      if (Context.STAGE_TIMES && !Parallel.inside()) {
        // (a variant routed alone is in no race, whose lines would hold its stages: said here, for the one who times it)
        for (String stage : ctx.stages) {
          System.err.println("stage: " + stage);
        }
      }
      return new Portfolio(one, List.of(), List.of());
    }
    boolean all = ctx.options.raceAll;
    Context given = ctx;
    Parallel.StopFlag cancel = ctx.stop;
    // Raced in heats, of four unless told otherwise: on a small machine more at once only slow
    // each other down (shared caches, efficiency cores) and each holds a routing of the whole
    // board; an easy board ends with the first heat.
    int size = Math.max(1, ctx.options.heat);
    // Only the best so far is held on to: a variant's routing (its states and its maps' logs) is as
    // large as a variant at work, and four of them kept through the next heat doubled what it took.
    Outcome best = null;
    boolean complete = false;
    List<Raced> race = new ArrayList<>();
    List<String> dropped = new ArrayList<>();
    RuntimeException failed = null;
    for (int start = 0; start < count; start += size) {
      List<Integer> heat = new ArrayList<>();
      for (int i = start; i < Math.min(count, start + size); i++) {
        heat.add(i);
      }
      ctx.report(
          String.format(
              Locale.ROOT,
              "racing variants %d-%d of %d",
              heat.get(0) + 1,
              heat.get(heat.size() - 1) + 1,
              count));
      Parallel.StopFlag stop = Parallel.stopFlag(cancel);
      List<Outcome> found =
          new ArrayList<>(
              // (every variant of the heat is wanted; one that fails hands its failure back, and
              // an Error ends the race at once)
              Parallel.run(
                  (g, index) -> variantTask(g, drcRounds, dropViolators, stop, resumed, index),
                  given,
                  heat,
                  Math.min(heat.size(), workers), // (with one worker: one after the other)
                  1,
                  null,
                  stop));
      if (cancel != null && cancel.isSet()) {
        throw new Parallel.Stopped();
      }
      for (Outcome o : found) {
        if (o != null && o.failed() != null) {
          failed = failed == null ? o.failed() : failed; // (the first by its number)
          dropped.add(
              String.format(
                  Locale.ROOT,
                  "variant %d of %d failed and is left out: %s",
                  o.variant() + 1,
                  count,
                  failure(o.failed())));
        } else if (o != null) {
          race.add(o.raced());
          complete |= o.key().complete();
          if (best == null || o.key().compareTo(best.key()) < 0) {
            best = o; // (of two alike the earlier variant, as before)
          }
        }
      }
      found.clear(); // (the list would hold the others until the next heat has ended)
      if (!all && complete) {
        break;
      }
    }
    if (best == null) {
      throw failed; // (every variant raced has failed)
    }
    Kept kept = best.kept();
    adopt(ctx, kept);
    ctx.report(
        String.format(Locale.ROOT, "variant %d of %d kept", best.raced().variant() + 1, count),
        1.0,
        1.0);
    return new Portfolio(new Realized(kept.lines, kept.violations, kept.wireNet), race, dropped);
  }

  /** A failure in one line: what it is, and where in the router it was thrown. */
  static String failure(RuntimeException e) {
    StackTraceElement[] at = e.getStackTrace();
    return e + (at.length == 0 ? "" : " (" + at[0] + ")");
  }

  /** The pairs this routing counts as routed that will be left open once they are split ({@link PairNets#refused}). */
  private static List<to.etc.rr.board.Pair> refusedPairs(Context ctx, Map<Integer, List<double[]>> lines, Map<Integer, Integer> wireNet) {
    Set<Integer> open = new HashSet<>();
    for (int w : ctx.unrouted) {
      open.add(ctx.conns.get(w).netId);
    }
    Map<Integer, Integer> layer = new HashMap<>();
    for (int w : lines.keySet()) {
      layer.put(w, ctx.conns.get(w).layer);
    }
    return PairNets.refused(ctx.fats, open, lines, wireNet, layer, Sites.viaPads(ctx.layers.get(0).pmap, ctx.board.rules));
  }

  private static Outcome variantTask(
      Context given,
      int drcRounds,
      boolean dropViolators,
      Parallel.StopFlag stop,
      boolean resumed,
      int index) {
    Context ctx = given.copy();
    ctx.stop = stop;
    ctx.seed += index;
    ctx.variant = index;
    // The variants' settings are relative to the given ones (a heuristic weight set by the user, a
    // perturbed run): the weighting multiplied, the growth scaled about the plain variant's. (Set
    // outright, they would drop a weight set by the user whenever variants race.)
    double[] v = VARIANTS[index % VARIANTS.length];
    ctx.params.hWeight = v[0] * ctx.params.hWeight;
    ctx.params.presGrowth = v[1] * (ctx.params.presGrowth / VARIANTS[0][1]);
    long t0 = System.nanoTime();
    if (index != 0) {
      // the console bar follows the plain variant; live events come from all of them
      ctx.progress = null;
    }
    try {
      Realized r = routeOnce(ctx, drcRounds, dropViolators, resumed);
      Kept kept = keep(ctx, r.polylines(), r.violations(), r.wireNet(), null);
      // (a pair routed so that P and N would cross at an end is left open when it is split, after the race: it counts
      // as open here, so that a variant that lays it is kept before one that does not)
      List<to.etc.rr.board.Pair> refused = ctx.fats.isEmpty() ? List.of() : refusedPairs(ctx, r.polylines(), r.wireNet());
      kept.key = new Key(kept.key.open() + refused.size(), kept.key.violations(), kept.key.vias(), kept.key.copper());
      Raced raced =
          new Raced(index, kept.key, (System.nanoTime() - t0) / 1e9, List.copyOf(ctx.stages), Left.of(ctx));
      return new Outcome(raced, kept);
    } catch (Parallel.Stopped e) {
      return null; // the run was stopped
    } catch (RuntimeException e) {
      // Left out of the race (routePortfolio). Said here too, with all of it, at the time it
      // happens: the heat's other variants may be at work for hours yet.
      synchronized (System.err) {
        System.err.println("variant " + (index + 1) + " failed and is left out of the race:");
        e.printStackTrace();
      }
      return new Outcome(null, null, index, e);
    }
  }

  /**
   * The most wires any gate holds, and how many gates are at the most one may hold ({@code Kernel.SLOTS} less one,
   * whatever its width), with the nets on them: past that a wire is turned away with no price told.
   */
  private static String fullest(Context ctx) {
    int most = 0;
    int full = 0;
    Set<String> nets = new java.util.TreeSet<>();
    for (Layer l : ctx.layers) {
      for (int e = 0; e < l.state.gateOrder.size(); e++) {
        var row = l.state.gateOrder.get(e);
        most = Math.max(most, row.size());
        if (row.size() >= Kernel.SLOTS - 1) {
          full++;
          for (int k = 0; k < row.size(); k++) {
            nets.add(ctx.board.netNames.getOrDefault(l.state.netOf(row.get(k)), "?"));
          }
        }
      }
    }
    return "  gates: at most " + most + " wires on one, " + full + " full at " + (Kernel.SLOTS - 1) + (full == 0 ? "" : ": " + String.join(", ", nets));
  }

  /** Notes in {@link Context#stages} what stands now (it changes nothing). */
  private static void stage(Context ctx, String what, Realized now) {
    if (Context.CHECK_VIAS) {
      ctx.checkVias("stage " + what);
    }
    String kinds = "";
    if (now != null && Boolean.getBoolean("we.t1.kinds")) { // T1 experiment: what the check finds
      Map<String, Integer> by = new java.util.TreeMap<>();
      for (Drc.Violation v : now.violations()) {
        double short_ = v.required - v.distance;
        String b = v.kind.equals("crossing") ? "" : short_ < 0.005 ? "<5um" : short_ < 0.03 ? "<30um" : short_ < 0.1 ? "<100um" : ">=100um";
        by.merge(v.kind + b, 1, Integer::sum);
      }
      kinds = " kinds " + by + partners(ctx, now.violations());
    }
    ctx.stages.add(
        what + " open " + ctx.unrouted.size() + " over " + Ripup.overCount(ctx)
            + (now == null ? "" : " violations " + now.violations().size()) + kinds);
    if (what.equals("negotiated") || what.equals("settled")) {
      ctx.stages.add(fullest(ctx));
    }
    if (now != null && to.etc.rr.realize.Relax.WHY) { // T9 measurement
      for (Layer l : ctx.layers) {
        List<String> found = to.etc.rr.realize.Relax.WHY_FOUND.remove(l.state);
        if (found != null) {
          for (String f : found) {
            ctx.stages.add("  " + l.name + " " + f);
          }
        }
      }
    }
    if (now != null && what.equals("drawn") && to.etc.rr.plan.Cuts.ON) { // T9 measurement
      ctx.stages.addAll(to.etc.rr.plan.Cuts.measure(ctx, now.polylines(), now.violations()));
    }
    if (now != null && SPLIT_ALL && (what.equals("drawn") || what.startsWith("repaired"))) {
      // T9 measurement (-Dwe.t1.splitAll): the room check at every round of the repair, and how
      // many of the round's violations were there in the first drawing already (the same wires,
      // within half a millimetre)
      if (!what.equals("drawn")) {
        ctx.stages.addAll(to.etc.rr.plan.Cuts.measure(ctx, now.polylines(), now.violations()));
      }
      List<Drc.Violation> first = FIRST_DRAWN.computeIfAbsent(ctx, k -> new ArrayList<>(now.violations()));
      int had = 0;
      int wiresHad = 0;
      Set<Integer> firstWires = new HashSet<>();
      for (Drc.Violation f : first) {
        for (int w : f.wires) {
          firstWires.add(w);
        }
      }
      for (Drc.Violation v : now.violations()) {
        boolean seen = false;
        for (Drc.Violation f : first) {
          if (f.layer == v.layer && Geo.hypot(f.at[0] - v.at[0], f.at[1] - v.at[1]) < 0.5
              && java.util.Arrays.equals(sorted(f.wires), sorted(v.wires))) {
            seen = true;
            break;
          }
        }
        had += seen ? 1 : 0;
        if (seen && what.startsWith("repaired") && Boolean.getBoolean("we.t1.splitStuck")) {
          // what penalise would narrow for it, and where that gate stands
          Layer layer = ctx.layers.get(v.layer);
          StringBuilder nets = new StringBuilder();
          for (int w : v.wires) {
            Connection c = ctx.conns.get(w);
            nets.append(c == null ? "?" : ctx.board.netNames.get(c.netId)).append(' ');
          }
          int g = stuckGate(layer, v);
          ctx.stages.add(String.format(Locale.ROOT,
              "  stuck %s: %s at %.3f,%.3f L%d short %.3f wires %s nets %s gate %d cap %.2f load %.0f width %.3f",
              what, v.kind, v.at[0], v.at[1], v.layer, v.required - v.distance,
              java.util.Arrays.toString(v.wires), nets.toString().trim(), g,
              g < 0 ? 0.0 : layer.state.cap[g], g < 0 ? 0.0 : layer.state.load[g],
              g < 0 ? 0.0 : layer.pmap.edgeLen[g]));
        }
        boolean anyWire = false;
        for (int w : v.wires) {
          anyWire |= firstWires.contains(w);
        }
        wiresHad += anyWire ? 1 : 0;
      }
      ctx.stages.add("  " + what + ": of " + now.violations().size() + " violations " + had
          + " were in the first drawing, " + wiresHad + " involve a wire that broke a rule there");
    }
  }

  static final boolean SPLIT_ALL = Boolean.getBoolean("we.t1.splitAll");

  /** The gate {@link #penalise} narrows for v (-1: none), as it picks it. */
  private static int stuckGate(Layer layer, Drc.Violation v) {
    PlanarMap pmap = layer.pmap;
    List<GatePath> paths = new ArrayList<>();
    for (int w : v.wires) {
      GatePath p = layer.paths.get(w);
      if (p != null) {
        paths.add(p);
      }
    }
    if (paths.isEmpty()) {
      return -1;
    }
    Set<Integer> pool0 = new TreeSet<>();
    if (paths.size() > 1) {
      for (int g : paths.get(0).gates) {
        pool0.add(g);
      }
      for (GatePath p : paths.subList(1, paths.size())) {
        Set<Integer> theirs = new HashSet<>();
        for (int g : p.gates) {
          theirs.add(g);
        }
        pool0.retainAll(theirs);
      }
    }
    if (pool0.isEmpty()) {
      for (GatePath p : paths) {
        for (int g : p.gates) {
          pool0.add(g);
        }
      }
    }
    int best = -1;
    double bd = 0;
    for (int g : pool0) {
      if (pmap.edgeKind[g] == PlanarMap.GATE && layer.state.usage(g) > 0) {
        double d = distToEdge(pmap, g, v.at);
        if (best < 0 || d < bd) {
          best = g;
          bd = d;
        }
      }
    }
    return best;
  }

  /** Per variant, the first drawing's violations ({@link #SPLIT_ALL}). */
  static final Map<Context, List<Drc.Violation>> FIRST_DRAWN =
      java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

  private static int[] sorted(int[] a) {
    int[] b = a.clone();
    java.util.Arrays.sort(b);
    return b;
  }

  /**
   * T1 experiment ({@code -Dwe.t1.kinds}): the violations by what the trace came too near. {@code
   * partners}: tt trace to trace (spacing, crossing); tv to a via the routing placed; tpv to copper
   * put down before the routing (a dog-bone's via or stub, a plane via or stub, a way out, a via of
   * the DSN); tpad to a pad of the board; tother to fixed copper, a keepout or the edge; and {@code
   * via}: those with a via in them at all, tv and tpv's vias, and tt where a via (any, any net)
   * stands within its radius and the distance asked of the two traces of the violation's place
   * ({@code tt~via}). {@code pre}: tpv by what it is. Read only.
   */
  private static String partners(Context ctx, List<Drc.Violation> violations) {
    Map<Integer, Pad> byId = new HashMap<>();
    for (Pad p : ctx.board.pads) {
      byId.put(p.padId, p);
    }
    List<double[]> vias = new ArrayList<>(); // x, y, radius, layer (-1: every layer)
    for (Site site : ctx.layers.get(0).pmap.sites.values()) {
      if (site.active()) {
        vias.add(new double[] {site.centre[0], site.centre[1], ctx.board.rules.viaDiameter(site.net) / 2.0, -1});
      }
    }
    for (Pad p : ctx.board.pads) {
      if (p.isVia) {
        double[] c = p.centre();
        double r = p.radius != null ? p.radius : ctx.board.rules.viaDiameter(p.netId) / 2.0;
        for (int l : p.layers == null ? Set.<Integer>of() : p.layers) {
          vias.add(new double[] {c[0], c[1], r, l});
        }
      }
    }
    Map<String, Integer> by = new java.util.TreeMap<>();
    Map<String, Integer> pre = new java.util.TreeMap<>();
    for (String k : new String[] {"tt", "tv", "tpv", "tpad", "tother", "via", "tt~via"}) {
      by.put(k, 0);
    }
    for (Drc.Violation v : violations) {
      String k;
      boolean via = false;
      if (v.wires.length >= 2) {
        k = "tt";
        for (double[] c : vias) {
          if ((c[3] < 0 || c[3] == v.layer) && Geo.hypot(v.at[0] - c[0], v.at[1] - c[1]) <= c[2] + v.required) {
            via = true;
            by.merge("tt~via", 1, Integer::sum);
            break;
          }
        }
      } else if (v.pad == null) {
        k = "tother";
      } else if (!byId.containsKey(v.pad.padId)) {
        k = v.pad.isVia ? "tv" : "tother";
        via = v.pad.isVia;
      } else {
        Pad p = v.pad;
        String what = null;
        if (p.fanout) {
          what = "plane";
        } else if (p.boneOf >= 0) {
          Pad served = byId.get(p.boneOf);
          Pad stands = served == null ? null : byId.get(served.boned);
          what = ctx.board.planeNets.contains(p.netId) ? "plane"
              : p.stubEnd || (stands != null && stands.stubEnd) ? "wayout" : "dogbone";
        } else if (p.isVia) {
          what = "dsn";
        }
        if (what == null) {
          k = "tpad";
        } else {
          k = "tpv";
          via = p.isVia;
          pre.merge(what + (p.isVia ? "-via" : "-stub"), 1, Integer::sum);
        }
      }
      by.merge(k, 1, Integer::sum);
      if (via) {
        by.merge("via", 1, Integer::sum);
      }
    }
    return " partners " + by + " pre " + pre;
  }

  /** {@link #routeOnce(Context, int, boolean, boolean)} from nothing. */
  public static Realized routeOnce(Context ctx, int drcRounds, boolean dropViolators) {
    return routeOnce(ctx, drcRounds, dropViolators, false);
  }

  /**
   * Phases 1 - 4 and realisation on a fixed set of pads and connections. {@code resumed}: the
   * context holds a routing already ({@link #adopt}); Phases 1 and 2 are not run, and everything
   * from Phase 3 on goes on from it.
   */
  public static Realized routeOnce(
      Context ctx, int drcRounds, boolean dropViolators, boolean resumed) {
    Options opts = ctx.options;
    ctx.broke.clear(); // (what an earlier pass took off for a rule is negotiated for again)
    // Going on from a checkpoint of this variant ({@link Checkpoint}): Phases 1 and 2, and the rounds
    // before it, are done.
    Checkpoint.Taken taken = resumed ? null : Checkpoint.load(ctx);
    Checkpoint.Loop from = taken == null ? null : taken.loop();
    if (taken != null && taken.repair() != null) {
      ctx.stages.add(
          (taken.repair().repaired
                  ? "went on from the checkpoint after the repair"
                  : "went on from the checkpoint at repair round " + (taken.repair().fix + 1))
              + (taken.other() == null ? "" : " of another run: " + taken.other()));
      return joinPlanes(ctx, planeStubs(ctx, afterDrawn(ctx, taken.repair().now, drcRounds, dropViolators, taken.repair())));
    }
    boolean negotiated = taken != null && taken.negotiated();
    if (negotiated) {
      // (the negotiation had ended, and its stage is among those taken up: the settling is next)
      ctx.stages.add("went on from the checkpoint after the negotiation" + (taken.other() == null ? "" : " of another run: " + taken.other()));
    } else if (from != null) {
      ctx.stages.add(
          "went on from the checkpoint at round " + ctx.rounds + (taken.other() == null ? "" : " of another run: " + taken.other()));
    } else if (!resumed) {
      // Phase 1: candidates for every connection on the empty map, one chosen per connection.
      Map<Integer, List<Candidate>> cands = new LinkedHashMap<>();
      Map<Integer, Integer> selection = new LinkedHashMap<>();
      ctx.report("candidates");
      if (opts.globalSelection) {
        cands = Candidates.generateAll(ctx);
        ctx.report("global selection");
        selection = Select.select(ctx, cands);
      }
      // Phase 2: commit in regret order.
      Commit.commitAll(ctx, cands, selection);
      stage(ctx, "committed", null);
    } else {
      // (T10's trial: the stubs of the plane pads are laid again when this pass has routed)
      to.etc.rr.plan.PlaneStubs.clear(ctx);
      // what could not be done then may be possible now: try everything again
      for (Connection conn : ctx.conns.values()) {
        conn.fails = 0;
        conn.dead = false;
      }
    }
    // Phase 3: negotiated rip-up and reroute. (Going on from a routing: as many rounds again, at
    // the most.)
    if (!negotiated) {
      if (opts.ripup) {
        Ripup.negotiate(ctx, resumed ? ctx.rounds + ctx.params.maxRounds : null, from);
      }
      stage(ctx, "negotiated", null);
      if (!resumed && Checkpoint.keepsNegotiated(ctx)) {
        Checkpoint.writeNegotiated(ctx);
      }
    }
    if ("try".equals(System.getProperty("we.t9.settleLegal", "rip"))) {
      // experiment: before the settle rips, an over-full gate first loses a wire that fits elsewhere
      int[] moved = Ripup.tryLegalise(ctx, Set.of());
      ctx.stages.add("  settle: " + moved[2] + " gates over-full, " + moved[1] + " tries, moved " + moved[0] + " wires where they fit before legalising");
    }
    // Phase 4: topology refinement, what still fits, and vias where a trace would do.
    Ripup.settle(ctx, Set.of(), true);
    stage(ctx, "settled", null);

    // Realisation, with DRC feedback into Phase 3.
    ctx.report("geometry");
    Realized now = realize(ctx);
    stage(ctx, "drawn", now);
    ctx.emitSnapshot(true, now.polylines());
    if (REPLAY != null) {
      replay(ctx, now, drcRounds, dropViolators);
    }
    if ("drawn".equals(System.getProperty("we.stopAt"))) {
      // test tool (-Dwe.stopAt=drawn): the first drawing is the result; no repair, drop or refine (a test of the
      // negotiation and the settle in a fraction of the time; the SES may break rules)
      return now;
    }
    return joinPlanes(ctx, planeStubs(ctx, afterDrawn(ctx, now, drcRounds, dropViolators, null)));
  }

  /** Rounds in which a plane pad whose stub drew badly gets another place ({@code -Dwe.planes.stubs.rounds}). */
  static final int STUB_ROUNDS = Integer.getInteger("we.planes.stubs.rounds", 4);

  /** mm by the round: how near a trace of a violation that names no stub a stub is laid to it ({@link #planeStubs}). */
  static final double STUB_NEAR = Double.parseDouble(System.getProperty("we.planes.stubs.near", "1.0"));

  /** Rounds after {@link #STUB_ROUNDS} before the stubs are given up altogether. */
  static final int STUB_MORE = 8;

  /**
   * T10, a trial ({@code -Dwe.planes.stubs=true} with {@code --fanout-last}, off): when a variant
   * has routed, every pad of a plane net its plane does not reach gets a stub to a via of its own,
   * laid in the maps ({@code plan.PlaneStubs}), and the board is drawn with them. A stub the check
   * names is taken out and laid at another place, {@link #STUB_ROUNDS} times; after that, or with
   * no place left, its pad goes without (the vias placed among the drawn traces at the end, {@code
   * plan.Fanout}, may still serve it). A violation that names no stub (traces a stub pushed) is
   * laid to the stubs whose vias stand within {@link #STUB_NEAR} mm times the round of a trace
   * the violation names, anywhere along it (to the stub nearest the place if there is none): in
   * the first round they are tried at another place, from the second given up at once. Every round
   * lays all of them again from the routing as it was, so what is kept is one laying with a clean
   * drawing; after {@link #STUB_MORE} rounds more than {@link #STUB_ROUNDS} none is kept.
   */
  static Realized planeStubs(Context ctx, Realized now) {
    if (!to.etc.rr.plan.PlaneStubs.on
        || ctx.options.fanoutFirst
        || !ctx.options.fanout
        || !ctx.options.vias
        || ctx.board.pours.isEmpty()
        || !now.violations().isEmpty()) {
      return now;
    }
    Map<Integer, List<double[]>> barred = new HashMap<>();
    Set<Integer> skip = new HashSet<>();
    for (int round = 1; ; round++) {
      Context.Snapshot before = ctx.snapshot();
      to.etc.rr.plan.PlaneStubs.Result r = to.etc.rr.plan.PlaneStubs.make(ctx, skip, barred);
      if (r.made().isEmpty()) {
        ctx.stages.add("  plane stubs " + round + ": none laid, " + r.left().size() + " pads without a place, " + skip.size() + " given up");
        return now;
      }
      ctx.report("plane vias");
      Realized with = realize(ctx);
      Map<Integer, to.etc.rr.plan.PlaneStubs.Made> byWire = new HashMap<>();
      Map<Integer, to.etc.rr.plan.PlaneStubs.Made> byVia = new HashMap<>();
      for (to.etc.rr.plan.PlaneStubs.Made m : r.made()) {
        byWire.put(m.wire(), m);
        byVia.put(m.via(), m);
      }
      Map<Integer, double[]> named = new LinkedHashMap<>(); // pad -> where its via stood
      Set<Integer> pushed = new HashSet<>(); // (named for being near, not for its own copper)
      StringBuilder told = new StringBuilder();
      for (Drc.Violation v : with.violations()) {
        boolean one = false;
        for (int w : v.wires) {
          Connection c = ctx.conns.get(w);
          to.etc.rr.plan.PlaneStubs.Made m = c == null ? null : byWire.get(c.whole());
          if (m != null) {
            named.put(m.pad(), m.at());
            one = true;
          }
        }
        if (v.pad != null && byVia.containsKey(v.pad.padId)) { // (a trace too near a stub's via)
          to.etc.rr.plan.PlaneStubs.Made m = byVia.get(v.pad.padId);
          named.put(m.pad(), m.at());
          one = true;
        }
        int nearBy = 0;
        if (!one) {
          // Traces that a stub has pushed, and the stub is not said. A trace that goes round a
          // new via lies differently all along, so the rule may break far from the via: it is the
          // doing of the stubs whose vias stand beside the traces the violation names, anywhere
          // along them, within a distance that grows by the round (or, if there is none, of the
          // stub nearest the place). In the first round they are tried at another place; from
          // the second they are given up at once: which of them it is would take a drawing each.
          List<Geometry> pass = new ArrayList<>();
          for (int w : v.wires) {
            List<double[]> line = with.polylines().get(w);
            if (line != null && line.size() > 1) {
              pass.add(Geo.line(line));
            }
          }
          to.etc.rr.plan.PlaneStubs.Made near = null;
          double least = Double.POSITIVE_INFINITY;
          for (to.etc.rr.plan.PlaneStubs.Made m : r.made()) {
            double d = v.at == null ? 0.0 : Geo.hypot(m.at()[0] - v.at[0], m.at()[1] - v.at[1]);
            if (d < least) {
              least = d;
              near = m;
            }
            Geometry at = Geo.point(m.at()[0], m.at()[1]);
            for (Geometry line : pass) {
              if (line.distance(at) <= STUB_NEAR * round) {
                named.put(m.pad(), m.at());
                if (round > 1) {
                  pushed.add(m.pad());
                }
                nearBy++;
                break;
              }
            }
          }
          if (nearBy == 0) {
            named.put(near.pad(), near.at());
            if (round > 1) {
              pushed.add(near.pad());
            }
          }
        }
        if (told.length() < 2000) {
          told.append("; ").append(v.kind).append(" on layer ").append(v.layer);
          if (v.at != null) {
            told.append(String.format(java.util.Locale.ROOT, " at %.3f %.3f", v.at[0], v.at[1]));
          }
          told.append(one ? ", a stub's own" : ", no stub's own (" + nearBy + " near)");
        }
      }
      ctx.stages.add(
          "  plane stubs " + round + ": " + r.made().size() + " laid, " + r.left().size() + " pads without a place, "
              + skip.size() + " given up, " + with.violations().size() + " violations naming " + named.size());
      if (Boolean.getBoolean("we.planes.stubs.debug")) {
        System.err.println(ctx.stages.get(ctx.stages.size() - 1) + "; without a place: " + r.why() + told);
      }
      if (named.isEmpty()) {
        stage(ctx, "stubbed", with);
        return with;
      }
      to.etc.rr.plan.PlaneStubs.undo(ctx, before, r.made());
      if (round >= STUB_ROUNDS + STUB_MORE) {
        ctx.stages.add("  plane stubs: none kept, the drawing was not clean after " + round + " rounds");
        return now;
      }
      for (var e : named.entrySet()) {
        barred.computeIfAbsent(e.getKey(), k -> new ArrayList<>()).add(e.getValue());
        if (round >= STUB_ROUNDS || pushed.contains(e.getKey())) {
          skip.add(e.getKey());
        }
      }
    }
  }

  /**
   * T24, the layer rule ({@code -Dwe.planes.dear=K}, 1: off): on a layer that carries the only
   * pour of one or more plane nets, over half the board, a millimetre of another net's trace counts
   * K in every search. The traces routed through such a pour are what cuts it (ulx3s: 1200 to
   * 1800 mm of signals on the +3V3 plane's layer, where the designers put 659); with this the
   * layer is used where the others are full, not as one of four alike.
   */
  static final double PLANE_DEAR = Double.parseDouble(System.getProperty("we.planes.dear", "1"));

  /** Sets {@code PlanarMap.dear} on the layers the layer rule holds for ({@link #PLANE_DEAR}). */
  static void planeLayers(Board board, Board given, List<Layer> layers) {
    planeLayers(board, given, layers, PLANE_DEAR);
    layerDirections(board, layers);
  }

  /**
   * T26, a direction per layer ({@code -Dwe.layerDir=K}, 0: off): on each layer that carries traces
   * a millimetre a search moves across the layer's direction costs K on top of its length, so that
   * the traces of a layer run mostly one way and a trace crosses a bundle by changing layer, as
   * routers and designers do (the mainboard's designers: F.Cu 57 % across, B.Cu 38 % up and down;
   * ours every way on both, and MEM-START-L's straight line crossed by 69 and 80 traces). The
   * directions alternate over the routed layers in order, the first across, unless {@code
   * -Dwe.layerDir.layers=F.Cu:h,B.Cu:v} names them (h across, v up and down, - none).
   */
  static final double LAYER_DIR = Double.parseDouble(System.getProperty("we.layerDir", "0"));

  /** Sets {@code PlanarMap.dirAxis} and {@code dirK} by {@link #LAYER_DIR}. */
  static void layerDirections(Board board, List<Layer> layers) {
    layerDirections(board, layers, LAYER_DIR, System.getProperty("we.layerDir.layers", ""));
  }

  /** {@link #layerDirections(Board, List)} with the factor and the names ({@code F.Cu:h,...}) given. */
  static void layerDirections(Board board, List<Layer> layers, double factor, String spec) {
    if (factor <= 0.0) {
      return;
    }
    Map<String, Integer> named = new HashMap<>();
    for (String part : spec.split(",")) {
      int colon = part.lastIndexOf(':');
      if (colon > 0) {
        String d = part.substring(colon + 1).trim();
        named.put(part.substring(0, colon).trim(), d.equals("h") ? 0 : d.equals("v") ? 1 : -1);
      }
    }
    int next = 0;
    for (Layer layer : layers) {
      if (!board.traces(layer.index)) {
        continue;
      }
      int axis = named.isEmpty() ? next : named.getOrDefault(layer.name, -1);
      next = 1 - next;
      layer.pmap.dirAxis = axis;
      layer.pmap.dirK = axis >= 0 ? factor : 0.0;
    }
  }

  /** {@link #planeLayers(Board, Board, List)} with the factor given. */
  static void planeLayers(Board board, Board given, List<Layer> layers, double factor) {
    if (factor == 1.0) {
      return;
    }
    Map<Integer, Set<Integer>> layersOf = new HashMap<>(); // plane net -> the layers it is poured on
    for (Pour p : given.pours) {
      if (board.planeNets.contains(p.net())) {
        layersOf.computeIfAbsent(p.net(), k -> new HashSet<>()).add(p.layer());
      }
    }
    double whole = given.outline.getArea();
    for (Layer layer : layers) {
      if (!board.traces(layer.index)) {
        continue;
      }
      List<Geometry> only = new ArrayList<>();
      Set<Integer> here = new java.util.LinkedHashSet<>();
      for (Pour p : given.pours) {
        Set<Integer> on = layersOf.get(p.net());
        if (on != null && p.layer() == layer.index) {
          here.add(p.net());
          if (on.size() == 1) {
            only.add(p.outline());
          }
        }
      }
      if (!only.isEmpty() && Geo.union(only).getArea() > 0.5 * whole) {
        layer.pmap.dear = factor;
        layer.pmap.dearFree = Set.copyOf(here);
      }
    }
  }

  /** Rounds of counting and placing ({@code -Dwe.planes.joinRounds}). */
  static final int JOIN_ROUNDS = Integer.getInteger("we.planes.joinRounds", 6);

  /**
   * T24, step two ({@code Options.planeJoin}, {@code -Dwe.planes.join}, off): what the routing has
   * cut off of a plane net is a connection to route. The plane nets' pads are counted as the CAD tool will count them ({@code
   * plan.Planes}); for every group but one of a net, a join that waits ({@code Context.joins}: the
   * spanning tree over the net's pads and vias) between that group and another is made a
   * connection, the shortest that bridges two groups first; they are placed where they fit with
   * nothing else moved and the drawing clean ({@link #fillLast}); and the count is made again,
   * since a new trace may cut another net's fill, and since a join that found no place, or drew
   * badly, is passed over for another between the same two groups while there is one. A join that
   * could not be placed stays a connection, open: it stands for a group that is cut off. Each variant does this for itself, so
   * the routing kept is the one with fewest open, these among them.
   */
  private static Realized joinPlanes(Context ctx, Realized now) {
    if (ctx.joins.isEmpty() || ctx.given == null) {
      return now;
    }
    Set<Integer> failed = new HashSet<>();
    for (int round = 0; ; round++) {
      if (!now.violations().isEmpty()) {
        break;
      }
      // the joins that wait are none again: which are wanted is told by the count
      for (int id : new ArrayList<>(ctx.joined)) {
        if (ctx.unrouted.contains(id)) {
          failed.add(id);
          ctx.deactivate(id);
        }
      }
      Map<Integer, Integer> layerOf = new HashMap<>();
      for (int w : now.polylines().keySet()) {
        Connection c = ctx.conns.get(w);
        if (c != null && c.layer != null) {
          layerOf.put(w, c.layer);
        }
      }
      List<to.etc.rr.plan.Planes.Count> counts =
          to.etc.rr.plan.Planes.count(
              ctx.given, ctx.boardWithVias(), now.polylines(), now.wireNet(), layerOf, Map.of());
      int cut = 0;
      for (var c : counts) {
        cut += c.open();
      }
      int fresh = wanted(ctx, counts, failed);
      ctx.stages.add(
          "  plane joins " + (round + 1) + ": " + cut + " groups cut off, " + fresh + " joins to place, "
              + (ctx.joined.size()) + " joins in all, " + failed.size() + " tried without a place");
      if (fresh == 0 || round >= JOIN_ROUNDS) {
        break;
      }
      int open = ctx.unrouted.size();
      now = fillLast(ctx, now);
      stage(ctx, "joined " + (round + 1), now);
      now = joinRescue(ctx, now, round + 1);
      int waiting = 0;
      Map<String, Integer> why = new java.util.TreeMap<>();
      for (int id : ctx.joined) {
        if (ctx.unrouted.contains(id)) {
          waiting++;
          Drc.Violation v = ctx.broke.get(id);
          why.merge(v == null ? "no way with room" : "drawn, broke a rule: " + v.kind, 1, Integer::sum);
        }
      }
      ctx.stages.add("  plane joins " + (round + 1) + ": placed " + (open - ctx.unrouted.size()) + ", not placed " + waiting + " " + why);
    }
    return now;
  }

  /**
   * {@code -Dwe.planes.joinRescue=false}: off. A join the last fill found no way for (every way
   * has a gate with no room) is given one as an open connection is in the settle ({@code
   * Ripup.rescue}): the wires and vias of the router's own in its way are taken out, it goes in,
   * and they are put back where they then fit. Kept only if the board then draws clean, fewer are
   * open, and nothing is open that was not; otherwise everything is put back as it was.
   */
  static final boolean JOIN_RESCUE = !"false".equals(System.getProperty("we.planes.joinRescue"));

  private static Realized joinRescue(Context ctx, Realized now, int round) {
    if (!JOIN_RESCUE || !ctx.options.rescue || !now.violations().isEmpty()) {
      return now;
    }
    int waiting = 0;
    for (int id : ctx.joined) {
      waiting += ctx.unrouted.contains(id) && !ctx.broke.containsKey(id) ? 1 : 0;
    }
    if (waiting == 0) {
      return now;
    }
    Context.Snapshot before = ctx.snapshot();
    Map<Integer, Drc.Violation> brokeBefore = new LinkedHashMap<>(ctx.broke);
    Set<Integer> openBefore = new HashSet<>(ctx.unrouted);
    // (the signals that are open stay as they are: only the joins are asked for)
    Set<Integer> hold = new HashSet<>();
    for (int w : ctx.unrouted) {
      if (!ctx.joined.contains(w)) {
        hold.add(w);
      }
    }
    int got = Ripup.rescue(ctx, hold, Ripup.RESCUE_SWEEPS);
    String said = "  plane joins " + round + ": " + waiting + " without a way, " + got + " given one by moving what was in it";
    if (got == 0) {
      ctx.stages.add(said);
      return now;
    }
    Ripup.refine(ctx, 2, hold);
    Ripup.fill(ctx, hold);
    Realized again = realize(ctx);
    boolean kept =
        again.violations().isEmpty() && ctx.unrouted.size() < openBefore.size() && openBefore.containsAll(ctx.unrouted);
    ctx.stages.add(
        said + (kept ? ": kept, " + ctx.unrouted.size() + " open" : ": put back (" + again.violations().size()
            + " violations then, " + ctx.unrouted.size() + " open against " + openBefore.size() + ")"));
    if (kept) {
      return again;
    }
    ctx.restore(before);
    ctx.broke = brokeBefore;
    return now;
  }

  /**
   * Makes connections of the joins that bridge two groups of a plane net as counted, the shortest
   * first, until every group of each net hangs on another: first those not tried in vain, then,
   * for the groups still apart, one that was (it stays open, for the group). Returns how many of
   * the first kind.
   */
  private static int wanted(Context ctx, List<to.etc.rr.plan.Planes.Count> counts, Set<Integer> failed) {
    int fresh = 0;
    for (var count : counts) {
      if (count.groups() <= 1) {
        continue;
      }
      Map<Integer, Integer> groupOf = count.groupOf();
      List<Integer> ids = new ArrayList<>();
      Map<Integer, Double> length = new HashMap<>();
      for (var e : ctx.joins.entrySet()) {
        Context.NetPair np = e.getValue();
        if (np.net() != count.net() || !groupOf.containsKey(np.a()) || !groupOf.containsKey(np.b())) {
          continue;
        }
        double[] a = ctx.padCentre(np.a());
        double[] b = ctx.padCentre(np.b());
        ids.add(e.getKey());
        length.put(e.getKey(), Geo.hypot(a[0] - b[0], a[1] - b[1]));
      }
      ids.sort((p, q) -> length.get(p).equals(length.get(q)) ? Integer.compare(p, q) : Double.compare(length.get(p), length.get(q)));
      Map<Integer, Integer> parent = new HashMap<>();
      for (int g : groupOf.values()) {
        parent.put(g, g);
      }
      for (int pass = 0; pass < 2; pass++) {
        for (int id : ids) {
          if (failed.contains(id) != (pass == 1)) {
            continue;
          }
          Context.NetPair np = ctx.joins.get(id);
          int ga = root(parent, groupOf.get(np.a()));
          int gb = root(parent, groupOf.get(np.b()));
          if (ga == gb) {
            continue;
          }
          parent.put(Math.max(ga, gb), Math.min(ga, gb));
          ctx.activate(id);
          fresh += pass == 0 ? 1 : 0;
        }
      }
    }
    return fresh;
  }

  private static int root(Map<Integer, Integer> parent, int g) {
    while (parent.get(g) != g) {
      g = parent.get(g);
    }
    return g;
  }

  /**
   * The joins that may be wanted for the plane nets that have a pour ({@link #joinPlanes}): for
   * each such net the spanning tree over its pads and vias that a trace may end on, and from each
   * of those to its {@link #JOIN_NEAR} nearest.
   */
  static List<Context.NetPair> planeJoins(Board board, Board given) {
    Set<Integer> poured = new HashSet<>();
    for (Pour p : given.pours) {
      poured.add(p.net());
    }
    List<Context.NetPair> out = new ArrayList<>();
    for (int net : board.planeNets) {
      if (!poured.contains(net)) {
        continue;
      }
      List<Integer> ids = new ArrayList<>();
      Map<Integer, double[]> centre = new HashMap<>();
      for (Pad p : board.pads) {
        if (p.netId == net && p.terminal()) {
          ids.add(p.padId);
          centre.put(p.padId, p.centre());
        }
      }
      if (ids.size() < 2) {
        continue;
      }
      Set<Long> have = new HashSet<>();
      for (Context.PadPair pp : Context.spanningPairs(ids, centre, List.of())) {
        out.add(new Context.NetPair(net, pp.a(), pp.b()));
        have.add(((long) Math.min(pp.a(), pp.b()) << 32) | Math.max(pp.a(), pp.b()));
      }
      // and each one's nearest few besides: where the tree's one join between two groups finds no
      // place, or draws badly, another between the same two may do
      for (int a : ids) {
        double[] at = centre.get(a);
        List<Integer> near = new ArrayList<>(ids);
        near.remove((Integer) a);
        near.sort(
            (p, q) -> {
              int c = Double.compare(Geo.hypot(centre.get(p)[0] - at[0], centre.get(p)[1] - at[1]), Geo.hypot(centre.get(q)[0] - at[0], centre.get(q)[1] - at[1]));
              return c != 0 ? c : Integer.compare(p, q);
            });
        for (int k = 0; k < Math.min(JOIN_NEAR, near.size()); k++) {
          int b = near.get(k);
          if (have.add(((long) Math.min(a, b) << 32) | Math.max(a, b))) {
            out.add(new Context.NetPair(net, a, b));
          }
        }
      }
    }
    return out;
  }

  /** The nearest pads of its net each pad has a waiting join to, beside the spanning tree's ({@code -Dwe.planes.joinNear}). */
  static final int JOIN_NEAR = Integer.getInteger("we.planes.joinNear", 3);

  /**
   * T9 tool ({@code -Dwe.t9.replay=NAME:KEY=VALUE,...;NAME:...}): after the first drawing each
   * variant saves its state and runs everything after the drawing once per configuration given, on
   * exactly that input, each time going back to the saved state; then the normal run goes on as if
   * nothing had happened. Each configuration is noted in the stage log as {@code replay NAME ...}
   * with its stages; {@link Context#exp} holds its settings while it runs.
   */
  static final String REPLAY = System.getProperty("we.t9.replay");

  /** What a replay has to put back beyond {@link Context#snapshot}. */
  private record Saved(
      Context.Snapshot snap,
      Map<Integer, Drc.Violation> broke,
      List<Context.Narrowed> narrowed,
      int rounds,
      to.etc.rr.topo.CostParams params,
      Map<Integer, int[]> failsDead,
      Map<Integer, Double> weights,
      long seed,
      List<Integer> unroutedOrder,
      List<Integer> connOrder) {}

  private static Saved save(Context ctx) {
    Map<Integer, int[]> fd = new HashMap<>();
    Map<Integer, Double> wt = new HashMap<>();
    for (var e : ctx.conns.entrySet()) {
      fd.put(e.getKey(), new int[] {e.getValue().fails, e.getValue().dead ? 1 : 0});
      wt.put(e.getKey(), e.getValue().weight);
    }
    return new Saved(ctx.snapshot(), new LinkedHashMap<>(ctx.broke), new ArrayList<>(ctx.narrowed), ctx.rounds,
        ctx.params.copy(), fd, wt, ctx.seed, new ArrayList<>(ctx.unrouted), new ArrayList<>(ctx.conns.keySet()));
  }

  private static void putBack(Context ctx, Saved s) {
    ctx.restore(s.snap());
    ctx.broke = new LinkedHashMap<>(s.broke());
    ctx.narrowed = new ArrayList<>(s.narrowed());
    ctx.holdNarrowed();
    ctx.rounds = s.rounds();
    ctx.params = s.params().copy();
    ctx.seed = s.seed();
    // (the orders as they were: the negotiation goes through them, ties by order)
    Map<Integer, Connection> byOrder = new LinkedHashMap<>();
    for (int w : s.connOrder()) {
      Connection c = ctx.conns.get(w);
      if (c != null) {
        byOrder.put(w, c);
      }
    }
    for (var e : ctx.conns.entrySet()) {
      byOrder.putIfAbsent(e.getKey(), e.getValue());
    }
    ctx.conns = byOrder;
    Set<Integer> open = new LinkedHashSet<>();
    for (int w : s.unroutedOrder()) {
      if (ctx.unrouted.contains(w)) {
        open.add(w);
      }
    }
    open.addAll(ctx.unrouted);
    ctx.unrouted = open;
    for (var e : ctx.conns.entrySet()) {
      int[] fd = s.failsDead().get(e.getKey());
      if (fd != null) {
        e.getValue().fails = fd[0];
        e.getValue().dead = fd[1] != 0;
      }
      Double w = s.weights().get(e.getKey());
      if (w != null) {
        e.getValue().weight = w;
      }
    }
  }

  private static void replay(Context ctx, Realized now, int drcRounds, boolean dropViolators) {
    Saved saved = save(ctx);
    to.etc.rr.plan.Progress progress = ctx.progress;
    to.etc.rr.plan.Events events = ctx.events;
    ctx.progress = null;
    ctx.events = null;
    try {
      for (String spec : REPLAY.split(";")) {
        if (spec.isBlank()) {
          continue;
        }
        String name = spec.contains(":") ? spec.substring(0, spec.indexOf(':')) : spec;
        Map<String, String> exp = new java.util.TreeMap<>();
        if (spec.contains(":")) {
          for (String kv : spec.substring(spec.indexOf(':') + 1).split(",")) {
            if (kv.contains("=")) {
              exp.put(kv.substring(0, kv.indexOf('=')), kv.substring(kv.indexOf('=') + 1));
            }
          }
        }
        ctx.exp = exp;
        int mark = ctx.stages.size();
        long t0 = System.nanoTime();
        Realized end = afterDrawn(ctx, now, drcRounds, dropViolators, null);
        double secs = (System.nanoTime() - t0) / 1e9;
        List<String> got = new ArrayList<>(ctx.stages.subList(mark, ctx.stages.size()));
        ctx.stages.subList(mark, ctx.stages.size()).clear();
        StringBuilder b = new StringBuilder();
        for (String g : got) {
          if (!g.startsWith(" ") && !g.startsWith("round")) {
            b.append(b.length() == 0 ? "" : " | ").append(g);
          }
        }
        ctx.stages.add(String.format(Locale.ROOT, "replay %s (%.1f s) open %d violations %d: %s",
            name, secs, ctx.unrouted.size(), end.violations().size(), b));
        for (String g : got) {
          if (g.startsWith(" ")) {
            ctx.stages.add("  replay " + name + g);
          }
        }
        putBack(ctx, saved);
      }
    } finally {
      ctx.exp = Map.of();
      ctx.progress = progress;
      ctx.events = events;
    }
  }

  /**
   * T9 experiment: the repair's negotiation knows the connections in a violation when it is set to
   * treat them apart ({@code repRip=excess} or {@code repOrder=viol}, a replay setting or {@code
   * -Dwe.t9.repRip} / {@code -Dwe.t9.repOrder}); evaluated per round, so a replay may turn it on.
   */
  private static boolean repairKnows(Context ctx) {
    return "excess".equals(ctx.exp.getOrDefault("repRip", System.getProperty("we.t9.repRip", "all")))
        || "viol".equals(ctx.exp.getOrDefault("repOrder", System.getProperty("we.t9.repOrder", "as")))
        || "try".equals(repLegal(ctx));
  }

  /**
   * How the repair legalises: "try" (each wire of an over-full gate tried elsewhere first, {@code
   * Ripup.tryLegalise}) unless the routing is to be fast ({@link Options#tries}), "rip" then; a
   * replay setting or {@code -Dwe.t9.repLegal} says otherwise.
   */
  private static String repLegal(Context ctx) {
    return ctx.exp.getOrDefault(
        "repLegal", System.getProperty("we.t9.repLegal", ctx.options.tries() ? "try" : "rip"));
  }

  /**
   * {@code -Dwe.t9.repSettle}, on by default (2026-12-16), off when {@link Options#fast}: a repair
   * round ends with the whole settle (legal, shortened, filled, untangled, its vias planned again, the
   * open rescued) instead of the legalise alone, so that what the round rips is placed again where
   * there is room before it is drawn. About 1.25 times the time on a dense board, fewer open.
   */
  private static boolean repSettle(Context ctx) {
    return Boolean.parseBoolean(ctx.exp.getOrDefault(
        "repSettle", System.getProperty("we.t9.repSettle", Boolean.toString(!ctx.options.fast))));
  }

  /** T9 measurement (-Dwe.t9.newOpen): per repair round, what it opens and whether that was in a violation. */
  static final boolean NEW_OPEN = Boolean.getBoolean("we.t9.newOpen");

  /**
   * Everything after the first drawing: the router's repair, the drop, the second settle, the last
   * fills. A checkpoint is written at the start of each repair round and after the last if the run
   * asks ({@link Checkpoint}); {@code from}, if not null, is one taken up: the repair goes on from
   * its round, or from after the repair.
   */
  /**
   * T9's test aid ({@code -Dwe.t9.redraw}, off): a run gone on from a checkpoint of a repair round
   * draws the routing again as it stood there, says whether the drawing is the one the checkpoint
   * holds, lists its violations (kind, layer, place, wires' nets) and ends the program. The drawing of
   * the settled mainboard, taken up from its checkpoint, in minutes: a change of the drawing is seen
   * on the very state that broke the rules, with no routing before it.
   */
  static final boolean REDRAW = Boolean.getBoolean("we.t9.redraw");

  private static void redraw(Context ctx, Realized stored, int fix) {
    long t0 = System.nanoTime();
    Realized again = realize(ctx);
    double s = (System.nanoTime() - t0) / 1e9;
    int differ = 0;
    double most = 0.0;
    Set<Integer> wires = new java.util.TreeSet<>(again.polylines().keySet());
    wires.addAll(stored.polylines().keySet());
    for (int w : wires) {
      List<double[]> o = stored.polylines().get(w);
      List<double[]> n = again.polylines().get(w);
      if (o == null || n == null || o.size() != n.size()) {
        differ++;
        most = Double.POSITIVE_INFINITY;
        Connection c = ctx.conns.get(w);
        System.out.println("redraw: wire " + w + " (" + (c != null ? ctx.board.netNames.getOrDefault(c.netId, "?") : "?") + ") "
            + (o == null ? "not in the checkpoint's drawing" : o.size() + " points") + ", drawn again "
            + (n == null ? "not at all" : n.size() + " points") + (o != null && n != null ? ": " + Num.fixed(o.get(0)[0], 3) + " "
            + Num.fixed(o.get(0)[1], 3) + " to " + Num.fixed(o.get(o.size() - 1)[0], 3) + " " + Num.fixed(o.get(o.size() - 1)[1], 3) : ""));
        continue;
      }
      boolean d = false;
      for (int i = 0; i < n.size(); i++) {
        double e = Math.hypot(o.get(i)[0] - n.get(i)[0], o.get(i)[1] - n.get(i)[1]);
        if (e > 0.0) {
          d = true;
          most = Math.max(most, e);
        }
      }
      if (d) {
        differ++;
      }
    }
    boolean same = differ == 0;
    System.out.println("redraw at repair round " + (fix + 1) + ": " + again.violations().size() + " violations ("
        + stored.violations().size() + " in the checkpoint's drawing), the drawing "
        + (same ? "the same as the checkpoint's" : "NOT the same as the checkpoint's: " + differ + " of " + wires.size()
            + " wires, by up to " + (Double.isInfinite(most) ? "another shape" : Num.fixed(most, 6) + " mm")) + ", " + Num.fixed(s, 1) + " s");
    for (Drc.Violation v : again.violations()) {
      StringBuilder nets = new StringBuilder();
      for (int w : v.wires) {
        Connection c = ctx.conns.get(w);
        nets.append(' ').append(c != null ? ctx.board.netNames.getOrDefault(c.netId, "net " + c.netId) : "wire " + w);
      }
      System.out.println("  " + v.kind + " " + ctx.layers.get(v.layer).name + " " + Num.fixed(v.at[0], 3) + " "
          + Num.fixed(v.at[1], 3) + " " + Num.fixed(v.distance, 4) + "/" + Num.fixed(v.required, 4) + nets);
    }
    String net = System.getProperty("we.t9.redraw.net"); // (the gates of one net's wires, for reading)
    if (net != null) {
      for (var e : ctx.conns.entrySet()) {
        if (net.equals(ctx.board.netNames.get(e.getValue().netId)) && e.getValue().routed()) {
          System.out.println("gates of wire " + e.getKey() + " (" + net + "):");
          for (String g : to.etc.rr.plan.Diagnosis.gatesOf(ctx, e.getKey())) {
            System.out.println("  " + g);
          }
        }
      }
    }
    if (to.etc.rr.plan.Cuts.ON) { // whether the room is there, violation by violation (-Dwe.t1.split, splitList)
      for (String l : to.etc.rr.plan.Cuts.measure(ctx, again.polylines(), again.violations())) {
        System.out.println("split: " + l);
      }
    }
    String out = System.getProperty("we.t9.redraw.out");
    if (out != null) { // the drawing: a line a wire, "wire net layer x y x y ..."
      Map<Integer, String> layerOf = new HashMap<>();
      for (Layer layer : ctx.layers) {
        for (int w : layer.paths.keySet()) {
          layerOf.put(w, layer.name);
        }
      }
      try (java.io.PrintWriter pw = new java.io.PrintWriter(java.nio.file.Files.newBufferedWriter(java.nio.file.Path.of(out)))) {
        for (var e : new java.util.TreeMap<>(again.polylines()).entrySet()) {
          Connection c = ctx.conns.get(e.getKey());
          StringBuilder line = new StringBuilder();
          line.append(e.getKey()).append('\t').append(c != null ? ctx.board.netNames.getOrDefault(c.netId, "?") : "?")
              .append('\t').append(layerOf.getOrDefault(e.getKey(), "?"));
          for (double[] q : e.getValue()) {
            line.append('\t').append(q[0]).append(' ').append(q[1]);
          }
          pw.println(line);
        }
        for (Pad v : ctx.boardWithVias().pads) { // the vias and the ends of the ways out: "via|end net - x y d"
          if (v.stubEnd) {
            org.locationtech.jts.geom.Point m = v.shape.getCentroid();
            pw.println("end\t" + ctx.board.netNames.getOrDefault(v.netId, "?") + "\t-\t" + m.getX() + " " + m.getY() + "\t"
                + (v.radius != null ? 2 * v.radius : v.shape.getEnvelopeInternal().getWidth()));
          }
          if (v.isVia) {
            org.locationtech.jts.geom.Point m = v.shape.getCentroid();
            pw.println("via\t" + ctx.board.netNames.getOrDefault(v.netId, "?") + "\t-\t" + m.getX() + " " + m.getY() + "\t"
                + (v.radius != null ? 2 * v.radius : v.shape.getEnvelopeInternal().getWidth()));
          }
        }
      } catch (java.io.IOException e) {
        throw new java.io.UncheckedIOException(e);
      }
    }
    System.out.flush();
    System.exit(0);
  }

  private static Realized afterDrawn(Context ctx, Realized now, int drcRounds, boolean dropViolators, Checkpoint.Repair from) {
    Options opts = ctx.options;
    drcRounds = Integer.parseInt(ctx.exp.getOrDefault("drcRounds", String.valueOf(drcRounds)));
    boolean disturbed = false; // whether anything has moved since the routing was settled
    // T1 experiment (-Dwe.t1.bestRepair): the repair round that would leave fewest open once what
    // breaks a rule is dropped is the one gone on from.
    boolean keepBest = T1_BEST_REPAIR && dropViolators;
    int bestScore = keepBest ? dropScore(ctx, now) : 0;
    Context.Snapshot bestRepair = keepBest ? ctx.snapshot() : null;
    int bestFix = 0;
    // T9 experiment (repBlk=new, -Dwe.t9.repBlk=new): the repair rips the blockers only of the
    // connections it opened itself, not of those the routing had left open.
    // (and repOld=skip, -Dwe.t9.repOld=skip: it does not take them up again at all, Ripup.repSkipOld)
    Set<Integer> openAtDrawn =
        "new".equals(ctx.exp.getOrDefault("repBlk", System.getProperty("we.t9.repBlk", "all")))
                || "skip".equals(ctx.exp.getOrDefault("repOld", System.getProperty("we.t9.repOld", "route")))
            ? new HashSet<>(ctx.unrouted)
            : null;
    int first = 0;
    if (from != null) {
      first = from.fix;
      disturbed = from.disturbed;
      if (from.fix > 0 || from.repaired) {
        bestScore = from.bestScore;
        bestRepair = from.bestRepair;
        bestFix = from.bestFix;
        openAtDrawn = from.openAtDrawn;
      }
      // (Taken up before the first repair, the routing is as drawn: what is reckoned above from it
      // holds, and is the checkpoint's own if the settings are the same. With other settings, a
      // run gone on from where another's repairs begin, it is this run's that must count: the
      // other run kept no best state and no list of what was open if its settings asked for none.)
    }
    boolean repaired = from != null && from.repaired;
    // (we.repair.negotiate=adapt: a negotiation of these repairs went back to where it began)
    boolean negotiationLost = from != null && from.fix > 0 && from.negotiationLost;
    if (REDRAW && from != null && !repaired) {
      redraw(ctx, now, first);
    }
    // T117 (we.openAgain): a drawing that breaks no rule and has connections open gets the rounds a repair would have
    // given it. The repair's negotiation takes up what is open as well as what broke a rule, and lays some of it; a
    // drawing without a fault never got there, so a board lost connections by drawing cleanly. Kept only where fewer
    // are open afterwards, counting what the new drawing would lose for a broken rule; else the routing is as it was.
    if (OPEN_AGAIN && from == null && opts.ripup && !T9_GENTLE && dropViolators && now.violations().isEmpty() && !ctx.unrouted.isEmpty()
        && !"0".equals(ctx.exp.getOrDefault("negRounds", ctx.options.repairRounds()))) {
      Context.Snapshot clean = ctx.snapshot();
      Realized was = now;
      int openWas = ctx.unrouted.size();
      ctx.repairViolators = repairKnows(ctx) ? new HashSet<>() : null;
      ctx.repairOldOpen = openAtDrawn;
      ctx.repairing = true;
      try {
        Ripup.negotiate(ctx, ctx.rounds + Integer.parseInt(ctx.exp.getOrDefault("negRounds", ctx.options.repairRounds())));
      } finally {
        ctx.repairing = false;
        ctx.repairViolators = null;
        ctx.repairOldOpen = null;
      }
      if ("try".equals(repLegal(ctx))) {
        Ripup.tryLegalise(ctx, new HashSet<>());
      }
      if (repSettle(ctx)) {
        Ripup.settle(ctx, Set.of(), true, REPAIR_REPLAN);
      } else {
        Ripup.legalise(ctx);
      }
      Realized again = realize(ctx);
      stage(ctx, "again", again);
      if (dropScore(ctx, again) < openWas) {
        AGAIN_KEPT.addAndGet(openWas - dropScore(ctx, again));
        now = again;
        disturbed = true;
      } else {
        ctx.restore(clean);
        now = was;
        ctx.stages.add("  again: not kept, " + openWas + " open as drawn");
      }
    }
    for (int fix = first; !repaired && fix < drcRounds; fix++) {
      if (now.violations().isEmpty()) {
        break;
      }
      if (Checkpoint.writes(ctx) && (from == null || fix != first)) {
        Checkpoint.Repair here = new Checkpoint.Repair();
        here.fix = fix;
        here.now = now;
        here.disturbed = disturbed;
        here.bestScore = bestScore;
        here.bestRepair = bestRepair;
        here.bestFix = bestFix;
        here.openAtDrawn = openAtDrawn;
        here.negotiationLost = negotiationLost;
        Checkpoint.write(ctx, here);
      }
      Set<Integer> openIn = NEW_OPEN ? new HashSet<>(ctx.unrouted) : null;
      Set<Integer> violators = new HashSet<>();
      if (NEW_OPEN || repairKnows(ctx)) {
        for (Drc.Violation v : now.violations()) {
          for (int w : v.wires) {
            Connection c = ctx.conns.get(w);
            if (c != null) {
              violators.add(c.whole());
            }
          }
        }
      }
      if (!penalise(ctx, now.violations())) {
        break;
      }
      ctx.report("design-rule repair", fix, drcRounds);
      disturbed = true;
      // (replay negRounds=0: no negotiation, the repair is penalise + legalise)
      boolean negotiates = opts.ripup && !T9_GENTLE && !"0".equals(ctx.exp.getOrDefault("negRounds", ctx.options.repairRounds()));
      if (negotiates
          && ("never".equals(REPAIR_NEGOTIATE)
              || "clean".equals(REPAIR_NEGOTIATE) && !ctx.unrouted.isEmpty()
              || "adapt".equals(REPAIR_NEGOTIATE) && negotiationLost && ctx.unrouted.size() > 2)) {
        negotiates = false;
        ctx.stages.add("  repair " + (fix + 1) + ": no negotiation (" + ctx.unrouted.size() + " connections open)");
      }
      if (negotiates) {
        ctx.repairViolators = repairKnows(ctx) ? violators : null;
        ctx.repairOldOpen = openAtDrawn;
        ctx.repairing = true;
        try {
          Ripup.negotiate(ctx, ctx.rounds + Integer.parseInt(ctx.exp.getOrDefault("negRounds", ctx.options.repairRounds())));
          negotiationLost |= !ctx.negotiationGained;
        } finally {
          ctx.repairing = false;
          ctx.repairViolators = null;
          ctx.repairOldOpen = null;
        }
      }
      if ("try".equals(repLegal(ctx))) {
        // an over-full gate first loses a wire that fits elsewhere (not when fast)
        int[] moved = Ripup.tryLegalise(ctx, violators);
        ctx.stages.add("  repair " + (fix + 1) + ": " + moved[2] + " gates over-full, " + moved[1] + " tries, moved " + moved[0] + " wires where they fit before legalising");
      }
      if (repSettle(ctx)) {
        Ripup.settle(ctx, Set.of(), true, REPAIR_REPLAN);
      } else {
        Ripup.legalise(ctx);
      }
      now = realize(ctx);
      stage(ctx, "repaired " + (fix + 1), now);
      if (NEW_OPEN) {
        int opened = 0;
        int openedViolators = 0;
        int closed = 0;
        for (int c : ctx.unrouted) {
          if (!openIn.contains(c)) {
            opened++;
            if (violators.contains(c)) {
              openedViolators++;
            }
          }
        }
        for (int c : openIn) {
          if (!ctx.unrouted.contains(c)) {
            closed++;
          }
        }
        int stillViolating = 0;
        for (Drc.Violation v : now.violations()) {
          for (int w : v.wires) {
            Connection c = ctx.conns.get(w);
            if (c != null && violators.contains(c.whole())) {
              stillViolating++;
              break;
            }
          }
        }
        ctx.stages.add(
            String.format(
                Locale.ROOT,
                "  repair %d: %d connections in a violation; open %d -> %d: %d newly open (%d of them in a violation), %d routed again; of %d violations now %d involve a connection that was in one",
                fix + 1, violators.size(), openIn.size(), ctx.unrouted.size(), opened, openedViolators, closed,
                now.violations().size(), stillViolating));
      }
      if (keepBest) {
        int sc = dropScore(ctx, now);
        if (sc < bestScore) {
          bestScore = sc;
          bestRepair = ctx.snapshot();
          bestFix = fix + 1;
        }
      }
    }
    if (!repaired && keepBest && bestRepair != null && dropScore(ctx, now) > bestScore) {
      ctx.restore(bestRepair);
      now = realize(ctx);
      stage(ctx, "back to repair " + bestFix, now);
    }
    ctx.releaseNarrowed();
    if (Checkpoint.writes(ctx) && !repaired) {
      Checkpoint.Repair here = new Checkpoint.Repair();
      here.repaired = true;
      here.now = now;
      here.disturbed = disturbed;
      Checkpoint.write(ctx, here);
    }
    asDrawn(ctx, now, "repaired");
    // Whatever still violates is not a routed connection: drop it.
    if (dropViolators && !now.violations().isEmpty()) {
      now = drop(ctx, now);
      disturbed = true;
      stage(ctx, "dropped", now);
      asDrawn(ctx, now, "dropped");
    }
    if ("dropped".equals(ctx.exp.get("stop"))) {
      return now; // (T9 replay: only the repair and the drop are studied)
    }
    if (opts.refine && disturbed) {
      // Repair has moved things since the routing was settled: it may have
      // left room for a connection that is open, or a via where a trace
      // would now do. Settle once more, and keep that if the check agrees.
      // If it does not, what breaks a rule is taken out of the settled routing,
      // and that is a candidate: the one with fewest open is kept if it has fewer than
      // where the routing stood (the earlier of two alike), so that a few traces the check
      // objects to do not cost everything the settle gained.
      Context.Snapshot before = ctx.snapshot();
      Map<Integer, Drc.Violation> brokeBefore = new LinkedHashMap<>(ctx.broke);
      Set<Integer> hold = new HashSet<>();
      List<Set<Integer>> held = new ArrayList<>(); // what each try left alone
      int best = -1; // the try to keep with what broke a rule out of it (-1: none)
      int fewest = ctx.unrouted.size();
      boolean stands = true; // whether the routing is as it stood before the tries
      for (int i = 0; i < SETTLE_AGAIN; i++) {
        held.add(Set.copyOf(hold));
        Ripup.settle(ctx, hold, true);
        Realized again = realize(ctx);
        stands = false;
        if (again.violations().size() <= now.violations().size()) {
          if (best < 0 || ctx.unrouted.size() < fewest) {
            now = again;
            best = -1;
            stands = true; // (nothing more to do)
          }
          break;
        }
        // The check objects: the connections whose traces it names are left alone in the next
        // try.
        Map<Integer, Drc.Violation> named = new LinkedHashMap<>();
        for (Drc.Violation v : again.violations()) {
          for (int w : v.wires) {
            Connection c = ctx.conns.get(w);
            if (c != null) {
              hold.add(c.parent != null ? c.parent : w);
              if (!named.containsKey(c.whole())) {
                named.put(c.whole(), whole(ctx, v));
              }
            }
          }
        }
        if (dropViolators) {
          Realized less = drop(ctx, again);
          if (less.violations().size() <= now.violations().size() && ctx.unrouted.size() < fewest) {
            fewest = ctx.unrouted.size();
            best = i;
            if (i == SETTLE_AGAIN - 1) { // (the last try, and the best: it stands as it is)
              now = less;
              best = -1;
              stands = true;
              break;
            }
          }
        }
        ctx.restore(before);
        stands = true;
        // (one that was open and is open again was placed, and its trace broke that rule: for the
        // diagnosis)
        for (var e : named.entrySet()) {
          if (ctx.unrouted.contains(e.getKey())) {
            brokeBefore.putIfAbsent(e.getKey(), e.getValue());
          }
        }
        ctx.broke = new LinkedHashMap<>(brokeBefore);
      }
      if (best >= 0) {
        // The best try once more (the maps can be taken back, not forward to a state kept), and
        // what breaks a rule out of it.
        if (!stands) {
          ctx.restore(before);
          ctx.broke = new LinkedHashMap<>(brokeBefore);
        }
        Ripup.settle(ctx, held.get(best), true);
        now = drop(ctx, realize(ctx));
      }
    }
    asDrawn(ctx, now, "settled again");
    if (dropViolators && opts.refine) {
      if (opts.giveBack && now.violations().isEmpty()) {
        if (GIVE_BACK_DRAWN) {
          // With their room back, trace ends that were held where they were may hop round their
          // pads at the next drawing, and that drawing may break a rule the one in hand does not:
          // then nothing the last fill places can be kept. So it is drawn now, and the room stays
          // given back only if the drawing stays clean.
          Context.Snapshot before = ctx.snapshot();
          List<Context.Narrowed> narrowed = new ArrayList<>(ctx.narrowed);
          Set<Context.Narrowed> keep = new LinkedHashSet<>(); // (GIVE_BACK_REST: those that stay narrowed)
          for (int tries = 0; tries < (GIVE_BACK_REST ? GIVE_BACK_TRIES : 1); tries++) {
            int given = giveBack(ctx, keep);
            if (given == 0) {
              break;
            }
            Realized again = realize(ctx);
            if (again.violations().isEmpty()) {
              now = again;
              if (!keep.isEmpty()) {
                ctx.stages.add("  " + given + " narrowed gates have their room back, " + keep.size() + " keep their narrowing: at the traces of a broken rule");
              }
              break;
            }
            boolean more = GIVE_BACK_REST && keep.addAll(narrowedAt(ctx, again.violations(), narrowed));
            ctx.restore(before);
            ctx.narrowed = new ArrayList<>(narrowed);
            ctx.holdNarrowed();
            ctx.stages.add(
                "  the narrowed gates keep their narrowing: with their room back the drawing breaks " + again.violations().size() + " rules"
                    + (GIVE_BACK_REST ? " (the first: " + again.violations().get(0) + "; " + given + " given back, " + keep.size() + " to be kept)" : ""));
            if (!more) {
              break;
            }
          }
        } else {
          giveBack(ctx);
        }
        asDrawn(ctx, now, "given back");
      }
      now = fillLast(ctx, now);
    }
    stage(ctx, "refined", now);
    asDrawn(ctx, now, "refined");
    if (opts.vias && opts.slide) {
      ctx.report("straightening vias");
      now = Slide.slide(ctx, now, Router::realize);
      asDrawn(ctx, now, "slid");
      if (dropViolators && opts.refine) {
        // A via that has moved leaves room where it stood: what fits now was last tried before.
        now = fillLast(ctx, now);
        asDrawn(ctx, now, "filled last");
      }
    }
    stage(ctx, "finished", now);
    ctx.emitSnapshot(true, now.polylines());
    ctx.report(
        "finished",
        0.0,
        1.0,
        Map.of("complete", ctx.unrouted.isEmpty() && now.violations().isEmpty()));
    return now;
  }

  /**
   * Debug ({@code -Dwe.asDrawn}): whether the state is the one the drawing in hand was made from.
   * It is drawn again from a copy of where it stands and compared; the state is put back.
   */
  static final boolean AS_DRAWN = Boolean.getBoolean("we.asDrawn");

  private static void asDrawn(Context ctx, Realized now, String where) {
    if (!AS_DRAWN) {
      return;
    }
    Context.Snapshot here = ctx.snapshot();
    Realized again = realize(ctx);
    int differ = 0;
    for (var e : now.polylines().entrySet()) {
      List<double[]> other = again.polylines().get(e.getKey());
      boolean same = other != null && other.size() == e.getValue().size();
      for (int i = 0; same && i < other.size(); i++) {
        same = Math.abs(other.get(i)[0] - e.getValue().get(i)[0]) < 1e-9 && Math.abs(other.get(i)[1] - e.getValue().get(i)[1]) < 1e-9;
      }
      differ += same ? 0 : 1;
    }
    ctx.restore(here);
    ctx.stages.add("  as drawn at " + where + ": " + differ + " traces differ when drawn again, " + again.violations().size()
        + " violations then (" + now.violations().size() + " in hand)");
  }

  /**
   * The ways out of the area arrays for what is open ({@link Escape}), drawn: an escape whose trace
   * the check names is taken out again and all are made afresh, that one to another place (to none
   * after {@code Escape.DRAWN} places), until the drawing is as clean as it was. (If the check
   * names only traces that were there, the escape made last goes.) Adds
   * what is in to {@code made} and the balls with no way out to {@code left}; returns the drawing
   * with the escapes, or {@code now} if there are none.
   */
  static Realized escape(Context ctx, Realized now, List<Escape.Made> made, List<Escape.Left> left) {
    Map<Long, List<double[]>> barred = new HashMap<>();
    while (true) {
      Context.Snapshot before = ctx.snapshot();
      Escape.Result r = Escape.make(ctx, barred);
      if (r.made().isEmpty()) {
        left.addAll(r.left());
        return now;
      }
      ctx.report("ways out of the arrays");
      Realized with = realize(ctx);
      Map<Integer, Escape.Made> byWire = new HashMap<>();
      for (Escape.Made m : r.made()) {
        byWire.put(m.wire(), m);
      }
      Map<Long, double[]> named = new LinkedHashMap<>();
      for (Drc.Violation v : with.violations()) {
        for (int w : v.wires) {
          Connection c = ctx.conns.get(w);
          Escape.Made m = c == null ? null : byWire.get(c.whole());
          if (m != null) {
            named.put(Escape.key(m.conn(), m.pad()), m.at());
          }
        }
      }
      if (named.isEmpty() && with.violations().size() <= now.violations().size()) {
        made.addAll(r.made());
        left.addAll(r.left());
        return with;
      }
      if (named.isEmpty()) {
        Escape.Made last = r.made().get(r.made().size() - 1);
        named.put(Escape.key(last.conn(), last.pad()), last.at());
      }
      Escape.undo(ctx, before, r.made());
      for (var e : named.entrySet()) {
        barred.computeIfAbsent(e.getKey(), k -> new ArrayList<>()).add(e.getValue());
      }
    }
  }

  /** T1 experiment: keep the best repair round. */
  static final boolean T1_BEST_REPAIR = Boolean.getBoolean("we.t1.bestRepair");

  /**
   * T117 ({@code -Dwe.openAgain=false} off): a drawing that breaks no rule and has connections open gets the rounds of
   * negotiation a repair would have given it, kept where fewer are open afterwards.
   */
  static final boolean OPEN_AGAIN = !"false".equals(System.getProperty("we.openAgain"));

  /** For the tests: how many connections the rounds of {@link #OPEN_AGAIN} have laid and kept, over all routings of this program. */
  static final java.util.concurrent.atomic.AtomicInteger AGAIN_KEPT = new java.util.concurrent.atomic.AtomicInteger();

  /**
   * When a repair after the drawing negotiates before it legalises ({@code -Dwe.repair.negotiate}).
   * {@code adapt} (the default): every repair until one of the variant's negotiations goes back to
   * where it began, and after that only a repair that begins with at most two connections open.
   * {@code always}: every repair (as it was until 2026-12-28). {@code clean}: only a repair that
   * begins with nothing open. {@code never}: none. The negotiation takes up the open connections
   * with the violators, rips what is in their way, and where connections are open that cannot be
   * routed it ends worse than it began and is put back: on the benchmark mainboard all but two of
   * 302, a sixth of the variants' time. (Tried as {@code we.x.repNeg}.)
   */
  static final String REPAIR_NEGOTIATE = System.getProperty("we.repair.negotiate", "adapt");

  /** T1 experiment: open now, and as many again as {@link #drop}'s first pass would take out. */
  private static int dropScore(Context ctx, Realized now) {
    Set<Integer> dropped = new HashSet<>();
    for (Drc.Violation v : now.violations()) {
      boolean hit = false;
      int most = Integer.MIN_VALUE;
      for (int w : v.wires) {
        hit |= dropped.contains(w);
        most = Math.max(most, w);
      }
      if (!hit) {
        dropped.add(most);
      }
    }
    return ctx.unrouted.size() + dropped.size();
  }

  /**
   * Whatever still violates is not a routed connection: of each violation the wire with the highest
   * id is taken out (noted in {@code Context.broke}), until the check has nothing left. Returns
   * the geometry of what remains.
   */
  private static Realized drop(Context ctx, Realized now) {
    while (!now.violations().isEmpty()) {
      // (ripped in the order found: a rip that takes vias out frees slots of the map, which later
      // sites take in turn)
      Map<Integer, Drc.Violation> dropped = new LinkedHashMap<>();
      // T9 replay setting dropPick=most: of a violation's wires the one in most violations goes
      Map<Integer, Integer> in = new HashMap<>();
      boolean byCount = "most".equals(ctx.exp.get("dropPick"));
      if (byCount) {
        for (Drc.Violation v : now.violations()) {
          for (int w : v.wires) {
            in.merge(w, 1, Integer::sum);
          }
        }
      }
      for (Drc.Violation v : now.violations()) {
        boolean hit = false;
        int most = Integer.MIN_VALUE;
        for (int w : v.wires) {
          hit |= dropped.containsKey(w);
          if (most == Integer.MIN_VALUE || !byCount) {
            most = Math.max(most, w);
          } else {
            int cw = in.getOrDefault(w, 0);
            int cm = in.getOrDefault(most, 0);
            most = cw > cm || (cw == cm && w > most) ? w : most;
          }
        }
        if (!hit) {
          dropped.put(most, v);
        }
      }
      for (var e : dropped.entrySet()) {
        int w = e.getKey();
        if (ctx.conns.containsKey(w)) { // not a piece of a connection ripped up a moment ago
          ctx.broke.put(ctx.conns.get(w).whole(), whole(ctx, e.getValue())); // (for the diagnosis)
          ctx.rip(w);
        }
      }
      now = realize(ctx);
    }
    return now;
  }

  /**
   * What is open at the end of a pass and fits now goes in, if its trace keeps the rules.
   *
   * <p>The pass ends by taking out what breaks a rule ({@link #drop}), and that leaves room: for a
   * connection that waited on a trace now gone, and for one the settle had placed in a try that
   * was given up. Nothing looked at them again; the diagnosis found them as "there is room for it
   * now". Here every open connection that fits with no gate over capacity is placed ({@code
   * Ripup.fill}: nothing else moves), the board is drawn, and a placed one whose trace the check
   * names is taken out again, until the check has nothing left. Kept if fewer are open than
   * before. If the check names traces that were there already (one placed has pushed them), all
   * of it is undone and they go in one at a time, each kept only if the drawing with it is clean.
   *
   * <p>It is done twice: before the vias are slid, and after, since a via that has moved leaves
   * room where it stood.
   *
   * <p>A connection taken off for a rule its trace broke ({@code Context.broke}) is left alone:
   * its room is by the count of the gaps, and it has been drawn there.
   */
  public static Realized fillLast(Context ctx, Realized now) {
    if (ctx.unrouted.isEmpty() || !now.violations().isEmpty()) {
      return now;
    }
    Set<Integer> hold = new HashSet<>(ctx.broke.keySet());
    List<Integer> open = new ArrayList<>(ctx.unrouted);
    Context.Snapshot before = ctx.snapshot();
    Map<Integer, Drc.Violation> brokeBefore = new LinkedHashMap<>(ctx.broke);
    if (Ripup.fill(ctx, hold) == 0) {
      return now;
    }
    ctx.report("last fill");
    List<Integer> placed = new ArrayList<>();
    for (int w : open) {
      if (!ctx.unrouted.contains(w)) {
        placed.add(w);
      }
    }
    Map<Integer, Drc.Violation> named = new LinkedHashMap<>(); // placed, and its trace broke a rule
    Realized filled = realize(ctx);
    boolean others = false; // the check names traces that were there before
    while (!filled.violations().isEmpty() && !others) {
      Set<Integer> out = new LinkedHashSet<>();
      for (Drc.Violation v : filled.violations()) {
        int pick = -1;
        for (int w : v.wires) {
          Connection c = ctx.conns.get(w);
          if (c != null && placed.contains(c.whole()) && !ctx.unrouted.contains(c.whole())) {
            pick = Math.max(pick, c.whole());
          }
        }
        if (pick < 0) {
          others = true;
          break;
        }
        if (out.add(pick)) {
          named.putIfAbsent(pick, whole(ctx, v));
        }
      }
      if (!others) {
        for (int w : out) {
          ctx.rip(w);
        }
        filled = realize(ctx);
      }
    }
    if (!others && ctx.unrouted.size() < open.size()) {
      for (var e : named.entrySet()) {
        if (ctx.unrouted.contains(e.getKey())) {
          ctx.broke.put(e.getKey(), e.getValue());
        }
      }
      return filled;
    }
    ctx.restore(before);
    ctx.broke = new LinkedHashMap<>(brokeBefore);
    if (!others) {
      // (none of them stays: each was drawn, and broke a rule)
      ctx.broke.putAll(named);
      return now;
    }
    // One at a time, in the order the fill takes them.
    placed.sort(
        (a, b) -> {
          int c = Double.compare(ctx.conns.get(a).airLen, ctx.conns.get(b).airLen);
          return c != 0 ? c : Integer.compare(a, b);
        });
    for (int w : placed) {
      Context.Snapshot here = ctx.snapshot();
      Set<Integer> rest = new HashSet<>(ctx.unrouted);
      rest.remove(w);
      if (Ripup.fill(ctx, rest) == 0) {
        continue;
      }
      Realized with = realize(ctx);
      if (with.violations().isEmpty()) {
        now = with;
        continue;
      }
      Drc.Violation why = whole(ctx, with.violations().get(0));
      for (Drc.Violation v : with.violations()) {
        for (int x : v.wires) {
          Connection c = ctx.conns.get(x);
          if (c != null && c.whole() == w) {
            why = whole(ctx, v);
          }
        }
      }
      Map<Integer, Drc.Violation> broke = new LinkedHashMap<>(ctx.broke);
      ctx.restore(here);
      broke.put(w, why);
      ctx.broke = broke;
    }
    return now;
  }

  /**
   * A violation with the connections its wires are pieces of in their place (pieces come and go;
   * the connections stay), for {@code Context.broke}.
   */
  private static Drc.Violation whole(Context ctx, Drc.Violation v) {
    int[] wires = new int[v.wires.length];
    for (int i = 0; i < wires.length; i++) {
      Connection c = ctx.conns.get(v.wires[i]);
      wires[i] = c == null ? v.wires[i] : c.whole();
    }
    Drc.Violation out = new Drc.Violation(v.kind, wires, v.distance, v.required, v.at, v.layer);
    out.pad = v.pad; // (the diagnosis names it)
    out.obstacle = v.obstacle;
    return out;
  }

  /** What one layer's realisation gives: the wires straightened, and the geometry. */
  private record LayerRealized(Set<Integer> changed, Realized realized) {}

  /**
   * Geometry of every layer. Layers are independent, so each gets a worker. (A worker thread works
   * on the layer's own state, which nothing else touches meanwhile.)
   */
  public static Realized realize(Context ctx) {
    Board board = ctx.boardWithVias();
    List<Integer> idx = new ArrayList<>();
    for (int i = 0; i < ctx.layers.size(); i++) {
      idx.add(i);
    }
    List<LayerRealized> parts =
        Parallel.run((c, i) -> realizeTask(c, board, i), ctx, idx, ctx.workers, 2, null);
    Map<Integer, List<double[]>> lines = new LinkedHashMap<>();
    List<Drc.Violation> violations = new ArrayList<>();
    Map<Integer, Integer> wireNet = new LinkedHashMap<>();
    for (int i = 0; i < parts.size(); i++) {
      Layer layer = ctx.layers.get(i);
      LayerRealized part = parts.get(i);
      for (int w : part.changed()) {
        layer.paths.put(w, Runs.pathFromSteps(layer.pmap, layer.state.wirePath.get(w)));
      }
      lines.putAll(part.realized().polylines());
      violations.addAll(part.realized().violations());
      wireNet.putAll(part.realized().wireNet());
    }
    return new Realized(lines, violations, wireNet);
  }

  /**
   * T9 experiment ({@code -Dwe.t1.gentle}): the repair of a drawing that broke a rule does not
   * negotiate; the gates narrowed at the violations are made legal (what is over-full there goes
   * out and is put back where it fits), and nothing else moves.
   */
  static final boolean T9_GENTLE = Boolean.getBoolean("we.t1.gentle");

  /** T9 experiment: the drawing's own repair rounds ({@code -Dwe.t1.relaxRounds}, default 4). */
  static final int RELAX_ROUNDS = Integer.getInteger("we.t1.relaxRounds", 4);

  private static LayerRealized realizeTask(Context ctx, Board board, int index) {
    Layer layer = ctx.layers.get(index);
    // Let each trace leave its pad through the edge it is heading for.
    Set<Integer> changed = Terminals.straighten(layer.state, board);
    Realized r = Relax.realize(layer.state, board, RELAX_ROUNDS);
    return new LayerRealized(changed, r);
  }

  /**
   * Round the corners of one layer; keep the original if the check finds anything wrong with the
   * result.
   */
  static Smooth.Result smoothTask(
      Board board, Map<Integer, Integer> wireNet, Map<Integer, List<double[]>> onLayer, int index) {
    Smooth.Result r = Smooth.smooth(board, onLayer, wireNet, index);
    r = new Smooth.Result(board.rules.split(r.polylines(), index), r.rounded(), r.kept());
    if (!Drc.check(board, r.polylines(), wireNet, index).isEmpty()) {
      return new Smooth.Result(onLayer, 0, r.rounded() + r.kept());
    }
    return r;
  }

  /**
   * T97, being judged ({@code -Dwe.repair.tightest=true}; 2026-12-29): {@link #penalise} narrows, of the gates the wires of
   * a violation share, the one with the least room left among those near it (up to three times the distance the rule asks
   * further off than the nearest), not the nearest. A trace that comes through a tight gap may break the rule only just past
   * it, in the open, and narrowing a gate there sends no wire another way: the same violation stood round after round.
   */
  static final boolean NARROW_TIGHTEST = Boolean.getBoolean("we.repair.tightest");

  /**
   * Capacity was only an estimate: lower it on the gate nearest each violation and add history, so
   * Phase 3 moves a wire away. Returns false if there was nothing to adjust.
   */
  static final boolean PEN_LOAD = Boolean.parseBoolean(System.getProperty("we.t1.penLoad", "true"));

  /**
   * T97, the default since 2026-12-30 ({@code -Dwe.repair.floor=false} goes back): a gate is not narrowed below nothing. One with a single wire that counts
   * for less than one (0.9) was left -0.1, and stood over-full from then on with no wire on it, which nothing can mend; and {@code
   * Ripup.replan} takes no plan while any gate of the board is over-full, so that it did nothing in the repair rounds after.
   */
  static final boolean NARROW_FLOOR = !"false".equals(System.getProperty("we.repair.floor"));

  /**
   * T97, being judged ({@code -Dwe.repair.replan=false}; 2026-12-29): whether the settling of a repair round plans the connections again
   * ({@code Ripup.replan}). It places some that are open and moves many that stand, and the drawing after it breaks new rules; an over-full
   * empty gate ({@link #NARROW_FLOOR}) kept it from working in most rounds. The settling after the repairs plans again in either case.
   */
  static final boolean REPAIR_REPLAN = !"false".equals(System.getProperty("we.repair.replan"));

  /** What a gate of room {@code cap} that carries {@code load} is narrowed to: a wire's room less than it carries. */
  static double narrowTo(double cap, double load, boolean floor) {
    double to = firstMin(cap, load - 1.0);
    return floor && to < 0.0 ? firstMin(cap, 0.0) : to;
  }

  public static boolean penalise(Context ctx, List<Drc.Violation> violations) {
    boolean changed = false;
    for (Drc.Violation v : violations) {
      Layer layer = ctx.layers.get(v.layer);
      PlanarMap pmap = layer.pmap;
      TopoState state = layer.state;
      List<GatePath> paths = new ArrayList<>();
      for (int w : v.wires) {
        GatePath p = layer.paths.get(w);
        if (p != null) {
          paths.add(p);
        }
      }
      if (paths.isEmpty()) {
        continue;
      }
      // The gates all the paths share, else every gate of any of them (by gate number: of gates
      // as near to the violation as each other, the lowest is taken).
      Set<Integer> pool0 = new TreeSet<>();
      if (paths.size() > 1) {
        for (int g : paths.get(0).gates) {
          pool0.add(g);
        }
        for (GatePath p : paths.subList(1, paths.size())) {
          Set<Integer> theirs = new HashSet<>();
          for (int g : p.gates) {
            theirs.add(g);
          }
          pool0.retainAll(theirs);
        }
      }
      if (pool0.isEmpty()) {
        for (GatePath p : paths) {
          for (int g : p.gates) {
            pool0.add(g);
          }
        }
      }
      List<Integer> pool = new ArrayList<>();
      // Only a gate where the wires take room: a wire between two pads of its own net takes none
      // there (PlanarMap.gapNet), and narrowing that gate moves nothing, so the violation stood
      // round after round (T9, 2026-11-26; -Dwe.t1.penLoad=false, or the replay setting penLoad=0,
      // for the old way).
      boolean byLoad = "1".equals(ctx.exp.getOrDefault("penLoad", PEN_LOAD ? "1" : "0"));
      for (int g : pool0) {
        if (pmap.edgeKind[g] == PlanarMap.GATE && state.usage(g) > 0 && (!byLoad || state.load[g] > 0)) {
          pool.add(g);
        }
      }
      if (byLoad && pool.isEmpty() && paths.size() > 1) {
        // none shared where they take room: any gate of either where it does
        for (GatePath p : paths) {
          for (int g : p.gates) {
            if (pmap.edgeKind[g] == PlanarMap.GATE && state.usage(g) > 0 && state.load[g] > 0 && !pool.contains(g)) {
              pool.add(g);
            }
          }
        }
        java.util.Collections.sort(pool);
      }
      if (pool.isEmpty()) {
        continue;
      }
      int g = pool.get(0);
      double best = distToEdge(pmap, g, v.at);
      for (int k = 1; k < pool.size(); k++) {
        double d = distToEdge(pmap, pool.get(k), v.at);
        if (d < best) {
          best = d;
          g = pool.get(k);
        }
      }
      if (NARROW_TIGHTEST) {
        double reach = best + 3.0 * v.required;
        double least = Double.MAX_VALUE;
        for (int q : pool) { // (the pool is in the order of the gates' numbers: of equals the lowest)
          double room = Sites.capacityOf(pmap, q) - state.load[q];
          if (room < least && distToEdge(pmap, q, v.at) <= reach) {
            least = room;
            g = q;
          }
        }
      }
      state.cap[g] = narrowTo(state.cap[g], state.load[g], NARROW_FLOOR);
      ctx.narrowed.add(
          new Context.Narrowed(v.layer, g, pmap.edgeV[2 * g], pmap.edgeV[2 * g + 1], Sites.capacityOf(pmap, g), state.cap[g],
              pmap.edgeMid[2 * g], pmap.edgeMid[2 * g + 1]));
      state.hist[g] += ctx.params.histInc;
      changed = true;
    }
    ctx.holdNarrowed();
    return changed;
  }

  /**
   * {@code -Dwe.giveBack.drawn} (on since 2026-12-05; {@code =false} to go back): after {@link
   * #giveBack} the board is drawn again, and the room stays given back only if that drawing is
   * clean. (Without: the drawing in hand is kept and the state is no longer the one it was made
   * from; km11g-small, three variants of eight: drawn again as it stood, each broke a rule, and the
   * last fill could keep nothing. The mainboard over three seeds 242 open per variant against 252.)
   */
  static final boolean GIVE_BACK_DRAWN = !"false".equals(System.getProperty("we.giveBack.drawn"));

  /**
   * T9 (the default since 2026-12-19; {@code -Dwe.giveBack.rest=false} without): where the drawing
   * breaks a rule with the room given back, only the narrowed gates its traces pass keep their
   * narrowing, and the board is drawn again, up to {@link #GIVE_BACK_TRIES} times. Without it one
   * broken rule anywhere refuses the room to every gate (the mainboard, 2026-12-17: refused in 39 of
   * 40 variants, in 32 for one rule).
   */
  static final boolean GIVE_BACK_REST = !"false".equals(System.getProperty("we.giveBack.rest"));

  /** How often {@link #GIVE_BACK_REST} gives back and draws. */
  static final int GIVE_BACK_TRIES = 5;

  /**
   * The gates narrowed by {@link #penalise} get their room back, where they still are the gates
   * they were (the same ends): the room their width gives them now. Returns how many did.
   *
   * <p>A gate is narrowed so that the negotiation moves a wire away from where a drawing broke a
   * rule, and it stays narrowed for the rest of the pass: what the drawing could not do with those
   * wires there says little of what it can do with others, or once they have gone, but nothing
   * asked again, and at the end connections were open for want of room in gaps with room to
   * spare. Before the last fill the room is given back: that fill places what fits by the count
   * and keeps only what is drawn clean.
   */
  public static int giveBack(Context ctx) {
    return giveBack(ctx, Set.of());
  }

  /** {@link #giveBack(Context)} for all but those of {@code keep}, which stay narrowed (and in {@code ctx.narrowed}). */
  public static int giveBack(Context ctx, Set<Context.Narrowed> keep) {
    int given = 0;
    for (Context.Narrowed n : ctx.narrowed) {
      if (keep.contains(n)) {
        continue;
      }
      Layer layer = ctx.layers.get(n.layer());
      PlanarMap pmap = layer.pmap;
      int e = n.edge();
      if (e >= pmap.numEdges
          || pmap.edgeKind[e] != PlanarMap.GATE
          || pmap.edgeV[2 * e] != n.u()
          || pmap.edgeV[2 * e + 1] != n.v()) {
        continue;
      }
      // (its room by its width now: a via at an end of it may have come, gone or changed since)
      double room = Sites.capacityOf(pmap, e);
      boolean free = layer.state.cap[e] == 0.0 && layer.state.gateOrder.get(e).isEmpty(); // (a slot with no site)
      if (!free && layer.state.cap[e] < room) {
        layer.state.cap[e] = room;
        given++;
      }
    }
    ctx.narrowed.retainAll(keep);
    ctx.holdNarrowed();
    if (given > 0) {
      ctx.rebuildBarrier();
    }
    return given;
  }

  /** Those of {@code narrowed} that a trace of one of {@code violations} passes, as the routing stands. */
  public static Set<Context.Narrowed> narrowedAt(Context ctx, List<Drc.Violation> violations, List<Context.Narrowed> narrowed) {
    Set<Context.Narrowed> out = new LinkedHashSet<>();
    for (Drc.Violation v : violations) {
      Layer layer = ctx.layers.get(v.layer);
      for (int w : v.wires) {
        GatePath p = layer.paths.get(w);
        if (p == null) {
          continue;
        }
        for (Context.Narrowed n : narrowed) {
          if (n.layer() == v.layer && p.pos.containsKey(n.edge())) {
            out.add(n);
          }
        }
      }
    }
    return out;
  }

  /** The smaller of two doubles: the first unless the second is less (the first wins a tie). */
  private static double firstMin(double a, double b) {
    return b < a ? b : a;
  }

  private static double firstMax(double a, double b) {
    return b > a ? b : a;
  }

  static double distToEdge(PlanarMap pmap, int e, double[] p) {
    int a = pmap.edgeU(e);
    int b = pmap.edgeVv(e);
    double ax = pmap.vx[a];
    double ay = pmap.vy[a];
    double bx = pmap.vx[b];
    double by = pmap.vy[b];
    double dx = bx - ax;
    double dy = by - ay;
    double t = ((p[0] - ax) * dx + (p[1] - ay) * dy) / (dx * dx + dy * dy);
    t = firstMin(1.0, firstMax(0.0, t));
    return Geo.hypot(p[0] - ax - t * dx, p[1] - ay - t * dy);
  }
}
