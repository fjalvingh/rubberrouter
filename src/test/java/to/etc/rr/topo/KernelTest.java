package to.etc.rr.topo;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.Random;
import org.junit.jupiter.api.Test;

class KernelTest {
  /**
   * A half-edge gets its places once in a search, one block after the other, each at infinite
   * cost; in the next search, which begins the tables anew, what an earlier search left for a
   * half-edge is not taken for this search's, whatever stands at that place now.
   */
  @Test
  void aHalfEdgeGetsItsPlacesAnewInEverySearch() {
    Kernel.Workspace w = new Kernel.Workspace();
    w.ensure(40, 10);
    Random r = new Random(5L);
    for (int search = 0; search < 200; search++) {
      w.used = 0;
      int[] at = new int[80];
      int[] wires = new int[80];
      Arrays.fill(at, -1);
      int given = 0;
      for (int step = 0; step < 60; step++) {
        int h = r.nextInt(80);
        if (at[h] < 0) {
          wires[h] = r.nextInt(Kernel.SLOTS);
        }
        int b = w.base(h, wires[h]);
        if (at[h] < 0) {
          assertEquals(given, b, "a new block follows the last");
          at[h] = b;
          given += wires[h] + 1;
          for (int p = 0; p <= wires[h]; p++) {
            assertEquals(Double.POSITIVE_INFINITY, w.g[b + p], 0.0);
            assertEquals(h * Kernel.SLOTS + p, w.node[b + p]);
            w.g[b + p] = 1000.0 * search + h; // (as a search writes a cost)
          }
        } else {
          assertEquals(at[h], b, "the same block again");
          assertEquals(1000.0 * search + h, w.g[b], 0.0, "and what the search wrote there is kept");
        }
        assertEquals(given, w.used);
      }
    }
  }

  /** The search from the table of steps gives the index the halving gives, for any value. */
  @Test
  void searchSortedFromTheTableIsTheHalving() {
    Random r = new Random(11L);
    for (int round = 0; round < 400; round++) {
      int n = 16 + r.nextInt(300);
      double[] a = new double[n];
      double spread = round % 7 == 0 ? 1e-3 : 200.0;
      for (int i = 0; i < n; i++) {
        // (many equal values now and then, and clusters: steps with nothing and steps with much)
        a[i] = round % 3 == 0 ? Math.rint(r.nextDouble() * 20.0) : r.nextDouble() * r.nextDouble() * spread - 50.0;
      }
      Arrays.sort(a);
      if (!(a[n - 1] - a[0] > 1e-6 * n)) {
        continue;
      }
      int[] first = Kernel.firsts(a);
      double perX = first.length / (a[n - 1] - a[0]);
      for (int q = 0; q < 300; q++) {
        double v =
            switch (q % 10) {
              case 0 -> a[r.nextInt(n)];
              case 1 -> a[0] - r.nextDouble();
              case 2 -> a[n - 1] + r.nextDouble();
              case 3 -> Math.nextUp(a[r.nextInt(n)]);
              case 4 -> Math.nextDown(a[r.nextInt(n)]);
              default -> a[0] + r.nextDouble() * (a[n - 1] - a[0]);
            };
        assertEquals(Kernel.searchSorted(a, v), Kernel.searchSorted(a, first, perX, v), "at " + v);
      }
      for (double v : new double[] {Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY, -1e300, 1e300}) {
        assertEquals(Kernel.searchSorted(a, v), Kernel.searchSorted(a, first, perX, v), "at " + v);
      }
    }
  }
}
