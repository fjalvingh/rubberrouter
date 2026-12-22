package to.etc.rr.plan;

import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import org.locationtech.jts.geom.*;
import to.etc.rr.Router;
import to.etc.rr.board.*;
import to.etc.rr.geom.Geo;
import to.etc.rr.io.Dsn;

/**
 * WaysOut DSN PART [RUN.json]...: the ways out laid at PART with nothing on the board, and with the laid pairs of
 * each run kept: which balls get none, and what each of their ways meets (scratch, 2026-12-17).
 */
public class WaysOut {
  static Board prepared(Board b) {
    b = Router.neck(b).board();
    return Router.ends(b).board();
  }

  public static void main(String[] a) throws Exception {
    Board given = Dsn.readDsn(a[0]).board;
    String part = a[1];
    look(prepared(given), part, "no pairs kept", Set.of());
    for (int i = 2; i < a.length; i++) {
      JsonObject j = JsonParser.parseString(Files.readString(Path.of(a[i]))).getAsJsonObject();
      Set<String> laid = new TreeSet<>();
      for (JsonElement e : j.getAsJsonArray("pairs")) {
        JsonObject p = e.getAsJsonObject();
        if (p.get("said").getAsString().contains(": routed as a pair")) laid.add(p.get("name").getAsString());
      }
      Set<Integer> nets = new TreeSet<>();
      for (Pair p : given.pairs) if (laid.contains(p.name())) { nets.add(p.p()); nets.add(p.n()); }
      Map<Integer, Integer> net = new HashMap<>(), lay = new HashMap<>();
      for (JsonElement e : j.getAsJsonArray("wire_net")) net.put(e.getAsJsonArray().get(0).getAsInt(), e.getAsJsonArray().get(1).getAsInt());
      for (JsonElement e : j.getAsJsonArray("wire_layer")) lay.put(e.getAsJsonArray().get(0).getAsInt(), e.getAsJsonArray().get(1).getAsInt());
      Board b = given.shallowCopy();
      b.obstacles = new ArrayList<>(given.obstacles);
      int traces = 0, vias = 0;
      for (JsonElement e : j.getAsJsonArray("lines")) {
        int w = e.getAsJsonArray().get(0).getAsInt();
        if (!nets.contains(net.get(w))) continue;
        List<double[]> pts = new ArrayList<>();
        for (JsonElement q : e.getAsJsonArray().get(1).getAsJsonArray()) pts.add(new double[] {q.getAsJsonArray().get(0).getAsDouble(), q.getAsJsonArray().get(1).getAsDouble()});
        for (int k = 0; k + 1 < pts.size(); k++) {
          for (Polygon g : Geo.polygons(Geo.stroke(pts.subList(k, k + 2), b.rules.drawn(net.get(w)) / 2.0))) {
            Obstacle o = new Obstacle(g, net.get(w), Set.of(lay.get(w))); o.wired = true; b.obstacles.add(o);
          }
        }
        traces++;
      }
      for (JsonElement e : j.getAsJsonArray("vias")) {
        JsonArray v = e.getAsJsonArray();
        // (the dump's via: its net or pad first; taken for the net of the pair trace that ends on it)
        double x = v.get(1).getAsDouble(), y = v.get(2).getAsDouble();
        int of = -1;
        for (JsonElement l : j.getAsJsonArray("lines")) {
          int w = l.getAsJsonArray().get(0).getAsInt();
          if (!nets.contains(net.get(w))) continue;
          JsonArray ps = l.getAsJsonArray().get(1).getAsJsonArray();
          for (int k : new int[] {0, ps.size() - 1}) {
            JsonArray q = ps.get(k).getAsJsonArray();
            if (Math.hypot(q.get(0).getAsDouble() - x, q.get(1).getAsDouble() - y) < 0.02) of = net.get(w);
          }
        }
        if (of < 0) continue;
        double d = b.rules.viaDiameter(of);
        for (Polygon g : Geo.polygons(Geo.point(x, y).buffer(d / 2.0, 16))) {
          Obstacle o = new Obstacle(g, of, null); o.wired = true; o.viaDiameter = d; b.obstacles.add(o);
        }
        vias++;
      }
      { long t0 = System.nanoTime(); Set<Integer> not = new TreeSet<>(nets); for (Pair p : given.pairs) if (p.name().endsWith("raw")) { not.add(p.p()); not.add(p.n()); }
        List<String> n = new ArrayList<>(); for (WaysLeft.Way w : WaysLeft.shutPads(prepared(given), prepared(b), not)) { var c = w.via().getCentroid(); n.add(w.ball() + String.format(Locale.ROOT, "(%.2f, %.2f)", c.getX(), c.getY())); }
        System.out.println("PADS " + a[i].replaceAll(".*/([^/]+/[^/]+)$", "$1") + " shut in " + n.size() + " " + n + String.format(" %.1f s", (System.nanoTime() - t0) / 1e9)); }
      look(prepared(b), part, a[i].replaceAll(".*/([^/]+/[^/]+)$", "$1") + ": " + laid.size() + " pairs kept, " + traces + " traces, " + vias + " vias", nets);
    }
  }

  static void look(Board board, String part, String what, Set<Integer> kept) throws Exception {
    Dogbone.Result r = Breakout.place(board, Dogbone.DEPTH);
    System.out.println("## " + what + "\n" + r.said());
    Map<Integer, Pad> after = new HashMap<>();
    for (Pad p : r.board().pads) after.put(p.padId, p);
    var waysOf = Breakout.class.getDeclaredMethod("ways", Dogbone.Field.class, int.class, int.class, double[].class, double[].class);
    waysOf.setAccessible(true);
    Class<?> way = Class.forName("to.etc.rr.plan.Breakout$Way");
    var line = way.getDeclaredMethod("line"); line.setAccessible(true);
    var chan = way.getDeclaredMethod("channel"); chan.setAccessible(true);
    Room full = new Room(r.board()); full.measure();   // (with the stubs of the others in it)
    Room bare = new Room(board); bare.measure();       // (the pairs, no stub)
    Map<Integer, List<Integer>> nets = board.nets();
    Map<Integer, Pad> byId = new HashMap<>();
    for (Pad p : board.pads) byId.put(p.padId, p);
    int pairStubs = 0, wants = 0, pairWants = 0;
    for (Dogbone.Field f : Dogbone.fields(board)) {
      if (!f.comp().reference.equals(part)) continue;
      for (int k = 0; k < f.balls().size(); k++) {
        Pad ball = f.balls().get(k);
        int ring = f.ring(k);
        if (ball.netId < 0 || board.planeNets.contains(ball.netId) || !nets.containsKey(ball.netId) || ring >= Dogbone.DEPTH) continue;
        wants++;
        boolean own = kept.contains(ball.netId);
        if (own) pairWants++;
        if (after.get(ball.padId).boned >= 0) { if (own) pairStubs++; continue; }
        StringBuilder s = new StringBuilder();
        double[] from = ball.centre();
        double[] goal = null; double best = 1e9;
        for (int id : nets.get(ball.netId)) { Pad p = byId.get(id); if (p == null || f.comp().pads.contains(id)) continue; double[] c = p.centre(); double d = Math.hypot(c[0] - from[0], c[1] - from[1]); if (d < best) { best = d; goal = c; } }
        if (goal == null) continue;
        for (Object w : (List<?>) waysOf.invoke(null, f, k, ring, from, goal)) {
          @SuppressWarnings("unchecked") List<double[]> l = (List<double[]>) line.invoke(w);
          Geometry stub = Room.stub(board.rules, board.rules.local(), ball.netId, f.layer(), l, board.rules.drawn(ball.netId) / 2.0);
          s.append("\n      way ").append(String.format(Locale.ROOT, "to (%.2f, %.2f):", l.get(l.size() - 1)[0], l.get(l.size() - 1)[1]));
          Set<String> by = new LinkedHashSet<>();
          for (Room.Thing t : bare.refusers(stub, ball.netId, f.layer(), board.rules.clearance(ball.netId), false)) by.add((kept.contains(t.net()) ? "PAIR " : "") + name(board, t));
          if (by.isEmpty()) for (Room.Thing t : full.refusers(stub, ball.netId, f.layer(), board.rules.clearance(ball.netId), false)) by.add("then " + (kept.contains(t.net()) ? "PAIR-NET " : "") + name(r.board(), t));
          s.append(" ").append(by);
        }
        System.out.println("  none: " + ball.name + " ring " + ring + " " + board.netNames.get(ball.netId) + (own ? "  (of a kept pair)" : "") + s);
      }
    }
    System.out.println("  " + wants + " balls want one, " + pairWants + " of them of kept pairs, of which " + pairStubs + " got one");
    bones(r.board(), part, kept);
  }

  static void bones(Board board, String part, Set<Integer> kept) {
    Dogbone.Result r = Dogbone.place(board, Dogbone.DEPTH);
    System.out.println("  bones: " + r.said());
    Map<Integer, Pad> byId = new HashMap<>();
    for (Pad p : board.pads) byId.put(p.padId, p);
    Map<String, Integer> n = new TreeMap<>();
    Set<Integer> got = new HashSet<>();
    List<String> useless = new ArrayList<>();
    for (Dogbone.Bone b : r.bones()) {
      got.add(b.ball());
      Pad p = byId.get(b.ball());
      if (p.name.startsWith(part + "-") && kept.contains(p.netId)) useless.add(p.name);
    }
    List<String> none = new ArrayList<>();
    for (Dogbone.Field f : Dogbone.fields(board)) {
      if (!f.comp().reference.equals(part)) continue;
      for (int k = 0; k < f.balls().size(); k++) {
        Pad p = f.balls().get(k);
        if (p.netId < 0 || board.planeNets.contains(p.netId) || f.ring(k) < Dogbone.DEPTH || got.contains(p.padId) || !board.nets().containsKey(p.netId)) continue;
        if (!kept.contains(p.netId)) {
          Room room = new Room(board); room.measure();
          for (int n2 : board.nets().keySet()) room.widest = Math.max(room.widest, room.keepOf(n2));
          int i = f.lat().at()[k][0], j = f.lat().at()[k][1];
          StringBuilder t = new StringBuilder();
          for (int si = -1; si <= 1; si += 2) for (int sj = -1; sj <= 1; sj += 2) {
            double[] at = f.lat().point(i + si / 2.0, j + sj / 2.0);
            Set<String> by = new LinkedHashSet<>();
            Geometry disc = Pad.circlePolygon(at[0], at[1], board.rules.viaDiameter / 2.0);
            for (int l = 0; l < board.layers.size(); l++)
              for (Room.Thing th : room.refusers(disc, p.netId, l, board.rules.apart(p.netId, board.rules.viaClearance), true)) by.add((kept.contains(th.net()) ? "PAIR " : "") + board.layers.get(l) + " " + name(board, th));
            Geometry stub = Room.stub(board.rules, board.rules.local(), p.netId, f.layer(), List.of(p.centre(), at), board.rules.drawn(p.netId) / 2.0);
            for (Room.Thing th : room.refusers(stub, p.netId, f.layer(), board.rules.clearance(p.netId), false)) by.add("stub: " + (kept.contains(th.net()) ? "PAIR " : "") + name(board, th));
            t.append(String.format(Locale.ROOT, "\n        gap (%.2f, %.2f) ", at[0], at[1])).append(by.isEmpty() ? "free of the board: taken by another bone " : by);
          }
          System.out.println("    no bone: " + p.name + " ring " + f.ring(k) + " " + board.netNames.get(p.netId) + t);
        }
        none.add(p.name + (kept.contains(p.netId) ? "(pair)" : "") + " " + board.netNames.get(p.netId));
      }
    }
    System.out.println("  bones on balls of kept pairs: " + useless + "\n  deep balls of routed nets with none: " + none);
  }

  static String name(Board b, Room.Thing t) {
    return t.blocker().kind() + " " + b.netNames.getOrDefault(t.net(), "" + t.net()) + " " + t.blocker().name();
  }
}
