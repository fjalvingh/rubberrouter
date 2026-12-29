package to.etc.rr.geom;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.prep.PreparedGeometry;
import org.locationtech.jts.geom.prep.PreparedGeometryFactory;
import org.locationtech.jts.operation.union.UnaryUnionOp;
import to.etc.rr.board.Board;
import to.etc.rr.board.Locals;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;

/**
 * Where local rules hold, the place on a layer for the middle of a via of one net, reckoned from the fixed copper itself.
 * The map's free space cannot say it there: the copper near an area whose rules let some traces be narrower, or nearer, is
 * grown for those ({@link Inflate#here}), and what the via's own net asks more is no one figure for the whole board. Each
 * item is grown by the via's radius and what the rules ask of the two, for a via that stands in the areas it stands in
 * there: a via is in an area if its copper meets it, as KiCad has it, so if its middle is within its radius of it.
 */
public final class ViaRegion {
  /** The most areas that may hold for one part of an item's surroundings and not for another; past them the most is asked. */
  private static final int MOST = 5;

  private final Rules rules;
  private final int layer;
  private final int net;
  private final double radius;
  private final double own;

  /** An area with the radius round it: where the middle of a via is that is in it. */
  private record Near(int bit, Geometry shape, PreparedGeometry quick, Envelope box) {}

  private final List<Near> areas = new ArrayList<>();

  private ViaRegion(Board board, int layer, int net, double radius, double own) {
    this.rules = board.rules;
    this.layer = layer;
    this.net = net;
    this.radius = radius;
    this.own = own;
    for (int k = 0; k < rules.locals.areas.size(); k++) {
      Locals.Area a = rules.locals.areas.get(k);
      if (a.on(layer)) {
        Geometry g = Geo.buffer(a.shape, radius);
        areas.add(new Near(k, g, PreparedGeometryFactory.prepare(g), g.getEnvelopeInternal()));
      }
    }
  }

  /**
   * The region for vias of {@code net}, {@code radius} the via's, {@code grown} what it is taken for (a polygon's corners
   * and a hair with it), {@code own} what it asks of its own beyond the clearance (0: nothing).
   */
  public static Geometry of(Board board, int layer, int net, double radius, double grown, double own) {
    ViaRegion v = new ViaRegion(board, layer, net, radius, own);
    List<Geometry> shut = new ArrayList<>();
    for (Pad p : board.padsOn(layer)) {
      v.shut(p.shape, p.netId, p.isVia ? Locals.VIA : Locals.PAD, p.isVia ? board.rules.viaClearance(p) : p.clearance, grown, shut);
    }
    for (Obstacle o : board.obstaclesOn(layer)) {
      v.shut(o.shape, o.netId, Locals.OTHER, o.clearance, grown, shut);
    }
    Geometry inside = Geo.buffer(board.outline, -(board.rules.edgeClearanceOrDefault() + grown));
    return shut.isEmpty() ? inside : Geo.difference(inside, UnaryUnionOp.union(shut));
  }

  /** Puts in {@code shut} where an item keeps the via's middle out. */
  private void shut(Geometry shape, int of, int kind, double asks, double grown, List<Geometry> shut) {
    Locals.Side item = Rules.side(of, kind, layer, rules.maskOf(shape, layer));
    double least = Math.max(asks > 0 ? asks + rules.margin : 0.0, own > 0 ? own + rules.margin : 0.0);
    double most = Math.max(least, rules.widestAny());
    Envelope box = new Envelope(shape.getEnvelopeInternal());
    box.expandBy(grown + most);
    long always = 0;
    List<Near> some = new ArrayList<>();
    Geometry round = null;
    for (Near a : areas) {
      if (!a.box.intersects(box)) {
        continue;
      }
      if (round == null) {
        round = Inflate.inflate(shape, grown + most);
      }
      if (a.quick.covers(round)) {
        always |= 1L << a.bit;
      } else if (a.quick.intersects(round)) {
        some.add(a);
      }
    }
    int n = some.size();
    if (n > MOST) {
      shut.add(Inflate.inflate(shape, grown + most));
      return;
    }
    double[] need = new double[1 << n];
    double least1 = Double.POSITIVE_INFINITY;
    Set<Double> kinds = new TreeSet<>();
    for (int k = 0; k < need.length; k++) {
      long in = always;
      for (int i = 0; i < n; i++) {
        in |= (k & 1 << i) != 0 ? 1L << some.get(i).bit : 0L;
      }
      // (whether the via lies in an area as a whole is not looked at: the more of the two)
      need[k] = Math.max(least, Math.max(rules.pair(Locals.Side.exact(net, Locals.VIA, layer, in, in), item), rules.pair(Locals.Side.exact(net, Locals.VIA, layer, 0L, in), item)));
      least1 = Math.min(least1, need[k]);
      kinds.add(need[k]);
    }
    shut.add(Inflate.inflate(shape, grown + least1)); // (whatever the via is in)
    for (double c : kinds) {
      if (c == least1) {
        continue;
      }
      // (what asks this much: in just these of the areas)
      Geometry all = Inflate.inflate(shape, grown + c);
      for (int k = 0; k < need.length; k++) {
        if (need[k] != c) {
          continue;
        }
        Geometry part = all;
        for (int i = 0; i < n && !part.isEmpty(); i++) {
          part = (k & 1 << i) != 0 ? Geo.intersection(part, some.get(i).shape) : Geo.difference(part, some.get(i).shape);
        }
        if (!part.isEmpty()) {
          shut.add(part);
        }
      }
    }
  }
}
