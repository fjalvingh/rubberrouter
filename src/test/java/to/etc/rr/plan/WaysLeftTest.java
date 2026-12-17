package to.etc.rr.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import to.etc.rr.board.Board;
import to.etc.rr.board.Component;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;

/** The pads that copper laid first shuts in ({@link WaysLeft#shutPads}). */
public class WaysLeftTest {
  /** A row of five pins at 0.5 mm with a large pad of another net behind them, as a QFN's edge. */
  private static Board row() {
    Rules rules = new Rules(0.1, 0.1);
    rules.viaDiameter = 0.3;
    rules.viaDrill = 0.15;
    Board board = Board.rectangle(30, 30, rules, List.of("F.Cu", "B.Cu"));
    Component u = new Component("U1");
    for (int i = 0; i < 5; i++) {
      board.pads.add(Pad.rect(i, 15, 14 + 0.5 * i, 0.8, 0.25, i, 0, "U1-" + (i + 1), Set.of(0)));
      board.pads.add(Pad.rect(10 + i, 25, 5 + 4 * i, 0.8, 0.8, i, 0, "P" + (i + 1), Set.of(0)));
      u.pads.add(i);
    }
    board.pads.add(Pad.rect(5, 12.1, 15, 4.6, 6, 9, 0, "U1-6", Set.of(0)));
    u.pads.add(5);
    board.components.add(u);
    return board;
  }

  /**
   * A trace of the last pin's net down the front of the row leaves the pins behind it no place for
   * a via: they are told, each with its place in front of it, clear of the others'; the pin whose
   * trace it is, and the pads far from it, are not.
   */
  @Test
  void aTraceAlongARowOfPinsShutsInThoseBehindIt() {
    Board board = row();
    Board with = board.shallowCopy();
    with.obstacles = new ArrayList<>(board.obstacles);
    // (from pin 5 out, down past pins 4 to 1 and on; back round below the row to the large pad)
    for (var g : Geo.polygons(Geo.stroke(List.of(new double[] {15, 16}, new double[] {15.6, 15.8}, new double[] {15.6, 13.4}, new double[] {14, 13.4}), 0.05))) {
      Obstacle o = new Obstacle(g, 4, Set.of(0));
      o.wired = true;
      with.obstacles.add(o);
    }
    List<WaysLeft.Way> shut = WaysLeft.shutPads(board, with, Set.of(4));
    assertEquals(List.of("U1-1", "U1-2", "U1-3", "U1-4"), shut.stream().map(WaysLeft.Way::ball).toList());
    for (int i = 0; i < shut.size(); i++) {
      double[] at = {shut.get(i).via().getCentroid().getX(), shut.get(i).via().getCentroid().getY()};
      // (the pin at the end of the row has its nearest place past that end)
      assertTrue(i == 0 || at[0] > 15.5, "in front of the row, not at " + at[0] + ", " + at[1]);
      for (int j = 0; j < i; j++) {
        assertTrue(shut.get(i).via().distance(shut.get(j).via()) >= 0.1 - 1e-9);
      }
    }
    assertEquals(List.of(), WaysLeft.shutPads(board, board, Set.of(4)));
    assertEquals(3, WaysLeft.shutPads(board, with, Set.of(4, 0)).size()); // (none of the nets left out)
  }

  /**
   * A kept place is a little larger than its copper on every side: a pair pulled taut round it must
   * leave the ball its way with the pair's copper drawn a hair fuller than it is.
   */
  @Test
  void aKeptPlaceIsALittleLargerThanItsCopper() {
    var stub = Geo.polygons(Geo.stroke(List.of(new double[] {10, 10}, new double[] {10, 11}), 0.0635)).get(0);
    var via = Pad.circlePolygon(10, 11.5, 0.15);
    List<Obstacle> kept = new WaysLeft.Way("U1-A1", List.of(stub), 0, via).kept();
    assertEquals(2, kept.size());
    assertTrue(kept.get(0).shape.contains(stub.buffer(0.004)) && kept.get(1).shape.contains(via.buffer(0.004)));
    assertTrue(stub.buffer(0.006).contains(kept.get(0).shape) && via.buffer(0.006).contains(kept.get(1).shape));
    assertEquals(Set.of(0), kept.get(0).layers);
    assertEquals(null, kept.get(1).layers);
  }

  /**
   * A way out's place reaches a trace and its clearance past its end: copper of another net against
   * it there leaves a trace room to pass between that copper and the end of the way out beside it.
   */
  @Test
  void aWayOutsPlaceLeavesRoomToGoOnPastTheNextEnd() {
    Rules rules = new Rules(0.2, 0.1);
    double w = rules.drawn(3);
    double c = rules.clearance(3);
    var bone = new Dogbone.Bone(1, 2, 3, 3, 0, List.of(new double[] {10, 10}, new double[] {10, 12}));
    List<Obstacle> kept = new WaysLeft.Way("U1-A1", WaysLeft.onward(rules, bone), 0, null).kept();
    assertEquals(1, kept.size());
    double front = kept.get(0).shape.getEnvelopeInternal().getMaxY() + c; // (where the other copper may begin)
    double nextEnd = 12 + w / 2.0;
    assertTrue(front - nextEnd >= w + 2 * c, "room " + (front - nextEnd) + " of " + (w + 2 * c));
    assertTrue(front - nextEnd <= w + 2 * c + 0.01); // (and no more than that)
  }
}
