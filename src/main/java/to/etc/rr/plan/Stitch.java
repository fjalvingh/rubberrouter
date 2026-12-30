package to.etc.rr.plan;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.operation.union.UnaryUnionOp;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pour;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;

/**
 * More vias where a wide trace changes layer: one via carries what a trace about as wide as it
 * does, so a trace wider than its via gets one more via for each via's width it has (a 2 mm trace
 * with 0.8 mm vias: three in all; at most {@link #MOST}). Drawn after the routing, beside the via
 * it changes layer at, in the copper of the traces on every layer the via joins (its hole that far
 * inside them), and where the room among everything else lets a via of its net stand. It adds
 * copper only where it fits, so it cannot cost a connection; where it does not fit the via stays
 * alone, and is named (the user, 2026-11-22: "a 2mm trace ... tiny VIA to back copper").
 */
public final class Stitch {
  private Stitch() {}

  /** The most vias in all at one layer change. */
  public static final int MOST = 4;

  /** mm: how far a via added on a main path stays from the pads of its net: solder mask between them. */
  static final double GAP = 0.1;

  /** mm: how far inside the copper of each layer an added via's hole is kept. */
  static final double INSIDE = 0.05;

  /** The vias added, what was done ("" for nothing), and every place looked at ({@link Place}). */
  public record Result(List<Pad> vias, String said, List<Place> places) {
    Result(List<Pad> vias, String said) {
      this(vias, said, List.of());
    }
  }

  /** Something that kept a via from a place tried beside another: what, and on which layer (-1: on none in particular, a via). */
  public record InWay(Diagnosis.Blocker what, int layer) {}

  /**
   * One via the pass looked at: its pad id, net and place, the width of the narrowest trace it joins there (infinite:
   * planes alone), the vias the place had before ({@code had}, this one counted) and how many its width asks ({@code
   * want}), those added for it, the pads of its net it serves (its own pad if it is a pad's via, and those near it), and
   * for a place left short ({@link #got} under {@code want}): whether any place tried lay within its own copper, and what
   * of other nets kept a via from those that did, the nearest first. {@code taken}: vias added for it that a later check
   * took out again ({@link #kept}).
   */
  public record Place(
      int via, int net, double x, double y, double width, int had, int want, List<Pad> added, List<Integer> pads, boolean inCopper, List<InWay> ways, int taken) {
    /** The vias the place has now. */
    public int got() {
      return had + added.size();
    }

    /** The place with those of its added vias only that are in {@code stay} (the same objects). */
    public Place kept(Collection<Pad> stay) {
      List<Pad> left = new ArrayList<>();
      for (Pad a : added) {
        if (stay.stream().anyMatch(s -> s == a)) {
          left.add(a);
        }
      }
      return new Place(via, net, x, y, width, had, want, List.copyOf(left), pads, inCopper, ways, taken + added.size() - left.size());
    }
  }

  /**
   * The vias to add beside those of {@code vias} where traces of {@code lines} wider than the via
   * meet it on two layers or more (a plane of its net on a power layer counts as one, where the via
   * is in it). {@code shapes}: more copper to keep clear of (the teardrops). {@code nextId}: the
   * first pad id free.
   */
  public static Result stitch(
      Board board,
      Map<Integer, List<double[]>> lines,
      Map<Integer, Integer> wireNet,
      Map<Integer, Integer> wireLayer,
      Collection<Fanout.Shape> shapes,
      List<Pad> vias,
      int nextId) {
    return stitch(board, lines, wireNet, wireLayer, Map.of(), null, shapes, vias, nextId);
  }

  /**
   * The same for traces that have their own widths ({@code widths}, by wire; another has its net's), at the vias
   * {@code main} only and for the traces it names (T4: the main paths, {@link Thin#main}; null: at every one, as it is
   * while the board is drawn). Where all of a net's current goes into a plane there are two at least, however narrow. With them
   * given, a trace that goes from the via over a plane of its net may have the others further on along it, as many
   * as {@link #MOST} side by side take: the plane is below it there too. None stands on a pad of its net.
   */
  public static Result stitch(
      Board board,
      Map<Integer, List<double[]>> lines,
      Map<Integer, Integer> wireNet,
      Map<Integer, Integer> wireLayer,
      Map<Integer, Double> widths,
      Map<Integer, Map<Integer, Boolean>> main,
      Collection<Fanout.Shape> shapes,
      List<Pad> vias,
      int nextId) {
    Map<List<double[]>, Double> own = new java.util.IdentityHashMap<>();
    widths.forEach((w, x) -> own.put(lines.get(w), x));
    Rules rules = board.rules;
    int nlayers = board.layers.size();
    // the vias a wide trace ends on: via -> layer -> the lines ending there (in wire order)
    Map<Integer, Map<Integer, List<List<double[]>>>> linesAt = new LinkedHashMap<>();
    Map<Integer, java.util.Set<Integer>> whole = new HashMap<>(); // via -> the layers of the traces that carry all of its net's current
    Map<Integer, List<Pad>> viasOf = new HashMap<>();
    for (Pad v : vias) {
      // (while the board is drawn a pad's own via is left alone; on the main paths it counts as any other: the path into a plane is most often one)
      if ((main != null || v.boneOf < 0) && v.radius != null && (main == null || main.containsKey(v.padId))) {
        viasOf.computeIfAbsent(v.netId, k -> new ArrayList<>()).add(v);
      }
    }
    if (viasOf.isEmpty()) {
      return new Result(List.of(), "");
    }
    List<Integer> wires = new ArrayList<>(lines.keySet());
    java.util.Collections.sort(wires);
    for (int w : wires) {
      Integer net = wireNet.get(w);
      Integer layer = wireLayer.get(w);
      List<double[]> line = lines.get(w);
      if (net == null || layer == null || line.size() < 2 || !viasOf.containsKey(net)) {
        continue;
      }
      for (Pad v : viasOf.get(net)) {
        Boolean all = main == null ? Boolean.FALSE : main.get(v.padId).get(w); // (null: no main path)
        if (all == null) {
          continue;
        }
        double[] c = v.centre();
        if (main != null && !(v.layers == null || v.layers.contains(layer))) {
          continue;
        }
        for (double[] end : new double[][] {line.get(0), line.get(line.size() - 1)}) {
          if ((main != null || Geo.hypot(end[0] - c[0], end[1] - c[1]) <= 1e-6)
              && (own.containsKey(line) ? own.get(line) : rules.widthAt(net, layer, c[0], c[1])) > (all ? 0.0 : 2.0 * v.radius + 1e-9)) {
            if (all) {
              whole.computeIfAbsent(v.padId, k -> new java.util.HashSet<>()).add(layer);
            }
            linesAt.computeIfAbsent(v.padId, k -> new TreeMap<>()).computeIfAbsent(layer, k -> new ArrayList<>()).add(line);
            break; // (once)
          }
        }
      }
    }
    if (linesAt.isEmpty()) {
      return new Result(List.of(), "");
    }
    Map<Integer, Pad> byId = new HashMap<>();
    for (Pad v : vias) {
      byId.put(v.padId, v);
    }
    Room room = new Room(board);
    room.addLines(lines, wireNet, wireLayer);
    if (shapes != null) {
      for (Fanout.Shape s : shapes) {
        room.addTrack(s.shape(), s.net(), s.layer());
      }
    }
    room.measure();
    double edge = rules.edgeClearanceOrDefault();
    Geometry margin = null;
    if (!board.margin.isEmpty()) {
      List<Geometry> ms = new ArrayList<>();
      for (Geometry m : board.margin) {
        ms.add(Geo.buffer(m, edge));
      }
      margin = UnaryUnionOp.union(ms);
    }
    Map<Double, Geometry> inside = new HashMap<>();
    List<Place> looked = new ArrayList<>();
    List<Pad> added = new ArrayList<>();
    Map<String, int[]> perNet = new TreeMap<>(); // net name -> {vias added, vias wanted}
    int joints = 0;
    int full = 0;
    int capped = 0; // (whose width asks more than MOST)
    for (var e : linesAt.entrySet()) {
      Pad v = byId.get(e.getKey());
      Map<Integer, List<List<double[]>>> byLayer = e.getValue();
      double[] c = v.centre();
      Point at = Geo.point(c[0], c[1]);
      // the layers the via joins: those with a wide trace ending on it, and its net's planes there
      List<Geometry> planes = new ArrayList<>(); // (each: where a via's centre is in that plane)
      for (Pour pour : board.pours) {
        if (pour.net() == v.netId && !board.traces(pour.layer()) && !byLayer.containsKey(pour.layer())) {
          Geometry in = Geo.buffer(pour.outline(), -v.radius);
          if (in.contains(at)) {
            planes.add(in);
          }
        }
      }
      boolean all = !planes.isEmpty() && whole.containsKey(v.padId);
      if (all) {
        byLayer.keySet().retainAll(whole.get(v.padId)); // (into the plane: what else ends at the via is not this path)
      }
      if (byLayer.size() + planes.size() < 2) {
        continue; // (no change of layer: a via a trace ends on alone)
      }
      double r = v.radius;
      double drill = rules.viaDrill(v);
      double width = Double.POSITIVE_INFINITY;
      Map<Integer, Geometry> copper = new TreeMap<>();
      double far = main != null && byLayer.size() == 1 ? MOST * Math.max(2.0 * r, drill + rules.holeToHole) : 0.0; // (along the trace over the plane)
      Geometry near = Geo.buffer(at, Math.max(4.0 * r + rules.widestAny(), far + 2.0 * r));
      List<Geometry> off = new ArrayList<>(); // (its net's pads: solder runs off into a via on one)
      List<Integer> serves = new ArrayList<>(); // (the pads it is at, for what is told of the place)
      if (v.boneOf >= 0) {
        serves.add(v.boneOf);
      }
      for (Pad p : board.pads) {
        if (main != null && p.netId == v.netId && !p.isVia && p.boneOf < 0 && p.shape.distance(at) < far + width(rules, v)) {
          off.add(p.shape);
          if (!serves.contains(p.padId)) {
            serves.add(p.padId);
          }
        }
      }
      for (var l : byLayer.entrySet()) {
        List<Geometry> parts = new ArrayList<>();
        for (List<double[]> line : l.getValue()) {
          double w = own.containsKey(line) ? own.get(line) : rules.widthAt(v.netId, l.getKey(), c[0], c[1]);
          width = Math.min(width, w);
          parts.add(Geo.stroke(line, w / 2.0).intersection(near));
        }
        if (main != null) { // (the trace goes on in stretches of other widths, and other traces of the net run into it)
          for (int w : wires) {
            List<double[]> line = lines.get(w);
            if (wireNet.getOrDefault(w, -1) == v.netId && wireLayer.getOrDefault(w, -1).equals(l.getKey()) && line.size() >= 2 && near.intersects(Geo.line(line))) {
              double x = own.containsKey(line) ? own.get(line) : rules.widthAt(v.netId, l.getKey(), line.get(0)[0], line.get(0)[1]);
              parts.add(Geo.stroke(line, x / 2.0).intersection(near));
            }
          }
        }
        Geometry joined = UnaryUnionOp.union(parts);
        for (int i = 0; main != null && i < joined.getNumGeometries(); i++) {
          if (joined.getGeometryN(i).contains(at)) { // (what hangs together with the via)
            joined = joined.getGeometryN(i);
          }
        }
        copper.put(l.getKey(), joined);
      }
      int asked = (int) Math.ceil(width / (2.0 * r) - 1e-9);
      int want = Math.min(MOST, all ? Math.max(2, asked) : asked);
      if (want < 2) {
        continue;
      }
      capped += asked > MOST ? 1 : 0;
      joints++;
      Geometry centres = inside.computeIfAbsent(r, k -> Room.viaCentres(board, k, edge));
      double keep = room.keepOf(v.netId);
      // the first way of the lowest layer's first trace, for where the tries begin
      List<double[]> first = byLayer.values().iterator().next().get(0);
      double[] next = Geo.hypot(first.get(0)[0] - c[0], first.get(0)[1] - c[1]) <= 1e-6 ? first.get(1) : first.get(first.size() - 2);
      double base = Math.atan2(next[1] - c[1], next[0] - c[0]);
      double from = (2.0 * drill) / 2.0 + rules.holeToHole;
      double to = Math.max(far, width / 2.0 - drill / 2.0 - INSIDE);
      int got = 1;
      if (main != null) { // (those that stand in the same copper already, from the drawing or beside another via of this path)
        for (List<Pad> list : List.of(vias, added)) {
          for (Pad u : list) {
            if (u != v && u.netId == v.netId) {
              Point p = Geo.point(u.centre()[0], u.centre()[1]);
              boolean here = copper.values().stream().allMatch(g -> g.contains(p)) && planes.stream().allMatch(g -> g.contains(p));
              got += here ? 1 : 0;
            }
          }
        }
        got = Math.min(got, want);
      }
      int had = got;
      int mark = added.size();
      List<double[]> places = new ArrayList<>();
      for (double rho = from; rho <= to + 1e-9; rho += 0.05) {
        for (int k = 0; k < 24; k++) {
          double a = base + Math.PI / 2.0 + k * Math.PI / 12.0;
          places.add(new double[] {c[0] + rho * Math.cos(a), c[1] + rho * Math.sin(a), rho});
        }
      }
      if (far > 0.0) { // (and in the middle of the traces that go on from here, which bend)
        for (int w : wires) {
          List<double[]> line = lines.get(w);
          if (wireNet.getOrDefault(w, -1) == v.netId && byLayer.containsKey(wireLayer.getOrDefault(w, -1)) && line.size() >= 2 && near.intersects(Geo.line(line))) {
            for (int k = 0; k + 1 < line.size(); k++) {
              double[] a = line.get(k);
              double[] b = line.get(k + 1);
              int n = (int) Math.ceil(Geo.hypot(b[0] - a[0], b[1] - a[1]) / 0.05);
              for (int i = 0; i <= n; i++) {
                double x = a[0] + (b[0] - a[0]) * i / Math.max(1, n);
                double y = a[1] + (b[1] - a[1]) * i / Math.max(1, n);
                double rho = Geo.hypot(x - c[0], y - c[1]);
                if (rho >= from && rho <= to + 1e-9) {
                  places.add(new double[] {x, y, rho});
                }
              }
            }
          }
        }
        places.sort(java.util.Comparator.comparingDouble(q -> q[2])); // (stable: the nearest first, else as they came)
      }
      for (double[] q : places) {
        if (got < want) {
          double x = q[0];
          double y = q[1];
          if (off.stream().noneMatch(p -> p.distance(Geo.point(x, y)) < r + GAP - 1e-9)
              && inCopper(copper, planes, centres, margin, x, y, r, drill)
              && clear(room, v, x, y, r, keep, nlayers, foreign(vias, added, v.netId, x, y, r), null)) {
            Pad via = Pad.circle(nextId, x, y, r, v.netId, "via" + nextId, null, true);
            via.drill = v.drill;
            via.clearance = v.clearance; // (as the via it stands beside: the same size)
            nextId++;
            added.add(via);
            room.addVia(via);
            got++;
          }
        }
      }
      full += got >= want ? 1 : 0;
      boolean within = false;
      List<InWay> ways = new ArrayList<>();
      if (got < want) { // (what is told of a place left short: the places tried once more, for what refused them)
        for (double[] q : places) {
          double x = q[0];
          double y = q[1];
          if (off.stream().noneMatch(p -> p.distance(Geo.point(x, y)) < r + GAP - 1e-9) && inCopper(copper, planes, centres, margin, x, y, r, drill)) {
            within = true;
            if (ways.size() < 8) {
              clear(room, v, x, y, r, keep, nlayers, foreign(vias, added, v.netId, x, y, r), ways);
            }
          }
        }
      }
      looked.add(
          new Place(v.padId, v.netId, c[0], c[1], width, had, want, List.copyOf(added.subList(mark, added.size())), List.copyOf(serves), within, List.copyOf(ways), 0));
      String name = board.netNames.getOrDefault(v.netId, "net " + v.netId);
      int[] count = perNet.computeIfAbsent(name, k -> new int[2]);
      count[0] += got - had;
      count[1] += want - had;
    }
    if (joints == 0) {
      return new Result(List.of(), "");
    }
    List<String> parts = new ArrayList<>();
    perNet.forEach((k, n) -> parts.add(k + " " + n[0] + (n[0] == n[1] ? "" : " of " + n[1])));
    String said =
        added.size()
            + " vias added beside "
            + joints
            + (main != null ? " where a main path goes into its plane or changes layer (" : " where a trace wider than its via changes layer (")
            + (full == joints ? "all of these as many as their width asks" : full + " of " + joints + " as many as their width asks, the rest have no room")
            + (capped == 0 ? "" : "; but " + capped + " by their width ask more than the " + MOST + " vias the router places at one: add the rest by hand")
            + "): "
            + String.join(", ", parts);
    return new Result(List.copyOf(added), said, List.copyOf(looked));
  }

  private static double width(Rules rules, Pad v) {
    return rules.width(v.netId) + 2.0 * v.radius;
  }

  /** The vias of other nets that a via of {@code net} at (x, y), {@code r} across half, could come near. */
  private static List<Pad> foreign(List<Pad> vias, List<Pad> added, int net, double x, double y, double r) {
    List<Pad> out = new ArrayList<>();
    for (List<Pad> list : List.of(vias, added)) {
      for (Pad o : list) {
        if (o.netId != net && o.radius != null && Geo.hypot(x - o.centre()[0], y - o.centre()[1]) < r + o.radius + 2.0) {
          out.add(o);
        }
      }
    }
    return out;
  }

  /**
   * Whether a via of radius {@code r} at (x, y) stands in the copper of every layer the via it is
   * beside joins (its hole {@link #INSIDE} within the traces, within the plane), and on the board.
   */
  private static boolean inCopper(
      Map<Integer, Geometry> copper, List<Geometry> planes, Geometry centres, Geometry margin, double x, double y, double r, double drill) {
    Point pt = Geo.point(x, y);
    if (!centres.contains(pt)) {
      return false;
    }
    Geometry hole = Pad.circlePolygon(x, y, drill / 2.0 + INSIDE);
    for (Geometry g : copper.values()) {
      if (!g.contains(hole)) {
        return false;
      }
    }
    for (Geometry in : planes) {
      if (!in.contains(pt)) {
        return false;
      }
    }
    return margin == null || !Pad.circlePolygon(x, y, r).intersects(margin);
  }

  /**
   * Whether a via of {@code v}'s net and size at (x, y) is clear of everything else: the vias of other nets ({@code
   * others}) and what stands on each layer. With {@code ways} not null it does not stop at the first thing in its way:
   * each is put there (once), and false returned if there was one.
   */
  private static boolean clear(Room room, Pad v, double x, double y, double r, double keep, int nlayers, List<Pad> others, List<InWay> ways) {
    Geometry disc = Pad.circlePolygon(x, y, r);
    boolean ok = true;
    for (Pad o : others) { // (another net's via: what the two keep apart by the rules)
      double[] oc = o.centre();
      double away = Geo.hypot(x - oc[0], y - oc[1]);
      if (away < r + o.radius + room.mostApart(v.netId, o.netId)
          && away < r + o.radius + room.viaApart(v.netId, disc, o.netId, o.shape) - 1e-9) {
        if (ways == null) {
          return false;
        }
        ok = false;
        InWay w = new InWay(new Diagnosis.Blocker(Diagnosis.Kind.VIA, o.padId, o.netId, ""), -1);
        if (!ways.contains(w)) {
          ways.add(w);
        }
      }
    }
    for (int i = 0; i < nlayers; i++) {
      if (ways == null) {
        if (!room.clear(disc, v.netId, i, keep, true)) {
          return false;
        }
      } else {
        for (Room.Thing t : room.refusers(disc, v.netId, i, keep, true)) {
          ok = false;
          InWay w = new InWay(t.blocker(), i);
          if (t.net() != v.netId && !ways.contains(w)) { // (its own net's holes are in its way too, and are not what to name)
            ways.add(w);
          }
        }
      }
    }
    return ok;
  }
}
