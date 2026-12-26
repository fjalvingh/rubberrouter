package to.etc.rr.topo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import to.etc.rr.TestBoards;
import to.etc.rr.util.Rng;

/**
 * {@link PlanarMap#vertexNets} and {@link PlanarMap#sitePads}: what the map keeps of its via sites is what it
 * works out anew.
 */
class VertexNetsTest {
  /** A site at the middle of a random triangle; null where none fits. */
  private static Site make(PlanarMap pmap, TopoState state, Rng rng, int pad) {
    int t = (int) (rng.random() * pmap.numTriangles);
    double[] at = {pmap.triCen[2 * t], pmap.triCen[2 * t + 1]};
    try {
      return Sites.create(pmap, state, t, at, pad);
    } catch (RuntimeException e) {
      return null;
    }
  }

  @Test
  void theKeptTableFollowsTheViaSites() {
    boolean was = PlanarMap.checkVertexNets;
    boolean wasPads = PlanarMap.checkSitePads;
    PlanarMap.checkVertexNets = true; // every vertexNets() below compares the two tables
    PlanarMap.checkSitePads = true; // and every sitePads() the sites by net
    try {
      for (int size : new int[] {6, 14}) {
        PlanarMap pmap = PlanarMap.build(TestBoards.gridBoard(size, 10.0, 3, 1.0), 0);
        TopoState state = new TopoState(pmap);
        Rng rng = new Rng(23 + size);
        int ofPads = 0;
        for (int v = 0, n = pmap.numVertices; v < n; v++) {
          ofPads += pmap.vertexNets()[v] >= 0 ? 1 : 0;
        }
        assertTrue(ofPads > 0, "the pads' corners have their nets");
        assertTrue(pmap.sitePads(-1).isEmpty() && pmap.sitePads(3).isEmpty(), "no via site yet");
        int room = pmap.vertexNets().length;
        List<Site> sites = new ArrayList<>();
        int made = 0;
        int moved = 0;
        int gone = 0;
        int named = 0;
        int undone = 0;
        int back = 0;
        for (int step = 0; step < 600; step++) {
          double pick = rng.random();
          if (sites.isEmpty() || pick < 0.35) {
            Site site = make(pmap, state, rng, 100000 + step);
            if (site != null) {
              sites.add(site);
              made++;
            }
          } else if (pick < 0.55) {
            Site site = sites.get((int) (rng.random() * sites.size()));
            double reach = Double.POSITIVE_INFINITY;
            for (int e : site.spokes) {
              reach = Math.min(reach, pmap.edgeLen[e]);
            }
            double angle = rng.random() * 2 * Math.PI;
            double[] to = {
              site.centre[0] + 0.3 * reach * Math.cos(angle), site.centre[1] + 0.3 * reach * Math.sin(angle)
            };
            moved += Sites.move(pmap, state, site, to) ? 1 : 0;
          } else if (pick < 0.8) {
            Site site = sites.get((int) (rng.random() * sites.size()));
            int net = rng.random() < 0.3 ? -1 : (int) (rng.random() * 7);
            Sites.setNet(pmap, state, site, net);
            named++;
            for (int v : site.verts) {
              assertEquals(net, pmap.vertexNets()[v], "the corner of a via of net " + net);
            }
            assertTrue(pmap.sitePads(net).contains(site.pad), "among the sites of net " + net);
          } else if (pick < 0.9) {
            int k = (int) (rng.random() * sites.size());
            Site site = sites.get(k);
            if (Sites.delete(pmap, state, site)) {
              sites.remove(k);
              gone++;
              for (int v : site.verts) {
                assertEquals(-1, pmap.vertexNets()[v], "the corner of a site that is gone");
              }
              assertTrue(!pmap.sitePads(-1).contains(site.pad), "no longer among the sleeping sites");
            }
          } else {
            // A few sites made and given a net and a sleeping one taken out (only those can be),
            // then all of it undone by the map's log: the one taken out is back, asleep.
            int mark = Sites.log(pmap).size();
            for (int i = 0; i < 4; i++) {
              Site site = make(pmap, state, rng, 200000 + 10 * step + i);
              if (site != null) {
                Sites.setNet(pmap, state, site, 3);
                pmap.vertexNets();
                pmap.sitePads(3);
              }
            }
            Site old = sites.get((int) (rng.random() * sites.size()));
            boolean out = old.net < 0 && Sites.delete(pmap, state, old);
            pmap.vertexNets();
            pmap.sitePads(-1);
            Sites.rewind(pmap, mark);
            undone++;
            if (out) {
              back++;
              for (int v : old.verts) {
                assertEquals(-1, pmap.vertexNets()[v], "the corner of a site that is back");
              }
              assertTrue(pmap.sitePads(-1).contains(old.pad), "back among the sleeping sites");
            }
          }
          pmap.vertexNets();
          List<Integer> asleep = pmap.sitePads(-1);
          for (int i = 1; i < asleep.size(); i++) {
            assertTrue(asleep.get(i - 1) < asleep.get(i), "in order of pad");
          }
          if (step % 50 == 0) {
            assertEquals(asleep, pmap.copy().sitePads(-1), "the copy's sleeping sites");
            int[] own = pmap.vertexNets();
            int[] copied = pmap.copy().vertexNets();
            for (int v = 0; v < pmap.numVertices; v++) {
              assertEquals(own[v], copied[v], "the copy's net of vertex " + v);
            }
          }
        }
        assertTrue(
            made > 50 && moved > 20 && gone > 10 && named > 50 && undone > 20 && back > 5,
            "sites made " + made + ", moved " + moved + ", taken out " + gone + ", given a net " + named
                + ", undone " + undone + ", back " + back);
        assertTrue(pmap.vertexNets().length > room, "the table grew with the map: " + room);
      }
    } finally {
      PlanarMap.checkVertexNets = was;
      PlanarMap.checkSitePads = wasPads;
    }
  }
}
