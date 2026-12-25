package to.etc.rr.plan;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.Polygon;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pour;
import to.etc.rr.geom.Geo;

/**
 * The pours on layers that carry traces, sorted by what they are to the routing.
 *
 * <p>A zone on a power layer is a plane: no trace runs there, and it joins every pad of its net
 * that reaches it. A zone on a layer that carries traces is filled by the CAD tool after the
 * routing, around the traces, so it joins nothing for certain. Two kinds:
 *
 * <ul>
 *   <li><b>An island</b>: its outline holds two or more of its net's surface pads on its layer and
 *       no pad of another net. It is the copper that joins its net's pads there (a designer keeps other traces out of it: on PocketBeagle the SiP's
 *       VDD_1V8 and VDD_3V3A balls have no trace and no via, only such an island on Top). It is
 *       kept as a pour of its net, and is given to the routing as a pad of its net: other nets keep
 *       clear of it, its own may end on it.
 *   <li><b>A flood</b>: its outline holds surface pads of other nets (a ground fill round
 *       everything). The
 *       fill is cut by the traces that pass, so it is no pour to the routing: its pads are joined
 *       as if it were not there.
 *   <li>Neither: a plane, kept as it was. Round other nets' through-hole pads only (an inner plane
 *       on a layer the DSN calls a signal layer, as ulx3s's), or with fewer than two of its own
 *       surface pads (a two-layer board's ground on the back, reached through vias).
 * </ul>
 *
 * A net with no plane left (its pours dropped, or islands only) is no plane net: it is routed as any
 * other, its islands pads of it.
 */
public final class Pours {
  private Pours() {}

  /**
   * {@code -Dwe.pours.join=true}: more pours are islands, so that a pad too closely packed for a trace
   * is joined by way of its pour. One with a single surface pad of its net in it (the DSN reader leaves
   * those out, {@link Board#loosePours}), and one that other nets' pads only reach into over its
   * border: those are cut out of it with their clearance ({@link #cut}), as the fill does.
   */
  static final boolean JOIN = Boolean.getBoolean("we.pours.join");

  /** The board as sorted, and what was done ("": nothing). */
  public record Sorted(Board board, String said, List<to.etc.rr.RoutingResult.Remark> remarks) {
    public Sorted(Board board, String said) {
      this(board, said, List.of());
    }
  }

  public static Sorted sort(Board board) {
    return sort(board, JOIN);
  }

  static Sorted sort(Board board, boolean join) {
    List<Pour> kept = new ArrayList<>();
    List<Pad> islands = new ArrayList<>();
    Map<String, Integer> floods = new TreeMap<>(); // net name -> floods dropped
    Map<String, Integer> isles = new TreeMap<>();
    int nextId = 0;
    for (Pad p : board.pads) {
      nextId = Math.max(nextId, p.padId + 1);
    }
    boolean changed = false; // (a pour dropped or an island made)
    Set<Integer> planed = new LinkedHashSet<>(); // nets with a plane: a pour that is no island
    Set<Pour> isled = new java.util.HashSet<>();
    for (Pour pour : board.pours) {
      if (!board.traces(pour.layer())) {
        kept.add(pour); // (a plane)
        planed.add(pour.net());
        continue;
      }
      String name = board.netNames.getOrDefault(pour.net(), "net " + pour.net());
      int kind = foreign(board, pour);
      List<Polygon> cut = join && kind == SURFACE ? cut(board, pour) : List.of();
      if (!cut.isEmpty()) {
        for (Polygon part : cut) {
          Pour left = pour.within(part);
          kept.add(left);
          isled.add(left);
          islands.add(island(nextId++, pour, part, name));
        }
        isles.merge(name, 1, Integer::sum);
        changed = true;
        continue;
      }
      if (kind == SURFACE) {
        floods.merge(name, 1, Integer::sum);
        changed = true;
        continue;
      }
      kept.add(pour);
      if (kind == THROUGH || own(board, pour) < 2) {
        planed.add(pour.net());
        continue; // (a plane: round other nets' holes, or reached through vias)
      }
      isles.merge(name, 1, Integer::sum);
      isled.add(pour);
      changed = true;
      for (Polygon part : Geo.polygons(pour.outline())) {
        islands.add(island(nextId++, pour, part, name));
      }
    }
    if (join) {
      for (Pour pour : board.loosePours) {
        if (!board.traces(pour.layer())) {
          continue;
        }
        String name = board.netNames.getOrDefault(pour.net(), "net " + pour.net());
        List<Polygon> parts = cut(board, pour);
        for (Polygon part : parts) {
          islands.add(island(nextId++, pour, part, name));
        }
        if (!parts.isEmpty()) {
          isles.merge(name, 1, Integer::sum);
          changed = true;
        }
      }
    }
    if (!changed) {
      return new Sorted(board, "");
    }
    // A net whose pours are islands only has no plane: it is routed as traces, its islands pads of
    // it that its traces join (a pad its islands touch is joined by them already).
    kept.removeIf(p -> isled.contains(p) && !planed.contains(p.net()));
    Board out = board.shallowCopy();
    out.pours = kept;
    out.pads = new ArrayList<>(board.pads);
    out.pads.addAll(islands);
    Set<Integer> planes = new LinkedHashSet<>();
    for (Pour p : kept) {
      if (board.planeNets.contains(p.net())) {
        planes.add(p.net());
      }
    }
    out.planeNets = planes;
    List<String> said = new ArrayList<>();
    if (!isles.isEmpty()) {
      said.add(count(isles) + " kept as their nets' copper (nothing else in them): " + names(isles));
    }
    if (!floods.isEmpty()) {
      said.add(count(floods) + " left to the fill (other nets' pads in them; routed as if not there): " + names(floods));
    }
    Set<String> routed = new java.util.TreeSet<>();
    for (int n : board.planeNets) {
      if (!planes.contains(n)) {
        routed.add(board.netNames.getOrDefault(n, "net " + n));
      }
    }
    if (!routed.isEmpty()) {
      said.add("routed as traces, having no plane (an island a pad of its net): " + String.join(", ", routed));
    }
    // (each net on its own, for the notes on the routing)
    List<to.etc.rr.RoutingResult.Remark> remarks = new ArrayList<>();
    isles.forEach(
        (net, k) ->
            remarks.add(
                remark(
                    net,
                    net + ": " + pours(k) + " kept as its copper",
                    pours(k) + " of " + net + " on a layer that carries traces "
                        + (k == 1 ? "has" : "have") + " nothing else in "
                        + (k == 1 ? "it" : "them") + ", and " + (k == 1 ? "is" : "are") + " kept as " + net + "'s copper")));
    floods.forEach(
        (net, k) ->
            remarks.add(
                remark(
                    net,
                    net + ": " + pours(k) + " left to the fill",
                    pours(k) + " of " + net + " on a layer that carries traces "
                        + (k == 1 ? "has" : "have") + " other nets' pads in " + (k == 1 ? "it" : "them")
                        + ". The traces are routed as if " + (k == 1 ? "it were" : "they were")
                        + " not there, and KiCad's zone fill gives " + net
                        + " what is left: check after the fill that it still joins what it must")));
    for (String net : routed) {
      remarks.add(
          remark(
              net,
              net + ": routed as traces",
              net + " is a plane net with no plane on the board (its pour is an island round one of its pads):"
                  + " it is routed as traces"));
    }
    return new Sorted(out, "pours on layers that carry traces: " + String.join("; ", said), List.copyOf(remarks));
  }

  /**
   * The pieces of {@code pour} that hold a surface pad of its net, once the pads of other nets that
   * reach into it over its border are cut out with their clearance, and with them what that leaves
   * narrower than the zone's least width. None where a pad of another net has its centre in it (a
   * flood, or a plane round holes), or where nothing is left at a pad of its own.
   */
  static List<Polygon> cut(Board board, Pour pour) {
    Geometry left = pour.outline();
    for (Pad p : board.pads) {
      if (p.netId == pour.net() || !p.on(pour.layer()) || !pour.outline().intersects(p.shape)) {
        continue;
      }
      if (pour.outline().contains(Geo.point(p.centre()[0], p.centre()[1]))) {
        return List.of();
      }
      double clear = Math.max(board.rules.clearance(pour.net()), board.rules.clearance(p.netId));
      if (pour.fill() != null) {
        clear = Math.max(clear, pour.fill().clearance());
      }
      left = left.difference(p.shape.buffer(clear));
    }
    // (where what is left is narrower than the zone's least width there is no copper in the fill)
    double least = pour.fill() != null ? pour.fill().least() : 0.0;
    if (least > 0.0 && left != pour.outline()) {
      left = Geo.intersection(left, Geo.buffer(Geo.buffer(left, -least / 2.0), least / 2.0));
    }
    List<Polygon> parts = new ArrayList<>();
    for (Polygon part : Geo.polygons(left)) {
      // (a piece without a pad is filled for nothing: KiCad takes it away)
      if (own(board, pour.within(part)) > 0) {
        parts.add(part);
      }
    }
    return parts;
  }

  /** A piece of an island's outline as a pad of its net. */
  private static Pad island(int id, Pour pour, Polygon part, String name) {
    Pad island = new Pad(id, pour.net(), part, "island of " + name, Set.of(pour.layer()));
    Coordinate in = part.getInteriorPoint().getCoordinate();
    island.anchor = new double[] {in.x, in.y}; // (inside it, where its pour holds it)
    island.island = true;
    return island;
  }

  /** What of other nets the outline of a pour holds ({@link #foreign}). */
  static final int NONE = 0;

  static final int THROUGH = 1;

  static final int SURFACE = 2;

  /**
   * What of other nets' pads on its layer the outline of {@code pour} holds: a pad on that layer
   * alone ({@link #SURFACE}: a flood, filled round it), only pads through every layer ({@link
   * #THROUGH}: a plane, with a clearance hole round each, as an inner plane on a layer the DSN calls
   * a signal layer), or none.
   */
  static int foreign(Board board, Pour pour) {
    Geometry outline = pour.outline();
    org.locationtech.jts.geom.Envelope box = outline.getEnvelopeInternal();
    int found = NONE;
    for (Pad p : board.pads) {
      if (p.netId == pour.net() || !p.on(pour.layer())) {
        continue;
      }
      if (box.intersects(p.shape.getEnvelopeInternal()) && outline.intersects(p.shape)) {
        if (!through(board, p)) {
          return SURFACE;
        }
        found = THROUGH;
      }
    }
    return found;
  }

  /**
   * Whether a pad is on every layer of a board of several (a through-hole pad, a via). On a board
   * of one layer no pad is: a pour round other nets' pads there is a flood on the only layer the
   * traces have, not a plane under them.
   */
  static boolean through(Board board, Pad p) {
    return board.layers.size() > 1 && (p.layers == null || p.layers.size() >= board.layers.size());
  }

  /** How many pads of its net on its layer alone (surface pads) the outline of {@code pour} holds. */
  static int own(Board board, Pour pour) {
    Geometry outline = pour.outline();
    int n = 0;
    for (Pad p : board.pads) {
      if (p.netId == pour.net() && p.on(pour.layer()) && !through(board, p) && outline.intersects(p.shape)) {
        n++;
      }
    }
    return n;
  }

  private static int count(Map<String, Integer> m) {
    int n = 0;
    for (int v : m.values()) {
      n += v;
    }
    return n;
  }

  private static String pours(int k) {
    return k == 1 ? "1 pour" : k + " pours";
  }

  private static to.etc.rr.RoutingResult.Remark remark(String net, String title, String text) {
    return to.etc.rr.RoutingResult.Remark.of("poured", "info", net, List.of(), List.of(), title, text);
  }

  private static String names(Map<String, Integer> m) {
    List<String> out = new ArrayList<>();
    m.forEach((k, v) -> out.add(v == 1 ? k : k + " (" + v + ")"));
    return String.join(", ", out);
  }
}
