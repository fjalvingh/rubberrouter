package to.etc.rr;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.Polygon;
import to.etc.rr.board.Board;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pair;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;
import to.etc.rr.io.Dsn;
import to.etc.rr.io.Ses;
import to.etc.rr.plan.Checkpoint;
import to.etc.rr.plan.Diagnosis;
import to.etc.rr.plan.Options;
import to.etc.rr.plan.OtherLines;
import to.etc.rr.plan.PairNets;
import to.etc.rr.plan.Pairs;
import to.etc.rr.plan.WaysLeft;
import to.etc.rr.util.Num;

/**
 * T8: the differential pairs laid first, on a board with nothing else to route, and kept ({@code
 * -Dwe.pairs.alone}, on with {@code -Dwe.pairs}; the user, 2026-12-10).
 *
 * <p>Stage 1 routes the pair nets alone: the pads of every other net, but the plane nets, are copper
 * of no net, so the pairs go round them and take what room they need. A pair laid whole and clean
 * ({@link PairNets.Outcome#LAID}) is kept: its traces and vias become locked copper of its nets, as
 * a DSN's wiring of type fix is, and stage 2 routes the rest of the board round it. Nothing else of
 * stage 1 is kept (its plane vias and dog-bones are laid again in stage 2).
 *
 * <p>A pair that was tried and could not be laid ({@link PairNets.Outcome#FAILED}) stops the run
 * after stage 1 ({@code -Dwe.pairs.stop}, on): the result holds the pairs that were laid and nothing
 * else, and says for each pair that was not which it is, where its ends are and why it was not laid,
 * so that it can be laid by hand (or the placement changed) and the rest routed with it locked.
 * With the stop off such a pair is routed in stage 2 as two loose nets, and the run has failed all
 * the same. A pair the router does not lay as one ({@link PairNets.Outcome#NOT_A_PAIR}: too short,
 * more than two ends, its ends not side by side) is routed in stage 2 as two loose nets, and the run
 * fails, naming it (the user, 2026-12-10: "route them not as a pair, but still fail the routing"). A
 * pair too short to need coupling ({@link PairNets.Outcome#SHORT}) is routed so too, with a warning,
 * and the run does not fail for it (the user, 2026-12-16).
 */
public final class PairsFirst {
  private PairsFirst() {}

  /**
   * A trial: the run ends after stage 1 whatever became of the pairs, its session the laid pairs
   * alone ({@code -Dwe.pairs.only}, off): to compare ways of laying them in minutes, not a whole run.
   */
  public static final boolean ONLY = Boolean.getBoolean("we.pairs.only");


  /** Whether {@code board} is routed so with these options. */
  static boolean applies(Board board, Options options) {
    return options.pairs && options.pairsAlone && !board.pairs.isEmpty();
  }

  /** Routes {@code board} in the two stages. */
  static RoutingResult route(Board board, Router.Args a) {
    long t0 = System.nanoTime();
    boolean stop = (a.options != null ? a.options : new Options()).pairsStop;
    Set<Integer> pairNets = new HashSet<>();
    for (Pair p : board.pairs) {
      pairNets.add(p.p());
      pairNets.add(p.n());
    }
    Map<Integer, List<String>> padNames = new TreeMap<>();
    for (Pad q : board.pads) {
      if (pairNets.contains(q.netId)) {
        padNames.computeIfAbsent(q.netId, k -> new ArrayList<>()).add(q.name);
      }
    }
    // The pairs as an earlier run laid them, where this run goes on from that run's checkpoints or
    // was told to take them (Checkpoint.loadPairs): stage 1 is then not made again.
    Checkpoint.Pairs taken = a.checkpoints != null ? Checkpoint.loadPairs(a.checkpoints) : null;
    if (taken != null) {
      Stage1 one = ((Stage1) taken.kept()).whole();
      a.checkpoints.routings(taken.routings()); // (the routings that follow numbered as in the run that laid them)
      a.dropped.clear();
      a.dropped.addAll(one.dropped());
      if (a.checkpoints.dir != null && !taken.file().equals(Checkpoint.pairsFile(a.checkpoints))) {
        Checkpoint.writePairs(a.checkpoints, one.plain());
      }
      return then(board, a, pairNets, padNames, one, null, taken.said(), t0);
    }
    // Stage 1: the pair nets alone (and the plane nets, whose vias the pairs must leave room for)
    // (A pad without its net is without its class: where that asks more than the pairs keep of
    // themselves, the pad asks it. Only there: a pad's own clearance holds inside a rule area too, where
    // a custom rule may allow less.)
    double kept = Double.POSITIVE_INFINITY;
    for (Pair p : board.pairs) {
      kept = Math.min(kept, Math.max(board.rules.clearance(-1), board.rules.between(p.p(), p.n())));
    }
    Board alone = board.shallowCopy();
    alone.pads = new ArrayList<>();
    for (Pad q : board.pads) {
      if (q.netId >= 0 && !pairNets.contains(q.netId) && !board.planeNets.contains(q.netId)) {
        Pad c = q.copy();
        c.netId = -1;
        double asks = board.rules.clearance(q.netId);
        if (asks > kept + 1e-9) {
          c.clearance = Math.max(c.clearance, asks);
        }
        alone.pads.add(c);
      } else {
        alone.pads.add(q);
      }
    }
    List<OtherLines.Line> others = OtherLines.of(board, pairNets);
    Router.Args firstArgs = copy(a);
    firstArgs.alone = true;
    double price = (a.options != null ? a.options : new Options()).pairsOthers;
    if (price > 0.0) {
      firstArgs.others = others;
      firstArgs.othersEach = price;
    }
    RoutingResult first = Router.routeOnce(alone, firstArgs);
    String necked = "";
    List<Grant> necks = List.of();
    if ((a.options != null ? a.options : new Options()).pairsNeckNeeded && !PairNets.NECK) {
      Necked n = neckWhereNeeded(board, alone, firstArgs, first);
      first = n.result();
      necked = n.said();
      necks = n.grants();
    }
    if ((a.options != null ? a.options : new Options()).pairsTurnNeeded && !PairNets.TURN) {
      Necked t = turnWhereNeeded(board, alone, firstArgs, first);
      first = t.result();
      necked += t.said();
    }
    if (MOVE_VIAS) {
      Necked t = viasMovedWhereNeeded(board, alone, firstArgs, first);
      first = t.result();
      necked += t.said();
    }
    if ((a.options != null ? a.options : new Options()).pairsNeckNeeded && !PairNets.NECK && PairNets.LEADS_WIDE) {
      Necked t = neckedOnceMore(board, alone, firstArgs, first, necks);
      first = t.result();
      necked += t.said();
      necks = t.grants();
    }
    if (TAKE_BACK) {
      Necked t = takenBackWhereNeeded(board, alone, firstArgs, first, necks);
      first = t.result();
      necked += t.said();
    }
    firstArgs.options = (a.options != null ? a.options : new Options()).copy();
    firstArgs.options.pairsBranchesLeft = BRANCHES.equals("false") || (BRANCHES.equals("shut") && branchesShut(board, first, firstArgs, pairNets));
    if (LEAVE_WAYS) {
      Necked t = waysLeftWhereNeeded(board, alone, firstArgs, first, pairNets);
      first = t.result();
      necked += t.said();
    }
    if ((a.options != null ? a.options : new Options()).pairsShorten) {
      Necked t = longOnesLaidAgain(board, alone, firstArgs, first, others, pairNets);
      first = t.result();
      necked += t.said();
    }
    if ((a.options != null ? a.options : new Options()).pairsCleanup && !necks.isEmpty()) {
      Necked t = necksTakenOff(board, alone, firstArgs, first, necks, others, pairNets);
      first = t.result();
      necked += t.said();
    }
    a.dropped.replaceAll(line -> "laying the pairs: " + line);
    double firstSeconds = (System.nanoTime() - t0) / 1e9;
    Set<Integer> keptOf = new HashSet<>();
    Map<String, String> why = new LinkedHashMap<>();
    Map<String, Pairs.Report> reportOf = new LinkedHashMap<>();
    for (Pairs.Report r : first.pairs) {
      reportOf.put(r.pair().name(), r);
    }
    for (Pair p : board.pairs) {
      PairNets.Laid l = first.pairLaid.get(p.name());
      if (l != null && l.outcome() == PairNets.Outcome.LAID) {
        keptOf.add(p.p());
        keptOf.add(p.n());
      } else if (l != null && l.outcome() == PairNets.Outcome.FAILED) {
        why.put(p.name(), failedNote(p, first, padNames, reportOf.get(p.name())));
      }
    }
    Copper laid = held(board, first, keptOf, firstArgs.options);
    Map<Integer, Integer> freed = new TreeMap<>();
    if (firstArgs.options.pairsBranchesLeft) {
      Copper all = Copper.of(first, keptOf);
      int left = all.wires().size() - laid.wires().size();
      necked += "; " + left + (left == 1 ? " trace" : " traces") + " of branches left to the rest";
      for (int net : keptOf) {
        // (against all its copper: a pair swapped at a connector ends on the other net's pad, and joins none of its own there)
        int joins = leftToJoin(withCopper(board, laid), net) - leftToJoin(withCopper(board, all), net);
        if (joins > 0) {
          freed.put(net, joins);
        }
      }
    }
    Stage1 one =
        new Stage1(
            laid, first.pairLaid, first.pairs, first.stats.paired, necked, why, crossed(board, others, laid, price), firstSeconds,
            List.copyOf(a.dropped), null, freed);
    boolean ends = (!why.isEmpty() && stop) || ONLY; // (the run ends after the pairs: nothing to go on from)
    if (!ends && a.checkpoints != null && a.checkpoints.dir != null) {
      Checkpoint.writePairs(a.checkpoints, one.plain());
    }
    return then(board, a, pairNets, padNames, one, first, "", t0);
  }

  /**
   * What the pairs laid alone leave for the rest of the run: the copper kept, what became of each
   * pair, and what was said. All that stage 2 and the report take of stage 1, so that a run can
   * keep it ({@code Checkpoint.writePairs}) and a later one take it up in place of laying the pairs
   * again.
   *
   * <p>{@code failed}: by pair, why it was not laid ({@link #failedNote}). {@code seconds}: what
   * laying them took. {@code dropped}: the run's list of what was left out, as it stood then.
   * {@code viaShapes}: only in the plain form ({@link #plain}), the vias' shapes as the points of
   * their rings (the outline first), where the vias themselves have none. {@code freed}: by net of a laid pair, how many
   * joins of its pads are left to the rest ({@link #BRANCHES}); null in a checkpoint from before there were any.
   */
  record Stage1(
      Copper copper,
      Map<String, PairNets.Laid> pairLaid,
      List<Pairs.Report> pairs,
      String paired,
      String necked,
      Map<String, String> failed,
      String crossed,
      double seconds,
      List<String> dropped,
      List<List<List<double[]>>> viaShapes,
      Map<Integer, Integer> freed) {

    /** How many joins of net {@code net}'s pads were left to the rest. */
    int left(int net) {
      return freed == null ? 0 : freed.getOrDefault(net, 0);
    }

    /** As plain data, to be kept: the copper without its routing, a via's shape as its points. */
    Stage1 plain() {
      Copper c = copper.plain();
      List<Pad> vias = new ArrayList<>();
      List<List<List<double[]>>> shapes = new ArrayList<>();
      for (Pad v : c.vias()) {
        Pad q = v.copy();
        shapes.add(q.shape == null ? null : rings(q.shape));
        q.shape = null;
        vias.add(q);
      }
      return new Stage1(
          new Copper(null, c.wires(), vias, c.traces()), pairLaid, pairs, paired, necked, failed, crossed, seconds, dropped, shapes, freed);
    }

    /** {@link #plain} as read back: the vias with their shapes again. */
    Stage1 whole() {
      List<Pad> vias = new ArrayList<>();
      for (int k = 0; k < copper.vias().size(); k++) {
        Pad q = copper.vias().get(k).copy();
        List<List<double[]>> its = viaShapes.get(k);
        q.shape = its == null ? null : polygon(its);
        vias.add(q);
      }
      return new Stage1(
          new Copper(null, copper.wires(), vias, copper.traces()), pairLaid, pairs, paired, necked, failed, crossed, seconds, dropped, null, freed);
    }

    /** The points of a polygon's rings as they stand, each ring closed: the outline, then the holes. */
    private static List<List<double[]>> rings(Polygon shape) {
      List<List<double[]>> out = new ArrayList<>();
      out.add(points(shape.getExteriorRing()));
      for (int k = 0; k < shape.getNumInteriorRing(); k++) {
        out.add(points(shape.getInteriorRingN(k)));
      }
      return out;
    }

    private static List<double[]> points(org.locationtech.jts.geom.LineString ring) {
      List<double[]> out = new ArrayList<>();
      for (org.locationtech.jts.geom.Coordinate c : ring.getCoordinates()) {
        out.add(new double[] {c.x, c.y});
      }
      return out;
    }

    private static Polygon polygon(List<List<double[]>> rings) {
      org.locationtech.jts.geom.LinearRing[] holes = new org.locationtech.jts.geom.LinearRing[rings.size() - 1];
      for (int k = 1; k < rings.size(); k++) {
        holes[k - 1] = ring(rings.get(k));
      }
      return Geo.F.createPolygon(ring(rings.get(0)), holes);
    }

    private static org.locationtech.jts.geom.LinearRing ring(List<double[]> points) {
      org.locationtech.jts.geom.Coordinate[] cs = new org.locationtech.jts.geom.Coordinate[points.size()];
      for (int k = 0; k < cs.length; k++) {
        cs[k] = new org.locationtech.jts.geom.Coordinate(points.get(k)[0], points.get(k)[1]);
      }
      return Geo.F.createLinearRing(cs);
    }
  }

  /**
   * The rest of the run after the pairs were laid alone ({@code was}): the run ended there if it is
   * to stop, or stage 2, the laid pairs locked and the rest routed round them. {@code first}: stage
   * 1's own result, null if the pairs were taken up from a checkpoint; then {@code takenSaid} says
   * of which run.
   */
  private static RoutingResult then(
      Board board, Router.Args a, Set<Integer> pairNets, Map<Integer, List<String>> padNames, Stage1 was, RoutingResult first,
      String takenSaid, long t0) {
    boolean stop = (a.options != null ? a.options : new Options()).pairsStop;
    String necked = was.necked();
    double firstSeconds = was.seconds();
    Set<Integer> keptNets = new HashSet<>();
    List<Pair> laid = new ArrayList<>();
    List<Pair> failed = new ArrayList<>();
    List<Pair> notPairs = new ArrayList<>();
    List<Pair> shortPairs = new ArrayList<>();
    for (Pair p : board.pairs) {
      PairNets.Laid l = was.pairLaid().get(p.name());
      if (l == null) {
        continue; // (not routed as a pair: on the board already, its traces kept)
      }
      switch (l.outcome()) {
        case LAID -> {
          laid.add(p);
          keptNets.add(p.p());
          keptNets.add(p.n());
        }
        case FAILED -> failed.add(p);
        case NOT_A_PAIR -> notPairs.add(p);
        case SHORT -> shortPairs.add(p);
      }
    }
    Map<String, Pairs.Report> firstReport = new LinkedHashMap<>();
    for (Pairs.Report r : was.pairs()) {
      firstReport.put(r.pair().name(), r);
    }
    List<String> said = new ArrayList<>();
    for (Pair p : failed) {
      said.add(was.failed().get(p.name()) + (stop ? "" : "; routed as two loose nets (-Dwe.pairs.stop=false)"));
    }
    for (Pair p : notPairs) {
      said.add(
          p.name() + " (" + ends(p, padNames) + "): not a pair the router lays as one, routed as two loose nets: "
              + reason(firstReport.get(p.name())));
    }

    List<PairTrouble> troubles = new ArrayList<>();
    if (first != null) {
      List<Pair> notLaid = new ArrayList<>(failed);
      notLaid.addAll(notPairs); // (in the order of what is said of them)
      for (int i = 0; i < notLaid.size(); i++) {
        Pair p = notLaid.get(i);
        troubles.add(PairTrouble.of(board, first, p, padNames, reason(firstReport.get(p.name())), said.get(i)));
      }
    }

    List<String> warned = new ArrayList<>();
    for (Pair p : shortPairs) {
      warned.add(p.name() + " (" + ends(p, padNames) + "): routed as two loose nets: " + reason(firstReport.get(p.name())));
    }

    Copper copper = was.copper();
    String crossed = was.crossed();
    if ((!failed.isEmpty() && stop) || ONLY) {
      if (first == null) {
        throw new to.etc.rr.board.BadInput(
            "the pairs were taken up from a checkpoint, and this run ends after the pairs ("
                + (ONLY ? "-Dwe.pairs.only" : failed.size() + " not laid as pairs; -Dwe.pairs.stop=false routes the rest all the same")
                + "): lay them in this run, without the checkpoint");
      }
      RoutingResult out = copper.alone(first);
      out.pairsFailed = List.copyOf(said);
      out.pairTroubles = List.copyOf(troubles);
      out.pairsShort = List.copyOf(warned);
      out.stopped = !failed.isEmpty() && stop;
      out.pairsLaid = laid.size();
      out.pairsAsked = laid.size() + failed.size();
      out.stats.paired =
          was.paired()
              + "; laid alone first: "
              + laid.size()
              + " of "
              + (laid.size() + failed.size() + notPairs.size() + shortPairs.size())
              + (out.stopped
                  ? ", the run stopped there (-Dwe.pairs.stop=false routes the rest all the same)"
                  : ", the run ends there (-Dwe.pairs.only)")
              + necked
                + "; "
              + crossed;
      out.stats.timeTotal = (System.nanoTime() - t0) / 1e9;
      return out;
    }

    // Stage 2: the laid pairs locked, the rest routed round them as loose nets
    Board rest = board.shallowCopy();
    rest.obstacles = new ArrayList<>(board.obstacles);
    rest.obstacles.addAll(copper.obstacles(board.rules));
    Router.Args second = copy(a);
    second.options = (a.options != null ? a.options : new Options()).copy();
    second.options.pairs = false;
    RoutingResult then = Router.routeOnce(rest, second);
    RoutingResult out = copper.into(then, board);
    List<Pairs.Report> reports = new ArrayList<>();
    for (Pairs.Report r : then.pairs) {
      Pairs.Report one = firstReport.get(r.pair().name());
      PairNets.Laid l = was.pairLaid().get(r.pair().name());
      if (one != null && l != null && l.outcome() == PairNets.Outcome.LAID) {
        int left = was.left(r.pair().p()) + was.left(r.pair().n());
        reports.add(
            left == 0
                ? one.withHow(one.how() + ", laid alone first and kept")
                : Pairs.again(board, r, out).withHow(one.how() + ", laid alone first and kept, " + left + (left == 1 ? " branch" : " branches") + " routed with the rest"));
      } else if (one != null && l != null && l.outcome() == PairNets.Outcome.SHORT) {
        reports.add(r.withHow("routed as two loose nets, a warning: " + reason(one)));
      } else if (one != null && l != null) {
        reports.add(r.withHow("routed as two loose nets, the run has failed: " + reason(one)));
      } else {
        reports.add(r);
      }
    }
    out.pairs = List.copyOf(reports);
    out.pairLaid = was.pairLaid();
    out.pairsFailed = List.copyOf(said);
    out.pairTroubles = List.copyOf(troubles);
    out.pairsShort = List.copyOf(warned);
    int counted = 0;
    for (Pair p : laid) {
      for (int net : new int[] {p.p(), p.n()}) {
        counted += Math.max(0, padNames.getOrDefault(net, List.of()).size() - 1) - was.left(net);
      }
    }
    out.stats.connections += counted;
    out.stats.routed += counted;
    out.stats.completion = out.stats.connections == 0 ? 1.0 : (double) out.stats.routed / out.stats.connections;
    out.stats.paired =
        was.paired()
            + "; laid alone first ("
            + Num.fixed(firstSeconds, 1)
            + " s"
            + takenSaid
            + ") and kept: "
            + laid.size()
            + " of "
            + (laid.size() + failed.size() + notPairs.size() + shortPairs.size())
            + (warned.isEmpty() ? "" : "; " + warned.size() + " too short to need coupling, routed as two loose nets")
            + (said.isEmpty() ? "" : "; the run has failed: " + said.size() + " not as asked")
            + necked
            + "; "
            + crossed;
    out.stats.timeTotal = (System.nanoTime() - t0) / 1e9;
    return out;
  }

  /**
   * Stage 1 as it ended with the neck where needed, what that said ("" if no pair needed it), and
   * the necks given, in the order they were given.
   */
  record Necked(RoutingResult result, String said, List<Grant> grants) {
    Necked(RoutingResult result, String said) {
      this(result, said, List.of());
    }
  }

  /**
   * A neck given to the pair {@code pair} at the part {@code end}, {@code shape} that part's pin
   * field in the pair's rule areas. {@code forPair} is null for a neck the pair got because it was
   * not laid itself, and else the pair in whose way it was ({@link #neckWhereNeeded}).
   */
  record Grant(String pair, String end, Geometry shape, String forPair) {}

  /** An end of a pair where it may neck down: the part's name and its pin field in the pair's rule areas. */
  record NeckEnd(String name, Geometry shape) {}

  /**
   * The neck only where a pair needs it ({@link Options#pairsNeckNeeded}). Stage 1 was routed with
   * every pair at its full width. Each pair that could not be laid gets a neck at one end more, the
   * end nearest where its routing stayed open of those it has one at ({@link #neckEnds}), and stage
   * 1 is routed again; a pair necked at an end and still not laid there for another pair's trace in
   * its way has that pair necked at the same part as well (pairs crowding at a connector). So until
   * every pair is laid or nothing is left to neck. A pair so
   * narrows only inside the pin field of a part it ends at, not wherever it passes a rule area that
   * would let it (the mainboard, 2026-12-12: with the neck in every area each of the nine pairs ran
   * 3 to 26 mm narrow, where all nine are laid at full width).
   */
  static Necked neckWhereNeeded(Board board, Board alone, Router.Args args, RoutingResult first) {
    return neckWhereNeeded(board, alone, args, first, List.of());
  }

  /** The same, going on from the necks {@code given} earlier, which stay; {@code first} was laid with them. */
  static Necked neckWhereNeeded(Board board, Board alone, Router.Args args, RoutingResult first, List<Grant> given) {
    Map<String, Geometry> granted = new TreeMap<>(necks(given));
    Map<String, List<String>> grantedAt = new LinkedHashMap<>();
    for (Grant g : given) {
      grantedAt.computeIfAbsent(g.pair(), k -> new ArrayList<>()).add(g.end());
    }
    Map<String, List<NeckEnd>> endsOf = new HashMap<>();
    List<Grant> grants = new ArrayList<>(given);
    int again = 0;
    long t0 = System.nanoTime();
    while (true) {
      boolean more = false;
      Map<Integer, Pair> pairOf = new HashMap<>();
      for (Pair q : board.pairs) {
        pairOf.put(q.p(), q);
        pairOf.put(q.n(), q);
        PairNets.Laid ql = first.pairLaid.get(q.name());
        if (ql != null && ql.net() >= 0) {
          pairOf.put(ql.net(), q);
        }
        if (ql != null && PairNets.LEADS_WIDE) {
          for (int lead : ql.leads()) {
            pairOf.put(lead, q);
          }
        }
      }
      for (Pair p : board.pairs) {
        PairNets.Laid l = first.pairLaid.get(p.name());
        if (l == null || l.outcome() != PairNets.Outcome.FAILED) {
          continue;
        }
        List<NeckEnd> ends = endsOf.computeIfAbsent(p.name(), k -> neckEnds(board, p));
        List<String> had = grantedAt.computeIfAbsent(p.name(), k -> new ArrayList<>());
        List<String> before = List.copyOf(had);
        List<Geometry> open = new ArrayList<>();
        Set<Pair> inWay = new java.util.LinkedHashSet<>();
        for (Diagnosis.Open o : first.why) {
          // (a lead at the pair's width that stays open wants the neck at its own end: we.pairs.leadsWide)
          boolean lead = PairNets.LEADS_WIDE && l.leads().contains(o.net());
          if (!o.planePad() && (o.net() == p.p() || o.net() == p.n() || o.net() == l.net() || lead)) {
            if (Double.isFinite(o.x()) && Double.isFinite(o.y())) {
              open.add(Geo.point(o.x(), o.y()));
            }
            for (Diagnosis.Blocker b : o.blockers()) {
              Pair q = pairOf.get(b.net());
              if (q != null && q != p) {
                inWay.add(q);
              }
            }
          }
        }
        // (necked at an end and still not laid for another pair's trace in the way: the pairs crowd
        // there, and each pair in its way narrows at that part too)
        for (Pair q : inWay) {
          List<String> qHad = grantedAt.computeIfAbsent(q.name(), k -> new ArrayList<>());
          for (NeckEnd e : endsOf.computeIfAbsent(q.name(), k -> neckEnds(board, q))) {
            if (before.contains(e.name()) && !qHad.contains(e.name())) {
              qHad.add(e.name());
              granted.merge(q.name(), e.shape(), Geometry::union);
              grants.add(new Grant(q.name(), e.name(), e.shape(), p.name()));
              more = true;
            }
          }
        }
        NeckEnd best = null;
        double near = Double.POSITIVE_INFINITY;
        for (NeckEnd e : ends) {
          if (had.contains(e.name())) {
            continue;
          }
          double d = Double.POSITIVE_INFINITY;
          for (Geometry q : open) {
            d = Math.min(d, e.shape().distance(q));
          }
          if (best == null || d < near - 1e-9) {
            best = e;
            near = d;
          }
        }
        if (best != null) {
          had.add(best.name());
          granted.merge(p.name(), best.shape(), Geometry::union);
          grants.add(new Grant(p.name(), best.name(), best.shape(), null));
          more = true;
        }
      }
      if (!more) {
        break;
      }
      alone.pairNecks = Map.copyOf(granted);
      first = Router.routeOnce(alone, args);
      again++;
    }
    if (granted.isEmpty()) {
      return new Necked(first, "");
    }
    List<String> each = new ArrayList<>();
    for (var e : grantedAt.entrySet()) {
      if (e.getValue().isEmpty()) {
        continue;
      }
      PairNets.Laid l = first.pairLaid.get(e.getKey());
      each.add(e.getKey() + " at " + String.join(" and ", e.getValue())
          + (l != null && l.outcome() == PairNets.Outcome.LAID ? " (laid)" : " (not laid)"));
    }
    return new Necked(first, "; necked down where needed: " + String.join(", ", each) + " (the pairs laid again "
        + again + (again == 1 ? " time, " : " times, ") + Num.fixed((System.nanoTime() - t0) / 1e9, 1) + " s)",
        List.copyOf(grants));
  }

  /**
   * T68 (with {@code we.pairs.leadsWide}): the necks once more, after the turns and the plane vias moved. Each of those
   * lays all the pairs again, and a pair that was laid when the necks were given may be lost there; nothing went back to
   * give it one (the mainboard, 2026-12-26: PCIE_MPU_TX, laid when the necks were given and not at the end, its lead at U1
   * then open at the pair's width). Kept only if more pairs are laid; else all is as it was.
   */
  static Necked neckedOnceMore(Board board, Board alone, Router.Args args, RoutingResult first, List<Grant> given) {
    if (first.pairLaid.values().stream().noneMatch(l -> l.outcome() == PairNets.Outcome.FAILED)) {
      return new Necked(first, "", given);
    }
    Map<String, Geometry> had = alone.pairNecks;
    Necked n = neckWhereNeeded(board, alone, args, first, given);
    if (n.grants().size() == given.size()) {
      return new Necked(first, "", given);
    }
    int was = laidPairs(first).size();
    int now = laidPairs(n.result()).size();
    String said = n.said().replaceFirst("necked down where needed", "necked once more") + ", " + was + " laid to " + now;
    if (now <= was) {
      alone.pairNecks = had;
      return new Necked(first, said + ": not kept", given);
    }
    return new Necked(n.result(), said + ": kept", n.grants());
  }

  /**
   * T37 ({@code -Dwe.pairs.takeBack}, off, a trial): when a pair is still not laid after the necks,
   * the turns and the plane vias moved, every neck that a pair which is laid got for another
   * pair's sake ({@link #neckWhereNeeded}: "the pairs crowd there") is taken back, and the pairs are
   * laid once more; that laying is kept only if it lays more pairs, so never fewer than without.
   * Which pair is named in a necked pair's way hangs on which variant of the laying before was kept,
   * often by a fraction of a millimetre of copper, and a neck once given stays: the mainboard
   * (2026-12-18) so got /mpu/ETH_TRD3 necked at J1601 for /mpu/ETH_TRD1's sake in four layings of
   * seven, where it then ran another way and /mpu/ETH_TRD2 found none.
   */
  static final boolean TAKE_BACK = Boolean.getBoolean("we.pairs.takeBack");

  /**
   * The necks of {@code grants} that {@link #TAKE_BACK} takes back when the pairs {@code failed}
   * are not laid: those given for another pair's sake to a pair that is laid. None if no pair failed.
   */
  static List<Grant> takenBack(List<Grant> grants, Set<String> failed) {
    List<Grant> back = new ArrayList<>();
    if (failed.isEmpty()) {
      return back;
    }
    for (Grant g : grants) {
      if (g.forPair() != null && !failed.contains(g.pair())) {
        back.add(g);
      }
    }
    return back;
  }

  /** Where each pair may neck down with {@code grants} given: {@link Board#pairNecks}. */
  static Map<String, Geometry> necks(List<Grant> grants) {
    Map<String, Geometry> necks = new TreeMap<>();
    for (Grant g : grants) {
      necks.merge(g.pair(), g.shape(), Geometry::union);
    }
    return Map.copyOf(necks);
  }

  /** The one laying more of {@link #TAKE_BACK}, and whether it was kept. */
  static Necked takenBackWhereNeeded(Board board, Board alone, Router.Args args, RoutingResult first, List<Grant> grants) {
    Set<String> failed = new java.util.TreeSet<>();
    for (Pair p : board.pairs) {
      PairNets.Laid l = first.pairLaid.get(p.name());
      if (l != null && l.outcome() == PairNets.Outcome.FAILED) {
        failed.add(p.name());
      }
    }
    List<Grant> back = takenBack(grants, failed);
    if (back.isEmpty()) {
      return new Necked(first, "");
    }
    long t0 = System.nanoTime();
    List<Grant> stay = new ArrayList<>();
    List<String> each = new ArrayList<>();
    for (Grant g : grants) {
      if (back.contains(g)) {
        each.add(g.pair() + " at " + g.end() + " (given for " + g.forPair() + ")");
      } else {
        stay.add(g);
      }
    }
    Map<String, Geometry> had = alone.pairNecks;
    alone.pairNecks = necks(stay);
    RoutingResult again = Router.routeOnce(alone, args);
    int before = laidPairs(first).size();
    int after = laidPairs(again).size();
    boolean kept = after > before;
    if (!kept) {
      alone.pairNecks = had;
    }
    return new Necked(kept ? again : first, "; necks given for another pair's sake taken back, " + String.join(" and ", failed)
        + " not laid: " + String.join(", ", each) + ": " + after + " pairs laid without, " + before + " with, "
        + (kept ? "kept" : "not kept") + " (the pairs laid again 1 time, " + Num.fixed((System.nanoTime() - t0) / 1e9, 1) + " s)");
  }

  /**
   * T8 ({@code -Dwe.pairs.moveVias}, on since 2026-12-17): a pair not laid for a gap too narrow at a via to a
   * plane of the router's own gets the next round's plane vias kept off that gap ({@link
   * Board#planeViaKeep}: a disc of the pair's width and clearance round the gap's middle, as copper of
   * the pair's net),
   * and the pairs are laid again; at most {@link #MOVE_ROUNDS} rounds. CPArti's USB_D_P/_N: the gap
   * between C4-1's plane via and C2-2 held 4.18 base traces where the pair needs 4.29 (2026-12-17).
   */
  static final boolean MOVE_VIAS = !"false".equals(System.getProperty("we.pairs.moveVias"));

  /** The most rounds {@link #MOVE_VIAS} lays the pairs again. */
  static final int MOVE_ROUNDS = 3;

  static Necked viasMovedWhereNeeded(Board board, Board alone, Router.Args args, RoutingResult first) {
    List<double[]> keep = new ArrayList<>(alone.planeViaKeep);
    Set<String> moved = new java.util.TreeSet<>();
    int again = 0;
    long t0 = System.nanoTime();
    while (again < MOVE_ROUNDS) {
      int before = keep.size();
      for (Pair p : board.pairs) {
        PairNets.Laid l = first.pairLaid.get(p.name());
        if (l == null || l.outcome() != PairNets.Outcome.FAILED || l.net() < 0) {
          continue;
        }
        double w = Math.max(board.rules.width(p.p()), Double.isNaN(p.width()) ? 0.0 : p.width());
        double gap = Double.isNaN(p.gap()) ? board.rules.clearance : p.gap();
        double r = 2.0 * w + gap + board.rules.clearance(p.p()); // (the pair's width and its clearance)
        for (to.etc.rr.plan.Diagnosis.Open o : first.why) {
          if (o.net() != l.net()) {
            continue;
          }
          for (to.etc.rr.plan.Diagnosis.Tight t : o.tight()) {
            boolean planeVia = (t.a() != null && t.a().kind() == to.etc.rr.plan.Diagnosis.Kind.PLANE_VIA)
                || (t.b() != null && t.b().kind() == to.etc.rr.plan.Diagnosis.Kind.PLANE_VIA);
            boolean known = false;
            for (double[] k : keep) {
              known |= k[0] == t.layer() && Math.hypot(k[1] - t.x(), k[2] - t.y()) < 1e-6;
            }
            if (planeVia && !known) {
              keep.add(new double[] {t.layer(), t.x(), t.y(), r, l.net()});
              moved.add(p.name());
            }
          }
        }
      }
      if (keep.size() == before) {
        break;
      }
      alone.planeViaKeep = List.copyOf(keep);
      first = Router.routeOnce(alone, args);
      again++;
    }
    if (moved.isEmpty()) {
      return new Necked(first, "");
    }
    List<String> each = new ArrayList<>();
    for (String name : moved) {
      PairNets.Laid l = first.pairLaid.get(name);
      each.add(name + (l != null && l.outcome() == PairNets.Outcome.LAID ? " (laid)" : " (not laid)"));
    }
    return new Necked(first, "; plane vias moved off their way: " + String.join(", ", each) + " (the pairs laid again "
        + again + (again == 1 ? " time, " : " times, ") + Num.fixed((System.nanoTime() - t0) / 1e9, 1) + " s)");
  }

  /**
   * T8 (the default since 2026-12-19; {@code -Dwe.pairs.leaveWays=false} without): a ball of
   * another net that the laid pairs shut in, so that it gets neither a way out nor a dog-bone any
   * more where it had one on the board without them ({@link WaysLeft}), has that one place kept
   * free, and the pairs are laid again round it; at most {@link #LEAVE_ROUNDS} rounds. Kept is the
   * round with the fewest balls shut in that lays every pair the first did. Glasgow's U8
   * (2026-12-17): K1, K2, K3, P7, J3 and N7 shut in by the pairs' vias and traces in the gaps round
   * them, and open at the end of every run.
   */
  static final boolean LEAVE_WAYS = !"false".equals(System.getProperty("we.pairs.leaveWays"));

  /**
   * T109 (on; {@code -Dwe.pairs.leaveWide=false} off): {@link #LEAVE_WAYS} also for a pad of any other part that a trace of its
   * net's own width gets away from without the pairs and not with them: a trace's width round it is kept free. And a
   * laying that shuts such a pad in is not kept by the clean-up ({@link #pinsShut}). The mainboard's R50-1 (2027-01-01):
   * a pair beside it left some 4 % too little for a trace of 0.6 mm, and its two connections were open in all forty
   * variants.
   */
  static boolean LEAVE_WIDE = !"false".equals(System.getProperty("we.pairs.leaveWide")); // (not final: a test sets it)

  /**
   * T125 (on; {@code -Dwe.pairs.leaveWide.loose=false} off): {@link #LEAVE_WIDE} also on a board where a pair is none to the router or too
   * short to be one. Such a pair counted as missing, and then no pad but an array's ball was looked at: phaseloom's /I,
   * laid all round U4, walled in the pins of /Q there, which is routed as two loose nets (2027-01-02).
   */
  static boolean WIDE_LOOSE = !"false".equals(System.getProperty("we.pairs.leaveWide.loose")); // (not final: a test sets it)

  /** The most rounds {@link #LEAVE_WAYS} lays the pairs again. */
  static final int LEAVE_ROUNDS = 6;

  /**
   * T125: mm by which the longer net of a pair may come out longer in a round of {@link #LEAVE_WAYS} than it was first laid; more,
   * or a pair whose two lengths were within its limit and are not any more, counts as a pair lost to the places kept, which are then given back. As {@link #CLEAN_SLACK}, by the user's reasoning there. ssla's
   * USB pair went from 17 mm to 56 for the place round three pads, and 18 connections were open for 6 (2027-01-02). 0: off.
   */
  static double LEAVE_SLACK = Double.parseDouble(System.getProperty("we.pairs.leaveWays.slack", "10.0")); // (not final: a test sets it)

  /**
   * Whether the pairs may be laid again for a pad of {@link #LEAVE_WIDE}: with a pair missing there is no room to give (such a run
   * ends after the pairs unless asked to go on). A pair that is none to the router, or too short to be one, is not missing
   * ({@link #WIDE_LOOSE}): its two nets are routed after the pairs, like any other.
   */
  static boolean roomToGive(java.util.Collection<PairNets.Laid> laid) {
    return laid.stream().allMatch(l -> WIDE_LOOSE ? l.outcome() != PairNets.Outcome.FAILED : l.outcome() == PairNets.Outcome.LAID);
  }

  /**
   * After so many rounds in a row for a pad of {@link #LEAVE_WIDE} that come to nothing it is given up: a second often does it (the
   * place given back, the connection laid with the pairs), and on a board full of such pads every round shuts in others (cm5io,
   * 2027-01-01: 17 minutes of a run of 40 for nothing).
   */
  static final int LEAVE_IDLE = 2;

  /**
   * The rounds of {@link #LEAVE_WAYS}. A pair that was laid and is not with the places kept free may
   * first have a lead turned (as {@link #turnWhereNeeded} gives it), and if it had that already, the
   * kept place nearest to where it is stuck is given back, for good. For a pad of {@link #LEAVE_WIDE} its connection is
   * laid with the pairs then, before any lead is turned ({@link #connection}): that asks for one way out where the place
   * round it asked for all sides of it. If a pair is lost with that too, it is taken out again.
   */
  static Necked waysLeftWhereNeeded(Board board, Board alone, Router.Args args, RoutingResult first, Set<Integer> pairNets) {
    long t0 = System.nanoTime();
    Options options = args.options != null ? args.options : new Options();
    RoutingResult best = first;
    boolean wide = roomToGive(first.pairLaid.values());
    List<WaysLeft.Way> shut = shutIn(board, first, options, pairNets, args, wide);
    if (shut.isEmpty()) {
      return new Necked(first, "");
    }
    Set<String> laid = laidPairs(first);
    int idle = 0;
    List<String> rounds = new ArrayList<>(List.of(laid.size() + " laid, " + names(shut) + " shut in"));
    List<WaysLeft.Way> now = shut;
    Map<String, WaysLeft.Way> kept = new LinkedHashMap<>();
    Set<String> givenBack = new java.util.TreeSet<>();
    List<Obstacle> given = alone.obstacles;
    List<Pad> pads = alone.pads;
    List<Pad> bestPads = pads;
    Map<Integer, int[]> joined = new LinkedHashMap<>(); // by pad: it and the pad its connection is laid to with the pairs
    Set<Integer> tried = new HashSet<>();
    RoutingResult last = first;
    for (int again = 0; again < LEAVE_ROUNDS; again++) {
      boolean more = false;
      for (WaysLeft.Way w : now) {
        more |= !givenBack.contains(w.ball()) && kept.putIfAbsent(w.ball(), w) == null;
      }
      Set<String> turned = new java.util.TreeSet<>(alone.pairTurns);
      for (Pair p : board.pairs) {
        PairNets.Laid l = last.pairLaid.get(p.name());
        boolean spoilt = worseThan(first, last, p);
        if (!laid.contains(p.name()) || l == null || (l.outcome() == PairNets.Outcome.LAID && !spoilt)) {
          continue;
        }
        String ball = inWay(board, p, l, last, kept);
        boolean round = spoilt || (ball != null && kept.get(ball).pad() >= 0); // (the place round a pad: there is a milder way to ask)
        if (!round && options.pairsTurnNeeded && turned.add(p.name())) {
          more = true;
        } else {
          if (ball != null) {
            int pad = kept.remove(ball).pad();
            int[] ends = pad >= 0 && tried.add(pad) ? connection(board, pad, shut) : null;
            if (ends != null) {
              joined.put(pad, ends);
            }
            givenBack.add(ball);
            more = true;
          } else if (!joined.isEmpty()) {
            joined.clear();
            more = true;
          }
        }
      }
      if (!more) {
        break; // (nothing more to ask for or to give)
      }
      alone.pairTurns = Set.copyOf(turned);
      alone.obstacles = new ArrayList<>(given);
      for (WaysLeft.Way w : kept.values()) {
        alone.obstacles.addAll(w.kept());
      }
      alone.pads = withNets(pads, board, joined);
      last = Router.routeOnce(alone, args);
      now = shutIn(board, last, options, pairNets, args, wide);
      Set<String> has = laidPairs(last);
      Set<String> lost = new java.util.TreeSet<>(laid);
      lost.removeAll(has);
      Set<String> far = new java.util.TreeSet<>();
      for (Pair p : board.pairs) {
        if (laid.contains(p.name()) && worseThan(first, last, p)) {
          far.add(p.name());
        }
      }
      rounds.add(has.size() + " laid" + (lost.isEmpty() ? "" : " (not " + String.join(", ", lost) + ")")
          + (far.isEmpty() ? "" : " (worse than before: " + String.join(", ", far) + ")")
          + (joined.isEmpty() ? "" : " with the connection" + (joined.size() == 1 ? "" : "s") + " of " + padNames(board, joined.keySet())) + ", " + names(now) + " shut in");
      if (has.containsAll(laid) && far.isEmpty() && now.size() < shut.size()) {
        best = last;
        bestPads = alone.pads;
        shut = now;
        idle = 0;
      } else if (kept.values().stream().anyMatch(w -> w.pad() >= 0) || !joined.isEmpty()) {
        idle++;
      }
      if (shut.isEmpty() || idle == LEAVE_IDLE) {
        break;
      }
    }
    alone.obstacles = given;
    alone.pads = bestPads; // (the connections laid with the pairs kept stay in that routing: the clean-up goes round them)
    return new Necked(best, "; ways kept free for the balls the pairs shut in: " + String.join("; then ", rounds)
        + " (" + (best == first ? "no round kept" : shut.size() + " left")
        + (givenBack.isEmpty() ? "" : "; given back: " + String.join(", ", givenBack))
        + ", " + Num.fixed((System.nanoTime() - t0) / 1e9, 1) + " s)");
  }

  /** {@link #shutInAll}; without {@code wide} only the balls of an array. */
  private static List<WaysLeft.Way> shutIn(Board board, RoutingResult r, Options options, Set<Integer> pairNets, Router.Args args, boolean wide) {
    List<WaysLeft.Way> all = shutInAll(board, r, options, pairNets, args);
    return wide ? all : all.stream().filter(w -> w.pad() < 0).toList();
  }

  /**
   * T109: the connection of a pad the pairs shut in that is laid together with them, so that they leave it a way: the pad
   * and the nearest pad of its net that is not shut in itself. Null for a pad of a plane net, or where there is none.
   */
  static int[] connection(Board board, int pad, List<WaysLeft.Way> shut) {
    Set<Integer> in = new HashSet<>();
    for (WaysLeft.Way w : shut) {
      in.add(w.pad());
    }
    Pad from = null;
    for (Pad p : board.pads) {
      from = p.padId == pad ? p : from;
    }
    if (from == null || board.planeNets.contains(from.netId)) {
      return null;
    }
    Pad to = null;
    double near = Double.POSITIVE_INFINITY;
    for (Pad p : board.pads) {
      if (p.netId == from.netId && !in.contains(p.padId) && p.padId != pad) {
        double d = p.shape.distance(from.shape);
        if (d < near - 1e-9) {
          near = d;
          to = p;
        }
      }
    }
    return to == null ? null : new int[] {pad, to.padId};
  }

  /** The pads of stage 1, where those of {@code joined} have their net as on {@code board}. */
  private static List<Pad> withNets(List<Pad> pads, Board board, Map<Integer, int[]> joined) {
    if (joined.isEmpty()) {
      return pads;
    }
    Set<Integer> ends = new HashSet<>();
    for (int[] e : joined.values()) {
      ends.add(e[0]);
      ends.add(e[1]);
    }
    Map<Integer, Pad> own = new java.util.HashMap<>();
    for (Pad p : board.pads) {
      if (ends.contains(p.padId)) {
        own.put(p.padId, p);
      }
    }
    List<Pad> out = new ArrayList<>();
    for (Pad p : pads) {
      out.add(own.getOrDefault(p.padId, p));
    }
    return out;
  }

  private static String padNames(Board board, Set<Integer> pads) {
    List<String> out = new ArrayList<>();
    for (Pad p : board.pads) {
      if (pads.contains(p.padId)) {
        out.add(p.name);
      }
    }
    return String.join(", ", out);
  }

  /** A pair is laid again by {@link #longOnesLaidAgain} when it is this many times as long as the way between its ends. */
  static final double LONG = 1.3;

  /** The part of the price on the other nets' lines at which such a pair is laid again. */
  static final double LONG_PRICE = 0.3;

  /** The most times {@link #longOnesLaidAgain} goes over the pairs (one laid shorter may make way for the next). */
  static final int LONG_ROUNDS = 2;

  /** No shorter way: a pair's way with no other pair laid is more than this part of the way it has. */
  static final double LONG_GAIN = 0.9;

  /** mm (a line of another net crossed counted at its full price) a new laying must gain to be kept. */
  static final double LONG_LEAST = 2.0;

  /** The variants raced for such a laying: one pair or a few, among copper that stands. */
  static final int LONG_VARIANTS = 2;

  /**
   * T68 ({@link Options#pairsShorten}): the pairs that came out long, laid again, the longest way round
   * first, at {@link #LONG_PRICE} of the price on the other nets' lines. First a pair is routed as if no
   * other pair were laid. If that way is no shorter there is nothing to gain. Otherwise the pairs
   * whose copper stands in it are laid again together with it, among the copper of the rest, locked;
   * and if that is not kept, or leaves the pair itself long, or none stands in it, the pair by itself
   * among the copper of all the others. What comes out is kept if all of them are laid, gain taken together by the router's own
   * measure (their length, and the full price for each of those lines crossed) and shut in no more
   * balls. So no pair is lost by it. The mainboard's
   * /mpu/MPU_PCIE_RX (2026-12-24, the pairs on the front only): 326 mm round the whole Ethernet part,
   * over 22 lines, where the board's own way is 64 mm over 17; /mpu/MPU_PCIE_CLK shuts that way.
   */
  static Necked longOnesLaidAgain(Board board, Board alone, Router.Args args, RoutingResult first, List<OtherLines.Line> others, Set<Integer> pairNets) {
    long t0 = System.nanoTime();
    Options options = args.options != null ? args.options : new Options();
    RoutingResult cur = first;
    Seen seen = new Seen();
    List<String> said = new ArrayList<>();
    Map<String, RoutingResult> free = new HashMap<>(); // (a pair's way with no other laid: the same in every round)
    Map<String, String> before = new HashMap<>(); // (a pair -> it and those in its way as they were after its last try)
    for (int round = 0; round < LONG_ROUNDS; round++) {
      boolean changed = false;
      Map<Pair, Double> over = new LinkedHashMap<>();
      for (Pair p : board.pairs) {
        double way = way(board, p);
        double length = length(cur, p);
        if (laid(cur, p) && length > LONG * way) {
          over.put(p, length - way);
        }
      }
      List<Pair> longest = new ArrayList<>(over.keySet());
      longest.sort(java.util.Comparator.comparingDouble((Pair p) -> -over.get(p))); // (stable: the board's order)
      for (Pair p : longest) {
        double was = length(cur, p);
        RoutingResult f = free.get(p.name());
        if (f == null) {
          f = laidAmong(board, alone, args, List.of(p), Copper.of(cur, Set.of()), pairNets);
          free.put(p.name(), f);
        }
        if (!laid(f, p) || length(f, p) > LONG_GAIN * was) {
          if (round == 0) {
            said.add(p.name() + " " + Num.fixed(was, 1) + " mm: no shorter way");
          }
          continue;
        }
        List<List<Pair>> sets = new ArrayList<>();
        List<Pair> with = inWay(board, cur, f, p);
        if (asLaid(cur, p, with).equals(before.get(p.name()))) {
          continue; // (nothing in its way has moved since)
        }
        if (!with.isEmpty()) {
          with.add(0, p);
          sets.add(with);
        }
        sets.add(List.of(p));
        for (List<Pair> set : sets) {
          RoutingResult t = laidTogether(board, alone, args, cur, set, others, options, pairNets, said, seen);
          if (t != null) {
            cur = t;
            changed = true;
            if (length(f, p) > LONG_GAIN * length(cur, p)) {
              break; // (the pair has about the way it would have alone; else those in it may have made way now)
            }
          }
        }
        before.put(p.name(), asLaid(cur, p, inWay(board, cur, f, p)));
      }
      if (!changed) {
        break;
      }
    }
    return new Necked(cur, said.isEmpty() ? "" : "; long ones laid again: " + String.join("; ", said)
        + " (" + Num.fixed((System.nanoTime() - t0) / 1e9, 1) + " s)");
  }

  /**
   * mm, a line of another net crossed at {@link #LONG_PRICE} of its price, as the laying itself counts it (the user,
   * 2026-12-30; at the full price, 10 mm on the mainboard, one line more was too much whatever the length): by how much a pair may come out worse without a neck and be
   * kept so ({@code -Dwe.pairs.cleanup.slack}, 10: the user, 2026-12-26). What a longer way costs is delay and loss, which
   * go by its millimetres, not by the part of the pair it is: 10 mm is some 65 ps. The mainboard's one case is 6.8 mm
   * longer for 9.1 mm of trace at 0.1 mm gone on each side.
   */
  static final double CLEAN_SLACK = Double.parseDouble(System.getProperty("we.pairs.cleanup.slack", "10.0"));

  /**
   * T68 ({@link Options#pairsCleanup}): the necks the pairs as they lie do not need, taken off. A neck is
   * given when a pair could not be laid at a part ({@link #neckWhereNeeded}): to that pair, and to each
   * pair in its way there; it holds over the part's whole pin field in the pair's rule area, and stays
   * when a later laying went another way. So each laid pair that has one is laid once more by itself,
   * among the copper of the others as it stands, without its necks, and where it has them at several
   * parts and that is not kept, without each in turn. A laying is kept if the pair is laid, is not
   * more than {@link #CLEAN_SLACK} worse (its length, and {@link #LONG_PRICE} of the price
   * for each line of another net crossed) and shuts in no more balls. In the board's order of pairs:
   * of two that crowd, the first laid at its full width leaves the other its neck. So no pair is lost.
   */
  static Necked necksTakenOff(Board board, Board alone, Router.Args args, RoutingResult first, List<Grant> grants, List<OtherLines.Line> others, Set<Integer> pairNets) {
    long t0 = System.nanoTime();
    Options options = args.options != null ? args.options : new Options();
    RoutingResult cur = first;
    Seen seen = new Seen();
    List<Grant> stay = new ArrayList<>(grants);
    List<String> said = new ArrayList<>();
    for (Pair p : board.pairs) {
      if (!laid(cur, p)) {
        continue;
      }
      List<String> ends = new ArrayList<>();
      for (Grant g : stay) {
        if (g.pair().equals(p.name()) && !ends.contains(g.end())) {
          ends.add(g.end());
        }
      }
      if (ends.isEmpty()) {
        continue;
      }
      // (what is tried, in this order: no neck; of several, without each; then the necks no farther than a reach from the pair's own pads)
      List<List<String>> offs = new ArrayList<>();
      offs.add(ends);
      if (ends.size() > 1) {
        for (String e : ends) {
          offs.add(List.of(e));
        }
      }
      boolean none = false;
      for (List<String> off : offs) {
        List<Grant> without = new ArrayList<>();
        for (Grant g : stay) {
          if (!g.pair().equals(p.name()) || !off.contains(g.end())) {
            without.add(g);
          }
        }
        Map<String, Geometry> had = alone.pairNecks;
        alone.pairNecks = necks(without);
        RoutingResult t =
            laidTogether(board, alone, args, cur, List.of(p), others, options, pairNets, said, " without its neck at " + String.join(" and ", off), -CLEAN_SLACK, LONG_PRICE, seen);
        if (t == null) {
          alone.pairNecks = had;
          continue;
        }
        cur = t;
        stay = without;
        if (off == ends) {
          none = true;
          break; // (none left to take off)
        }
      }
      if (none) {
        continue;
      }
      double w = board.rules.width(p.p());
      double gap = Double.isNaN(p.gap()) ? board.rules.clearance : p.gap();
      double wide = 2.0 * Math.max(w, Double.isNaN(p.width()) ? 0.0 : p.width()) + gap;
      for (double reach : CLEAN_REACH) {
        double r = reach * wide;
        List<Grant> near = new ArrayList<>();
        boolean less = false;
        for (Grant g : stay) {
          if (!g.pair().equals(p.name())) {
            near.add(g);
            continue;
          }
          Geometry pads = padsAt(board, p, g.end());
          Geometry shape = pads == null ? g.shape() : g.shape().intersection(Geo.buffer(pads, r));
          less |= shape.getArea() < g.shape().getArea() - 1e-6;
          if (!shape.isEmpty()) {
            near.add(new Grant(g.pair(), g.end(), shape, g.forPair()));
          }
        }
        if (!less) {
          break; // (the necks are no larger than this already)
        }
        Map<String, Geometry> had = alone.pairNecks;
        alone.pairNecks = necks(near);
        RoutingResult t =
            laidTogether(
                board, alone, args, cur, List.of(p), others, options, pairNets, said, " with its neck within " + Num.fixed(r, 1) + " mm of its pads", -CLEAN_SLACK, LONG_PRICE, seen);
        if (t == null) {
          alone.pairNecks = had;
          continue;
        }
        cur = t;
        stay = near;
        break; // (the shortest reach that is kept)
      }
    }
    return new Necked(cur, said.isEmpty() ? "" : "; necks not needed taken off: " + String.join("; ", said)
        + " (" + Num.fixed((System.nanoTime() - t0) / 1e9, 1) + " s)", List.copyOf(stay));
  }

  /**
   * How far from the pair's own pads a neck is left, in widths of the pair (its two traces and the gap), the shortest
   * first ({@link #necksTakenOff}): a neck belongs at the very end of a pair, not along its way through a part's field.
   */
  static final double[] CLEAN_REACH = {2.0, 4.0, 8.0};

  /** The pads of the pair's two nets in the part {@code part}, as one shape; null if it has none there. */
  static Geometry padsAt(Board board, Pair p, String part) {
    List<Geometry> its = new ArrayList<>();
    for (to.etc.rr.board.Component c : board.components) {
      if (!part.equals(c.reference)) {
        continue;
      }
      for (Pad q : board.pads) {
        if ((q.netId == p.p() || q.netId == p.n()) && c.pads.contains(q.padId)) {
          its.add(q.shape);
        }
      }
    }
    return its.isEmpty() ? null : Geo.union(its);
  }

  /**
   * What a laying shuts in, each part worked out when it is first asked for: every one of them builds both layers' maps
   * and places the plane vias of the whole board.
   */
  private static final class Shut {
    final RoutingResult of;
    private int balls = -1;
    private Board with;
    private Set<Integer> pads;

    Shut(RoutingResult of) {
      this.of = of;
    }

    int balls(Board board, Options options, Set<Integer> pairNets) {
      if (balls < 0) {
        balls = shutIn(board, of, options, pairNets).size();
      }
      return balls;
    }

    Set<Integer> pads(Board board, Options options, Set<Integer> pairNets, Router.Args args) {
      if (pads == null) {
        pads = shutPads(with(board, options), of, pairNets, args);
      }
      return pads;
    }

    Board with(Board board, Options options) {
      if (with == null) {
        with = withPairs(board, of, options)[1];
      }
      return with;
    }
  }

  /**
   * T72: what the laying that stands shuts in, kept from one try to the next. The pairs are laid again one try after the
   * other against the laying that stands, and that changes only when a try is kept; it was worked out anew for each.
   */
  private static final class Seen {
    Shut last;

    Shut of(RoutingResult r) {
      if (last == null || last.of != r) {
        Shut s = new Shut(r);
        if (last == null) {
          last = s;
        }
        return s;
      }
      return last;
    }
  }

  /** The pairs of {@code set} laid again among the copper of the others, or null when that is not kept ({@code said} tells). */
  private static RoutingResult laidTogether(
      Board board, Board alone, Router.Args args, RoutingResult cur, List<Pair> set, List<OtherLines.Line> others, Options options,
      Set<Integer> pairNets, List<String> said, Seen seen) {
    return laidTogether(board, alone, args, cur, set, others, options, pairNets, said, "", LONG_LEAST, 1.0, seen);
  }

  /**
   * The same; {@code how} is said after each pair's name, and the laying is kept if it gains at least {@code least} (mm, a
   * line of another net crossed at {@code part} of its full price; negative: it may be that much worse).
   */
  private static RoutingResult laidTogether(
      Board board, Board alone, Router.Args args, RoutingResult cur, List<Pair> set, List<OtherLines.Line> others, Options options,
      Set<Integer> pairNets, List<String> said, String how, double least, double part, Seen seen) {
    Set<Integer> own = nets(set);
    Set<Integer> kept = new HashSet<>();
    for (Pair q : board.pairs) {
      if (!set.contains(q) && laid(cur, q)) {
        kept.addAll(nets(List.of(q)));
      }
    }
    Copper rest = Copper.of(cur, kept);
    List<double[]> keep = alone.planeViaKeep;
    alone.planeViaKeep = placeKept(board, cur, own, keep);
    RoutingResult r = laidAmong(board, alone, args, set, rest, pairNets);
    alone.planeViaKeep = keep;
    double was = 0.0;
    double now = 0.0;
    boolean all = true;
    List<String> each = new ArrayList<>();
    for (Pair q : set) {
      double before = length(cur, q);
      was += before;
      if (laid(r, q)) {
        now += length(r, q);
        each.add(q.name() + how + " " + Num.fixed(before, 1) + " mm to " + Num.fixed(length(r, q), 1) + " mm");
      } else {
        all = false;
        each.add(q.name() + how + " " + Num.fixed(before, 1) + " mm: not laid again" + whyNot(r, q));
      }
    }
    String what = String.join(" with ", each);
    if (!all) {
      said.add(what);
      return null;
    }
    int crossed = crossing(board, others, Copper.of(cur, own));
    int crosses = crossing(board, others, Copper.of(r, own));
    what += ", " + crossed + " lines crossed to " + crosses;
    if (was - now + part * lineWorth(board, args) * (crossed - crosses) < least) {
      said.add(what + ": not kept");
      return null;
    }
    RoutingResult with = Copper.of(r, own).into(rest.alone(cur), board);
    List<Pairs.Report> reports = new ArrayList<>();
    for (Pairs.Report q : cur.pairs) {
      Pairs.Report again = q;
      for (Pairs.Report x : r.pairs) {
        if (own.contains(q.pair().p()) && x.pair().name().equals(q.pair().name())) {
          again = x;
        }
      }
      reports.add(again);
    }
    with.pairs = List.copyOf(reports);
    with.pairLaid = cur.pairLaid;
    Shut had = seen.of(cur);
    Shut has = seen.of(with);
    if (has.balls(board, options, pairNets) > 0 && has.balls(board, options, pairNets) > had.balls(board, options, pairNets)) {
      said.add(what + ": not kept, it shuts a ball in");
      return null;
    }
    List<String> pins = pinsShut(had, has, board, options, pairNets, args);
    if (!pins.isEmpty()) {
      said.add(what + ": not kept, it shuts in " + names(pins, 4));
      return null;
    }
    seen.last = has;
    said.add(what + ": kept");
    return with;
  }

  /**
   * T68: {@code keep} (see {@link Board#planeViaKeep}) and the place of the copper of {@code own} as it lies in {@code
   * cur}: a pair laid again is taken off first, and the vias to the planes are placed anew before it is routed. One
   * then took the place the pair left, and no pair could be laid again where it had been (the mainboard, 2026-12-30:
   * /mpu/ETH_TRD0, "not laid again" with nothing changed, for a ground via where its N had left J1603).
   */
  static List<double[]> placeKept(Board board, RoutingResult cur, Set<Integer> own, List<double[]> keep) {
    List<double[]> out = new ArrayList<>(keep);
    Copper its = Copper.of(cur, own);
    for (Pad v : its.vias()) {
      double[] c = v.centre();
      for (int l = 0; l < board.layers.size(); l++) {
        if (v.on(l)) {
          out.add(new double[] {l, c[0], c[1], v.radius, v.netId});
        }
      }
    }
    for (int wire : its.wires()) {
      int net = cur.wireNet.get(wire);
      double w = board.rules.width(net);
      List<double[]> line = cur.polylines.get(wire);
      for (int i = 0; i + 1 < line.size(); i++) {
        double[] a = line.get(i);
        double[] b = line.get(i + 1);
        int n = Math.max(1, (int) Math.ceil(Math.hypot(b[0] - a[0], b[1] - a[1]) / w));
        for (int k = 0; k <= n; k++) { // (a disc a width, each reaching half a width past the trace)
          out.add(new double[] {cur.wireLayer.get(wire), a[0] + (b[0] - a[0]) * k / n, a[1] + (b[1] - a[1]) * k / n, w, net});
        }
      }
    }
    return List.copyOf(out);
  }

  /** Why pair {@code p} is not laid in {@code r}, by the first of its connections left open: " (...)", or "" if nothing says. */
  private static String whyNot(RoutingResult r, Pair p) {
    PairNets.Laid l = r.pairLaid.get(p.name());
    for (Diagnosis.Open o : r.why) {
      if (!o.planePad() && (o.net() == p.p() || o.net() == p.n() || l != null && (o.net() == l.net() || l.leads().contains(o.net())))) {
        return " (" + to.etc.rr.cli.Cli.whyNote(o, r.board) + ")";
      }
    }
    return "";
  }

  /** mm: what a line of another net crossed costs while the pairs are laid ({@link Router.Args#othersEach}). */
  private static double lineWorth(Board board, Router.Args args) {
    double[][] at = board.pads.stream().filter(p -> p.on(0)).map(Pad::centre).toArray(double[][]::new);
    if (at.length < 2) {
      return args.othersEach;
    }
    double[] near = to.etc.rr.geom.Spatial.nearestOther(at);
    java.util.Arrays.sort(near);
    return args.othersEach * near[near.length / 2];
  }

  /** The pairs of {@code set} routed by themselves among {@code rest}, locked. */
  private static RoutingResult laidAmong(Board board, Board alone, Router.Args args, List<Pair> set, Copper rest, Set<Integer> pairNets) {
    Set<Integer> own = nets(set);
    Set<Integer> kept = new HashSet<>();
    for (int w : rest.wires()) {
      kept.add(rest.from().wireNet().get(w));
    }
    Board one = alone.shallowCopy();
    one.pairs = new ArrayList<>(set);
    one.obstacles = new ArrayList<>(alone.obstacles);
    one.obstacles.addAll(rest.obstacles(board.rules));
    one.pads = new ArrayList<>();
    for (Pad q : alone.pads) { // (the pads of a pair that is not there: in the way, not to be routed)
      if (pairNets.contains(q.netId) && !own.contains(q.netId) && !kept.contains(q.netId)) {
        Pad c = q.copy();
        c.clearance = Math.max(c.clearance, board.rules.clearance(q.netId));
        c.netId = -1;
        one.pads.add(c);
      } else {
        one.pads.add(q);
      }
    }
    Router.Args low = copy(args);
    low.othersEach = args.othersEach * LONG_PRICE;
    low.options = (args.options != null ? args.options : new Options()).copy();
    low.options.portfolio = low.options.portfolio > 0 ? Math.min(low.options.portfolio, LONG_VARIANTS) : LONG_VARIANTS;
    return Router.routeOnce(one, low);
  }

  /** The laid pairs, but {@code p}, whose copper stands too near that of {@code p} as laid in {@code free}. */
  private static List<Pair> inWay(Board board, RoutingResult cur, RoutingResult free, Pair p) {
    List<Obstacle> mine = Copper.of(free, nets(List.of(p))).obstacles(board.rules);
    List<Pair> out = new ArrayList<>();
    for (Pair q : board.pairs) {
      if (q == p || !laid(cur, q)) {
        continue;
      }
      boolean near = false;
      for (Obstacle o : Copper.of(cur, nets(List.of(q))).obstacles(board.rules)) {
        for (Obstacle m : mine) {
          near |= !apart(o, m) && o.shape.distance(m.shape) < Math.max(board.rules.clearance(o.netId), board.rules.clearance(m.netId)) - 1e-6;
        }
      }
      if (near) {
        out.add(q);
      }
    }
    return out;
  }

  /** Pair {@code p} and those in its way, with their lengths: the same as long as none is laid anew. */
  private static String asLaid(RoutingResult r, Pair p, List<Pair> inWay) {
    StringBuilder s = new StringBuilder(p.name() + " " + length(r, p));
    for (Pair q : inWay) {
      s.append(", ").append(q.name()).append(' ').append(length(r, q));
    }
    return s.toString();
  }

  private static boolean apart(Obstacle a, Obstacle b) {
    return a.layers != null && b.layers != null && java.util.Collections.disjoint(a.layers, b.layers);
  }

  private static boolean laid(RoutingResult r, Pair p) {
    PairNets.Laid l = r.pairLaid.get(p.name());
    return l != null && l.outcome() == PairNets.Outcome.LAID;
  }

  private static Set<Integer> nets(List<Pair> pairs) {
    Set<Integer> nets = new java.util.TreeSet<>();
    for (Pair p : pairs) {
      nets.add(p.p());
      nets.add(p.n());
    }
    return nets;
  }

  /** Whether {@code p}, laid in both, came out {@link #worse} in {@code now} than in {@code was}. */
  private static boolean worseThan(RoutingResult was, RoutingResult now, Pair p) {
    return LEAVE_SLACK > 0.0 && laid(was, p) && laid(now, p) && worse(longerNet(was, p), overLimit(was, p), longerNet(now, p), overLimit(now, p));
  }

  /** Whether a pair is worse than it was: more than {@link #LEAVE_SLACK} longer, or its nets' lengths no longer within its limit. */
  static boolean worse(double was, boolean overWas, double now, boolean overNow) {
    return now > was + LEAVE_SLACK || (overNow && !overWas);
  }

  private static boolean overLimit(RoutingResult r, Pair p) {
    return r.pairs.stream().anyMatch(q -> q.pair().name().equals(p.name()) && q.over());
  }

  /** The length of the traces of the longer of the two nets: one may go round while the other goes straight. */
  static double longerNet(RoutingResult r, Pair p) {
    double[] sum = new double[2];
    for (var e : r.polylines.entrySet()) {
      int net = r.wireNet.get(e.getKey());
      if (net == p.p() || net == p.n()) {
        sum[net == p.p() ? 0 : 1] += Geo.line(e.getValue()).getLength();
      }
    }
    return Math.max(sum[0], sum[1]);
  }

  /** The straight way between the ends of a pair: between the two pads of its P net farthest apart. */
  private static double way(Board board, Pair p) {
    double far = 0.0;
    List<double[]> at = new ArrayList<>();
    for (Pad q : board.pads) {
      if (q.netId == p.p() && !q.isVia && q.boneOf < 0) {
        double[] c = q.centre();
        for (double[] o : at) {
          far = Math.max(far, Math.hypot(c[0] - o[0], c[1] - o[1]));
        }
        at.add(c);
      }
    }
    return far;
  }

  /** The length of the P net's traces. */
  private static double length(RoutingResult r, Pair p) {
    double sum = 0.0;
    for (var e : r.polylines.entrySet()) {
      if (r.wireNet.get(e.getKey()) == p.p()) {
        sum += Geo.line(e.getValue()).getLength();
      }
    }
    return sum;
  }

  /** How many of the other nets' lines {@code copper} crosses on a layer both their ends are on. */
  private static int crossing(Board board, List<OtherLines.Line> others, Copper copper) {
    Map<Integer, String> one = new HashMap<>();
    for (int w : copper.wires()) {
      one.put(copper.from().wireNet().get(w), "it");
    }
    return OtherLines.count(others, board.layers.size(), copper.obstacles(board.rules), one).onEnds();
  }

  /**
   * The ball whose kept place stands nearest to where pair {@code p} is stuck: to the gaps without
   * room on its way or the place its trace broke a rule, or where neither is known to its pads. Null
   * if no place is kept.
   */
  private static String inWay(Board board, Pair p, PairNets.Laid l, RoutingResult r, Map<String, WaysLeft.Way> kept) {
    List<Geometry> at = new ArrayList<>();
    for (Diagnosis.Open o : r.why) {
      if (o.planePad() || (o.net() != p.p() && o.net() != p.n() && o.net() != l.net())) {
        continue;
      }
      if (Double.isFinite(o.x()) && Double.isFinite(o.y())) {
        at.add(Geo.point(o.x(), o.y()));
      }
      for (Diagnosis.Tight t : o.tight()) {
        at.add(Geo.point(t.x(), t.y()));
      }
    }
    if (at.isEmpty()) {
      for (Pad q : board.pads) {
        if (q.netId == p.p() || q.netId == p.n()) {
          at.add(q.shape);
        }
      }
    }
    String best = null;
    double near = Double.POSITIVE_INFINITY;
    for (WaysLeft.Way w : kept.values()) {
      for (Obstacle o : w.kept()) {
        for (Geometry g : at) {
          double d = o.shape.distance(g);
          if (d < near - 1e-9) {
            near = d;
            best = w.ball();
          }
        }
      }
    }
    return best;
  }

  private static String names(List<WaysLeft.Way> ways) {
    List<String> out = new ArrayList<>();
    for (WaysLeft.Way w : ways) {
      out.add(w.ball());
    }
    return ways.size() + (out.isEmpty() ? "" : " (" + String.join(", ", out) + ")");
  }

  private static Set<String> laidPairs(RoutingResult r) {
    Set<String> out = new java.util.TreeSet<>();
    for (var e : r.pairLaid.entrySet()) {
      if (e.getValue().outcome() == PairNets.Outcome.LAID) {
        out.add(e.getKey());
      }
    }
    return out;
  }

  /**
   * Of the pairs' nets those whose balls need no way out kept: all but the nets of a pair left out of
   * the first stage or too short for it. The second stage routes those two as any other nets, and
   * the laid pairs can shut their balls in as well (ulx3s's FPDI_CLK at U1-A17, 2026-12-17).
   */
  static Set<Integer> laidAsPairs(List<Pair> pairs, Map<String, PairNets.Laid> laid, Set<Integer> pairNets) {
    Set<Integer> out = new HashSet<>(pairNets);
    for (Pair p : pairs) {
      PairNets.Laid l = laid.get(p.name());
      if (l != null && (l.outcome() == PairNets.Outcome.NOT_A_PAIR || l.outcome() == PairNets.Outcome.SHORT)) {
        out.remove(p.p());
        out.remove(p.n());
      }
    }
    return out;
  }

  /**
   * T68: the pads no trace gets away from any more ({@link to.etc.rr.plan.Context#shutIn}), nor a via to their plane
   * ({@link to.etc.rr.plan.Fanout#before}), with the pairs as {@code now} lays them, where one did with {@code was}. {@link WaysLeft} asks of the balls of area arrays only; the mainboard's
   * J1603-2, a ground pin of a connector, stood between the two leads of ETH_TRD1 laid again without its neck, and its
   * two connections were open in all forty variants (2026-12-30); J1603-1 beside it kept the place of its via, and was not.
   */
  static List<String> pinsShut(Board board, RoutingResult was, RoutingResult now, Options options, Set<Integer> pairNets, Router.Args args) {
    return pinsShut(new Shut(was), new Shut(now), board, options, pairNets, args);
  }

  private static List<String> pinsShut(Shut was, Shut now, Board board, Options options, Set<Integer> pairNets, Router.Args args) {
    List<String> out = new ArrayList<>();
    Set<Integer> after = now.pads(board, options, pairNets, args);
    if (after.isEmpty()) {
      return out;
    }
    Set<Integer> before = was.pads(board, options, pairNets, args);
    for (Pad p : now.with(board, options).pads) {
      if (after.contains(p.padId) && !before.contains(p.padId)) {
        out.add(p.name);
      }
    }
    return out;
  }

  private static Set<Integer> shutPads(Board with, RoutingResult r, Set<Integer> pairNets, Router.Args args) {
    return shutPads(with, laidAsPairs(with.pairs, r.pairLaid, pairNets), args);
  }

  /** The pads of {@code with}, but those of the nets {@code not}, that neither a trace nor a via to their plane gets away from. */
  static Set<Integer> shutPads(Board with, Set<Integer> not, Router.Args args) {
    Set<Integer> down = new HashSet<>();
    to.etc.rr.plan.Dogbone.Result planes = to.etc.rr.plan.Fanout.before(with);
    for (to.etc.rr.plan.Dogbone.Bone b : planes.bones()) {
      down.add(b.ball());
    }
    // (With the planes' vias on it, which go in before anything else is routed: two of them and a pair that hooks round
    // them shut the mainboard's J1604-104 in, 2027-01-01.)
    List<to.etc.rr.plan.Layer> layers = Router.layers(LEAVE_WIDE ? planes.board() : with, args.workers, args.maps);
    Map<Integer, Integer> of = new java.util.HashMap<>(); // (a pad alone in its net needs no way out, but to its plane)
    for (Pad p : with.pads) {
      of.merge(p.netId, 1, Integer::sum);
    }
    Set<Integer> out = new HashSet<>();
    for (Pad p : with.pads) {
      if (p.netId >= 0 && !not.contains(p.netId) && !down.contains(p.padId) && (!LEAVE_WIDE || of.get(p.netId) > 1 || with.planeNets.contains(p.netId)) && shut(with, layers, p)) {
        out.add(p.padId);
      }
    }
    return out;
  }

  private static boolean shut(Board with, List<to.etc.rr.plan.Layer> layers, Pad p) {
    return LEAVE_WIDE ? to.etc.rr.plan.Context.shutInForItsOwn(with, layers, p.padId, p.netId) : to.etc.rr.plan.Context.shutIn(with, layers, p.padId, p.netId);
  }

  private static String names(List<String> pins, int most) {
    return String.join(", ", pins.subList(0, Math.min(most, pins.size()))) + (pins.size() > most ? " and " + (pins.size() - most) + " more" : "");
  }

  /**
   * {@link #shutIn}, and with {@link #LEAVE_WIDE} the other pads the laid pairs of {@code r} shut in ({@link #shutPads}),
   * each with the place round it that a trace of its net takes.
   */
  static List<WaysLeft.Way> shutInAll(Board board, RoutingResult r, Options options, Set<Integer> pairNets, Router.Args args) {
    List<WaysLeft.Way> balls = shutIn(board, r, options, pairNets);
    if (!LEAVE_WIDE) {
      return balls;
    }
    List<WaysLeft.Way> out = new ArrayList<>(balls);
    Set<String> has = new HashSet<>();
    for (WaysLeft.Way w : balls) {
      has.add(w.ball());
    }
    Board[] b = withPairs(board, r, options);
    Set<Integer> not = laidAsPairs(board.pairs, r.pairLaid, pairNets);
    Set<Integer> after = shutPads(b[1], not, args);
    if (after.isEmpty()) {
      return out;
    }
    Set<Integer> before = shutPads(b[0], not, args);
    for (Pad p : b[1].pads) {
      if (after.contains(p.padId) && !before.contains(p.padId) && !has.contains(p.name)) {
        out.addAll(WaysLeft.round(board, p));
      }
    }
    return out;
  }

  /** The balls the laid pairs of {@code r} shut in, on the board as the second stage would have it. */
  private static List<WaysLeft.Way> shutIn(Board board, RoutingResult r, Options options, Set<Integer> pairNets) {
    Board[] b = withPairs(board, r, options);
    return WaysLeft.shut(b[0], b[1], options, laidAsPairs(board.pairs, r.pairLaid, pairNets));
  }

  /** The board as the second stage would have it, without the pairs {@code r} laid and with their copper on it. */
  private static Board[] withPairs(Board board, RoutingResult r, Options options) {
    Set<Integer> nets = new HashSet<>();
    for (Pair p : board.pairs) {
      PairNets.Laid l = r.pairLaid.get(p.name());
      if (l != null && l.outcome() == PairNets.Outcome.LAID) {
        nets.add(p.p());
        nets.add(p.n());
      }
    }
    Board ready = board;
    if (options.narrow) {
      ready = Router.neck(ready).board();
      if (options.ends) {
        ready = Router.ends(ready).board();
      }
    }
    Board with = ready.shallowCopy();
    with.obstacles = new ArrayList<>(ready.obstacles);
    with.obstacles.addAll(held(board, r, nets, options).obstacles(board.rules));
    return new Board[] {ready, with};
  }

  /**
   * The turn only where a pair needs it ({@link Options#pairsTurnNeeded}). Stage 1 was routed with no
   * lead turned. Each pair that could not be laid, and was not yet allowed it, may now have a lead
   * turned round the other net's pad at a fanned-in end ({@link Board#pairTurns}), and stage 1 is
   * routed again; so until no pair left open was routed without the turn. A pair twisted between its
   * ends (Glasgow's Z6: N above P at the connector, P above N at the FPGA) is laid so; one whose way
   * out the turned lead then takes (Z10, beside Z6) is turned in the next round. Given to every pair
   * ({@code -Dwe.pairs.turn}) the turn changes the ends of pairs that need none, and on Glasgow two
   * pairs were lost for it at a connector's ends (2026-12-12).
   */
  static Necked turnWhereNeeded(Board board, Board alone, Router.Args args, RoutingResult first) {
    Set<String> granted = new java.util.TreeSet<>();
    int again = 0;
    long t0 = System.nanoTime();
    while (true) {
      boolean more = false;
      for (Pair p : board.pairs) {
        PairNets.Laid l = first.pairLaid.get(p.name());
        if (l != null && l.outcome() == PairNets.Outcome.FAILED && granted.add(p.name())) {
          more = true;
        }
      }
      if (!more) {
        break;
      }
      alone.pairTurns = Set.copyOf(granted);
      first = Router.routeOnce(alone, args);
      again++;
    }
    if (granted.isEmpty()) {
      return new Necked(first, "");
    }
    List<String> each = new ArrayList<>();
    for (String name : granted) {
      PairNets.Laid l = first.pairLaid.get(name);
      each.add(name + (l != null && l.outcome() == PairNets.Outcome.LAID ? " (laid)" : " (not laid)"));
    }
    return new Necked(first, "; turned where needed: " + String.join(", ", each) + " (the pairs laid again "
        + again + (again == 1 ? " time, " : " times, ") + Num.fixed((System.nanoTime() - t0) / 1e9, 1) + " s)");
  }

  /**
   * The ends of a pair where it may neck down: for each part its pads are on (a pad of no part: the
   * pads in the same rule area), that part's pads' hull grown by twice the pair's width, inside the rule
   * areas where a rule gives the pair another gap ({@link Pair#areaGap}). An end in none of those
   * areas is not one.
   */
  static List<NeckEnd> neckEnds(Board board, Pair p) {
    to.etc.rr.board.Locals l = board.rules.locals;
    if (l == null || p.areaGap().isEmpty()) {
      return List.of();
    }
    List<Geometry> areas = new ArrayList<>();
    for (to.etc.rr.board.Locals.Area a : l.areas) {
      if (p.areaGap().containsKey(a.name)) {
        areas.add(a.shape);
      }
    }
    if (areas.isEmpty()) {
      return List.of();
    }
    Geometry where = Geo.union(areas);
    Map<Integer, Pad> byId = new HashMap<>();
    for (Pad q : board.pads) {
      byId.put(q.padId, q);
    }
    Map<Integer, to.etc.rr.board.Component> partOf = new HashMap<>();
    for (to.etc.rr.board.Component c : board.components) {
      for (int id : c.pads) {
        partOf.putIfAbsent(id, c);
      }
    }
    double w = board.rules.width(p.p());
    double gap = Double.isNaN(p.gap()) ? board.rules.clearance : p.gap();
    // (twice the pair's width: past the last pin the neck's core reaches beyond the band where the
    // sides move apart again, so the pair is out of the field before it widens)
    double grow = 2.0 * (2.0 * Math.max(w, Double.isNaN(p.width()) ? 0.0 : p.width()) + gap);
    Map<String, List<Geometry>> fields = new LinkedHashMap<>();
    for (Pad q : board.pads) {
      if ((q.netId != p.p() && q.netId != p.n()) || q.isVia || q.boneOf >= 0) {
        continue;
      }
      to.etc.rr.board.Component c = partOf.get(q.padId);
      String name = c != null ? c.reference : q.name;
      if (fields.containsKey(name)) {
        continue;
      }
      List<Geometry> field = new ArrayList<>();
      if (c != null) {
        for (int id : c.pads) {
          Pad r = byId.get(id);
          if (r != null) {
            field.add(r.shape);
          }
        }
      } else {
        for (Geometry a : areas) {
          if (a.intersects(q.shape)) {
            for (Pad r : board.pads) {
              if (!r.isVia && a.intersects(r.shape)) {
                field.add(r.shape);
              }
            }
          }
        }
        field.add(q.shape);
      }
      fields.put(name, field);
    }
    List<NeckEnd> out = new ArrayList<>();
    for (var e : fields.entrySet()) {
      Geometry shape = Geo.buffer(Geo.union(e.getValue()).convexHull(), grow).intersection(where);
      if (!shape.isEmpty() && shape.getArea() > 1e-9) {
        out.add(new NeckEnd(e.getKey(), shape));
      }
    }
    return out;
  }

  /** What the laid pairs leave the rest: the other nets' lines across them ({@link OtherLines}), by pair. */
  private static String crossed(Board board, List<OtherLines.Line> others, Copper copper, double price) {
    Map<Integer, String> pairOf = new TreeMap<>();
    for (Pair p : board.pairs) {
      pairOf.put(p.p(), p.name());
      pairOf.put(p.n(), p.name());
    }
    OtherLines.Crossed c = OtherLines.count(others, board.layers.size(), copper.obstacles(board.rules), pairOf);
    List<String> by = new ArrayList<>();
    for (var e : c.perPair().entrySet()) {
      by.add(e.getKey() + " " + e.getValue()[1]);
    }
    return c.said() + (price > 0.0 ? " (priced at " + Num.fixed(price, 2) + " pitches a line)" : "") + (by.isEmpty() ? "" : "; by pair: " + String.join(", ", by));
  }

  /** What became of the pair, as its report says (without the coupling, which says nothing here). */
  private static String how(Pairs.Report r) {
    return r == null || r.how().isEmpty() ? "not routed" : r.how();
  }

  /** Why a pair that is not laid is not, without what was done with it then. */
  private static String reason(Pairs.Report r) {
    return how(r).replaceFirst("^not routed: ", "").replaceFirst("^routed as two loose nets(, a warning)?: ", "");
  }

  /** "P U2-A3, J1603-5; N U2-A4, J1603-6". */
  private static String ends(Pair p, Map<Integer, List<String>> padNames) {
    return "P " + String.join(", ", padNames.getOrDefault(p.p(), List.of()))
        + "; N " + String.join(", ", padNames.getOrDefault(p.n(), List.of()));
  }

  /**
   * T68 ({@code -Dwe.pairs.branches}: {@code shut}, the default since 2027-01-02, only where the branches are what shuts pads in,
   * {@link #branchesShut}; {@code false}, always; {@code true}, never, as before). With {@code false}, of a laid pair's two nets only the pair itself is kept, with the
   * shortest way from each port to a pad. The other joins of its pads at a port (a USB-C socket's second row, a protection
   * part's four pins) are plain traces of one net, laid in stage 1 before any other net has a trace there: kept, they shut in
   * the pads they go round (kawa: F1-1 and U3-5). Left out they are routed in stage 2 with the rest.
   */
  static String BRANCHES = System.getProperty("we.pairs.branches", "shut"); // (not final: a test sets it)

  static {
    if (!Set.of("true", "false", "shut").contains(BRANCHES)) {
      throw new IllegalArgumentException("-Dwe.pairs.branches=" + BRANCHES + ": true, false or shut");
    }
  }

  /**
   * Whether the laid pairs of {@code r} shut a pad in, and none without the branches of their ends: then the branches are the cause. Where a pad
   * stays shut in all the same they stay too: hdd-synth's freed one of five pads, and a freed branch found no way itself (1 open became 6).
   */
  private static boolean branchesShut(Board board, RoutingResult r, Router.Args args, Set<Integer> pairNets) {
    Options with = args.options.copy();
    with.pairsBranchesLeft = false;
    if (shutInAll(board, r, with, pairNets, args).isEmpty()) {
      return false;
    }
    Options without = with.copy();
    without.pairsBranchesLeft = true;
    return shutInAll(board, r, without, pairNets, args).isEmpty();
  }

  /** The copper of {@code nets} in {@code r} that the rest of the run is routed round. */
  private static Copper held(Board board, RoutingResult r, Set<Integer> nets, Options options) {
    Copper all = Copper.of(r, nets);
    return options.pairsBranchesLeft ? withoutBranches(board, r, all) : all;
  }

  /** {@code board} with {@code copper} on it. */
  private static Board withCopper(Board board, Copper copper) {
    Board with = board.shallowCopy();
    with.obstacles = new ArrayList<>(board.obstacles);
    with.obstacles.addAll(copper.obstacles(board.rules));
    return with;
  }

  /** How many joins of net {@code net} the copper on {@code board} leaves to be made. */
  private static int leftToJoin(Board board, int net) {
    List<Obstacle> copper = new ArrayList<>();
    for (Obstacle o : board.obstacles) {
      if (o.wired && o.netId == net) {
        copper.add(o);
      }
    }
    return Math.max(0, new HashSet<>(to.etc.rr.plan.Context.keptGroups(board, net, copper).values()).size() - 1);
  }

  /** A trace, via or pad of one net: where it is, and what going through it costs. */
  private record Bit(Geometry shape, Set<Integer> layers, double length, int wire, Pad via, boolean pad, boolean body) {
    boolean meets(Bit o) {
      if (layers != null && o.layers != null && java.util.Collections.disjoint(layers, o.layers)) {
        return false;
      }
      return shape.distance(o.shape) < 1e-6;
    }
  }

  /** {@code all} without the branches of its nets' ends ({@link #BRANCHES}). */
  private static Copper withoutBranches(Board board, RoutingResult r, Copper all) {
    Set<Integer> leadNets = new HashSet<>();
    for (PairNets.Laid l : r.pairLaid.values()) {
      leadNets.addAll(l.leads());
    }
    Map<Integer, List<Bit>> of = new TreeMap<>();
    for (int w : all.wires()) {
      int net = r.wireNet.get(w);
      int layer = r.wireLayer.getOrDefault(w, 0);
      List<Geometry> parts = new ArrayList<>();
      for (Run run : runs(r, r.board.rules, w)) {
        for (Obstacle o : Copper.trace(run, net, layer)) {
          parts.add(o.shape);
        }
      }
      if (!parts.isEmpty()) {
        boolean lead = leadNets.contains(r.widthNet.getOrDefault(w, net));
        of.computeIfAbsent(net, k -> new ArrayList<>())
            .add(new Bit(Geo.F.buildGeometry(parts).union(), Set.of(layer), Geo.line(r.polylines.get(w)).getLength(), w, null, false, !lead));
      }
    }
    Set<Integer> wires = new HashSet<>();
    List<Pad> vias = new ArrayList<>();
    for (var e : of.entrySet()) {
      List<Bit> bits = e.getValue();
      List<Bit> body = new ArrayList<>(bits.stream().filter(Bit::body).toList());
      for (Pad v : all.vias()) {
        if (v.netId == e.getKey()) {
          Bit b = new Bit(v.shape, v.layers, 0.0, -1, v, false, false);
          boolean its = body.stream().anyMatch(x -> x.wire() >= 0 && x.meets(b));
          Bit as = new Bit(v.shape, v.layers, 0.0, -1, v, false, its);
          bits.add(as);
          if (its) {
            body.add(as);
          }
        }
      }
      for (Pad p : board.pads) {
        if (p.netId == e.getKey()) {
          bits.add(new Bit(p.shape, p.layers, 0.0, -1, null, true, false));
        }
      }
      Set<Bit> keep = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
      keep.addAll(body);
      Set<Bit> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
      for (Bit from : bits) {
        if (from.body() || from.pad() || seen.contains(from)) {
          continue;
        }
        List<Bit> group = new ArrayList<>(List.of(from)); // (the leads that hang together without the pair and the pads)
        seen.add(from);
        for (int i = 0; i < group.size(); i++) {
          for (Bit b : bits) {
            if (!b.body() && !b.pad() && !seen.contains(b) && b.meets(group.get(i))) {
              seen.add(b);
              group.add(b);
            }
          }
        }
        keep.addAll(toNearestPad(group, body, bits.stream().filter(Bit::pad).toList()));
      }
      for (Bit b : keep) {
        if (b.wire() >= 0) {
          wires.add(b.wire());
        }
      }
      for (Pad v : all.vias()) {
        if (v.netId == e.getKey() && keep.stream().anyMatch(b -> b.via() == v)) {
          vias.add(v);
        }
      }
    }
    return new Copper(r, all.wires().stream().filter(wires::contains).toList(), vias, null);
  }

  /** Of the leads {@code group}: the shortest way from {@code body} to one of {@code pads}; none where the pair is not met or no pad is. */
  private static List<Bit> toNearestPad(List<Bit> group, List<Bit> body, List<Bit> pads) {
    int n = group.size();
    double[] cost = new double[n];
    int[] before = new int[n];
    boolean[] done = new boolean[n];
    for (int i = 0; i < n; i++) {
      Bit b = group.get(i);
      cost[i] = body.stream().anyMatch(b::meets) ? b.length() : Double.POSITIVE_INFINITY;
      before[i] = -1;
    }
    while (true) {
      int best = -1;
      for (int i = 0; i < n; i++) {
        if (!done[i] && cost[i] < Double.POSITIVE_INFINITY && (best < 0 || cost[i] < cost[best])) {
          best = i;
        }
      }
      if (best < 0) {
        return List.of();
      }
      done[best] = true;
      Bit at = group.get(best);
      if (pads.stream().anyMatch(at::meets)) {
        List<Bit> out = new ArrayList<>();
        for (int i = best; i >= 0; i = before[i]) {
          out.add(group.get(i));
        }
        return out;
      }
      for (int i = 0; i < n; i++) {
        if (!done[i] && group.get(i).meets(at) && cost[best] + group.get(i).length() < cost[i]) {
          cost[i] = cost[best] + group.get(i).length();
          before[i] = best;
        }
      }
    }
  }

  /** Which pair, where its ends are, why it was not laid, and where its routing stayed open. */
  private static String failedNote(Pair p, RoutingResult first, Map<Integer, List<String>> padNames, Pairs.Report r) {
    StringBuilder b = new StringBuilder();
    b.append(p.name()).append(" (").append(ends(p, padNames)).append("): not laid as a pair: ").append(how(r));
    PairNets.Laid l = first.pairLaid.get(p.name());
    Set<Integer> nets = new HashSet<>(List.of(p.p(), p.n()));
    if (l != null && l.net() >= 0) {
      nets.add(l.net());
    }
    List<String> where = new ArrayList<>();
    for (Diagnosis.Open o : first.why) {
      if (!o.planePad() && nets.contains(o.net()) && where.size() < 3) {
        String w = to.etc.rr.cli.Cli.whyNote(o, first.board);
        if (o.layer() >= 0 && o.layer() < first.board.layers.size() && !w.contains(" at (")) {
          w += " (" + first.board.layers.get(o.layer()) + " at (" + Num.fixed(o.x(), 3) + ", " + Num.fixed(o.y(), 3) + "))";
        }
        where.add(w);
      }
    }
    if (!where.isEmpty()) {
      // (a net made for a side's trace to its pads is no net of the board: said as what it is)
      b.append("; open where: ").append(String.join("; ", where).replace(" (to a)", " (at its pads)").replace(" (to b)", " (at its pads)"));
    }
    return b.toString();
  }

  private static Router.Args copy(Router.Args a) {
    Router.Args c = new Router.Args();
    c.params = a.params;
    c.options = a.options;
    c.seed = a.seed;
    c.drcRounds = a.drcRounds;
    c.dropViolators = a.dropViolators;
    c.workers = a.workers;
    c.progress = a.progress;
    c.events = a.events;
    c.resume = a.resume;
    c.checkpoints = a.checkpoints;
    c.stop = a.stop;
    c.maps = a.maps;
    c.overrides = a.overrides;
    c.others = a.others;
    c.othersEach = a.othersEach;
    c.alone = a.alone;
    c.dropped = a.dropped; // (one list for the run)
    return c;
  }

  /** The copper of the laid pairs in stage 1's result: its traces (as they are written) and vias. */
  record Copper(
      Ses.Routed from,
      List<Integer> wires,
      List<Pad> vias,
      Map<Integer, Trace> traces) {

    /**
     * A trace of the copper without the routing it came from: all that the rest of a run takes of
     * it. {@code layer} and {@code drops} are null where the routing had none.
     */
    record Trace(int net, Integer layer, List<Run> runs, List<List<double[]>> drops) {}

    /**
     * This copper as plain data ({@link #from} null): what {@link #into} and {@link #obstacles} take
     * of it and nothing of the routing it came from, so that it can be kept ({@code
     * Checkpoint.writePairs}) and gives the same when read back.
     */
    Copper plain() {
      Map<Integer, Trace> all = new LinkedHashMap<>();
      for (int w : wires) {
        List<Run> runs = new ArrayList<>();
        for (Run run : runsOf(w)) {
          runs.add(new Run(new ArrayList<>(run.points()), run.width()));
        }
        all.put(w, new Trace(net(w), layer(w), runs, drops(w)));
      }
      return new Copper(null, wires, vias, all);
    }

    private int net(int w) {
      return traces != null ? traces.get(w).net() : from.wireNet().get(w);
    }

    private Integer layer(int w) {
      return traces != null ? traces.get(w).layer() : from.wireLayer().get(w);
    }

    /** The runs of a trace at the widths it is written at (stage 1's rules: they know its lead nets). */
    private List<Run> runsOf(int w) {
      return traces != null ? traces.get(w).runs() : runs(from, from.board().rules, w);
    }

    private List<List<double[]>> drops(int w) {
      return traces != null ? traces.get(w).drops() : from.teardrops().get(w);
    }

    static Copper of(RoutingResult r, Set<Integer> nets) {
      List<Integer> wires = new ArrayList<>();
      for (var e : new TreeMap<>(r.wireNet).entrySet()) {
        if (nets.contains(e.getValue()) && r.polylines.containsKey(e.getKey())) {
          wires.add(e.getKey());
        }
      }
      List<Pad> vias = new ArrayList<>();
      for (Pad v : r.vias) {
        if (nets.contains(v.netId)) {
          vias.add(v);
        }
      }
      return new Copper(r, wires, vias, null);
    }

    /** Stage 1's result with only this copper in it: what a stopped run gives. */
    RoutingResult alone(RoutingResult r) {
      Map<Integer, List<double[]>> lines = new LinkedHashMap<>();
      Map<Integer, Integer> wireNet = new LinkedHashMap<>();
      Map<Integer, Integer> wireLayer = new LinkedHashMap<>();
      Map<Integer, List<List<double[]>>> drops = new LinkedHashMap<>();
      Map<Integer, Double> caps = new LinkedHashMap<>();
      Map<Integer, Double> widths = new LinkedHashMap<>();
      Map<Integer, Integer> widthNet = new LinkedHashMap<>();
      for (int w : wires) {
        lines.put(w, r.polylines.get(w));
        wireNet.put(w, r.wireNet.get(w));
        wireLayer.put(w, r.wireLayer.get(w));
        copyIf(r.teardrops, drops, w, w);
        copyIf(r.wireCap, caps, w, w);
        copyIf(r.wireWidth, widths, w, w);
        copyIf(r.widthNet, widthNet, w, w);
      }
      RoutingResult out =
          new RoutingResult(r.board, r.layers, r.connections, lines, wireNet, wireLayer, List.of(), List.copyOf(r.unrouted), List.copyOf(vias), drops, r.stats);
      out.kept = r.kept;
      out.wireCap = caps;
      out.wireWidth = widths;
      out.widthNet = widthNet;
      out.why = r.why;
      out.pairs = r.pairs;
      out.pairLaid = r.pairLaid;
      out.lostPairs = r.lostPairs;
      out.stats.wires = wires.size();
      out.stats.vias = vias.size();
      return out;
    }

    /** Stage 2's result with this copper added to it, under wire and pad numbers of its own. */
    RoutingResult into(RoutingResult r, Board given) {
      Map<Integer, List<double[]>> lines = new LinkedHashMap<>(r.polylines);
      Map<Integer, Integer> wireNet = new LinkedHashMap<>(r.wireNet);
      Map<Integer, Integer> wireLayer = new LinkedHashMap<>(r.wireLayer);
      Map<Integer, List<List<double[]>>> drops = new LinkedHashMap<>(r.teardrops);
      Map<Integer, Double> caps = new LinkedHashMap<>(r.wireCap);
      Map<Integer, Double> widths = new LinkedHashMap<>(r.wireWidth);
      Map<Integer, Integer> widthNet = new LinkedHashMap<>(r.widthNet);
      int next = 1;
      for (int w : r.polylines.keySet()) {
        next = Math.max(next, w + 1);
      }
      for (int w : r.connections.keySet()) {
        next = Math.max(next, w + 1);
      }
      // (each run of one width a trace of its own at that width: a lead of a pair is drawn as its
      // lead net, whose rules only stage 1's board has; stage 2's would draw it at the class width)
      for (int w : wires) {
        boolean first = true;
        for (Run run : runsOf(w)) {
          int id = next++;
          lines.put(id, new ArrayList<>(run.points()));
          wireNet.put(id, net(w));
          wireLayer.put(id, layer(w));
          widths.put(id, run.width());
          if (first) {
            List<List<double[]>> its = drops(w);
            if (its != null) {
              drops.put(id, its);
            }
            first = false;
          }
        }
      }
      int nextPad = 0;
      for (Pad p : r.board.pads) {
        nextPad = Math.max(nextPad, p.padId + 1);
      }
      for (Pad p : r.vias) {
        nextPad = Math.max(nextPad, p.padId + 1);
      }
      List<Pad> allVias = new ArrayList<>(r.vias);
      for (Pad v : vias) {
        Pad c = v.copy();
        c.padId = nextPad++;
        allVias.add(c);
      }
      RoutingResult out =
          new RoutingResult(r.board, r.layers, r.connections, lines, wireNet, wireLayer, r.violations, r.unrouted, allVias, drops, r.stats);
      out.kept = r.kept;
      out.wireCap = caps;
      out.wireWidth = widths;
      out.widthNet = widthNet;
      out.wirePads = r.wirePads;
      out.why = r.why;
      out.viaBlame = r.viaBlame;
      out.planes = r.planes;
      out.escapes = r.escapes;
      out.stuck = r.stuck;
      out.lostPairs = r.lostPairs;
      out.stats.wires += wires.size();
      out.stats.vias += vias.size();
      return out;
    }

    /**
     * The copper as locked copper of its nets ({@link Obstacle#wired}): each trace at the widths it
     * is written at ({@code io.Ses}), its teardrops, each via with what the hole clearance asks of
     * it where its ring is narrow (T32).
     */
    List<Obstacle> obstacles(Rules rules) {
      List<Obstacle> out = new ArrayList<>();
      for (int w : wires) {
        int net = net(w);
        Integer on = layer(w);
        int layer = on != null ? on : 0;
        for (Run run : runsOf(w)) {
          out.addAll(trace(run, net, layer));
        }
        List<List<double[]>> its = drops(w);
        for (List<double[]> poly : its != null ? its : List.<List<double[]>>of()) {
          if (poly.size() >= 3) {
            add(out, Geo.buffer(Geo.polygon(poly), 0), net, Set.of(layer));
          }
        }
      }
      for (Pad v : vias) {
        double d = v.radius != null ? 2.0 * v.radius : rules.viaDiameter(v.netId);
        double drill = rules.viaDrill(v);
        for (Polygon p : Geo.polygons(v.shape)) {
          Obstacle o = new Obstacle(p, v.netId, null);
          o.wired = true;
          o.viaDiameter = d;
          o.viaDrill = drill;
          o.clearance = rules.viaClearanceFor(d, drill);
          out.add(o);
        }
      }
      return out;
    }

    /**
     * A kept trace as locked copper: one obstacle a segment, as KiCad has the tracks. A board's own
     * rule that holds for copper in an area (a pair's neck-down at the pins: 0.1 mm) then holds for
     * the segments in the area only, as KiCad checks it, and not for a whole run that ends there.
     */
    static List<Obstacle> trace(Run run, int net, int layer) {
      List<Obstacle> out = new ArrayList<>();
      List<double[]> pts = run.points();
      for (int k = 0; k + 1 < pts.size(); k++) {
        add(out, Dsn.pathCopper(pts.subList(k, k + 2), run.width() / 2.0, Pad.FLAT_ON_AXES), net, Set.of(layer));
      }
      return out;
    }

    private static void add(List<Obstacle> out, Geometry g, int net, Set<Integer> layers) {
      for (Polygon p : Geo.polygons(g)) {
        Obstacle o = new Obstacle(p, net, layers);
        o.wired = true;
        out.add(o);
      }
    }
  }

  private static <V> void copyIf(Map<Integer, V> from, Map<Integer, V> to, int w, int as) {
    V v = from.get(w);
    if (v != null) {
      to.put(as, v);
    }
  }

  /** A run of a trace at one width. */
  record Run(List<double[]> points, double width) {}

  /** The runs of {@code wire} at the widths {@code io.Ses} writes it at (as its writeSes). */
  static List<Run> runs(Ses.Routed result, Rules rules, int wire) {
    int net = result.wireNet().get(wire);
    int index = result.wireLayer().getOrDefault(wire, 0);
    List<double[]> line = result.polylines().get(wire);
    double cap = result.wireCap().getOrDefault(wire, Double.POSITIVE_INFINITY);
    Double own = result.wireWidth().get(wire);
    int as = result.widthNet().getOrDefault(wire, net);
    List<Run> out = new ArrayList<>();
    if (own != null) {
      out.add(new Run(line, own));
    } else if (!rules.local()) {
      out.add(new Run(line, Double.isInfinite(cap) ? rules.drawn(as) : rules.cappedIn(as, index, 0L, cap)));
    } else {
      line = rules.locals.split(line, index);
      int from = 0;
      double was = Double.NaN;
      for (int k = 0; k + 1 < line.size(); k++) {
        double[] a = line.get(k);
        double[] b = line.get(k + 1);
        long mask = rules.maskAt((a[0] + b[0]) / 2.0, (a[1] + b[1]) / 2.0, index);
        double w = rules.cappedIn(as, index, mask, cap);
        if (!Double.isNaN(was) && Math.abs(w - was) > 1e-9) {
          out.add(new Run(line.subList(from, k + 1), was));
          from = k;
        }
        was = w;
      }
      out.add(new Run(line.subList(from, line.size()), Double.isNaN(was) ? rules.drawn(as) : was));
    }
    return out;
  }
}
