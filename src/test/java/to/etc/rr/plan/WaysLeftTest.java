package to.etc.rr.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;

/** The places kept free for what copper laid first shuts in ({@link WaysLeft}). */
public class WaysLeftTest {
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
