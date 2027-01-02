package to.etc.rr.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** A via gives way with every connection routed through it ({@link Ripup#owners}). */
class RipupOwnersTest {
  @Test
  void aViaTwoConnectionsPassThroughIsOwnedByBoth() {
    Context ctx = ContextTest.routed(PlanBoards.crossingBoard(6));
    List<Connection> two = new ArrayList<>();
    for (Connection c : ctx.conns.values()) {
      if (c.parent == null && two.size() < 2) {
        two.add(c);
      }
    }
    assertEquals(2, two.size());
    int via = 9000; // (one via's pad, in the way of a third: both that pass through it have to give way for it to move)
    int alone = 9001;
    two.get(0).sites = new int[] {via, alone};
    two.get(1).sites = new int[] {via};

    Map<Integer, Set<Integer>> owners = Ripup.owners(ctx);

    assertTrue(Ripup.VIA_OWNERS);
    assertEquals(Set.of(two.get(0).whole(), two.get(1).whole()), owners.get(via));
    assertEquals(Set.of(two.get(0).whole()), owners.get(alone));
  }
}
