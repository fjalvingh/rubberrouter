package to.etc.rr.plan;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import org.locationtech.jts.geom.Geometry;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.geom.Geo;

/**
 * Where a via has room among the board's pads, vias, keepouts and edge ({@link Room}), for the
 * tidying of a finished routing: the traces are the caller's to test.
 */
public final class ViaRoom {
  private final Board board;
  private final Room room;
  private final double edge;
  private final java.util.Map<Double, Geometry> centres = new java.util.HashMap<>();
  private final Set<Geometry> gone = Collections.newSetFromMap(new IdentityHashMap<>());

  /** For {@code board}, its vias among its pads. */
  public ViaRoom(Board board) {
    this.board = board;
    room = new Room(board);
    room.measure();
    edge = board.rules.edgeClearanceOrDefault();
  }

  /** Whether {@code via}, put at (x, y), keeps what it must from everything but itself where it stands now. */
  public boolean fits(Pad via, double x, double y) {
    if (!centres.computeIfAbsent(via.radius, r -> Room.viaCentres(board, r, edge)).contains(Geo.point(x, y))) {
      return false;
    }
    Geometry disc = Pad.circlePolygon(x, y, via.radius);
    double keep = board.rules.apart(via.netId, board.rules.viaClearance(via));
    for (Geometry m : board.margin) {
      if (m.distance(disc) < edge) {
        return false;
      }
    }
    for (int i = 0; i < room.nlayers; i++) {
      for (Room.Thing t : room.refusers(disc, via.netId, i, keep, true)) {
        if (t.shape() != via.shape && !gone.contains(t.shape())) {
          return false;
        }
      }
    }
    return true;
  }

  /** {@code was} stands at {@code is} now. */
  public void moved(Pad was, Pad is) {
    gone.add(was.shape);
    gone.remove(is.shape);
    room.addVia(is);
  }
}
