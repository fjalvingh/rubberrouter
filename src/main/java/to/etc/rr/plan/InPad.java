package to.etc.rr.plan;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.Polygon;
import to.etc.rr.board.Board;
import to.etc.rr.board.Component;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;

/**
 * A via inside a pad that no trace can leave on its own layer: the large pad in the middle of a part
 * (the exposed pad of a QFN), with the part's pins all round it.
 *
 * <p>The pins stand closer together than a trace and its clearances are wide, so the pad and the room
 * between it and the pins are a pocket. A trace from the pad ends there, and a via does not fit in
 * the pocket beside the pad. Every connection of the pad then stays open, whatever the routing does.
 * A designer joins such a pad by a via in the pad itself, and so does this, before the routing, as
 * {@link Dogbone} gives a ball its via: the via stands for the pad in its net's connections ({@link
 * Pad#boned}), joined to it by a stub that lies inside the pad, and is left off again when no trace
 * ends on it.
 *
 * <p>Only a pad of a routed net (a plane net's pad gets its via from {@link Fanout}), on one layer,
 * that holds the whole via and is either several times a via across or lies in the middle of its
 * part; and only where the pocket holds no other pad of its net, since a trace on the pad's layer
 * cannot end on a via that lies inside the pad.
 */
public final class InPad {
  /** On ({@code -Dwe.inPadVias=false} off). */
  static final boolean ON = !"false".equals(System.getProperty("we.inPadVias"));

  /** mm: how far round the pad the pocket is looked for; one that goes on beyond is no pocket. */
  static final double LOOK = 3.0;

  /** Pads a part has at least beside the one in its middle. */
  static final int RING = 4;

  private InPad() {}

  /**
   * The vias inside the closed-in pads of {@code board}. The board returned is a copy with them and
   * their stubs as pads, each pad that got one copied with {@link Pad#boned} set; the input is not
   * changed, and is returned as it is when there is none.
   */
  public static Dogbone.Result place(Board board) {
    Rules rules = board.rules;
    int nlayers = board.layers.size();
    if (!ON || nlayers < 2 || !(rules.viaDiameter > 0)) {
      return new Dogbone.Result(board, List.of(), "");
    }
    Set<Integer> routed = board.nets().keySet();
    double r = rules.viaDiameter / 2.0; // (the board's smallest, as a ball's)
    Map<Integer, Component> partOf = new HashMap<>();
    for (Component c : board.components) {
      for (int id : c.pads) {
        partOf.put(id, c);
      }
    }
    Map<Integer, Pad> byId = new HashMap<>();
    int nextId = 0;
    for (Pad p : board.pads) {
      byId.put(p.padId, p);
      nextId = Math.max(nextId, p.padId + 1);
    }
    List<Pad> wants = new ArrayList<>();
    for (Pad p : board.pads) {
      if (p.netId < 0 || !routed.contains(p.netId) || p.isVia || p.boneOf >= 0 || p.boned >= 0 || p.layers == null || p.layers.size() != 1) {
        continue;
      }
      double cap = new org.locationtech.jts.algorithm.MinimumDiameter(p.shape).getLength();
      if (Geo.buffer(p.shape, -(r + Fanout.GAP)).isEmpty() || !(cap > Fanout.IN_PAD_WIDE * r || middle(p, partOf.get(p.padId), byId))) {
        continue;
      }
      wants.add(p);
    }
    if (wants.isEmpty()) {
      return new Dogbone.Result(board, List.of(), "");
    }
    // (the largest first: of several pads of one net that lie on each other, the one that holds the others)
    wants.sort(Comparator.comparingDouble((Pad p) -> -p.shape.getArea()).thenComparingInt(p -> p.padId));

    boolean local = rules.local();
    double edge = rules.edgeClearanceOrDefault();
    Geometry inside = Room.viaCentres(board, r, edge);
    Geometry inEdge = Geo.buffer(board.outline, -edge);
    Geometry margin = null;
    if (!board.margin.isEmpty()) {
      List<Geometry> ms = new ArrayList<>();
      for (Geometry m : board.margin) {
        ms.add(Geo.buffer(m, edge));
      }
      margin = Geo.union(ms);
    }
    Room room = new Room(board);
    room.measure();
    for (int net : routed) {
      room.widest = Math.max(room.widest, room.keepOf(net));
    }

    List<Pad> pads = new ArrayList<>(board.pads);
    Map<Integer, Integer> index = new HashMap<>();
    for (int k = 0; k < pads.size(); k++) {
      index.put(pads.get(k).padId, k);
    }
    List<Dogbone.Bone> bones = new ArrayList<>();
    List<Pad> done = new ArrayList<>();
    List<String> said = new ArrayList<>();
    for (Pad want : wants) {
      int net = want.netId;
      int layer = want.layers.iterator().next();
      boolean covered = false;
      for (Pad d : done) { // (one via for pads that are one piece of copper)
        covered |= d.netId == net && d.on(layer) && d.shape.intersects(want.shape);
      }
      if (covered || !pocket(board, want, layer)) {
        continue;
      }
      double[] from = want.centre();
      double keep = rules.apart(net, rules.viaClearance);
      double half = (local ? rules.drawnIn(net, layer, rules.maskAt(from[0], from[1], layer)) : rules.drawn(net)) / 2.0;
      final Geometry marginF = margin;
      Geometry[] got = new Geometry[2];
      double[] at =
          Fanout.inPadSpot(
              want,
              r,
              (x, y) -> {
                Point pt = Geo.point(x, y);
                if (!inside.contains(pt)) {
                  return false;
                }
                Geometry disc = Pad.circlePolygon(x, y, r);
                if (marginF != null && disc.intersects(marginF)) {
                  return false;
                }
                for (int i = 0; i < nlayers; i++) {
                  if (!room.clear(disc, net, i, keep, true)) {
                    return false;
                  }
                }
                Geometry stub = Room.stub(rules, local, net, layer, List.of(from, new double[] {x, y}), half);
                if (Geo.polygons(stub).size() != 1 || !inEdge.contains(stub) || !room.clear(stub, net, layer, rules.clearance(net), false)) {
                  return false;
                }
                got[0] = stub;
                got[1] = disc;
                return true;
              });
      if (at == null) {
        continue;
      }
      List<Polygon> parts = Geo.polygons(got[0]);
      Pad ball = want.copy();
      Pad stub = new Pad(nextId++, net, parts.get(0), ball.name + "~", Set.of(layer));
      stub.boneOf = ball.padId;
      Pad via = Pad.circle(nextId++, at[0], at[1], r, net, "via" + (nextId - 1), null, true);
      via.boneOf = ball.padId;
      if (r != rules.viaDiameter(net) / 2.0) {
        via.drill = rules.viaDrill; // (not its class's)
      }
      via.clearance = rules.viaClearance(via);
      ball.boned = via.padId;
      pads.set(index.get(ball.padId), ball);
      pads.add(stub);
      pads.add(via);
      room.addTrack(got[0], net, layer);
      room.addVia(via);
      bones.add(new Dogbone.Bone(ball.padId, stub.padId, via.padId, net, layer, List.of(from, via.centre())));
      done.add(want);
      said.add(want.name);
    }
    if (bones.isEmpty()) {
      return new Dogbone.Result(board, List.of(), "");
    }
    Board out = board.shallowCopy();
    out.pads = pads;
    return new Dogbone.Result(
        out, bones, "a via inside " + String.join(", ", said) + " (no trace can leave " + (said.size() == 1 ? "it" : "them") + " between the part's pins)");
  }

  /** Whether {@code pad} lies in the middle of its part: its centre inside the box of the part's other pads. */
  static boolean middle(Pad pad, Component part, Map<Integer, Pad> byId) {
    if (part == null) {
      return false;
    }
    double minx = Double.POSITIVE_INFINITY;
    double miny = Double.POSITIVE_INFINITY;
    double maxx = Double.NEGATIVE_INFINITY;
    double maxy = Double.NEGATIVE_INFINITY;
    int others = 0;
    for (int id : part.pads) {
      Pad q = byId.get(id);
      if (q == null || q == pad || q.shape.intersects(pad.shape)) {
        continue; // (not the pad's own pieces)
      }
      double[] c = q.centre();
      minx = Math.min(minx, c[0]);
      miny = Math.min(miny, c[1]);
      maxx = Math.max(maxx, c[0]);
      maxy = Math.max(maxy, c[1]);
      others++;
    }
    double[] c = pad.centre();
    return others >= RING && c[0] > minx && c[0] < maxx && c[1] > miny && c[1] < maxy;
  }

  /**
   * Whether the room a trace of {@code pad}'s net has on {@code layer} from the pad is a pocket: the
   * part of the layer its middle line can reach from the pad, past the copper of other nets each
   * with the clearance and half the trace's width round it, ends within {@link #LOOK} of the pad,
   * and holds no other pad of the net (but those lying on this one).
   */
  static boolean pocket(Board board, Pad pad, int layer) {
    Rules rules = board.rules;
    int net = pad.netId;
    double[] c = pad.centre();
    double[] b = Geo.bounds(pad.shape);
    Polygon box = Geo.box(b[0] - LOOK, b[1] - LOOK, b[2] + LOOK, b[3] + LOOK);
    double half = Math.min(rules.drawn(net), rules.widthIn(net, layer, rules.maskAt(c[0], c[1], layer))) / 2.0;
    List<Geometry> walls = new ArrayList<>();
    for (Pad q : board.pads) {
      if (q.netId == net || !q.on(layer) || !q.shape.getEnvelopeInternal().intersects(box.getEnvelopeInternal())) {
        continue;
      }
      double need = (q.netId >= 0 ? rules.between(net, q.netId) : rules.clearance(net)) + half - to.etc.rr.geom.Exits.SLACK;
      walls.add(Geo.buffer(q.shape, need));
    }
    if (walls.isEmpty()) {
      return false;
    }
    // (the pad itself is copper of the net: a trace starts anywhere on it)
    Geometry free = Geo.union(List.of(Geo.difference(box, Geo.union(walls)), pad.shape));
    Point centre = Geo.point(c[0], c[1]);
    Polygon mine = null;
    for (Polygon p : Geo.polygons(free)) {
      if (p.intersects(centre)) {
        mine = p;
      }
    }
    if (mine == null) {
      return false;
    }
    if (mine.getExteriorRing().intersects(box.getExteriorRing())) {
      return false; // (it goes on beyond)
    }
    for (Pad q : board.pads) {
      if (q != pad && q.netId == net && q.on(layer) && !q.shape.intersects(pad.shape) && mine.intersects(q.shape)) {
        return false;
      }
    }
    return true;
  }
}
