package to.etc.rr.plan;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.locationtech.jts.algorithm.MinimumDiameter;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.operation.distance.DistanceOp;
import org.locationtech.jts.operation.union.UnaryUnionOp;
import to.etc.rr.board.Board;
import to.etc.rr.board.Locals;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pour;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Exits;
import to.etc.rr.geom.Geo;
import to.etc.rr.geom.Spatial;

/**
 * Vias that join pads to their net's plane.
 *
 * <p>A net with a copper plane (a pour, in KiCad a zone) is not routed as traces: the plane joins
 * its pads when the CAD tool fills it. A pad the plane does not reach, because the plane is on
 * another layer (an inner ground plane, the ground pour on the back of a two-layer board) or does
 * not extend to it, stays unconnected unless something takes it there. Once the board is routed,
 * each such pad gets a via beside it where a via may stand among everything else (pads, keepouts,
 * the traces and vias of other nets, on every layer) and lands inside a plane of its net, joined to
 * the pad by a short straight trace that keeps its clearances too and is no wider than the pad is
 * across (where the board's minimum width is known, and never below it or a local rule's); or it
 * shares a via of its net close by, one placed here or one the board has in a plane of the net
 * already (a dog-bone). A via stands in no area that forbids vias, and its hole keeps the rules'
 * distance from every other hole.
 *
 * <p>It is done twice. Before anything is routed ({@link #before}), when the board is empty and
 * nearly every pad finds its place: those vias and stubs are part of the board the traces are
 * routed on. And once more when the board is routed, among the traces, for the pads that had no
 * place the first time; a pad with none then either is left as it was, and named.
 */
public final class Fanout {
  /** Rays round a pad a via is tried along. */
  public static final int DIRECTIONS = 24;

  /** mm beyond the pad a via is looked for. */
  public static final double REACH = 2.0;

  /** mm between the places tried along a ray. */
  public static final double STEP = 0.1;

  /** mm: a via of the net this near the pad is joined to instead of a new one. */
  public static final double SHARE = 1.0;

  /** mm between a pad and its via. */
  public static final double GAP = 0.05;

  /** mm: a pour's fill is not narrower than this (KiCad's default zone minimum width). */
  public static final double FILL = 0.25;

  /**
   * {@code -Dwe.planes.offPads=true}: a pad's via is put at the nearest place that is clear of
   * every other pad of its net, and on such a pad only where there is no other place. Without it
   * the nearest place to the pad is taken, which between pads of one net at a fine pitch is on the
   * pad's neighbour: a via on a pad, which must be filled and capped. A pad several times the via
   * across (a part's thermal pad) is not kept clear of: a via in it is how it is joined ({@link
   * #others}).
   */
  static final boolean OFF_PADS = Boolean.getBoolean("we.planes.offPads");


  private static final int KEEPOUT = Room.KEEPOUT;

  private Fanout() {}

  /**
   * T121, on ({@code -Dwe.endsBeside=false} off): a trace's end on a pad, and a plane pad's stub, is narrow enough for the
   * one on the pad beside it. Two pads of different nets may stand nearer than two traces may (a rule for a fine part's
   * pads: 0.1 mm to the pads of an LGA at 0.35 mm, under a class that asks 0.2 of traces); each got an end as wide as
   * itself, and the two ends were then as near as the pads: under the clearance of traces, which KiCad reports and the
   * routing's own checks did not.
   */
  public static final boolean ENDS_BESIDE = !"false".equals(System.getProperty("we.endsBeside"));

  /**
   * By how much a pad beside {@code pad}, of another net and with a connection of its own, stands nearer to it than
   * a trace of the one net may come to a trace of the other (0: none does): each of the two ends, as wide as its pad,
   * must be narrower than the pad by this ({@code Router.pinched} is the same for copper that stays as it is).
   */
  public static double besideEnds(Board board, Pad pad) {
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
        if (q == pad || q.isVia || q.netId < 0 || q.netId == pad.netId || box.distance(q.shape.getEnvelopeInternal()) > far) {
          continue;
        }
        int pads = 0; // (of its net, a plane's too: one pad alone gets no trace)
        for (Pad o : board.pads) {
          if (o.netId == q.netId && !o.isVia && ++pads > 1) {
            break;
          }
        }
        if (pads < 2) { // (one pad alone gets no trace)
          continue;
        }
        double[] c = q.centre();
        Locals.Side other = Rules.track(q.netId, layer, rules.maskAt(c[0], c[1], layer));
        most = Math.max(most, to.etc.rr.realize.Drc.need(rules, trace, other, 0.0) - pad.shape.distance(q.shape));
      }
    }
    return most;
  }

  /**
   * The width a stub that leaves {@code pad} is at most: the pad's narrow side, and with {@link #ENDS_BESIDE} a step
   * under what the end on the pad beside it leaves room for ({@link #besideEnds}), where the board's least width allows.
   */
  public static double stubCap(Board board, Pad pad) {
    double across = new MinimumDiameter(pad.shape).getLength();
    double beside = ENDS_BESIDE ? besideEnds(board, pad) : 0.0;
    if (beside > 1e-9 && board.rules.minWidth > 0.0) {
      double fit = Math.floor((across - beside) / 0.005 + 1e-9) * 0.005 - 0.005;
      if (fit >= board.rules.minWidth - 1e-9) {
        across = Math.min(across, fit);
      }
    }
    return across;
  }

  /** Other copper to keep clear of (a teardrop): its shape, net and layer. */
  public record Shape(Geometry shape, int net, int layer) {}

  /**
   * A trace to add: its net, layer and points, and the width it is at most (its pad's narrow side;
   * see {@code Rules.cappedIn}); the pad it starts at, the via it ends at (-1: none, it ends in the
   * plane on its own layer), and its copper.
   */
  public record Trace(
      int net, int layer, List<double[]> points, double cap, int pad, int via, Geometry copper) {}

  /**
   * The vias to add, the traces to add, the pads that were left with no place for one, and of each
   * of those why ({@link Diagnosis}).
   */
  public record Result(List<Pad> vias, List<Trace> traces, List<Pad> left, List<Diagnosis.Open> why, List<Pad> wantOnPad) {
    /** Without {@code wantOnPad}: the pads left that only a via on the pad itself would join, where it is not said whether such are made ({@link InPad#VIA_IN_PAD}). */
    public Result(List<Pad> vias, List<Trace> traces, List<Pad> left, List<Diagnosis.Open> why) {
      this(vias, traces, left, why, List.of());
    }
  }

  /**
   * Whether a plane of the pad's net reaches the pad: on a layer it has copper on, or by a via kept on
   * the board that it meets, itself or by way of other kept copper of the net ({@link Obstacle#wired}) or of a pour round
   * it alone.
   */
  public static boolean covered(Board board, Pad pad) {
    double[] c = pad.centre();
    Point centre = Geo.point(c[0], c[1]);
    for (Pour p : board.pours) {
      if (p.net() == pad.netId && pad.on(p.layer()) && p.joins(pad) && p.outline().contains(centre)) {
        return true;
      }
    }
    return keptToPlane(board, pad);
  }

  private static boolean keptToPlane(Board board, Pad pad) {
    List<Obstacle> kept = new ArrayList<>();
    for (Obstacle o : board.obstacles) {
      if (o.wired && o.netId == pad.netId && pad.netId >= 0) {
        kept.add(o);
      }
    }
    if (kept.stream().noneMatch(o -> o.layers == null)) {
      return false;
    }
    List<Obstacle> at = new ArrayList<>();
    for (Obstacle o : kept) {
      if ((o.layers == null || pad.layers == null || !disjoint(pad.layers, o.layers)) && o.shape.intersects(pad.shape)) {
        at.add(o);
      }
    }
    double[] c = pad.centre();
    for (Pour p : board.loosePours) { // (a pour round this pad alone: what stands in it is joined to the pad)
      if (p.net() == pad.netId && pad.on(p.layer()) && p.joins(pad) && p.outline().contains(Geo.point(c[0], c[1]))) {
        for (Obstacle o : kept) {
          if (o.layers == null && !at.contains(o) && p.outline().contains(o.shape.getCentroid())) {
            at.add(o);
          }
        }
      }
    }
    kept.removeAll(at);
    for (int i = 0; i < at.size(); i++) {
      Obstacle o = at.get(i);
      if (o.layers == null) {
        for (Pour p : board.pours) {
          if (p.net() == pad.netId && p.outline().contains(o.shape.getCentroid())) {
            return true;
          }
        }
      }
      for (Obstacle q : List.copyOf(kept)) {
        if ((o.layers == null || q.layers == null || !disjoint(o.layers, q.layers)) && o.shape.intersects(q.shape)) {
          at.add(q);
          kept.remove(q);
        }
      }
    }
    return false;
  }

  private static Geometry stub(
      Rules rules, boolean local, int net, int layer, List<double[]> line, double half, double cap) {
    return Room.stub(rules, local, net, layer, line, half, cap);
  }

  /**
   * For the routed {@code board} (its vias among its pads), its traces and other copper {@code
   * shapes} (teardrops): the vias to add, the traces to add, and the pads that were left with no
   * place for one. {@code anchors}: per layer, where traces end on the pads whose centre lies in a
   * keepout ({@code pmap.padAnchor}); a stub starts there.
   */
  public static Result fanout(
      Board board,
      Map<Integer, List<double[]>> lines,
      Map<Integer, Integer> wireNet,
      Map<Integer, Integer> wireLayer,
      Collection<Shape> shapes) {
    return fanout(board, lines, wireNet, wireLayer, shapes, null);
  }

  public static Result fanout(
      Board board,
      Map<Integer, List<double[]>> lines,
      Map<Integer, Integer> wireNet,
      Map<Integer, Integer> wireLayer,
      Collection<Shape> shapes,
      List<Map<Integer, double[]>> anchors) {
    return fanout(board, lines, wireNet, wireLayer, shapes, anchors, Set.of());
  }

  /** The same; the pads in {@code joined} are joined to their plane by a trace, or meant to be: they are not looked at. */
  public static Result fanout(
      Board board,
      Map<Integer, List<double[]>> lines,
      Map<Integer, Integer> wireNet,
      Map<Integer, Integer> wireLayer,
      Collection<Shape> shapes,
      List<Map<Integer, double[]>> anchors,
      Set<Integer> joined) {
    return fanout(board, lines, wireNet, wireLayer, shapes, anchors, joined, null, InPad.VIA_IN_PAD);
  }

  /**
   * The same; {@code beside} not null: this is the fan-out after the routing, and a pad that is left is joined to the
   * pad of its net beside it where that one has its via or its plane ({@link #JOIN_BESIDE}). The pads in {@code
   * beside} are those whose trace to the plane could not be laid: they get that try alone, and are not among the
   * pads left if it fails (their open connection says so).
   */
  public static Result fanout(
      Board board,
      Map<Integer, List<double[]>> lines,
      Map<Integer, Integer> wireNet,
      Map<Integer, Integer> wireLayer,
      Collection<Shape> shapes,
      List<Map<Integer, double[]>> anchors,
      Set<Integer> joined,
      Set<Integer> beside) {
    return fanout(board, lines, wireNet, wireLayer, shapes, anchors, joined, beside, InPad.VIA_IN_PAD);
  }

  /** The same; {@code onPads}: whether a via is made on a small pad that the board's own pads shut in ({@link InPad#VIA_IN_PAD}: "true", "all", "false", or "" for not said); "only": {@link #onPads(Board)}. */
  static Result fanout(
      Board board,
      Map<Integer, List<double[]>> lines,
      Map<Integer, Integer> wireNet,
      Map<Integer, Integer> wireLayer,
      Collection<Shape> shapes,
      List<Map<Integer, double[]>> anchors,
      Set<Integer> joined,
      String onPads) {
    return fanout(board, lines, wireNet, wireLayer, shapes, anchors, joined, null, onPads);
  }

  /** The same, with both: {@code beside} as the one above takes it, {@code onPads} as the other. */
  static Result fanout(
      Board board,
      Map<Integer, List<double[]>> lines,
      Map<Integer, Integer> wireNet,
      Map<Integer, Integer> wireLayer,
      Collection<Shape> shapes,
      List<Map<Integer, double[]>> anchors,
      Set<Integer> joined,
      Set<Integer> beside,
      String onPads) {
    return fanout(board, lines, wireNet, wireLayer, shapes, anchors, joined, beside, onPads, null);
  }

  /**
   * The same; {@code rowWays} ({@link #rowExits}, or null): ways a via and its stub keep clear of as of copper, but for a
   * pad that finds no place so, which is tried once more without them.
   */
  static Result fanout(
      Board board,
      Map<Integer, List<double[]>> lines,
      Map<Integer, Integer> wireNet,
      Map<Integer, Integer> wireLayer,
      Collection<Shape> shapes,
      List<Map<Integer, double[]>> anchors,
      Set<Integer> joined,
      Set<Integer> beside,
      String onPads,
      Collection<Shape> rowWays) {
    Rules rules = board.rules;
    List<Pad> lonely = lonely(board);
    Set<Integer> lone = new HashSet<>(); // (every pad its plane does not reach of itself, those joined by a trace too)
    for (Pad p : lonely) {
      lone.add(p.padId);
    }
    List<Pad> onlyJoin = new ArrayList<>();
    if (beside != null) {
      for (Pad p : lonely) {
        if (beside.contains(p.padId)) {
          onlyJoin.add(p);
        }
      }
    }
    lonely.removeIf(p -> joined.contains(p.padId) || (beside != null && beside.contains(p.padId)));
    if (lonely.isEmpty() && onlyJoin.isEmpty()) {
      return new Result(List.of(), List.of(), List.of(), List.of());
    }
    Room room = new Room(board);
    Map<Pad, double[]> centres = new java.util.IdentityHashMap<>(); // (the vias' middles: worked out once each)
    java.util.function.IntToDoubleFunction keepOf = room::keepOf;
    boolean local = rules.local();
    double edge = rules.edgeClearanceOrDefault();
    // (a via is its net's class's: the places for its centre by its radius, made once a size)
    Map<Double, Geometry> insideVias = new HashMap<>();
    java.util.function.DoubleFunction<Geometry> insideOf =
        rad -> insideVias.computeIfAbsent(rad, k -> Room.viaCentres(board, k, edge));
    Geometry inEdge = Geo.buffer(board.outline, -edge);
    Geometry margin = null; // (KiCad holds copper off these too)
    if (!board.margin.isEmpty()) {
      List<Geometry> ms = new ArrayList<>();
      for (Geometry m : board.margin) {
        ms.add(Geo.buffer(m, edge));
      }
      margin = UnaryUnionOp.union(ms);
    }
    int nlayers = board.layers.size();
    room.addLines(lines, wireNet, wireLayer);
    if (shapes != null) {
      for (Shape s : shapes) {
        room.addTrack(s.shape(), s.net(), s.layer());
      }
    }
    room.measure();
    final double widestF = room.widest;

    // net -> (layer, its fill, for a trace that ends in it; its outline drawn in by a via's radius,
    // for a via: the fill flows round a via of its net, wherever there is room for the via among
    // foreign copper)
    record PourFill(int at, Geometry fill, Geometry inner) {}
    Map<Integer, List<PourFill>> pours = new LinkedHashMap<>();
    Set<Integer> wanted = new HashSet<>();
    for (Pad p : lonely) {
      wanted.add(p.netId);
    }
    for (Pour pour : board.pours) {
      if (wanted.contains(pour.net())) {
        // Roughly where KiCad's fill of a pour of `net` will be: its outline, held off the board
        // edge and foreign copper, without the parts narrower than a fill's minimum width.
        Spatial.Tree t = room.tree(pour.layer());
        List<Geometry> held = new ArrayList<>();
        if (t != null) {
          for (int i : t.dwithin(pour.outline(), widestF)) {
            Room.Thing th = room.things.get(pour.layer()).get(i);
            if (th.net() != pour.net() && th.net() != Room.TRACES_OUT) { // (that area does not keep the fill out)
              held.add(Geo.buffer(th.shape(), th.net() != KEEPOUT ? th.asks() : 0.0, 4));
            }
          }
        }
        Geometry fill = pour.outline().intersection(inEdge);
        if (!held.isEmpty()) {
          fill = fill.difference(UnaryUnionOp.union(held));
        }
        fill = Geo.buffer(Geo.buffer(fill, -FILL / 2.0), FILL / 2.0);
        pours.computeIfAbsent(pour.net(), k -> new ArrayList<>()).add(new PourFill(pour.layer(), fill, Geo.buffer(pour.outline(), -rules.viaDiameter(pour.net()) / 2.0)));
      }
    }

    // The vias these nets have on the board already (dog-bones) that stand in a plane of their
    // net: a pad beside one is joined to it, as to a via placed here.
    Map<Integer, List<Pad>> standing = new LinkedHashMap<>();
    for (Pad v : board.pads) {
      if (v.isVia && wanted.contains(v.netId)) {
        double[] vc = v.centre();
        Point at = Geo.point(vc[0], vc[1]);
        for (PourFill pf : pours.getOrDefault(v.netId, List.of())) {
          if (pf.inner().contains(at)) {
            standing.computeIfAbsent(v.netId, k -> new ArrayList<>()).add(v);
            break;
          }
        }
      }
    }

    List<Pad> vias = new ArrayList<>();
    List<Trace> traces = new ArrayList<>();
    List<Pad> left = new ArrayList<>();
    List<Pad> wantOnPad = new ArrayList<>();
    List<Diagnosis.Open> why = new ArrayList<>();
    Map<Double, Geometry> inEdgeVias = new HashMap<>();
    int nextId = -1;
    for (Pad p : board.pads) {
      nextId = Math.max(nextId, p.padId);
    }
    nextId++;
    final Geometry marginF = margin;
    Map<Integer, Pad> served = new HashMap<>(); // a new via -> the pad it was placed for
    Map<Integer, List<Pad>> ofNet = new HashMap<>(); // (by net, its pads: OFF_PADS)
    for (Pad p : OFF_PADS ? board.pads : List.<Pad>of()) {
      ofNet.computeIfAbsent(p.netId, k -> new ArrayList<>()).add(p);
    }
    List<double[]> sites = ARRAY_SITES ? arraySites(board) : List.of();
    List<Pad> order = new ArrayList<>(lonely);
    Set<Integer> unheld = new HashSet<>(); // (a pad taken once more without the ways held: it had no place with them)
    Map<Integer, Double> narrow = new HashMap<>(); // (a pad taken once more: the width its stub is then at most, STUB_FITS)
    for (int turn = 0; turn < order.size(); turn++) {
      final Pad pad = order.get(turn);
      int layer0 = 0;
      for (int i = 0; i < nlayers; i++) {
        if (pad.on(i)) {
          layer0 = i;
          break;
        }
      }
      final int layer = layer0;
      final double r = rules.viaDiameter(pad.netId) / 2.0;
      final Geometry insideVia = insideOf.apply(r);
      double keep = keepOf.applyAsDouble(pad.netId);
      double clearance = rules.clearance(pad.netId);
      // (not from a centre in a keepout)
      double[] start =
          anchors != null && anchors.get(layer).containsKey(pad.padId)
              ? anchors.get(layer).get(pad.padId)
              : pad.centre();
      // (a stub wider than its pad carries no more than the pad does, and may not get away from it)
      // (T121: and no wider than the stub or end on the pad beside it leaves room for; STUB_FITS: nor than the copper beside the pad)
      final double cap = narrow.containsKey(pad.padId) ? narrow.get(pad.padId) : stubCap(board, pad);
      double half =
          rules.cappedIn(pad.netId, layer, local ? rules.maskAt(start[0], start[1], layer) : 0L, cap)
              / 2.0;

      interface Xy {
        boolean test(double x, double y);
      }
      // (the ways held near this pad, ROW_EXITS: none on its second turn)
      final List<Shape> ways = new ArrayList<>();
      if (rowWays != null && !unheld.contains(pad.padId)) {
        org.locationtech.jts.geom.Envelope pe = pad.shape.getEnvelopeInternal();
        for (Shape h : rowWays) {
          if (h.net() != pad.netId && h.shape().getEnvelopeInternal().distance(pe) <= REACH + 2.0 * r + clearance) {
            ways.add(h);
          }
        }
      }
      Xy stubOk =
          (x, y) -> {
            Geometry stub =
                stub(rules, local, pad.netId, layer, List.of(start, new double[] {x, y}), half, cap);
            if (marginF != null && stub.difference(pad.shape).intersects(marginF)) {
              return false;
            }
            for (Shape h : ways) {
              if (h.layer() == layer && stub.distance(h.shape()) < clearance - 1e-9) {
                return false;
              }
            }
            return inEdge.contains(stub) && room.clear(stub, pad.netId, layer, clearance, false);
          };

      List<Pad> near = new ArrayList<>();
      for (Pad v : vias) {
        double[] vc = v.centre();
        if (v.netId == pad.netId && pad.shape.distance(Geo.point(vc[0], vc[1])) - r <= SHARE) {
          near.add(v);
        }
      }
      for (Pad v : standing.getOrDefault(pad.netId, List.of())) {
        double[] vc = v.centre();
        if (pad.shape.distance(Geo.point(vc[0], vc[1])) - r <= SHARE) {
          near.add(v);
        }
      }
      near.sort(Comparator.comparingDouble(v -> Geo.hypot(v.centre()[0] - start[0], v.centre()[1] - start[1])));
      Pad shared = null;
      for (Pad v : near) {
        if (stubOk.test(v.centre()[0], v.centre()[1])) {
          shared = v;
          break;
        }
      }
      if (shared != null) {
        Geometry copper =
            stub(rules, local, pad.netId, layer, List.of(start, shared.centre()), half, cap);
        traces.add(
            new Trace(pad.netId, layer, List.of(start, shared.centre()), cap, pad.padId, shared.padId, copper));
        // (later vias and stubs keep clear of this stub too)
        room.addTrack(copper, pad.netId, layer, own(pad));
        continue;
      }

      List<PourFill> mine = pours.getOrDefault(pad.netId, List.of());
      Xy legal =
          (x, y) -> {
            // (inside a plane on a layer the pad has no copper on: a via into its own layer's plane
            // joins nothing)
            Point pt = Geo.point(x, y);
            if (!Room.in(insideVia, pt)) {
              return false;
            }
            boolean inPlane = false;
            for (PourFill pf : mine) {
              if (!pad.on(pf.at()) && pf.inner().contains(pt)) {
                inPlane = true;
                break;
              }
            }
            if (!inPlane) {
              return false;
            }
            Geometry disc = Pad.circlePolygon(x, y, r);
            if (marginF != null && disc.intersects(marginF)) {
              return false;
            }
            for (Pad v : vias) {
              double[] vc = centres.computeIfAbsent(v, Pad::centre);
              double far = Geo.hypot(x - vc[0], y - vc[1]);
              if (far < r + v.radius + room.mostApart(pad.netId, v.netId)
                  && far < r + v.radius + room.viaApart(pad.netId, disc, v.netId, v.shape) - 1e-9) {
                return false;
              }
            }
            for (Shape h : ways) {
              if (disc.distance(h.shape()) < keep - 1e-9) {
                return false;
              }
            }
            for (int i = 0; i < nlayers; i++) {
              if (!room.clear(disc, pad.netId, i, keep, true)) {
                return false;
              }
            }
            return stubOk.test(x, y);
          };
      // (a via on the pad itself: in a plane of its net on another layer, its place judged by the rules alone)
      Xy onPad =
          (x, y) -> {
            Point pt = Geo.point(x, y);
            return Room.in(insideVia, pt)
                && mine.stream().anyMatch(pf -> !pad.on(pf.at()) && pf.inner().contains(pt))
                && !(marginF != null && Pad.circlePolygon(x, y, r).intersects(marginF))
                && room.refusersOnPad(new double[] {x, y}, r, pad.netId).isEmpty();
          };

      // A plane of its net on its own layer that stops short of it: a short trace into the plane,
      // no via.
      double[] into = null;
      for (PourFill pf : mine) {
        if (pf.at() == layer && pad.shape.distance(pf.fill()) <= REACH) {
          Geometry inner = Geo.buffer(pf.fill(), -(half + GAP));
          if (!inner.isEmpty()) {
            Coordinate q = DistanceOp.nearestPoints(inner, Geo.point(start[0], start[1]))[0];
            if (pad.shape.distance(Geo.point(q.x, q.y)) <= REACH && stubOk.test(q.x, q.y)) {
              into = new double[] {q.x, q.y};
              break;
            }
          }
        }
      }
      if (into != null) {
        Geometry copper = stub(rules, local, pad.netId, layer, List.of(start, into), half, cap);
        traces.add(new Trace(pad.netId, layer, List.of(start, into), cap, pad.padId, -1, copper));
        room.addTrack(copper, pad.netId, layer, own(pad));
        continue;
      }
      // (only the small pads that take a via on themselves are asked about: InPad.onAll)
      double[] onIt = null;
      if (onPads.equals("only")) {
        if (!(new MinimumDiameter(pad.shape).getLength() > IN_PAD_WIDE * r)) {
          for (double[] q : InPad.spots(pad, true)) {
            if (onPad.test(q[0], q[1])) {
              onIt = q;
              break;
            }
          }
        }
        if (onIt == null) {
          continue;
        }
      }
      double[] spot = onIt != null ? onIt : spot(pad, r, legal::test, others(ofNet.getOrDefault(pad.netId, List.of()), pad, r, nlayers));
      if (spot == null && !sites.isEmpty()) {
        // the middle between the balls of an array, where the rays found no place
        spot = siteSpot(pad, r, legal::test, others(ofNet.getOrDefault(pad.netId, List.of()), pad, r, nlayers), sites);
      }
      if (spot == null && IN_PAD && new MinimumDiameter(pad.shape).getLength() > IN_PAD_WIDE * r) { // (the pad's own width, not its stub's)
        // a large pad with no place beside it (a part's thermal pad, its pins all round it): the via stands in the pad
        spot = inPadSpot(pad, r, legal::test);
      }
      if (spot == null && STUB_FITS && !narrow.containsKey(pad.padId) && rules.minWidth > 0.0) {
        // no place with a stub as wide as its pad: once more with one that keeps the asked distance from the copper
        // beside the pad, where that copper stands no farther from the pad than a trace has to keep from it
        double tooNear = room.shortOf(pad.shape, pad.netId, layer, clearance);
        double fit = Math.floor((Math.min(cap, 2.0 * half) - 2.0 * tooNear) / 0.005 + 1e-9) * 0.005;
        if (tooNear > 1e-9 && fit < 2.0 * half - 1e-9 && fit >= rules.minWidth - 1e-9) {
          narrow.put(pad.padId, fit);
          turn--;
          continue;
        }
      }
      if (spot == null && !ways.isEmpty()) {
        // no place with its neighbours' ways out held: once more without them; a via in a neighbour's way is better
        // than no via
        unheld.add(pad.padId);
        narrow.remove(pad.padId);
        turn--;
        continue;
      }
      if (spot == null && !onPads.equals("false") && !(new MinimumDiameter(pad.shape).getLength() > IN_PAD_WIDE * r)) {
        // a small pad that the board's own pads shut in (a ball of a fine ball grid): only a via on the pad itself joins
        // it, which is made where that is allowed, and listed where it is not said (InPad.check). Its hole at exactly
        // what the rules ask of it, without the margin: the place is the pad's own middle.
        double[] mid = pad.centre();
        if (InPad.shut(board, pad, layer) && onPad.test(mid[0], mid[1])) {
          if (onPads.equals("true") || onPads.equals("all")) {
            spot = mid;
          } else {
            wantOnPad.add(pad);
          }
        }
      }
      if (spot == null) {
        left.add(pad);
        // Why: how far the copper of its plane is, and if that is within reach, what refuses each
        // place in it a via could stand at (the tests of `legal`, in their order).
        double far = Double.POSITIVE_INFINITY;
        boolean within = false;
        for (PourFill pf : pours.getOrDefault(pad.netId, List.of())) {
          far = Math.min(far, pad.shape.distance(pf.fill()));
          within |=
              pf.at() == layer
                  ? pad.shape.distance(pf.fill()) <= REACH
                  : !pad.on(pf.at()) && pad.shape.distance(pf.inner()) <= REACH + r;
        }
        Map<Diagnosis.Blocker, Integer> refused = new LinkedHashMap<>();
        Map<Diagnosis.Blocker, Integer> alone = new LinkedHashMap<>(); // (where only the router's own refuse)
        int free = 0;
        Diagnosis.Blocker theEdge = new Diagnosis.Blocker(Diagnosis.Kind.EDGE, 0, -1, "");
        java.util.function.BiConsumer<double[], Set<Diagnosis.Blocker>> stubRefused =
            (to, by) -> {
              Geometry stub = stub(rules, local, pad.netId, layer, List.of(start, to), half, cap);
              if ((marginF != null && stub.difference(pad.shape).intersects(marginF)) || !inEdge.contains(stub)) {
                by.add(theEdge);
              }
              for (Room.Thing th : room.refusers(stub, pad.netId, layer, clearance, false)) {
                by.add(th.blocker());
              }
            };
        List<Set<Diagnosis.Blocker>> places = new ArrayList<>();
        for (PourFill pf : mine) { // (the stub into a plane on its own layer)
          if (pf.at() == layer && pad.shape.distance(pf.fill()) <= REACH) {
            Geometry inner = Geo.buffer(pf.fill(), -(half + GAP));
            if (!inner.isEmpty()) {
              Coordinate q = DistanceOp.nearestPoints(inner, Geo.point(start[0], start[1]))[0];
              if (pad.shape.distance(Geo.point(q.x, q.y)) <= REACH) {
                Set<Diagnosis.Blocker> by = new LinkedHashSet<>();
                stubRefused.accept(new double[] {q.x, q.y}, by);
                places.add(by);
              }
            }
          }
        }
        for (double[] tr : tries(pad, r)) {
          double x = tr[2];
          double y = tr[3];
          Point pt = Geo.point(x, y);
          boolean inPlane = false;
          for (PourFill pf : mine) {
            inPlane |= !pad.on(pf.at()) && pf.inner().contains(pt);
          }
          if (!inPlane) {
            continue; // (no place: the plane is not there)
          }
          Set<Diagnosis.Blocker> by = new LinkedHashSet<>();
          Geometry disc = Pad.circlePolygon(x, y, r);
          if (!Room.in(insideVia, pt)) {
            Geometry inEdgeVia = inEdgeVias.computeIfAbsent(r, k -> Geo.buffer(board.outline, -(edge + k)));
            by.add(inEdgeVia.contains(pt) ? new Diagnosis.Blocker(Diagnosis.Kind.COPPER, -1, -1, "") : theEdge);
          } else if (marginF != null && disc.intersects(marginF)) {
            by.add(theEdge);
          }
          for (Pad v : vias) {
            double[] vc = centres.computeIfAbsent(v, Pad::centre);
            double away = Geo.hypot(x - vc[0], y - vc[1]);
            if (away < r + v.radius + room.mostApart(pad.netId, v.netId)
                && away < r + v.radius + room.viaApart(pad.netId, disc, v.netId, v.shape) - 1e-9) {
              by.add(own(served.get(v.padId)));
            }
          }
          for (int i = 0; i < nlayers; i++) {
            for (Room.Thing th : room.refusers(disc, pad.netId, i, keep, true)) {
              by.add(th.blocker());
            }
          }
          stubRefused.accept(new double[] {x, y}, by);
          places.add(by);
        }
        for (Set<Diagnosis.Blocker> by : places) {
          boolean ownOnly = !by.isEmpty();
          for (Diagnosis.Blocker b : by) {
            refused.merge(b, 1, Integer::sum);
            ownOnly &= b.kind().own();
          }
          if (ownOnly) {
            free++;
            for (Diagnosis.Blocker b : by) {
              alone.merge(b, 1, Integer::sum);
            }
          }
        }
        // the most telling first: what alone stands in the way of a place, then what refuses most
        List<Diagnosis.Blocker> blockers = new ArrayList<>();
        for (Map<Diagnosis.Blocker, Integer> count : List.of(alone, refused)) {
          List<Map.Entry<Diagnosis.Blocker, Integer>> most = new ArrayList<>(count.entrySet());
          most.sort((x, y) -> Integer.compare(y.getValue(), x.getValue())); // (stable)
          for (var e : most) {
            if (!blockers.contains(e.getKey())) {
              blockers.add(e.getKey());
            }
          }
        }
        why.add(
            new Diagnosis.Open(
                -1,
                pad.netId,
                pad.padId,
                -1,
                within ? Diagnosis.Cause.NO_PLACE : Diagnosis.Cause.NO_PLANE,
                List.of(),
                blockers,
                far == Double.POSITIVE_INFINITY ? Double.NaN : far,
                free,
                ""));
        continue;
      }
      Pad via = Pad.circle(nextId, spot[0], spot[1], r, pad.netId, "via" + nextId, null, true);
      via.fanout = true;
      via.clearance = rules.viaClearance(via); // (what the hole clearance asks of it, as a routed via)
      nextId++;
      vias.add(via);
      Geometry copper = stub(rules, local, pad.netId, layer, List.of(start, spot), half, cap);
      traces.add(new Trace(pad.netId, layer, List.of(start, spot), cap, pad.padId, via.padId, copper));
      // (later vias and stubs keep clear of this one and its stub)
      room.addVia(via, own(pad));
      room.addTrack(copper, pad.netId, layer, own(pad));
      served.put(via.padId, pad);
    }
    if (JOIN_BESIDE && beside != null && !(left.isEmpty() && onlyJoin.isEmpty())) {
      // After the routing: a pad left, or one whose trace to its plane could not be laid, with a pad of its net right
      // beside it that has its via or its plane (two pins of a part side by side on one net): a straight stub from
      // the one to the other, as a designer joins them. Also to the via of a pad whose turn came after its own.
      // Until none is joined any more: a third in the row goes by the second. Not before the routing: there the pad
      // gets a trace to its plane if one can be laid, and a stub put down first stands in the way of its
      // neighbourhood (the-eagle's C213-2: two thirds of a connection a run).
      // A pad joined to its plane by a trace is not one to join to: where its trace ends is not known here, and it may
      // be this very pad (the-eagle's FB201-1 and its neighbour, one island).
      List<Pad> todo = new ArrayList<>(left);
      todo.addAll(onlyJoin);
      Map<Integer, Integer> viaOf = new HashMap<>(); // a pad that is joined -> its via (-1: its plane, on its own layer)
      for (Trace t : traces) {
        viaOf.put(t.pad(), t.via());
      }
      Map<Integer, Pad> byId = new HashMap<>();
      for (Pad p : board.pads) {
        byId.put(p.padId, p);
      }
      for (Pad v : vias) {
        byId.put(v.padId, v);
      }
      boolean any = true;
      while (any) {
        any = false;
        for (Pad pad : new ArrayList<>(todo)) {
          int layer0 = 0;
          for (int i = 0; i < nlayers; i++) {
            if (pad.on(i)) {
              layer0 = i;
              break;
            }
          }
          final int layer = layer0;
          final double r = rules.viaDiameter(pad.netId) / 2.0;
          double clearance = rules.clearance(pad.netId);
          double[] start = anchors != null && anchors.get(layer).containsKey(pad.padId) ? anchors.get(layer).get(pad.padId) : pad.centre();
          final double cap = new MinimumDiameter(pad.shape).getLength();
          double half = rules.cappedIn(pad.netId, layer, local ? rules.maskAt(start[0], start[1], layer) : 0L, cap) / 2.0;
          List<double[]> ends = new ArrayList<>(); // x, y, the via's id, how far
          for (Pad q : board.pads) {
            if (q == pad || q.netId != pad.netId) {
              continue;
            }
            double[] qc = q.isVia || anchors == null || !anchors.get(layer).containsKey(q.padId) ? q.centre() : anchors.get(layer).get(q.padId);
            if (q.isVia) { // (a via of the board that stands in the net's plane, as the first round takes it)
              if (standing.getOrDefault(pad.netId, List.of()).contains(q) && pad.shape.distance(Geo.point(qc[0], qc[1])) - r <= SHARE) {
                ends.add(new double[] {qc[0], qc[1], q.padId, Geo.hypot(qc[0] - start[0], qc[1] - start[1])});
              }
              continue;
            }
            if (q.boneOf >= 0 || !q.on(layer) || pad.shape.distance(q.shape) > SHARE) {
              continue;
            }
            Integer via = viaOf.get(q.padId);
            if (via == null && q.boned >= 0) {
              Pad stands = byId.get(q.boned);
              via = stands != null && stands.isVia ? q.boned : -1;
            }
            if (via == null && !lone.contains(q.padId) && q.terminal()) { // (a pad its plane reaches of itself)
              via = -1;
            }
            if (via != null) {
              ends.add(new double[] {qc[0], qc[1], via, Geo.hypot(qc[0] - start[0], qc[1] - start[1])});
            }
          }
          for (Pad v : vias) {
            double[] vc = v.centre();
            if (v.netId == pad.netId && pad.shape.distance(Geo.point(vc[0], vc[1])) - r <= SHARE) {
              ends.add(new double[] {vc[0], vc[1], v.padId, Geo.hypot(vc[0] - start[0], vc[1] - start[1])});
            }
          }
          ends.sort((a, b) -> a[3] != b[3] ? Double.compare(a[3], b[3]) : Double.compare(a[2], b[2]));
          for (double[] e : ends) {
            List<double[]> line = List.of(start, new double[] {e[0], e[1]});
            if (!(e[3] > 1e-9)) {
              continue;
            }
            Geometry copper = stub(rules, local, pad.netId, layer, line, half, cap);
            if ((marginF != null && copper.difference(pad.shape).intersects(marginF))
                || !inEdge.contains(copper)
                || !room.clear(copper, pad.netId, layer, clearance, false)) {
              continue;
            }
            traces.add(new Trace(pad.netId, layer, line, cap, pad.padId, (int) e[2], copper));
            room.addTrack(copper, pad.netId, layer, own(pad));
            viaOf.put(pad.padId, (int) e[2]);
            todo.remove(pad);
            left.remove(pad);
            why.removeIf(o -> o.src() == pad.padId);
            any = true;
            break;
          }
        }
      }
    }
    return new Result(vias, traces, left, why, wantOnPad);
  }

  /**
   * The plane pads of {@code board}, nothing routed yet, that only a via on the pad itself would join (no place
   * beside them, shut in by the board's own pads, the via legal on their middle), where it is not said whether such
   * vias are made: for {@link InPad#check}.
   */
  static List<Pad> wanting(Board board) {
    if (board.pours.isEmpty()) {
      return List.of();
    }
    List<Map<Integer, double[]>> anchors = new ArrayList<>();
    for (int i = 0; i < board.layers.size(); i++) {
      anchors.add(Exits.anchors(board, i));
    }
    return fanout(board, Map.of(), Map.of(), Map.of(), pairExits(board), anchors, Set.of(), null, InPad.VIA_IN_PAD, held(board))
        .wantOnPad();
  }

  /**
   * On ({@code -Dwe.planes.stubFits=false} off): a pad that finds no place for its via with a stub as wide as itself is
   * tried once more with the stub narrower, by what the copper beside the pad asks. A pin in a row whose pins stand
   * apart by exactly the clearance (0.3 mm pins at 0.5 mm under 0.2) has its neighbours no farther off than a trace
   * has to keep from them, the safety margin counted: a stub as wide as the pin, in line with it, was refused by the
   * two pins beside it, and the pin got no via wherever there was room for one. A step of 0.005 mm narrower it
   * passes. Only where the board's least width is known and allows it; a pad that has a place with the full stub
   * keeps that place.
   */
  static final boolean STUB_FITS = !"false".equals(System.getProperty("we.planes.stubFits"));

  /**
   * On ({@code -Dwe.planes.joinBeside=false} off): after the routing, a pad left without a via and without a trace to
   * its plane is joined by a straight stub to a pad of its net beside it (within {@link #SHARE}) that has its via or
   * its plane, or to a via placed after its own turn.
   */
  static final boolean JOIN_BESIDE = !"false".equals(System.getProperty("we.planes.joinBeside"));

  /**
   * The board with the vias and stubs of {@link #fanout} put on it before anything is routed, the
   * way a dog-bone is ({@link Dogbone}): where the board is still empty every pad finds the place
   * nearest to it, and the routing goes round the vias; put in last, they get what room the traces
   * left. The stub is a pad of the net on the pad's layer, the via a via of the board, and the pad
   * is no end any more ({@link Pad#boned}), so {@link #lonely} passes it by when the fanout runs
   * again after the routing, for the pads that found no place here.
   *
   * <p>Returns the input as it was if nothing was placed; it is not changed. The bones: one per
   * stub (its via an older one where the pad shares it, -1 where the stub ends in the plane on its
   * own layer), with the width the stub is at most. {@code said} is empty.
   */
  public static Dogbone.Result before(Board board) {
    return before(board, null);
  }

  /**
   * The same; {@code why}, if not null, is given why each pad that found no place on the empty
   * board found none ({@link Diagnosis}): that is the board's doing, whatever is routed later.
   */
  public static Dogbone.Result before(Board board, List<Diagnosis.Open> why) {
    return before(board, why, Set.of());
  }

  /** The same, but for the pads of {@code skip}: they are not looked at. */
  public static Dogbone.Result before(Board board, List<Diagnosis.Open> why, Set<Integer> skip) {
    if (board.pours.isEmpty()) {
      return new Dogbone.Result(board, List.of(), "");
    }
    List<Map<Integer, double[]>> anchors = new ArrayList<>();
    for (int i = 0; i < board.layers.size(); i++) {
      anchors.add(Exits.anchors(board, i));
    }
    return put(board, fanout(board, Map.of(), Map.of(), Map.of(), pairExits(board), anchors, skip, null, InPad.VIA_IN_PAD, held(board)), why);
  }

  /**
   * {@link #before} for the small pads alone that have a place for their via on themselves, or a via of their net close
   * beside them to share ({@link InPad#onAll}); the others are left to {@link #before}.
   */
  static Dogbone.Result onPads(Board board) {
    if (board.pours.isEmpty()) {
      return new Dogbone.Result(board, List.of(), "");
    }
    List<Map<Integer, double[]>> anchors = new ArrayList<>();
    for (int i = 0; i < board.layers.size(); i++) {
      anchors.add(Exits.anchors(board, i));
    }
    return put(board, fanout(board, Map.of(), Map.of(), Map.of(), pairExits(board), anchors, Set.of(), null, "only"), null);
  }

  /** The board with what {@code f} made put on it as dog-bones are ({@link #before(Board)}). */
  private static Dogbone.Result put(Board board, Result f, List<Diagnosis.Open> why) {
    if (why != null) {
      why.addAll(f.why());
    }
    if (f.traces().isEmpty()) {
      return new Dogbone.Result(board, List.of(), "");
    }
    List<Pad> pads = new ArrayList<>(board.pads);
    Map<Integer, Integer> index = new LinkedHashMap<>();
    int nextId = 0;
    for (int k = 0; k < pads.size(); k++) {
      index.put(pads.get(k).padId, k);
      nextId = Math.max(nextId, pads.get(k).padId + 1);
    }
    Map<Integer, Pad> placed = new LinkedHashMap<>();
    for (Pad v : f.vias()) {
      placed.put(v.padId, v);
      nextId = Math.max(nextId, v.padId + 1);
    }
    List<Dogbone.Bone> bones = new ArrayList<>();
    for (Trace t : f.traces()) {
      Pad via = placed.get(t.via());
      if (via != null && via.boneOf < 0) { // (the first pad it was placed for)
        via.boneOf = t.pad();
        pads.add(via);
      }
      int first = -1;
      for (Polygon part : Geo.polygons(t.copper())) {
        Pad stub = new Pad(nextId++, t.net(), part, pads.get(index.get(t.pad())).name + "~", Set.of(t.layer()));
        stub.boneOf = t.pad();
        pads.add(stub);
        first = first < 0 ? stub.padId : first;
      }
      Pad pad = pads.get(index.get(t.pad())).copy();
      pad.boned = t.via() >= 0 ? t.via() : first;
      pads.set(index.get(t.pad()), pad);
      bones.add(new Dogbone.Bone(t.pad(), first, t.via(), t.net(), t.layer(), t.points(), t.cap()));
    }
    Board out = board.shallowCopy();
    out.pads = pads;
    return new Dogbone.Result(out, bones, "");
  }

  /**
   * Whether the vias to the planes keep out of the way the trace of a pair routed as one leaves its
   * ends ({@link #pairExits}; {@code -Dwe.pairs.keepExits}, on).
   */
  static final boolean PAIR_EXITS = !"false".equals(System.getProperty("we.pairs.keepExits"));

  /**
   * The way out of each end of a pair routed as one ({@code PairNets}: a pad facing one way, its
   * anchor where the pair's trace starts), as copper of the pair's net to keep clear of: the trace's
   * width from the anchor on along the facing, as far as that width ({@code PairNets.exitOf}, as a
   * fan-in place is judged by). The end is made on the empty board; a via to a plane placed after
   * it in front of it would leave no trace a way out (the mainboard's ETH_TRD2 and TRD0, fanned in at
   * the pins of J1603 among its ground pins: "no trace can leave an end of it").
   */
  static List<Shape> pairExits(Board board) {
    List<Shape> out = new ArrayList<>();
    for (double[] k : board.planeViaKeep) { // (where a pair found its gap too narrow: PairsFirst)
      out.add(new Shape(Geo.point(k[1], k[2]).buffer(k[3], 16), (int) k[4], (int) k[0]));
    }
    if (!PAIR_EXITS) {
      return out;
    }
    for (Pad p : board.pads) {
      Double w = p.facing == null || p.anchor == null ? null : board.rules.netWidth.get(p.netId);
      if (w == null) {
        continue;
      }
      double[] to = {p.anchor[0] + p.facing[0] * w, p.anchor[1] + p.facing[1] * w};
      Geometry g = Geo.buffer(Geo.line(List.of(p.anchor, to)), w / 2.0);
      for (int l = 0; l < board.layers.size(); l++) {
        if (p.on(l)) {
          out.add(new Shape(g, p.netId, l));
        }
      }
    }
    return out;
  }

  /**
   * A trial, off ({@code -Dwe.planes.rowExits=true}): a plane pad's via keeps out of the straight way out of the pins
   * beside it, in a row whose pitch is finer than the via. A via in line with its pin there stands nearer to the
   * line straight out of each neighbour than a trace may come to it: both have to leave at a slant through what is
   * left between the via and the next pin, and often find nothing (lora-gps-tracker's U3-41, sunsprouthub's U8-13).
   * The ways out are held as copper of the neighbours' nets while the vias are placed, as the pairs' are
   * ({@link #pairExits}): the via then stands farther out, where the row has room to spread, or on the other side.
   */
  static final boolean ROW_EXITS = "true".equals(System.getProperty("we.planes.rowExits"));

  /** With {@link #ROW_EXITS}: how far out of its pin a neighbour's way is held, in diameters of the via ({@code -Dwe.planes.rowExits.vias}, 2). */
  static final double ROW_EXIT_VIAS = Double.parseDouble(System.getProperty("we.planes.rowExits.vias", "2"));

  /** With {@link #ROW_EXITS}, {@link #rowExits}; else null. */
  static List<Shape> held(Board board) {
    return ROW_EXITS ? rowExits(board) : null;
  }

  /**
   * For every pad of a plane net that stands in a row (longer than wide, a pin of a part): the straight way out of
   * each pin beside it that is of another net with a connection, where a via in line with the plane's pin would stand
   * too near that way: the neighbour's trace from its outer end on, {@link #ROW_EXIT_VIAS} via diameters long. Outer:
   * away from the middle of the part's pads; both ends where the part is one row.
   */
  static List<Shape> rowExits(Board board) {
    Rules rules = board.rules;
    Map<String, double[]> sum = new HashMap<>(); // part -> (x, y, pads)
    Map<Integer, Integer> padsOf = new HashMap<>();
    for (Pad q : board.pads) {
      if (q.isVia) {
        continue;
      }
      padsOf.merge(q.netId, 1, Integer::sum);
      String part = part(q);
      if (part != null) {
        double[] c = q.centre();
        double[] t = sum.computeIfAbsent(part, k -> new double[3]);
        t[0] += c[0];
        t[1] += c[1];
        t[2]++;
      }
    }
    List<Shape> out = new ArrayList<>();
    Set<String> done = new HashSet<>();
    for (Pad p : board.pads) {
      String part = part(p);
      if (p.isVia || part == null || !board.planeNets.contains(p.netId)) {
        continue;
      }
      org.locationtech.jts.geom.Envelope pb = p.shape.getEnvelopeInternal();
      boolean upright = pb.getHeight() > 1.2 * pb.getWidth();
      if (!upright && !(pb.getWidth() > 1.2 * pb.getHeight())) {
        continue; // (no pin of a row)
      }
      double r = rules.viaDiameter(p.netId) / 2.0;
      double[] pc = p.centre();
      double[] mid = sum.get(part);
      for (Pad q : board.pads) {
        if (q == p || q.isVia || q.netId < 0 || q.netId == p.netId || board.planeNets.contains(q.netId)
            || padsOf.getOrDefault(q.netId, 0) < 2 || !part.equals(part(q))) {
          continue;
        }
        org.locationtech.jts.geom.Envelope qb = q.shape.getEnvelopeInternal();
        if ((qb.getHeight() > 1.2 * qb.getWidth()) != upright || (!upright && !(qb.getWidth() > 1.2 * qb.getHeight()))) {
          continue;
        }
        double[] qc = q.centre();
        double across = upright ? Math.abs(qc[0] - pc[0]) : Math.abs(qc[1] - pc[1]);
        double along = upright ? Math.abs(qc[1] - pc[1]) : Math.abs(qc[0] - pc[0]);
        double length = upright ? pb.getHeight() : pb.getWidth();
        double w = rules.drawn(q.netId);
        if (along > 0.25 * length || across < 1e-6 || across >= r + rules.clearance(p.netId) + w / 2.0) {
          continue; // (not beside it in its row, or far enough for a via in line)
        }
        double from = upright ? qc[1] - mid[1] / mid[2] : qc[0] - mid[0] / mid[2];
        for (int sign = -1; sign <= 1; sign += 2) {
          if (Math.abs(from) > 0.25 * length && Math.signum(from) != sign) {
            continue; // (the inner end)
          }
          if (!done.add(q.padId + ":" + sign)) {
            continue;
          }
          double end = upright ? (sign > 0 ? qb.getMaxY() : qb.getMinY()) : (sign > 0 ? qb.getMaxX() : qb.getMinX());
          double far = end + sign * ROW_EXIT_VIAS * 2.0 * r;
          List<double[]> line =
              upright ? List.of(new double[] {qc[0], end}, new double[] {qc[0], far}) : List.of(new double[] {end, qc[1]}, new double[] {far, qc[1]});
          Geometry g = Geo.buffer(Geo.line(line), w / 2.0);
          for (int l = 0; l < board.layers.size(); l++) {
            if (q.on(l) && p.on(l)) {
              out.add(new Shape(g, q.netId, l));
            }
          }
        }
      }
    }
    return out;
  }

  /** The part a pad is a pin of, by its name ("U8-13": "U8"), or null. */
  private static String part(Pad p) {
    int dash = p.name == null ? -1 : p.name.lastIndexOf('-');
    return dash > 0 ? p.name.substring(0, dash) : null;
  }

  /**
   * The pads of plane nets no plane reaches, by itself or through copper of its net it touches (an
   * exposed pad's own holes, say).
   */
  public static List<Pad> lonely(Board board) {
    Map<Integer, List<Pad>> byNet = new TreeMap<>();
    for (Pad p : board.pads) {
      if (board.planeNets.contains(p.netId) && !p.isVia && p.terminal()) { // (a dog-bone is in its plane)
        byNet.computeIfAbsent(p.netId, k -> new ArrayList<>()).add(p);
      }
    }
    List<Pad> out = new ArrayList<>();
    for (List<Pad> pads : byNet.values()) {
      Set<Integer> reached = new LinkedHashSet<>();
      for (Pad p : pads) {
        if (covered(board, p)) {
          reached.add(p.padId);
        }
      }
      boolean grew = true;
      while (grew) {
        grew = false;
        for (Pad p : pads) {
          if (reached.contains(p.padId)) {
            continue;
          }
          for (Pad q : pads) {
            if (reached.contains(q.padId) && q.shape.intersects(p.shape) && (p.layers == null || q.layers == null || !disjoint(p.layers, q.layers))) {
              reached.add(p.padId);
              grew = true;
              break;
            }
          }
        }
      }
      for (Pad p : pads) {
        if (!reached.contains(p.padId)) {
          out.add(p);
        }
      }
    }
    return out;
  }

  private static boolean disjoint(Set<Integer> a, Set<Integer> b) {
    for (int x : a) {
      if (b.contains(x)) {
        return false;
      }
    }
    return true;
  }

  interface Legal {
    boolean test(double x, double y);
  }

  /** The via or stub put down for {@code pad}, as something in the way of another ({@link Diagnosis}). */
  private static Diagnosis.Blocker own(Pad pad) {
    return new Diagnosis.Blocker(
        Diagnosis.Kind.PLANE_VIA, pad == null ? -1 : pad.padId, pad == null ? -1 : pad.netId, pad == null ? "" : pad.name);
  }

  /**
   * The pads among {@code pads} that a via of radius {@code r} for {@code pad} keeps clear of
   * ({@link #OFF_PADS}): those of its net on one side of a board of {@code nlayers} layers within
   * reach, but for a pad more than three vias across. Such a pad is a part's thermal pad, which a
   * via in it is the way to join: often it has no other, the pins round it leaving no place beside
   * it, and it shares the via of the pin of its net next to it, which stands in its edge.
   */
  static List<Pad> others(List<Pad> pads, Pad pad, double r, int nlayers) {
    List<Pad> others = new ArrayList<>();
    for (Pad p : pads) {
      if (p != pad && p.netId == pad.netId && !p.isVia && p.boneOf < 0 && p.layers != null && p.layers.size() < nlayers
          && p.shape.getEnvelopeInternal().distance(pad.shape.getEnvelopeInternal()) <= REACH + 2 * r + GAP
          && new MinimumDiameter(p.shape).getLength() <= 6 * r) {
        others.add(p);
      }
    }
    return others;
  }

  /**
   * The nearest place beside {@code pad} a via of its net may stand, or null: the nearest that is
   * {@link #GAP} clear of all of {@code others} (the other pads of its net there, {@link
   * #OFF_PADS}), and only if there is none the nearest of all.
   */
  static double[] spot(Pad pad, double r, Legal legal, List<Pad> others) {
    List<double[]> tries = tries(pad, r);
    for (int round = others.isEmpty() ? 1 : 0; round < 2; round++) {
      for (double[] tr : tries) {
        if (!others.isEmpty()) {
          Point pt = Geo.point(tr[2], tr[3]);
          boolean clear = true;
          for (Pad p : others) {
            clear &= p.shape.distance(pt) >= r + GAP - 1e-9;
          }
          if (clear != (round == 0)) {
            continue;
          }
        }
        if (legal.test(tr[2], tr[3])) {
          return new double[] {tr[2], tr[3]};
        }
      }
    }
    return null;
  }

  /**
   * The middles between the balls of an area array within reach are places for a pad's via too,
   * besides those of {@link #tries}: one is taken where the rays have no place ({@code
   * -Dwe.planes.arraySites=false}: not). Under an array a via fits only there, and often within a
   * few hundredths of a millimetre of the middle: a 0.6 mm via between 0.5 mm balls at 1.0 mm has
   * 0.157 mm to each where 0.15 is asked, so the place is under 0.01 mm across, and a ray in steps
   * of {@link #STEP} does not come by it. (The mainboard, 2027-01-01: a capacitor of +1V0 under the
   * FPGA had "no place", with two free middles beside its pad, and was cut off from its plane in 7
   * of 40 variants.) Only for a pad without a place: a middle taken wherever it is nearer than the
   * rays' place was tried and is out: it puts vias into the ball field that need not be there
   * (ulx3s over its perturbed set: 71 connections open where 52 were).
   */
  static final boolean ARRAY_SITES = !"false".equals(System.getProperty("we.planes.arraySites"));

  /** The middles between the balls of every area array of the board, and one ring of them outside it. */
  static List<double[]> arraySites(Board board) {
    List<double[]> out = new ArrayList<>();
    for (Dogbone.Field f : Dogbone.fields(board)) {
      for (int i = f.imin() - 1; i <= f.imax(); i++) {
        for (int j = f.jmin() - 1; j <= f.jmax(); j++) {
          out.add(f.lat().point(i + 0.5, j + 0.5));
        }
      }
    }
    return out;
  }

  /**
   * The nearest of {@code sites} within {@link #REACH} of {@code pad} a via of its net may stand
   * at, or null; as {@link #spot}, first those {@link #GAP} clear of all of {@code others}.
   */
  static double[] siteSpot(Pad pad, double r, Legal legal, List<Pad> others, List<double[]> sites) {
    List<double[]> tries = new ArrayList<>(); // (gap, x, y)
    org.locationtech.jts.geom.Envelope box = pad.shape.getEnvelopeInternal();
    double far = REACH + r;
    for (double[] at : sites) {
      if (at[0] < box.getMinX() - far || at[0] > box.getMaxX() + far || at[1] < box.getMinY() - far || at[1] > box.getMaxY() + far) {
        continue;
      }
      double gap = pad.shape.distance(Geo.point(at[0], at[1])) - r;
      if (gap >= GAP - 1e-9 && gap <= REACH) {
        tries.add(new double[] {gap, at[0], at[1]});
      }
    }
    tries.sort(
        (a, b) -> {
          for (int i = 0; i < 3; i++) {
            int cmp = Double.compare(a[i], b[i]);
            if (cmp != 0) {
              return cmp;
            }
          }
          return 0;
        });
    for (int round = others.isEmpty() ? 1 : 0; round < 2; round++) {
      for (double[] tr : tries) {
        if (!others.isEmpty()) {
          Point pt = Geo.point(tr[1], tr[2]);
          boolean clear = true;
          for (Pad p : others) {
            clear &= p.shape.distance(pt) >= r + GAP - 1e-9;
          }
          if (clear != (round == 0)) {
            continue;
          }
        }
        if (legal.test(tr[1], tr[2])) {
          return new double[] {tr[1], tr[2]};
        }
      }
    }
    return null;
  }

  /**
   * On ({@code -Dwe.planes.inPad=false} off): a pad several times a via across that has no place for its via beside
   * it gets the via inside itself ({@link #inPadSpot}).
   */
  static final boolean IN_PAD = !"false".equals(System.getProperty("we.planes.inPad"));

  /** A pad is large enough for a via of its own inside it where its narrower side is more than this many via radii (as {@link #others}). */
  static final double IN_PAD_WIDE = 6.0;

  /**
   * A place inside {@code pad} for a via of its net, or null: the nearest to the pad's middle, along the rays of
   * {@link #tries}, at which the whole via lies in the pad, {@link #GAP} from its edge. For a part's thermal pad
   * with its pins all round it: beside it there is no place within reach, a trace cannot get to it between the
   * pins, and a via in it is how such a pad is joined to its plane. Not at the middle itself: the stub from there
   * to the via has a length.
   */
  static double[] inPadSpot(Pad pad, double r, Legal legal) {
    double[] c = pad.centre();
    Geometry inner = Geo.buffer(pad.shape, -(r + GAP));
    if (inner.isEmpty()) {
      return null;
    }
    List<double[]> tries = new ArrayList<>(); // (t, k, x, y)
    for (int k = 0; k < DIRECTIONS; k++) {
      double dx = Math.cos(2 * Math.PI * k / DIRECTIONS);
      double dy = Math.sin(2 * Math.PI * k / DIRECTIONS);
      for (double t = STEP; t < 20.0; t += STEP) {
        if (!inner.contains(Geo.point(c[0] + t * dx, c[1] + t * dy))) {
          break;
        }
        tries.add(new double[] {t, k, c[0] + t * dx, c[1] + t * dy});
      }
    }
    tries.sort(
        (a, b) -> {
          for (int i = 0; i < 4; i++) {
            int cmp = Double.compare(a[i], b[i]);
            if (cmp != 0) {
              return cmp;
            }
          }
          return 0;
        });
    for (double[] tr : tries) {
      if (legal.test(tr[2], tr[3])) {
        return new double[] {tr[2], tr[3]};
      }
    }
    return null;
  }

  /** The places beside {@code pad} a via is tried at, the nearest first: (gap, ray, x, y). */
  static List<double[]> tries(Pad pad, double r) {
    double[] c = pad.centre();
    double cx = c[0];
    double cy = c[1];
    List<double[]> tries = new ArrayList<>(); // (gap, k, x, y)
    for (int k = 0; k < DIRECTIONS; k++) {
      double dx = Math.cos(2 * Math.PI * k / DIRECTIONS);
      double dy = Math.sin(2 * Math.PI * k / DIRECTIONS);
      double t = 0.0;
      while (t < 20.0 && pad.shape.distance(Geo.point(cx + t * dx, cy + t * dy)) < r + GAP) { // out of the pad
        t += STEP / 2;
      }
      while (t < 20.0) {
        double gap = pad.shape.distance(Geo.point(cx + t * dx, cy + t * dy)) - r;
        if (gap > REACH) {
          break;
        }
        tries.add(new double[] {gap, k, cx + t * dx, cy + t * dy});
        t += STEP;
      }
    }
    tries.sort(
        (a, b) -> {
          for (int i = 0; i < 4; i++) {
            int cmp = Double.compare(a[i], b[i]);
            if (cmp != 0) {
              return cmp;
            }
          }
          return 0;
        });
    return tries;
  }
}
