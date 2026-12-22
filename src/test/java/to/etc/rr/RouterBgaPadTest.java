package to.etc.rr;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static to.etc.rr.RouterTest.route;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Geometry;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.geom.Geo;

/**
 * An 8 x 8 ball-grid array routed whole, with a pad of a ball's net under it.
 * A class of its own, as each class is run by one JVM: the slow ones so run side by side.
 */
class RouterBgaPadTest {
  /**
   * A deep ball of a BGA whose dog-bone via lands on a pad of its own net on the back (a decoupling
   * cap under the part): the two are one piece of copper to the decomposition, which joins the
   * pad, so no trace ends at the via; the dog-bone is kept all the same, the ball's only copper
   * (on the mainboard U1-H12's via on C1516-1 was dropped, the ball left with nothing, unreported).
   */
  @Test
  void aDogBoneWhoseViaTouchesAPadOfItsNetIsKept() {
    int n = 8;
    Board board = to.etc.rr.plan.DogboneTest.bga(n, Set.of());
    int ball = 3 * n + 3; // (ring 4)
    double[] c = null;
    for (Pad p : board.pads) {
      if (p.padId == ball) {
        c = p.centre();
      }
    }
    double[] far = null; // (the ball's pad on the ring round the array)
    for (Pad p : board.pads) {
      if (p.padId == n * n + ball) {
        far = p.centre();
      }
    }
    // a pad of its net on the back over the four gaps round it, reaching 4 mm towards its far pad:
    // its centre is nearer to that than the via is, so the tree joins the pad
    double len = Math.hypot(far[0] - c[0], far[1] - c[1]);
    double[] to = {c[0] + 4.0 * (far[0] - c[0]) / len, c[1] + 4.0 * (far[1] - c[1]) / len};
    org.locationtech.jts.geom.Geometry hull =
        Geo.union(List.of(Geo.box(c[0] - 0.65, c[1] - 0.65, c[0] + 0.65, c[1] + 0.65),
            Geo.box(to[0] - 0.65, to[1] - 0.65, to[0] + 0.65, to[1] + 0.65))).convexHull();
    board.pads.add(new Pad(5000, ball, (org.locationtech.jts.geom.Polygon) hull, "C9-1", Set.of(1)));
    RoutingResult result = route(board);
    Pad via = null;
    for (Pad p : result.board.pads) {
      if (p.isVia && p.boneOf == ball) {
        via = p;
      }
    }
    assertTrue(via != null, "the dog-bone of the ball is on the board");
    final Pad v = via;
    assertTrue(result.vias.stream().anyMatch(p -> p.padId == v.padId), "and its via is written");
  }
}
