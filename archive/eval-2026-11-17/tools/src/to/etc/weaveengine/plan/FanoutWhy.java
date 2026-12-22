package to.etc.weaveengine.plan;

import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.Point;
import to.etc.weaveengine.Router;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Pad;
import to.etc.weaveengine.board.Pour;
import to.etc.weaveengine.board.Rules;
import to.etc.weaveengine.cli.Cli;
import to.etc.weaveengine.geom.Geo;

/** Scratch: for pads the fanout leaves on the empty board, which test turns each place down. */
public final class FanoutWhy {
  public static void main(String[] argv) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(argv[0], "--quiet")), new PrintStream(new java.io.ByteArrayOutputStream()));
    Board board = Router.neck(p.design().board).board();
    Rules rules = board.rules;
    List<Integer> ids = new ArrayList<>();
    for (String s : Files.readString(Path.of(argv[1])).trim().split("\\s+")) {
      ids.add(Integer.parseInt(s));
    }
    Map<Integer, Pad> byId = new HashMap<>();
    Map<Geometry, String> nameOf = new IdentityHashMap<>();
    for (Pad q : board.pads) {
      byId.put(q.padId, q);
      nameOf.put(q.shape, q.name);
    }
    double r = rules.viaDiameter / 2.0;
    boolean local = rules.local();
    double edge = rules.edgeClearanceOrDefault();
    Geometry insideVia = Geo.buffer(board.outline, -(edge + r));
    Geometry inEdge = Geo.buffer(board.outline, -edge);
    Room room = new Room(board);
    room.measure();
    int nlayers = board.layers.size();
    System.out.println("via clearance " + rules.viaClearance + ", margin " + rules.margin + ", widest " + room.widest);
    Map<String, Integer> tally = new TreeMap<>();
    for (int id : ids) {
      Pad pad = byId.get(id);
      int layer = 0;
      for (int i = 0; i < nlayers; i++) {
        if (pad.on(i)) {
          layer = i;
          break;
        }
      }
      final int L = layer;
      double keep = room.keepOf(pad.netId);
      double clearance = rules.clearance(pad.netId);
      double[] start = pad.centre();
      double half = (local ? rules.drawnIn(pad.netId, L, rules.maskAt(start[0], start[1], L)) : rules.drawn(pad.netId)) / 2.0;
      org.locationtech.jts.geom.Envelope env = pad.shape.getEnvelopeInternal();
      Map<String, Integer> why = new TreeMap<>();
      String[] firstStub = {null};
      Fanout.spot(
          pad,
          r,
          (x, y) -> {
            Point pt = Geo.point(x, y);
            if (!insideVia.contains(pt)) {
              why.merge("via off the board", 1, Integer::sum);
              return false;
            }
            boolean in = false;
            for (Pour pour : board.pours) {
              if (pour.net() == pad.netId && !pad.on(pour.layer()) && Geo.buffer(pour.outline(), -r).contains(pt)) {
                in = true;
              }
            }
            if (!in) {
              why.merge("via not in its plane", 1, Integer::sum);
              return false;
            }
            Geometry disc = Pad.circlePolygon(x, y, r);
            for (int i = 0; i < nlayers; i++) {
              if (!room.clear(disc, pad.netId, i, keep, true)) {
                why.merge("via too close to something on layer " + i, 1, Integer::sum);
                return false;
              }
            }
            Geometry stub = Room.stub(rules, local, pad.netId, L, List.of(start, new double[] {x, y}), half);
            if (!inEdge.contains(stub)) {
              why.merge("stub off the board", 1, Integer::sum);
              return false;
            }
            if (!room.clear(stub, pad.netId, L, clearance, false)) {
              why.merge("stub too close to something", 1, Integer::sum);
              if (firstStub[0] == null) {
                // what is it too close to?
                String near = "?";
                double best = 1e9;
                for (Room.Thing th : room.things.get(L)) {
                  if (th.net() != pad.netId) {
                    double dd = stub.distance(th.shape());
                    if (dd < best) {
                      best = dd;
                      near = nameOf.getOrDefault(th.shape(), th.net() == Room.KEEPOUT ? "keepout" : "other copper") + " at " + String.format("%.3f", dd);
                    }
                  }
                }
                firstStub[0] = near;
              }
              return false;
            }
            why.merge("LEGAL", 1, Integer::sum);
            return false;
          });
      String top = "no place tried";
      int most = -1;
      for (var e : why.entrySet()) {
        if (e.getValue() > most) {
          most = e.getValue();
          top = e.getKey();
        }
      }
      String kind = why.containsKey("LEGAL") ? "a legal place exists (taken by an earlier via in the real pass)" : why.containsKey("stub too close to something") ? "via places exist, every stub too close" : top;
      tally.merge(kind, 1, Integer::sum);
      System.out.println(pad.name + " net " + board.netNames.get(pad.netId) + " layer " + L + " pad " + String.format("%.2fx%.2f", env.getWidth(), env.getHeight()) + " stub width " + 2 * half + " clearance " + clearance + " via keep " + keep + ": " + why + (firstStub[0] != null ? " ; first stub blocked by " + firstStub[0] : ""));
    }
    System.out.println("SUMMARY " + tally);
  }
}
