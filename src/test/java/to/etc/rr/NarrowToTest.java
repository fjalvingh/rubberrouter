package to.etc.rr;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** How far the repair narrows a gate at a broken rule ({@link Router#narrowTo}). */
class NarrowToTest {
  @Test
  void aGateIsNarrowedToNothingAtTheLeast() {
    assertEquals(2.0, Router.narrowTo(7.7, 3.0, true), 0.0); // a wire's room less than it carries
    assertEquals(0.0, Router.narrowTo(7.7, 1.0, true), 0.0);
    assertEquals(0.0, Router.narrowTo(7.7, 0.9, true), 0.0); // (without: -0.1, and over-full when empty)
    assertEquals(-0.1, Router.narrowTo(7.7, 0.9, false), 1e-12);
    assertEquals(0.5, Router.narrowTo(0.5, 3.0, true), 0.0); // never wider than it was
    assertEquals(-0.3, Router.narrowTo(-0.3, 0.9, true), 0.0);
  }
}
