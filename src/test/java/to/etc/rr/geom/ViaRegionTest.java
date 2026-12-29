package to.etc.rr.geom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.algorithm.locate.IndexedPointInAreaLocator;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.Location;
import org.locationtech.jts.index.strtree.STRtree;
import to.etc.rr.board.Board;
import to.etc.rr.board.Locals;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;
import to.etc.rr.io.Dsn;

/**
 * Where a net's via may stand by the local rules ({@link ViaRegion}), against the rules asked for a via at the point itself:
 * on a board with areas in which traces may be narrower and nearer, close round its copper.
 */
class ViaRegionTest {
  private record Item(Geometry shape, Locals.Side side, double asks) {}

  @Test
  void aViaStandsWhereTheRulesLetIt() throws Exception {
    Board board = Dsn.readDsn("boards-large/omnibone-mainboard.dsn").board;
    Rules rules = board.rules;
    assertTrue(rules.local());
    Map<List<?>, Integer> nets = new LinkedHashMap<>(); // one of each kind
    for (int n : new TreeSet<>(board.netNames.keySet())) {
      if (n >= 0) {
        nets.putIfAbsent(List.of(rules.viaDiameter(n), rules.clearance(n), rules.locals.viaSignature(n)), n);
      }
    }
    assertTrue(nets.size() > 2);
    int layer = 0;
    List<Item> items = new ArrayList<>();
    for (Pad p : board.padsOn(layer)) {
      items.add(new Item(p.shape, Rules.side(p.netId, p.isVia ? Locals.VIA : Locals.PAD, layer, rules.maskOf(p.shape, layer)), p.isVia ? rules.viaClearance(p) : p.clearance));
    }
    for (Obstacle o : board.obstaclesOn(layer)) {
      items.add(new Item(o.shape, Rules.side(o.netId, Locals.OTHER, layer, rules.maskOf(o.shape, layer)), o.clearance));
    }
    STRtree tree = new STRtree();
    items.forEach(i -> tree.insert(i.shape.getEnvelopeInternal(), i));
    tree.build();
    List<Locals.Area> areas = rules.locals.areas.stream().filter(a -> a.on(layer)).toList();
    int inside = 0;
    int refused = 0;
    for (int net : nets.values()) {
      double r = rules.viaDiameter(net) / 2.0;
      double grown = r / Math.cos(Math.PI / 16.0) + 0.01;
      IndexedPointInAreaLocator region = new IndexedPointInAreaLocator(ViaRegion.of(board, layer, net, r, grown, rules.viaClearance(net)));
      double own = rules.viaClearance(net) > 0 ? rules.viaClearance(net) + rules.margin : 0.0;
      Random random = new Random(net);
      for (int n = 0; n < 20000; n++) {
        // (close round an item, or along the edge of an area, where what is asked changes)
        Coordinate[] ring = (n % 2 == 0 ? items.get(random.nextInt(items.size())).shape : areas.get(random.nextInt(areas.size())).shape).getCoordinates();
        int k = random.nextInt(ring.length - 1);
        double f = random.nextDouble();
        double x = ring[k].x + f * (ring[k + 1].x - ring[k].x) + (random.nextDouble() - 0.5) * 1.5;
        double y = ring[k].y + f * (ring[k + 1].y - ring[k].y) + (random.nextDouble() - 0.5) * 1.5;
        Geometry p = Geo.point(x, y);
        double spare = board.outline.contains(p) ? p.distance(board.outline.getBoundary()) - r - rules.edgeClearanceOrDefault() : -1.0;
        long in = 0;
        long whole = 0;
        for (int a = 0; a < rules.locals.areas.size(); a++) {
          Locals.Area area = rules.locals.areas.get(a);
          if (area.on(layer) && area.shape.distance(p) <= r) {
            in |= 1L << a;
            whole |= area.shape.contains(p) && area.shape.getBoundary().distance(p) >= r ? 1L << a : 0L;
          }
        }
        Locals.Side via = Locals.Side.exact(net, Locals.VIA, layer, whole, in);
        Envelope box = new Envelope(x - 3, x + 3, y - 3, y + 3);
        for (Object o : tree.query(box)) {
          Item i = (Item) o;
          double need = Math.max(Math.max(own, i.asks > 0 ? i.asks + rules.margin : 0.0), rules.pair(via, i.side));
          spare = Math.min(spare, i.shape.distance(p) - r - need);
        }
        if (region.locate(new Coordinate(x, y)) == Location.INTERIOR) {
          inside++;
          assertTrue(spare > -1e-6, "a via of " + board.netNames.get(net) + " at " + x + ", " + y + " is " + -spare + " too near");
        } else if (spare > 0.1 * (grown + 0.2) + 0.01) { // (a corner is cut off, not round, and the via taken a little larger)
          refused++;
        }
      }
    }
    assertTrue(inside > 1000, "places for a via: " + inside);
    assertEquals(0, refused, "refused with room to spare");
  }
}
