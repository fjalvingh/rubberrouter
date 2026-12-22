package to.etc.rr.io;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SesWidthTest {
  /** A width between two steps of the session's grid (0.1 um) is written as the wider, one on a step as it is. */
  @Test
  void aWidthIsNeverRoundedDown() {
    assertEquals("1982", Ses.w(0.19812, 10000.0));
    assertEquals("2000", Ses.w(0.2, 10000.0));
    assertEquals("1020", Ses.w(0.102, 10000.0));
    assertEquals("3048", Ses.w(0.3048, 10000.0));
    assertEquals("1000", Ses.w(0.30000000000000004 - 0.2, 10000.0));
  }
}
