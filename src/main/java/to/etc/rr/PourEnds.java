package to.etc.rr;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.operation.distance.DistanceOp;
import to.etc.rr.board.Board;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pour;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;
import to.etc.rr.realize.LastCheck;

/**
 * T69 (the default since 2026-12-26; {@code -Dwe.pours.overlap=false} goes back): a trace that meets a pour of its net by a touch goes on into the pour, until
 * the two overlap over the trace's width, when the board is finished.
 *
 * <p>The CAD tool fills a zone on a trace layer after the routing and joins it to every trace of its net that touches
 * the fill. Where that is the round end of a trace lying beside the zone, the join is a sliver: the net counts as
 * joined, and all its current passes a few tenths of a millimetre of copper. Nothing in the routing knows of it (a
 * pour on a trace layer is no copper to it, or copper to end on at the first touch).
 *
 * <p>So here, for every pour on a layer that carries traces: where the traces of its net overlap its fill only in
 * pieces smaller than the trace is wide, a straight piece of the trace's width is added from the trace to the nearest
 * place in the fill where its whole width lies inside. Nothing moves. The fill is an estimate, the pour's outline
 * less what other nets' copper and the board's edge ask; a piece narrower than the trace is tried where the fill has
 * no room for the full width.
 *
 * <p>Checked as a whole ({@link LastCheck}): an added piece that breaks a rule or parts a plane is taken out, and said.
 */
public final class PourEnds {
  private PourEnds() {}

  /** On (the default since 2026-12-26) unless {@code -Dwe.pours.overlap=false}. */
  public static final boolean ON = !"false".equals(System.getProperty("we.pours.overlap"));

  /** mm: an overlap whose box is this much smaller across than the trace is wide is a touch. */
  static final double SLACK = 0.05;

  /** The widths tried for the added piece, as shares of the trace's. */
  static final double[] SHARES = {1.0, 0.75, 0.5};

  /** A touch: the trace, the piece of fill it touches, how large the overlap is across (mm) and where. */
  record Touch(int wire, int net, int layer, double width, Geometry fill, double across, double[] at) {}

  /** A piece to add: for which touch, its line and width. */
  record Stub(Touch touch, List<double[]> line, double width) {}

  /** {@code r}, the routing of {@code given} (the board as read), with the pieces; {@code r} itself where none is added. */
  static RoutingResult apply(Board given, RoutingResult r) {
    long t0 = System.nanoTime();
    LastTry.Drawn was =
        new LastTry.Drawn(r.board, r.polylines, r.wireNet, r.wireLayer, r.wireCap, r.wireWidth, r.widthNet, r.vias, r.teardrops);
    LastTry.Drawn is = joined(given, was);
    double took = (System.nanoTime() - t0) / 1e9;
    System.err.println(String.format(Locale.ROOT, "pour ends: %.1f s", took));
    if (is == was) {
      return r;
    }
    RoutingResult res = r.redrawn(r.board, is.polylines(), is.wireNet(), is.wireLayer(), r.vias, r.teardrops);
    res.wireCap = is.wireCap();
    res.wireWidth = is.wireWidth();
    res.widthNet = is.widthNet();
    res.wirePads = r.wirePads;
    res.stats.timeTotal += took;
    return res;
  }

  /** {@code r} with the pieces, checked; {@code r} itself where none is added. */
  public static LastTry.Drawn joined(Board given, LastTry.Drawn r) {
    List<Touch> touches = touches(given, r);
    if (touches.isEmpty()) {
      return r;
    }
    List<LastCheck.Fault> had = LastCheck.faults(given, r);
    Map<Integer, Integer> open = LastCheck.open(given, r);
    LastTry.Drawn at = r;
    int added = 0;
    for (Touch t : touches) {
      String where =
          String.format(
              Locale.ROOT, "%s on %s at (%.3f, %.3f)", given.netNames.getOrDefault(t.net(), "net " + t.net()), given.layers.get(t.layer()), t.at()[0], t.at()[1]);
      boolean done = false;
      String why = "its fill has no room for a piece of the trace's width";
      for (double share : SHARES) {
        if (t.width() * share <= t.across() + SLACK) {
          why = "a narrower piece would add nothing";
          break; // (no wider than what they have in common already)
        }
        Stub s = stub(at, t, t.width() * share);
        if (s == null) {
          continue;
        }
        LastTry.Drawn tried = with(at, s);
        List<LastCheck.Fault> fresh = LastCheck.fresh(had, LastCheck.faults(given, tried));
        Set<Integer> parted = LastCheck.parted(open, LastCheck.open(given, tried));
        if (fresh.isEmpty() && parted.isEmpty()) {
          at = tried;
          added++;
          done = true;
          double[] a = s.line().get(0);
          double[] b = s.line().get(s.line().size() - 1);
          System.err.println(
              String.format(
                  Locale.ROOT, "pour ends: %s the trace and its pour overlapped over %.2f mm; %.2f mm of trace %.2f mm wide added into the pour", where, t.across(),
                  Geo.hypot(b[0] - a[0], b[1] - a[1]), s.width()));
          break;
        }
        why = fresh.isEmpty() ? "a piece into the pour parts a plane" : "a piece into the pour breaks a rule: " + fresh.get(0).said(given);
      }
      if (!done) {
        // (a warning where less than half the trace's width is in common: the rest is said, and is no fault)
        System.err.println(
            String.format(
                Locale.ROOT, "pour ends: %s%s a trace %.2f mm wide and its pour overlap over %.2f mm, and it is left so: %s", t.across() < t.width() / 2.0 ? "WARNING: " : "", where,
                t.width(), t.across(), why));
      }
    }
    if (added > 0) {
      System.err.println("pour ends: " + added + " added");
    }
    return at;
  }

  /** The touches of {@code r}: by pour, the small overlaps of its net's traces with a piece of its fill that no trace of the net overlaps well. */
  static List<Touch> touches(Board given, LastTry.Drawn r) {
    List<Touch> out = new ArrayList<>();
    List<Pour> pours = new ArrayList<>(given.pours);
    pours.addAll(given.loosePours);
    if (pours.isEmpty()) {
      return out;
    }
    Board board = LastCheck.board(given, r);
    Rules rules = board.rules;
    // the traces by layer, as they are written: wire -> its copper and its width
    Map<Integer, Map<Integer, Geometry>> strokes = new TreeMap<>();
    Map<Integer, Double> widths = new LinkedHashMap<>();
    for (var e : r.polylines().entrySet()) {
      int w = e.getKey();
      Integer layer = r.wireLayer().get(w);
      if (layer == null || r.wireNet().get(w) == null || e.getValue().size() < 2) {
        continue;
      }
      List<Geometry> parts = new ArrayList<>();
      for (LastCheck.Piece p : LastCheck.pieces(rules, r, w, layer)) {
        parts.add(Geo.buffer(p.line(), p.half(), 4));
      }
      if (parts.isEmpty()) {
        continue;
      }
      // (the trace's own width, the widest it has: the tracks that fill a teardrop are copper above, and no width)
      Double own = r.wireWidth().get(w);
      double most = own != null ? own : 0.0;
      if (own == null) {
        int as = r.widthNet().getOrDefault(w, r.wireNet().get(w));
        double cap = r.wireCap().getOrDefault(w, Double.POSITIVE_INFINITY);
        for (double[] p : e.getValue()) {
          most = Math.max(most, rules.cappedIn(as, layer, rules.local() ? rules.maskAt(p[0], p[1], layer) : 0L, cap));
        }
      }
      strokes.computeIfAbsent(layer, k -> new LinkedHashMap<>()).put(w, parts.size() == 1 ? parts.get(0) : Geo.union(parts));
      widths.put(w, most);
    }
    Geometry inside = Geo.buffer(given.outline, -Math.max(0.0, rules.edgeClearanceOrDefault()));
    for (Pour pour : pours) {
      Map<Integer, Geometry> on = strokes.get(pour.layer());
      if (on == null) {
        continue;
      }
      // the traces of its net that reach its outline
      Envelope box = pour.outline().getEnvelopeInternal();
      Map<Integer, Geometry> mine = new LinkedHashMap<>();
      for (var e : on.entrySet()) {
        if (r.wireNet().get(e.getKey()) == pour.net() && box.intersects(e.getValue().getEnvelopeInternal()) && pour.outline().intersects(e.getValue())) {
          mine.put(e.getKey(), e.getValue());
        }
      }
      if (mine.isEmpty()) {
        continue;
      }
      Geometry fill = fill(board, pour, on, r.wireNet(), inside);
      for (Polygon part : Geo.polygons(fill)) {
        // (a piece of fill some trace of the net overlaps well is joined: a touch beside that carries nothing)
        List<Touch> here = new ArrayList<>();
        boolean well = false;
        for (var e : mine.entrySet()) {
          double width = widths.get(e.getKey());
          if (!part.getEnvelopeInternal().intersects(e.getValue().getEnvelopeInternal())) {
            continue;
          }
          for (Polygon over : Geo.polygons(Geo.intersection(part, e.getValue()))) {
            Envelope o = over.getEnvelopeInternal();
            double across = Math.hypot(o.getWidth(), o.getHeight());
            if (across >= width - SLACK) {
              well = true;
            } else {
              here.add(new Touch(e.getKey(), pour.net(), pour.layer(), width, part, across, new double[] {o.centre().x, o.centre().y}));
            }
          }
        }
        if (well || here.isEmpty()) {
          continue;
        }
        // (one piece a pour's part: from its widest trace, and of those the largest overlap)
        Touch best = here.get(0);
        for (Touch t : here) {
          if (t.width() > best.width() + 1e-9 || (Math.abs(t.width() - best.width()) <= 1e-9 && t.across() > best.across())) {
            best = t;
          }
        }
        out.add(best);
      }
    }
    return out;
  }

  /**
   * An estimate of the fill of {@code pour}: its outline inside the board's edge clearance, less where a rule area
   * keeps fills out, less the copper of other nets on its layer (pads, vias, fixed copper, the traces {@code on}) with
   * the clearance the two ask or the zone's own, the larger, and less what that leaves narrower than the zone's least
   * width.
   */
  static Geometry fill(Board board, Pour pour, Map<Integer, Geometry> on, Map<Integer, Integer> wireNet, Geometry inside) {
    Rules rules = board.rules;
    int net = pour.net();
    Pour.Fill how = pour.fill();
    double zone = how != null ? how.clearance() : 0.0;
    Geometry region = Geo.intersection(pour.outline(), inside);
    List<Geometry> out = new ArrayList<>();
    for (Pour no : board.noFill) {
      if (no.layer() == pour.layer() && no.outline().intersects(region)) {
        out.add(no.outline());
      }
    }
    Envelope box = region.getEnvelopeInternal();
    box.expandBy(Math.max(rules.widestClearance(), zone) + 1.0);
    for (Pad p : board.padsOn(pour.layer())) {
      if (p.netId != net && box.intersects(p.shape.getEnvelopeInternal())) {
        double keep = Math.max(Math.max(zone, Math.max(rules.clearance(net), rules.clearance(p.netId))), p.isVia ? Math.max(p.clearance, rules.viaClearance(p)) : p.clearance);
        out.add(Geo.buffer(p.shape, keep, 4));
      }
    }
    for (Obstacle o : board.obstaclesOn(pour.layer())) {
      if ((o.netId >= 0 || o.copper) && o.netId != net && box.intersects(o.shape.getEnvelopeInternal())) {
        out.add(Geo.buffer(o.shape, Math.max(Math.max(zone, Math.max(rules.clearance(net), rules.clearance(o.netId))), o.clearance), 4));
      }
    }
    for (var e : on.entrySet()) {
      int other = wireNet.get(e.getKey());
      if (other != net && box.intersects(e.getValue().getEnvelopeInternal())) {
        out.add(Geo.buffer(e.getValue(), Math.max(zone, Math.max(rules.clearance(net), rules.clearance(other))), 4));
      }
    }
    Geometry fill = out.isEmpty() ? region : Geo.difference(region, Geo.union(out));
    double least = how != null && how.least() > 0 ? how.least() : rules.baseWidth();
    return Geo.intersection(fill, Geo.buffer(Geo.buffer(fill, -least / 2.0), least / 2.0));
  }

  /**
   * The piece for {@code t} at {@code width}: from the place on the trace's line nearest to it, to the nearest place of
   * the fill where a piece that wide lies wholly inside; null where the fill has no such place.
   */
  static Stub stub(LastTry.Drawn r, Touch t, double width) {
    Geometry room = Geo.buffer(t.fill(), -width / 2.0);
    if (room.isEmpty()) {
      return null;
    }
    Geometry line = Geo.line(r.polylines().get(t.wire()));
    Coordinate[] near = DistanceOp.nearestPoints(line, room);
    if (near[0].distance(near[1]) < 1e-6) {
      return null; // (its line lies that deep in the fill already)
    }
    return new Stub(t, List.of(new double[] {near[0].x, near[0].y}, new double[] {near[1].x, near[1].y}), width);
  }

  /** The routing with the piece, under a wire number of its own. */
  private static LastTry.Drawn with(LastTry.Drawn r, Stub s) {
    Map<Integer, List<double[]>> lines = new LinkedHashMap<>(r.polylines());
    Map<Integer, Integer> nets = new LinkedHashMap<>(r.wireNet());
    Map<Integer, Integer> layers = new LinkedHashMap<>(r.wireLayer());
    Map<Integer, Double> widths = new LinkedHashMap<>(r.wireWidth());
    int next = 0;
    for (int x : new TreeSet<>(lines.keySet())) {
      next = Math.max(next, x + 1);
    }
    lines.put(next, s.line());
    nets.put(next, s.touch().net());
    layers.put(next, s.touch().layer());
    widths.put(next, s.width());
    return new LastTry.Drawn(r.board(), lines, nets, layers, r.wireCap(), widths, r.widthNet(), r.vias(), r.teardrops());
  }
}
