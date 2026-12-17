package to.etc.rr.plan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.locationtech.jts.geom.Polygon;
import to.etc.rr.board.Board;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;

/**
 * The balls of area arrays that the pairs laid first shut in ({@code PairsFirst}, {@code
 * -Dwe.pairs.leaveWays}): those that have a way out ({@link Breakout}) or a dog-bone ({@link Dogbone})
 * on the board without the pairs, and neither with the pairs kept on it.
 */
public final class WaysLeft {
  private WaysLeft() {}

  /** A ball's way on the board without the pairs: the ball's name and the way's copper (a stub, and a dog-bone's via). */
  public record Way(String ball, List<Polygon> stub, int layer, Polygon via) {
    /** The way as copper of no net, which the pairs go round: the stub on its layer, the via on every layer. */
    public List<Obstacle> kept() {
      List<Obstacle> out = new ArrayList<>();
      for (Polygon p : stub) {
        out.add(new Obstacle(p, -1, Set.of(layer)));
      }
      if (via != null) {
        out.add(new Obstacle(via, -1, null));
      }
      for (Obstacle o : out) {
        o.copper = true;
      }
      return out;
    }
  }

  /** One board's ways: what {@link Breakout#place} and {@link Dogbone#place} give, as the router asks them. */
  private static List<Dogbone.Result> ways(Board board, Options options) {
    boolean bones = options.dogbone && options.vias;
    List<Dogbone.Result> out = new ArrayList<>();
    if (options.breakout) {
      Dogbone.Result r = Breakout.place(board, bones ? options.dogboneDepth : Integer.MAX_VALUE);
      out.add(r);
      board = r.board();
    }
    if (bones) {
      out.add(Dogbone.place(board, options.dogboneDepth));
    }
    return out;
  }

  /**
   * The ways on {@code without} of the balls that have none on {@code with} (the same board with the
   * pairs kept on it), in the order they are laid; none of the nets {@code not} (the pairs').
   */
  public static List<Way> shut(Board without, Board with, Options options, Set<Integer> not) {
    Set<Integer> have = new HashSet<>();
    for (Dogbone.Result r : ways(with, options)) {
      for (Dogbone.Bone b : r.bones()) {
        have.add(b.ball());
      }
    }
    List<Way> out = new ArrayList<>();
    for (Dogbone.Result r : ways(without, options)) {
      Map<Integer, Pad> byId = new HashMap<>();
      for (Pad p : r.board().pads) {
        byId.put(p.padId, p);
      }
      for (Dogbone.Bone b : r.bones()) {
        if (have.contains(b.ball()) || not.contains(b.net())) {
          continue;
        }
        Pad via = byId.get(b.via());
        out.add(
            new Way(
                byId.get(b.ball()).name,
                List.of(byId.get(b.stub()).shape),
                b.layer(),
                via != null && via.isVia ? via.shape : null));
      }
    }
    return out;
  }

  /** mm: how far past its pad's copper a pad's place for a via is looked for ({@link #shutPads}). */
  static final double REACH = 2.0;

  /** The ways a straight stub may leave a pad: so many, evenly round it. */
  static final int BEARINGS = 16;

  /**
   * The pads of no area array that the laid pairs shut in ({@code -Dwe.pairs.leavePads}): each pad on
   * one layer, of a routed net, that has a place for a via at the end of a straight stub on {@code
   * without}, within {@link #REACH} of it, and none on {@code with} (a pair's trace along a row of
   * pins leaves the pins behind it none: Glasgow's U7, 2026-12-17). Their places on {@code without},
   * each clear of those before it; a pad whose place there is taken by another's is left out.
   */
  public static List<Way> shutPads(Board without, Board with, Set<Integer> not) {
    Set<Integer> balls = new HashSet<>();
    for (Dogbone.Field f : Dogbone.fields(without)) {
      balls.addAll(f.comp().pads);
    }
    Map<Integer, double[]> middle = new HashMap<>(); // (pad -> the middle of its part)
    Map<Integer, Pad> byId = new HashMap<>();
    for (Pad p : without.pads) {
      byId.put(p.padId, p);
    }
    for (to.etc.rr.board.Component c : without.components) {
      double x = 0.0;
      double y = 0.0;
      int n = 0;
      for (int id : c.pads) {
        Pad p = byId.get(id);
        if (p != null) {
          x += p.centre()[0];
          y += p.centre()[1];
          n++;
        }
      }
      for (int id : c.pads) {
        middle.put(id, new double[] {x / Math.max(n, 1), y / Math.max(n, 1)});
      }
    }
    Set<Integer> routed = without.nets().keySet();
    Room free = room(without, routed);
    Room left = room(with, routed);
    Map<Double, org.locationtech.jts.geom.Geometry> kept = new HashMap<>();
    java.util.function.DoubleFunction<org.locationtech.jts.geom.Geometry> centres =
        r -> kept.computeIfAbsent(r, k -> Room.viaCentres(without, k, without.rules.edgeClearanceOrDefault()));
    List<Way> out = new ArrayList<>();
    for (Pad p : without.pads) {
      if (p.netId < 0
          || p.isVia
          || p.boneOf >= 0
          || p.layers == null
          || p.layers.size() != 1
          || balls.contains(p.padId)
          || not.contains(p.netId)
          || without.planeNets.contains(p.netId)
          || !routed.contains(p.netId)) {
        continue;
      }
      if (place(with, left, centres, p, middle.get(p.padId)) != null) {
        continue;
      }
      Way w = place(without, free, centres, p, middle.get(p.padId));
      if (w != null) {
        out.add(w);
        for (Polygon g : w.stub()) {
          free.addTrack(g, p.netId, w.layer());
        }
        double[] at = {w.via().getCentroid().getX(), w.via().getCentroid().getY()};
        free.addVia(Pad.circle(-1, at[0], at[1], without.rules.viaDiameter(p.netId) / 2.0, p.netId, "", null, true));
      }
    }
    return out;
  }

  private static Room room(Board board, Set<Integer> routed) {
    Room room = new Room(board);
    room.measure();
    for (int net : routed) {
      room.widest = Math.max(room.widest, room.keepOf(net));
    }
    return room;
  }

  /**
   * The nearest place for a via at the end of a straight stub from {@code p}, its copper off the
   * pad's by the clearance; of places as near the one that leads most away from the part's middle.
   */
  private static Way place(
      Board board, Room room, java.util.function.DoubleFunction<org.locationtech.jts.geom.Geometry> centres, Pad p, double[] middle) {
    int layer = p.layers.iterator().next();
    int net = p.netId;
    double[] c = p.centre();
    double r = board.rules.viaDiameter(net) / 2.0;
    boolean local = board.rules.local();
    double half = (local ? board.rules.drawnIn(net, layer, board.rules.maskAt(c[0], c[1], layer)) : board.rules.drawn(net)) / 2.0;
    double away = middle == null ? 0.0 : Math.atan2(c[1] - middle[1], c[0] - middle[0]);
    double size = p.shape.getEnvelopeInternal().getDiameter();
    org.locationtech.jts.geom.Geometry in = centres.apply(r);
    Way best = null;
    double nearest = Double.POSITIVE_INFINITY;
    for (int k = 0; k < BEARINGS; k++) { // (away from the middle first, then to either side of that)
      double turn = (k + 1) / 2 * (k % 2 == 0 ? 1 : -1) * 2.0 * Math.PI / BEARINGS;
      double start = Math.round(away / (Math.PI / 2.0)) * (Math.PI / 2.0); // (square to the board)
      double ux = Math.cos(start + turn);
      double uy = Math.sin(start + turn);
      for (double d = r; d <= size + REACH + r; d += 0.1) {
        double[] at = {c[0] + d * ux, c[1] + d * uy};
        Polygon via = Pad.circlePolygon(at[0], at[1], r);
        double off = via.distance(p.shape);
        if (off < board.rules.clearance(net)) {
          continue;
        }
        if (off >= Math.min(nearest - 1e-9, REACH)) {
          break;
        }
        if (!in.contains(to.etc.rr.geom.Geo.point(at[0], at[1]))) {
          continue; // (the board's edge, or an area that takes no via)
        }
        org.locationtech.jts.geom.Geometry stub = Room.stub(board.rules, local, net, layer, List.of(c, at), half);
        if (!room.clear(stub, net, layer, board.rules.clearance(net), false)) {
          break; // (nor any place farther on this line)
        }
        boolean fits = true;
        for (int l = 0; l < board.layers.size() && fits; l++) {
          fits = room.clear(via, net, l, room.keepOf(net), true);
        }
        if (fits) {
          best = new Way(p.name, to.etc.rr.geom.Geo.polygons(stub), layer, via);
          nearest = off;
          break;
        }
      }
    }
    return best;
  }
}
