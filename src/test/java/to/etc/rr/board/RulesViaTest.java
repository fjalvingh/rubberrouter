package to.etc.rr.board;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Polygon;
import to.etc.rr.geom.Geo;

/**
 * T116: what a via asks of foreign copper beyond the clearance, for a via of the board's size and for one of another: what
 * the hole clearance asks beyond its ring.
 */
class RulesViaTest {
  private static Rules rules() {
    Rules r = new Rules(0.2, 0.2);
    r.viaDiameter = 0.6;
    r.viaDrill = 0.3;
    r.viaClearance = 0.07; // (the board's own, not what the formula gives: to tell the two apart)
    r.holeClearance = 0.45;
    r.netVia.put(2, new double[] {0.8, 0.4}); // ring 0.2
    r.netVia.put(3, new double[] {1.6, 0.4}); // ring 0.6: wider than the hole asks
    return r;
  }

  private static Pad via(int net, double diameter, double drill) {
    Pad p = new Pad(1, net, (Polygon) Geo.buffer(Geo.point(0, 0), diameter / 2));
    p.isVia = true;
    p.radius = diameter / 2;
    p.drill = drill;
    return p;
  }

  @Test
  void aNetWithAViaOfItsOwnAsksWhatItsRingLeavesOfTheHoleClearance() {
    Rules r = rules();
    assertEquals(0.07, r.viaClearance(1), 1e-9);
    assertEquals(0.25, r.viaClearance(2), 1e-9);
    assertEquals(0.0, r.viaClearance(3), 1e-9);
    assertEquals(0.25, r.mostViaClearance(), 1e-9);
    r.holeClearance = 0; // (not known)
    assertEquals(0.07, r.viaClearance(2), 1e-9);
  }

  @Test
  void aViaGoesByItsOwnSize() {
    Rules r = rules();
    assertEquals(0.07, r.viaClearanceFor(0.6, 0.3), 1e-9); // the board's size
    assertEquals(0.25, r.viaClearanceFor(0.6, 0.2), 1e-9); // its drill only is other
    assertEquals(0.20, r.viaClearanceFor(0.8, 0.3), 1e-9); // its diameter only is other
    assertEquals(0.25, r.viaClearance(via(1, 0.8, 0.4)), 1e-9); // not the size of its net
    assertEquals(0.07, r.viaClearance(via(2, 0.6, 0.3)), 1e-9);
  }

  @Test
  void aViaWhoseSizeIsNotKnownGoesByItsNet() {
    Rules r = rules();
    assertEquals(0.25, r.viaClearance(via(2, 0.6, 0.0)), 1e-9);
    Pad p = via(2, 0.6, 0.3);
    p.radius = null;
    assertEquals(0.25, r.viaClearance(p), 1e-9);
  }

  @Test
  void twoViasKeepWhatTheMoreAskingOfThemAsks() {
    Rules r = rules();
    r.margin = 0.01;
    assertEquals(0.26, r.viaPair(1, 2), 1e-9);
    assertEquals(0.26, r.viaPair(2, 1), 1e-9);
    assertEquals(0.2, r.viaPair(1, 3), 1e-9); // neither asks more than the clearance
  }
}
