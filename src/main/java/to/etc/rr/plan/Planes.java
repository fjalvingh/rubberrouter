package to.etc.rr.plan;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.geom.prep.PreparedGeometry;
import org.locationtech.jts.geom.prep.PreparedGeometryFactory;
import org.locationtech.jts.index.strtree.STRtree;
import to.etc.rr.board.Board;
import to.etc.rr.board.Locals;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pour;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;

/**
 * T24, the count: what the routing leaves of each plane net, as the CAD tool will find it.
 *
 * <p>The router takes a pad of a plane net as joined once it has its via or lies in the pour. The
 * CAD tool fills each pour afterwards, round everything of other nets, and what the traces and
 * vias cut the fill into may be pieces that join nothing: a pad with its via in a piece of copper
 * that reaches no other pad is open. This counts it the CAD tool's way, from the board as given
 * (every pour of the net, also the floods the routing does not count on) and the copper as routed:
 *
 * <ul>
 *   <li>a pour's fill on a layer is its outline, inside the board's edge clearance, less every
 *       item of another net there grown by the clearance the zone or the two nets keep, and less
 *       what is narrower than the zone's least width;
 *   <li>a pad the zone joins through a thermal relief has a gap round it, and a spoke across the
 *       gap wherever the spoke's far end lands in the fill and no other net's copper cuts it;
 *   <li>a piece of fill joins the pads, vias and traces of its net that touch it; a through pad
 *       or a via joins what it touches on every layer; a trace joins what it touches on its own;
 *   <li>the net's pads then fall into groups, and all but one of them are open.
 * </ul>
 *
 * The zone's settings come with the pour where the board's own file gives them ({@code
 * Pour.Fill}, from {@code io.Kicad}); without, the nets' clearance, the smallest trace as the least
 * width, and every pad joined solid. An estimate all the same: the CAD tool's fill has details
 * this does not follow (hatching, islands it removes, spokes at other angles). It changes nothing
 * of the routing.
 */
public final class Planes {
  private Planes() {}

  /** Debug ({@code -Dwe.planes.debug=NET}): each piece of that net's fill, with its area and bounds. */
  static final String DEBUG = System.getProperty("we.planes.debug");

  /**
   * T114: an area that keeps a fill out is left empty in every count ({@code
   * -Dwe.planes.keptOut=false}: only in the strict one, as before). With fill in such an area the
   * count called pieces joined that the CAD tool fills apart, and nothing was done for the pads
   * cut off.
   */
  static final boolean KEPT_OUT = !"false".equals(System.getProperty("we.planes.keptOut"));

  /**
   * One plane net: its pads, the groups they fall into, the size of the largest group, how many
   * pads are a group of their own, per layer with a pour of it the pieces its fill is in, and the
   * pads (ids) of every group but the largest, the smallest groups first. {@code groupOf}: for
   * every pad and via of the net on the board as routed (the router's own too), the group it is
   * in, as a number that says no more than which are together.
   */
  public record Count(
      int net,
      String name,
      int pads,
      int groups,
      int largest,
      int alone,
      Map<Integer, Integer> pieces,
      List<List<Integer>> cut,
      Map<Integer, Integer> groupOf) {
    /** The connections the CAD tool will count open for this net. */
    public int open() {
      return Math.max(0, groups - 1);
    }
  }

  /** A piece of copper; {@code own}: what it asks of foreign copper beyond the rule ({@link Rules#apart}). */
  private record Item(Geometry shape, int net, int kind, double own) {}

  /**
   * The count for every plane net of {@code work} that has a pour in {@code given}. {@code given}:
   * the board as read (its pours, its pads); {@code work}: the board as routed, with the router's
   * own vias and stubs; the wires as drawn.
   */
  public static List<Count> count(
      Board given,
      Board work,
      Map<Integer, List<double[]>> lines,
      Map<Integer, Integer> wireNet,
      Map<Integer, Integer> wireLayer,
      Map<Integer, Double> wireCap) {
    return count(given, work, lines, wireNet, wireLayer, wireCap, null);
  }

  /** The same, of the nets in {@code only} that have a pour, planes or routed ones (null: every plane net), the traces as wide as they are drawn at each place. */
  public static List<Count> count(
      Board given,
      Board work,
      Map<Integer, List<double[]>> lines,
      Map<Integer, Integer> wireNet,
      Map<Integer, Integer> wireLayer,
      Map<Integer, Double> wireCap,
      java.util.Set<Integer> only) {
    return count(given, work, lines, wireNet, wireLayer, wireCap, only, null);
  }

  /**
   * T38: a pad the fill joins through spokes that the CAD tool will find short of them on {@code
   * layer}: it counts {@code spokes} (at least one: a pad with none it does not count), fewer than
   * {@link #LEAST_SPOKES}. {@code fill}: the fill of its net on that layer as estimated, the
   * spokes in it; {@code how}: the zone's settings.
   */
  public record Starved(Pad pad, int layer, int spokes, Pour.Fill how, PreparedGeometry fill) {}

  /** T38: the least area (mm^2) of a piece of fill for a trace to end in it. */
  static final double FIRM = 1.0;

  /** T38: how far a spoke goes into its pad (mm). */
  static final double INTO_PAD = 0.01;

  /** The spokes the CAD tool asks of a pad joined through them, unless a rule says otherwise (KiCad's default). */
  public static final int LEAST_SPOKES = 2;

  /**
   * T38: the pads of every poured net that the CAD tool will find short of spokes ({@link
   * Starved}), counted its way: a spoke is laid where its end lands in the fill or in another
   * pad's spoke (a row of pads closer than their gaps is joined spoke to spoke); a round pad's
   * spokes go at 45 degrees; and a piece of trace of the net with one end in the pad and the other
   * in the fill counts as a spoke more. The lines as {@link #count}.
   */
  public static List<Starved> starved(
      Board given,
      Board work,
      Map<Integer, List<double[]>> lines,
      Map<Integer, Integer> wireNet,
      Map<Integer, Integer> wireLayer,
      Map<Integer, Double> wireCap) {
    java.util.Set<Integer> poured = new java.util.HashSet<>();
    for (Pour p : given.pours) {
      poured.add(p.net());
    }
    Spokes sink = new Spokes();
    count(given, work, lines, wireNet, wireLayer, wireCap, poured, sink);
    List<Starved> out = new ArrayList<>();
    for (var e : sink.counted.entrySet()) {
      Pad p = sink.pads.get(e.getKey());
      for (var l : e.getValue().entrySet()) {
        int n = l.getValue();
        if (n >= 1 && n < LEAST_SPOKES) {
          long key = ((long) p.netId << 8) | l.getKey();
          List<Geometry> firm = sink.fills.getOrDefault(key, List.of());
          out.add(new Starved(p, l.getKey(), n, sink.how.get(key), PreparedGeometryFactory.prepare(firm.isEmpty() ? Geo.point(0, 0).getFactory().createPolygon() : Geo.union(firm))));
        }
      }
    }
    return out;
  }

  /**
   * The count of the nets {@code only} by the stricter estimate of the fill, the one {@link #starved}
   * is made with: what a pad and a via's hole ask of their own, the areas that keep a fill out, and the
   * spokes laid the CAD tool's way. To compare a routing with itself after a change (the lines as
   * {@link #count}).
   */
  public static List<Count> strict(
      Board given,
      Board work,
      Map<Integer, List<double[]>> lines,
      Map<Integer, Integer> wireNet,
      Map<Integer, Integer> wireLayer,
      Map<Integer, Double> wireCap,
      java.util.Set<Integer> only) {
    return count(given, work, lines, wireNet, wireLayer, wireCap, only, new Spokes());
  }

  /** What {@link #starved} gathers while the fills are made: the spokes by pad and layer, the fills by net and layer. */
  private static final class Spokes {
    final Map<Integer, Map<Integer, Integer>> counted = new LinkedHashMap<>();
    final Map<Integer, Pad> pads = new LinkedHashMap<>();
    final Map<Long, List<Geometry>> fills = new LinkedHashMap<>();
    final Map<Long, Pour.Fill> how = new LinkedHashMap<>();
  }

  private static List<Count> count(
      Board given,
      Board work,
      Map<Integer, List<double[]>> lines,
      Map<Integer, Integer> wireNet,
      Map<Integer, Integer> wireLayer,
      Map<Integer, Double> wireCap,
      java.util.Set<Integer> only,
      Spokes sink) {
    List<Count> out = new ArrayList<>();
    Map<Integer, Map<Integer, List<Pour>>> pours = new TreeMap<>(); // net -> layer -> its pours
    for (Pour p : given.pours) {
      if (only == null ? work.planeNets.contains(p.net()) : only.contains(p.net())) {
        pours.computeIfAbsent(p.net(), k -> new TreeMap<>()).computeIfAbsent(p.layer(), k -> new ArrayList<>()).add(p);
      }
    }
    if (pours.isEmpty()) {
      return out;
    }
    if (sink == null) {
      // (a pour round a single pad joins nothing by itself, but it is filled all the same: with a via in
      // it, that pad is joined to the plane)
      for (Pour p : given.loosePours) {
        Map<Integer, List<Pour>> of = pours.get(p.net());
        if (of != null) {
          of.computeIfAbsent(p.layer(), k -> new ArrayList<>()).add(p);
        }
      }
    }
    Rules rules = work.rules;
    java.util.Set<Integer> givenPads = new java.util.HashSet<>();
    for (Pad p : given.pads) {
      givenPads.add(p.padId);
    }
    Map<Obstacle, Integer> keptVias = new java.util.IdentityHashMap<>();
    for (Obstacle o : work.obstacles) {
      if (o.wired && o.layers == null) {
        keptVias.put(o, keptVias.size());
      }
    }
    Geometry inside = Geo.buffer(given.outline, -Math.max(0.0, rules.edgeClearanceOrDefault() - rules.margin));
    // the copper of each layer, by net: pads and vias, fixed copper, the traces
    Map<Integer, List<Item>> copper = new LinkedHashMap<>();
    Map<Integer, STRtree> trees = new LinkedHashMap<>();
    Map<Integer, List<int[]>> wiresOn = new LinkedHashMap<>(); // layer -> {wire, net}
    for (int layer = 0; layer < work.layers.size(); layer++) {
      List<Item> items = new ArrayList<>();
      for (Pad p : work.padsOn(layer)) {
        // (T38: what a via's hole asks beyond its ring, as the CAD tool's fill keeps it)
        double own = sink == null ? 0.0 : p.isVia ? Math.max(p.clearance, rules.viaClearance(p)) : p.clearance;
        items.add(new Item(p.shape, p.netId, p.isVia ? Locals.VIA : Locals.PAD, own));
      }
      for (Obstacle o : work.obstaclesOn(layer)) {
        // (a keepout is no copper: it holds traces and vias off, and a fill only if its rule area
        // says so, which the input does not tell)
        if (o.netId >= 0 || o.copper) {
          items.add(new Item(o.shape, o.netId, Locals.OTHER, sink == null ? 0.0 : o.clearance));
        }
      }
      copper.put(layer, items);
      wiresOn.put(layer, new ArrayList<>());
    }
    Map<Integer, Geometry> stroke = new LinkedHashMap<>();
    for (var e : lines.entrySet()) {
      int w = e.getKey();
      Integer layer = wireLayer.get(w);
      if (e.getValue().size() < 2 || layer == null || !copper.containsKey(layer)) {
        continue;
      }
      int net = wireNet.getOrDefault(w, -1);
      double width = Math.min(rules.width(net), wireCap.getOrDefault(w, Double.POSITIVE_INFINITY));
      Geometry s =
          only == null || !rules.local()
              ? Geo.buffer(Geo.line(e.getValue()), width / 2.0, 4)
              : drawn(rules, e.getValue(), net, layer, wireCap.getOrDefault(w, Double.POSITIVE_INFINITY));
      stroke.put(w, s);
      copper.get(layer).add(new Item(s, net, Locals.TRACK, 0.0));
      wiresOn.get(layer).add(new int[] {w, net});
    }
    for (var e : copper.entrySet()) {
      STRtree tree = new STRtree();
      List<Item> items = e.getValue();
      for (int i = 0; i < items.size(); i++) {
        tree.insert(items.get(i).shape().getEnvelopeInternal(), i);
      }
      trees.put(e.getKey(), tree);
    }

    for (var byNet : pours.entrySet()) {
      int net = byNet.getKey();
      // nodes: the net's pads and vias (by pad id), its fixed copper and traces, the fill's pieces
      Map<Object, Integer> node = new LinkedHashMap<>();
      List<Integer> parent = new ArrayList<>();
      java.util.function.Function<Object, Integer> id =
          key ->
              node.computeIfAbsent(
                  key,
                  k -> {
                    parent.add(parent.size());
                    return parent.size() - 1;
                  });
      Map<Integer, Integer> pieces = new TreeMap<>();
      for (int layer = 0; layer < work.layers.size(); layer++) {
        // the net's own copper on this layer, each with the node it is
        List<Geometry> own = new ArrayList<>();
        List<Integer> ownNode = new ArrayList<>();
        for (Pad p : work.padsOn(layer)) {
          if (p.netId == net) {
            own.add(p.shape);
            ownNode.add(id.apply("pad" + p.padId));
          }
        }
        int k = 0;
        for (Obstacle o : work.obstaclesOn(layer)) {
          if (o.netId == net) {
            own.add(o.shape);
            // (a via kept on the board is one piece of copper on all its layers)
            Integer via = o.wired && o.layers == null ? keptVias.get(o) : null;
            ownNode.add(id.apply(via != null ? "kept" + via : "fixed" + layer + "/" + k));
          }
          k++;
        }
        for (int[] w : wiresOn.get(layer)) {
          if (w[1] == net) {
            own.add(stroke.get(w[0]));
            ownNode.add(id.apply("wire" + w[0]));
          }
        }
        STRtree ownTree = new STRtree();
        for (int i = 0; i < own.size(); i++) {
          ownTree.insert(own.get(i).getEnvelopeInternal(), i);
        }
        // own copper that touches is one
        for (int i = 0; i < own.size(); i++) {
          for (Object j : ownTree.query(own.get(i).getEnvelopeInternal())) {
            int other = (Integer) j;
            if (other > i && own.get(i).intersects(own.get(other))) {
              join(parent, ownNode.get(i), ownNode.get(other));
              if (DEBUG != null && DEBUG.equals(given.netNames.get(net))) {
                String[] what = {"?", "?"};
                for (var e : node.entrySet()) {
                  if (e.getValue().equals(ownNode.get(i))) {
                    what[0] = String.valueOf(e.getKey());
                  }
                  if (e.getValue().equals(ownNode.get(other))) {
                    what[1] = String.valueOf(e.getKey());
                  }
                }
                double[] c = Geo.centroid(own.get(i));
                double[] d = Geo.centroid(own.get(other));
                System.err.printf(
                    "planes-debug own layer %d: %s at %.2f,%.2f touches %s at %.2f,%.2f%n",
                    layer, what[0], c[0], c[1], what[1], d[0], d[1]);
              }
            }
          }
        }
        List<Pour> here = byNet.getValue().get(layer);
        if (here == null) {
          continue;
        }
        // the pads of the board itself, which a fill may join through spokes (a via, a stub or a
        // trace is joined solid)
        List<Pad> real = new ArrayList<>();
        for (Pad p : work.padsOn(layer)) {
          if (p.netId == net && !p.isVia && givenPads.contains(p.padId)) {
            real.add(p);
          }
        }
        int n = 0;
        List<Geometry> made = new ArrayList<>();
        List<Integer> madeNode = new ArrayList<>();
        for (Pour pour : here) {
          Pour.Fill how = pour.fill();
          double least = how != null && how.least() > 0 ? how.least() : rules.baseWidth();
          double zone = how != null ? how.clearance() : 0.0;
          Geometry region = Geo.intersection(pour.outline(), inside);
          if (sink != null || KEPT_OUT) {
            // (T38, T114: where a rule area keeps the fill out; the CAD tool leaves it empty)
            List<Geometry> kept = new ArrayList<>();
            for (Pour no : work.noFill) {
              if (no.layer() == layer && no.outline().intersects(region)) {
                kept.add(no.outline());
              }
            }
            if (!kept.isEmpty()) {
              region = Geo.difference(region, Geo.union(kept));
            }
          }
          if (region.isEmpty()) {
            continue;
          }
          Envelope box = region.getEnvelopeInternal();
          box.expandBy(Math.max(rules.widestClearance(), zone) + 1.0);
          List<Geometry> foreign = new ArrayList<>();
          List<Item> items = copper.get(layer);
          Locals.Side mine =
              rules.local() ? Rules.side(net, Locals.OTHER, layer, rules.maskOf(pour.outline(), layer)) : null;
          for (Object i : trees.get(layer).query(box)) {
            Item it = items.get((Integer) i);
            if (it.net() == net) {
              continue;
            }
            // (the zone's own clearance or the two classes', the larger; a rule of the board's own
            // for the two goes before either)
            double keep = Math.max(zone, Math.max(rules.clearance(net), rules.clearance(it.net())) - rules.margin);
            if (mine != null) {
              double ruled = rules.ruled(mine, Rules.side(it.net(), it.kind(), layer, rules.maskOf(it.shape(), layer)));
              if (!Double.isNaN(ruled)) {
                keep = ruled - rules.margin;
              }
            }
            if (it.own() > keep) {
              keep = it.own();
            }
            foreign.add(Geo.buffer(it.shape(), keep, 4));
          }
          Geometry holes = foreign.isEmpty() ? null : Geo.union(foreign);
          Geometry fill = holes == null ? region : Geo.difference(region, holes);
          // the pads joined through spokes, or not at all: the fill keeps a gap round each
          List<Pad> spoked = new ArrayList<>();
          List<Geometry> gaps = new ArrayList<>();
          if (how != null) {
            for (Pad p : real) {
              boolean through = p.layers == null || p.layers.size() > 1;
              Pour.Join join = p.join != null ? p.join : how.join(); // (the pad's own goes before the zone's)
              if (join == Pour.Join.SOLID || (join == Pour.Join.SPOKES_THROUGH && !through)) {
                continue;
              }
              if (!p.shape.intersects(region)) {
                continue;
              }
              boolean none = join == Pour.Join.NONE;
              gaps.add(Geo.buffer(p.shape, none ? Math.max(zone, rules.clearance(net) - rules.margin) : how.gap(), 4));
              if (!none && how.gap() > 0 && how.spoke() > 0) {
                spoked.add(p);
              }
            }
          }
          if (!gaps.isEmpty()) {
            fill = Geo.difference(fill, Geo.union(gaps));
          }
          // (what is narrower than the least width is no copper)
          fill = Geo.buffer(Geo.buffer(fill, -least / 2.0, 4), least / 2.0, 4);
          Map<Pad, List<Geometry>> landed = new LinkedHashMap<>(); // (T38: each pad's spokes laid, by the point at their end)
          if (!spoked.isEmpty()) {
            // a spoke is laid where its far end lands in the fill; another net's copper across it
            // still cuts it
            PreparedGeometry reached = PreparedGeometryFactory.prepare(fill);
            List<Geometry> spokes = new ArrayList<>();
            if (sink == null) {
              for (Pad p : spoked) {
                spokes.addAll(spokes(p, how, reached));
              }
            } else {
              // (T38, the CAD tool's way: a spoke whose end is in another pad's spoke is laid too)
              Map<Pad, List<Geometry[]>> all = new LinkedHashMap<>();
              STRtree tree = new STRtree();
              for (Pad p : spoked) {
                List<Geometry[]> c = candidates(p, how);
                all.put(p, c);
                for (Geometry[] g : c) {
                  tree.insert(g[0].getEnvelopeInternal(), g[0]);
                }
              }
              for (Pad p : spoked) {
                List<Geometry> ends = new ArrayList<>();
                // (a spoke's copper goes only a little way into its pad, as the CAD tool's: two
                // spokes of a pad are not one piece of fill through it)
                Geometry within = Geo.buffer(p.shape, -INTO_PAD, 4);
                for (Geometry[] g : all.get(p)) {
                  boolean in = reached.contains(g[1]);
                  for (Object o : in ? List.of() : tree.query(g[1].getEnvelopeInternal())) {
                    if (o != g[0] && ((Geometry) o).contains(g[1])) {
                      in = true;
                      break;
                    }
                  }
                  if (in) {
                    spokes.add(Geo.difference(g[0], within));
                    ends.add(g[2]);
                  }
                }
                sink.pads.put(p.padId, p);
                landed.put(p, ends);
              }
            }
            if (!spokes.isEmpty()) {
              spokes.add(fill);
              fill = Geo.union(spokes);
              if (holes != null) {
                fill = Geo.difference(fill, holes);
              }
              fill = Geo.buffer(Geo.buffer(fill, -least / 2.0, 4), least / 2.0, 4);
            }
          }
          Map<Pad, Integer> tracksOf = new LinkedHashMap<>();
          List<Polygon> kept = new ArrayList<>();
          List<Integer> keptTouches = new ArrayList<>();
          if (sink != null) {
            long key = ((long) net << 8) | layer;
            if (how != null) {
              sink.how.put(key, how);
            }
            if (!spoked.isEmpty()) {
              // (a piece of trace of the net from the pad into the fill is a spoke more to the CAD
              // tool: from inside the pad grown by half the gap, as it measures)
              PreparedGeometry in = PreparedGeometryFactory.prepare(fill);
              for (Pad p : spoked) {
                Geometry ring = Geo.buffer(p.shape, how.gap() / 2.0, 4);
                int more = 0;
                for (int[] w : wiresOn.get(layer)) {
                  List<double[]> pts = w[1] == net ? lines.get(w[0]) : List.of();
                  for (int i = 0; i + 1 < pts.size(); i++) {
                    Geometry a = Geo.point(pts.get(i)[0], pts.get(i)[1]);
                    Geometry b = Geo.point(pts.get(i + 1)[0], pts.get(i + 1)[1]);
                    if ((ring.covers(a) && in.covers(b)) || (ring.covers(b) && in.covers(a))) {
                      more++;
                    }
                  }
                }
                tracksOf.put(p, more);
              }
            }
          }
          for (Polygon piece : Geo.polygons(fill)) {
            if (piece.getArea() < least * least / 4.0) {
              continue;
            }
            int me = id.apply("piece" + layer + "/" + n++);
            if (DEBUG != null && DEBUG.equals(given.netNames.get(net))) {
              Envelope at = piece.getEnvelopeInternal();
              System.err.printf(
                  "planes-debug %s layer %d piece %d: area %.3f, x %.2f..%.2f y %.2f..%.2f%n",
                  DEBUG, layer, n - 1, piece.getArea(), at.getMinX(), at.getMaxX(), at.getMinY(), at.getMaxY());
            }
            PreparedGeometry prep = PreparedGeometryFactory.prepare(piece);
            int touches = 0;
            for (Object j : ownTree.query(piece.getEnvelopeInternal())) {
              int i = (Integer) j;
              if (prep.intersects(own.get(i))) {
                touches++;
                join(parent, me, ownNode.get(i));
                if (DEBUG != null && DEBUG.equals(given.netNames.get(net))) {
                  String what = "?";
                  for (var e : node.entrySet()) {
                    if (e.getValue().equals(ownNode.get(i))) {
                      what = String.valueOf(e.getKey());
                    }
                  }
                  double[] c = Geo.centroid(own.get(i));
                  System.err.printf("planes-debug   piece %d touches %s at %.2f,%.2f%n", n - 1, what, c[0], c[1]);
                }
              }
            }
            // (two pours of the net on one layer whose fills touch are one copper)
            for (int q = 0; q < made.size(); q++) {
              if (prep.intersects(made.get(q))) {
                join(parent, me, madeNode.get(q));
                if (DEBUG != null && DEBUG.equals(given.netNames.get(net))) {
                  System.err.printf("planes-debug   piece %d touches an earlier piece of the layer, node %d%n", n - 1, madeNode.get(q));
                }
              }
            }
            made.add(piece);
            madeNode.add(me);
            if (sink != null) {
              kept.add(piece);
              keptTouches.add(touches);
            }
            if (sink != null && piece.getArea() >= FIRM) {
              // (T38: a trace into the fill ends only in a piece the CAD tool will surely keep, a large
              // one: a small one the estimate has it may not, even where it touches the net's copper
              // (it holds such a piece only where a trace ends in it or a via's middle is in it))
              sink.fills.computeIfAbsent(((long) net << 8) | layer, x -> new ArrayList<>()).add(piece);
            }
          }
          if (sink != null) {
            // T38, the CAD tool's count: a spoke into a piece of fill that joins only one item (the
            // pad itself) joins nothing and counts only where the pad has nothing else; the
            // traces from the pad into the fill count as spokes; a pad with no spoke is not counted
            for (var e : landed.entrySet()) {
              int joining = 0;
              int island = 0;
              for (Geometry end : e.getValue()) {
                for (int q = 0; q < kept.size(); q++) {
                  if (kept.get(q).covers(end)) {
                    if (keptTouches.get(q) >= 2) {
                      joining++;
                    } else {
                      island++;
                    }
                    break;
                  }
                }
              }
              int got = 0;
              if (joining + island > 0) {
                got = joining + tracksOf.getOrDefault(e.getKey(), 0);
                got = got == 0 ? island : got;
              }
              sink.counted.computeIfAbsent(e.getKey().padId, x -> new TreeMap<>()).merge(layer, got, Math::max);
            }
          }
        }
        pieces.put(layer, n);
      }
      // the pads of the board as given, by group
      Map<Integer, Integer> size = new LinkedHashMap<>();
      Map<Integer, List<Integer>> members = new LinkedHashMap<>();
      int pads = 0;
      for (Pad p : given.pads) {
        if (p.netId != net) {
          continue;
        }
        pads++;
        Integer at = node.get("pad" + p.padId);
        int root = at == null ? -1 - p.padId : find(parent, at);
        size.merge(root, 1, Integer::sum);
        members.computeIfAbsent(root, k -> new ArrayList<>()).add(p.padId);
      }
      int largest = 0;
      int alone = 0;
      for (int s : size.values()) {
        largest = Math.max(largest, s);
        alone += s == 1 ? 1 : 0;
      }
      List<List<Integer>> cut = new ArrayList<>(members.values());
      cut.sort((a, b) -> a.size() != b.size() ? Integer.compare(a.size(), b.size()) : Integer.compare(a.get(0), b.get(0)));
      if (!cut.isEmpty()) {
        cut.remove(cut.size() - 1); // (the largest: what the others are cut off from)
      }
      Map<Integer, Integer> groupOf = new LinkedHashMap<>();
      for (Pad p : work.pads) {
        Integer at = p.netId == net ? node.get("pad" + p.padId) : null;
        if (at != null) {
          groupOf.put(p.padId, find(parent, at));
        }
      }
      out.add(
          new Count(net, given.netNames.getOrDefault(net, "net " + net), pads, size.size(), largest, alone, pieces, cut, groupOf));
    }
    return out;
  }

  /** A trace's copper as it is written: narrower where local rules make it so. */
  private static Geometry drawn(Rules rules, List<double[]> line, int net, int layer, double cap) {
    List<Geometry> parts = new ArrayList<>();
    List<double[]> pts = rules.locals.split(line, layer);
    int from = 0;
    double was = -1.0;
    for (int i = 0; i + 1 < pts.size(); i++) {
      double[] a = pts.get(i);
      double[] b = pts.get(i + 1);
      double w = rules.cappedIn(net, layer, rules.maskAt((a[0] + b[0]) / 2.0, (a[1] + b[1]) / 2.0, layer), cap);
      if (was >= 0.0 && w != was) {
        parts.add(Geo.buffer(Geo.line(pts.subList(from, i + 1)), was / 2.0, 4));
        from = i;
      }
      was = w;
    }
    parts.add(Geo.buffer(Geo.line(pts.subList(from, pts.size())), was / 2.0, 4));
    return parts.size() == 1 ? parts.get(0) : Geo.union(parts);
  }

  /**
   * The spokes of a pad's thermal relief that are laid: one from its middle along each of the four
   * directions of its own sides, as wide as the zone says (no wider than the pad), out across the
   * gap; laid where its far end lands in the fill.
   */
  private static List<Geometry> spokes(Pad p, Pour.Fill how, PreparedGeometry fill) {
    List<Geometry> out = new ArrayList<>();
    Geometry box = org.locationtech.jts.algorithm.MinimumDiameter.getMinimumRectangle(p.shape);
    org.locationtech.jts.geom.Coordinate[] c = box.getCoordinates();
    if (c.length < 5) {
      return out;
    }
    double cx = (c[0].x + c[2].x) / 2.0;
    double cy = (c[0].y + c[2].y) / 2.0;
    double[][] side = {{c[1].x - c[0].x, c[1].y - c[0].y}, {c[2].x - c[1].x, c[2].y - c[1].y}};
    for (int k = 0; k < 2; k++) {
      double len = Math.hypot(side[k][0], side[k][1]);
      double across = Math.hypot(side[1 - k][0], side[1 - k][1]);
      if (len < 1e-9) {
        continue;
      }
      double ux = side[k][0] / len;
      double uy = side[k][1] / len;
      double half = Math.min(how.spoke(), across) / 2.0;
      double reach = len / 2.0 + how.gap() + 0.02;
      for (int sign = -1; sign <= 1; sign += 2) {
        double tx = cx + sign * ux * reach;
        double ty = cy + sign * uy * reach;
        if (!fill.contains(Geo.point(tx, ty))) {
          continue;
        }
        double nx = -uy * half;
        double ny = ux * half;
        out.add(
            Geo.polygon(
                List.of(
                    new double[] {cx + nx, cy + ny},
                    new double[] {tx + nx, ty + ny},
                    new double[] {tx - nx, ty - ny},
                    new double[] {cx - nx, cy - ny})));
      }
    }
    return out;
  }

  /**
   * T38: every spoke the CAD tool would give a pad, each with the point that must land in the fill
   * (or in another pad's spoke), and a point of it halfway across the gap (where the CAD tool
   * looks for it): from its middle along its own sides, or at the angle the pad gives in the board
   * file (a round pad's at 45 degrees without one, KiCad's default), as wide as the zone says (no wider
   * than the pad's narrow side), out across the gap.
   */
  private static List<Geometry[]> candidates(Pad p, Pour.Fill how) {
    Geometry box = org.locationtech.jts.algorithm.MinimumDiameter.getMinimumRectangle(p.shape);
    org.locationtech.jts.geom.Coordinate[] c = box.getCoordinates();
    if (c.length < 5) {
      return new ArrayList<>();
    }
    double cx = (c[0].x + c[2].x) / 2.0;
    double cy = (c[0].y + c[2].y) / 2.0;
    double[][] side = {{c[1].x - c[0].x, c[1].y - c[0].y}, {c[2].x - c[1].x, c[2].y - c[1].y}};
    double narrow = Math.min(Math.hypot(side[0][0], side[0][1]), Math.hypot(side[1][0], side[1][1]));
    if (!Double.isNaN(p.spokeAngle) || p.radius != null) {
      // the sides as far as the pad reaches each way from its middle, at that angle
      double a = Math.toRadians(Double.isNaN(p.spokeAngle) ? 45.0 : p.spokeAngle);
      double[] m = p.centre();
      cx = m[0];
      cy = m[1];
      double far = Math.hypot(side[0][0], side[0][1]) + Math.hypot(side[1][0], side[1][1]);
      double[][] turned = new double[2][];
      for (int k = 0; k < 2; k++) {
        double ux = Math.cos(a + k * Math.PI / 2.0);
        double uy = Math.sin(a + k * Math.PI / 2.0);
        double both = 0.0;
        for (int sign = -1; sign <= 1; sign += 2) {
          Geometry ray = Geo.line(List.of(new double[] {cx, cy}, new double[] {cx + sign * ux * far, cy + sign * uy * far}));
          both += p.shape.intersection(ray).getLength();
        }
        turned[k] = new double[] {ux * both, uy * both};
      }
      side = turned;
    }
    return spokesAlong(cx, cy, side, narrow, how);
  }

  /** The four spokes along {@code side} (two vectors, as long as the pad is that way) from {@code (cx, cy)}, none wider than {@code narrow}. */
  private static List<Geometry[]> spokesAlong(double cx, double cy, double[][] side, double narrow, Pour.Fill how) {
    List<Geometry[]> out = new ArrayList<>();
    for (int k = 0; k < 2; k++) {
      double len = Math.hypot(side[k][0], side[k][1]);
      double across = Math.hypot(side[1 - k][0], side[1 - k][1]);
      if (len < 1e-9) {
        continue;
      }
      double ux = side[k][0] / len;
      double uy = side[k][1] / len;
      double half = Math.min(how.spoke(), Math.min(across, narrow)) / 2.0;
      double reach = len / 2.0 + how.gap() + 0.02;
      for (int sign = -1; sign <= 1; sign += 2) {
        double tx = cx + sign * ux * reach;
        double ty = cy + sign * uy * reach;
        double nx = -uy * half;
        double ny = ux * half;
        out.add(
            new Geometry[] {
              Geo.polygon(
                  List.of(
                      new double[] {cx + nx, cy + ny},
                      new double[] {tx + nx, ty + ny},
                      new double[] {tx - nx, ty - ny},
                      new double[] {cx - nx, cy - ny})),
              Geo.point(tx, ty),
              Geo.point(cx + sign * ux * (len / 2.0 + how.gap() / 2.0), cy + sign * uy * (len / 2.0 + how.gap() / 2.0))
            });
      }
    }
    return out;
  }

  private static int find(List<Integer> parent, int i) {
    while (parent.get(i) != i) {
      parent.set(i, parent.get(parent.get(i)));
      i = parent.get(i);
    }
    return i;
  }

  private static void join(List<Integer> parent, int a, int b) {
    int ra = find(parent, a);
    int rb = find(parent, b);
    if (ra != rb) {
      parent.set(Math.max(ra, rb), Math.min(ra, rb));
    }
  }

  /** The count in words, one line a net (nothing for a board without such nets). */
  public static List<String> said(List<Count> counts, Board board) {
    List<String> out = new ArrayList<>();
    for (Count c : counts) {
      StringBuilder s = new StringBuilder();
      s.append(c.name()).append(": ").append(c.pads()).append(c.pads() == 1 ? " pad" : " pads");
      if (c.groups() <= 1) {
        s.append(", joined");
      } else {
        s.append(" in ").append(c.groups()).append(" groups (").append(c.open()).append(" open; the largest ")
            .append(c.largest()).append(", ").append(c.alone()).append(" alone)");
      }
      if (!c.pieces().isEmpty()) {
        s.append("; its fill in ");
        boolean first = true;
        for (var e : c.pieces().entrySet()) {
          s.append(first ? "" : ", ").append(e.getValue()).append(" on ").append(board.layers.get(e.getKey()));
          first = false;
        }
        s.append(c.pieces().size() == 1 && c.pieces().values().iterator().next() == 1 ? " piece" : " pieces");
      }
      if (!c.cut().isEmpty()) {
        // the pads cut off, a group at a time, the first few
        Map<Integer, String> names = new LinkedHashMap<>();
        for (Pad p : board.pads) {
          names.put(p.padId, p.name == null || p.name.isEmpty() ? "pad " + p.padId : p.name);
        }
        s.append("; cut off: ");
        int shown = 0;
        for (List<Integer> g : c.cut()) {
          if (shown == 12) {
            s.append(" ... (").append(c.cut().size() - shown).append(" more)");
            break;
          }
          s.append(shown == 0 ? "" : " | ");
          for (int i = 0; i < g.size() && i < 4; i++) {
            s.append(i == 0 ? "" : " ").append(names.getOrDefault(g.get(i), "pad " + g.get(i)));
          }
          if (g.size() > 4) {
            s.append(" +").append(g.size() - 4);
          }
          shown++;
        }
      }
      out.add(s.toString());
    }
    return out;
  }
}
