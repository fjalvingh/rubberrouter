package to.etc.rr.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CarryTest {
  /** Review 3, E4: 13 mm at 0.165 mm is about 40 milliohm, good for some 0.6 A at a 10 C rise. */
  @Test
  void aNarrowRunToAPowerBall() {
    assertEquals(0.0387, Carry.ohms(13.0, 0.165), 1e-4);
    assertEquals(0.648, Carry.amps(0.165, true), 1e-3);
    assertEquals(Carry.amps(0.165, true) / 2.0, Carry.amps(0.165, false), 1e-12);
    assertEquals("13.0 mm, 39 milliohm, 0.65 A", Carry.said(13.0, Carry.ohms(13.0, 0.165), Carry.amps(0.165, true)));
  }
}
