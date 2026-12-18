package to.etc.rr.realize;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** A trace that turns back at the end of a way out, pulled straight ({@link Tidy#pulled}). */
class TidyTest {
  // the way out of mainboard U1-A8, straight up 1 mm; its lead comes down from the upper right
  private static final List<double[]> WAY = List.of(new double[] {0, 0}, new double[] {0, 1});
  private static final List<double[]> BACK = List.of(new double[] {0, 1}, new double[] {0.1, 1.05}, new double[] {0.36, 0.9}, new double[] {0.4, 3});

  @Test
  void aHookIsCutByTheStraightPieceThatSavesMost() {
    List<double[]> got = Tidy.pulled(WAY, BACK, (piece, instead) -> true);
    assertNotNull(got);
    assertArrayEquals(new double[] {0, 0}, got.get(0), 1e-9);
    assertArrayEquals(new double[] {0.4, 3}, got.get(got.size() - 1), 1e-9);
    assertTrue(Relax.polylineLength(got) < 3.2, "still " + Relax.polylineLength(got) + " mm");
  }

  @Test
  void aPieceTheRulesForbidIsNotTaken() {
    assertNull(Tidy.pulled(WAY, BACK, (piece, instead) -> false));
    // only from half way up: the ball keeps the first half of its way out
    List<double[]> got = Tidy.pulled(WAY, BACK, (piece, instead) -> piece.get(0)[1] >= 0.5 - 1e-9);
    assertNotNull(got);
    assertEquals(0.0, got.get(1)[0], 1e-9);
    assertTrue(got.get(1)[1] >= 0.5 - 1e-9);
  }

  @Test
  void aTraceThatGoesOnIsLeftAsItIs() {
    assertNull(Tidy.pulled(WAY, List.of(new double[] {0, 1}, new double[] {0.5, 2}), (piece, instead) -> true));
  }

  @Test
  void tracesOfOneTrunkShareTheStretchBeforeTheyPart() {
    List<double[]> other = List.of(new double[] {0, 1}, new double[] {0.1, 1.05}, new double[] {0.36, 0.9}, new double[] {2, 0.9});
    double both = Math.hypot(0.1, 0.05) + Math.hypot(0.26, 0.15);
    assertEquals(both, Tidy.shared(List.of(BACK, other)), 1e-9);
    assertEquals(Relax.polylineLength(BACK), Tidy.shared(List.of(BACK)), 1e-9);
    assertEquals(0.0, Tidy.shared(List.of(BACK, List.of(new double[] {0, 1}, new double[] {-1, 1}))), 1e-9);
  }

  @Test
  void theStretchLeftOutIsTheOneThePieceReplaces() {
    Tidy.pulled(WAY, BACK, (piece, instead) -> {
      assertArrayEquals(piece.get(0), instead.get(0), 1e-9);
      assertArrayEquals(piece.get(1), instead.get(instead.size() - 1), 1e-9);
      return false;
    });
  }
}
