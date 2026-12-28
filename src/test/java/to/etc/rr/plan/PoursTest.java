package to.etc.rr.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Polygon;
import to.etc.rr.board.Board;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Pour;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;

/** {@link Pours}: a pour on a layer that carries traces is an island of its net or a flood. */
class PoursTest {
  static final int ISLE = 10;
  static final int FLOOD = 11;
  static final int PLANE = 12;
  static final int OTHER = 13;

  /**
   * Three layers, the middle one a power layer. Net ISLE: two pads in a pour on F.Cu with nothing
   * else in it. Net FLOOD: a pour on B.Cu round a pad of OTHER. Net PLANE: a pour on the power layer,
   * whatever is in it.
   */
  static Board board() {
    Board b = Board.rectangle(40, 20, new Rules(0.2, 0.15), List.of("F.Cu", "In1.Cu", "B.Cu"));
    b.powerLayers = new LinkedHashSet<>(Set.of(1));
    b.netNames = Map.of(ISLE, "ISLE", FLOOD, "FLOOD", PLANE, "PLANE", OTHER, "OTHER");
    b.pads.add(Pad.rect(0, 5, 5, 1, 1, ISLE, 0, "I1", Set.of(0)));
    b.pads.add(Pad.rect(1, 9, 5, 1, 1, ISLE, 0, "I2", Set.of(0)));
    b.pads.add(Pad.rect(2, 25, 5, 1, 1, FLOOD, 0, "F1", Set.of(2)));
    b.pads.add(Pad.rect(3, 30, 5, 1, 1, OTHER, 0, "O1", Set.of(2)));
    b.pads.add(Pad.rect(4, 35, 15, 1, 1, PLANE, 0, "P1", null));
    b.pads.add(Pad.rect(5, 32, 15, 1, 1, OTHER, 0, "O2", null));
    b.pads.add(Pad.rect(6, 15, 15, 1, 1, FLOOD, 0, "F2", Set.of(0)));
    b.pours = new ArrayList<>(List.of(
        new Pour(ISLE, 0, Geo.box(3, 3, 11, 7)),
        new Pour(FLOOD, 2, Geo.box(20, 2, 38, 8)),
        new Pour(PLANE, 1, Geo.box(1, 1, 39, 19))));
    b.planeNets = new LinkedHashSet<>(Set.of(ISLE, FLOOD, PLANE));
    return b;
  }

  @Test
  void anIslandStaysItsNetsCopperAFloodJoinsNothing() {
    Board b = board();
    int pads = b.pads.size();
    Pours.Sorted s = Pours.sort(b);
    Board out = s.board();
    // the plane is a pour still; the flood is not, and its net is routed; the island's net, which
    // has no plane, is routed too, its island a pad of it
    assertEquals(Set.of(PLANE), out.planeNets);
    assertEquals(1, out.pours.size());
    assertTrue(out.pours.stream().noneMatch(p -> p.net() == FLOOD));
    // the island is a pad of its net, on its layer, that its pour holds
    assertEquals(pads + 1, out.pads.size());
    Pad island = out.pads.get(out.pads.size() - 1);
    assertEquals(ISLE, island.netId);
    assertEquals(Set.of(0), island.layers);
    assertTrue(island.shape.contains(Geo.point(island.centre()[0], island.centre()[1])));
    // both nets are routed; the island touches the pads in it, which are joined by it so
    assertTrue(out.nets().containsKey(FLOOD));
    assertEquals(3, out.nets().get(ISLE).size());
    assertTrue(island.shape.intersects(out.pads.get(0).shape) && island.shape.intersects(out.pads.get(1).shape));
    assertTrue(s.said().contains("1 kept as their nets' copper"), s.said());
    assertTrue(s.said().contains("1 left to the fill"), s.said());
    assertTrue(s.said().contains("routed as traces, having no plane (an island a pad of its net): FLOOD, ISLE"), s.said());
    // the input is not changed
    assertEquals(pads, b.pads.size());
    assertEquals(3, b.pours.size());
  }

  /** A pour on a trace layer that holds none of its own pads there is a plane reached by vias. */
  @Test
  void aPourWithoutItsOwnPadsOnItsLayerStaysAPlane() {
    Board b = board();
    b.pours = new ArrayList<>(List.of(new Pour(ISLE, 2, Geo.box(1, 10, 18, 19)))); // (B.Cu: I1, I2 are on F.Cu)
    Pours.Sorted s = Pours.sort(b);
    assertSame(b, s.board());
    assertEquals("", s.said());
  }

  /** An island of a net that has a plane as well stays a pour: its pads reach the plane through vias. */
  @Test
  void anIslandOfANetWithAPlaneStaysAPour() {
    Board b = board();
    b.pours.add(new Pour(ISLE, 1, Geo.box(1, 10, 18, 19)));
    Board out = Pours.sort(b).board();
    assertTrue(out.planeNets.contains(ISLE));
    assertEquals(2, out.pours.stream().filter(p -> p.net() == ISLE).count());
    assertFalse(out.nets().containsKey(ISLE));
  }

  /**
   * An inner plane on a layer the DSN calls a signal layer holds other nets' through-hole pads (with
   * a hole round each): a plane still (ulx3s's GND on In2.Cu), not a flood.
   */
  @Test
  void aPourRoundOtherNetsThroughHolePadsIsAPlane() {
    Board b = board();
    b.pads.add(Pad.rect(7, 6, 15, 1, 1, ISLE, 0, "I3", null)); // (through-hole pads: on every layer)
    b.pads.add(Pad.rect(8, 9, 15, 1, 1, OTHER, 0, "O3", null));
    b.pours = new ArrayList<>(List.of(new Pour(ISLE, 2, Geo.box(1, 10, 18, 19))));
    Pours.Sorted s = Pours.sort(b);
    assertSame(b, s.board());
    assertEquals(Pours.THROUGH, Pours.foreign(b, b.pours.get(0)));
  }

  /**
   * On a board of one layer a pour round other nets' pads is a flood, through-hole pads or not: the
   * traces have no other layer, and its net is routed.
   */
  @Test
  void onABoardOfOneLayerAPourRoundOtherNetsPadsIsAFlood() {
    Board b = Board.rectangle(40, 20, new Rules(0.2, 0.15), List.of("F.Cu"));
    b.netNames = Map.of(FLOOD, "FLOOD", OTHER, "OTHER");
    b.pads.add(Pad.rect(0, 5, 5, 1, 1, FLOOD, 0, "F1", null));
    b.pads.add(Pad.rect(1, 30, 5, 1, 1, FLOOD, 0, "F2", Set.of(0)));
    b.pads.add(Pad.rect(2, 15, 5, 1, 1, OTHER, 0, "O1", null));
    b.pads.add(Pad.rect(3, 20, 5, 1, 1, OTHER, 0, "O2", Set.of(0)));
    b.pours = new ArrayList<>(List.of(new Pour(FLOOD, 0, Geo.box(1, 1, 39, 19))));
    b.planeNets = new LinkedHashSet<>(Set.of(FLOOD));
    assertEquals(Pours.SURFACE, Pours.foreign(b, b.pours.get(0)));
    Pours.Sorted s = Pours.sort(b);
    assertTrue(s.board().pours.isEmpty(), s.said());
    assertFalse(s.board().planeNets.contains(FLOOD), s.said());
  }

  @Test
  void aBoardWithPlanesOnlyIsLeftAsItIs() {
    Board b = board();
    b.pours = new ArrayList<>(List.of(b.pours.get(2)));
    Pours.Sorted s = Pours.sort(b);
    assertSame(b, s.board());
    assertEquals("", s.said());
  }

  /**
   * T69: a pour round one pad of its net is left out by the DSN reader; with {@code we.pours.join} it
   * is an island, unless a pad of another net is in it or it is on a power layer.
   */
  @Test
  void aPourRoundOnePadIsAnIslandWithTheSwitch() {
    Board b = board();
    b.pours = new ArrayList<>();
    b.planeNets = new LinkedHashSet<>();
    b.loosePours = new ArrayList<>(List.of(
        new Pour(ISLE, 0, Geo.box(3, 3, 7, 12)), // (round I1 alone)
        new Pour(FLOOD, 2, Geo.box(20, 2, 38, 8)), // (O1 is in it)
        new Pour(PLANE, 1, Geo.box(1, 1, 39, 19)),
        new Pour(OTHER, 0, Geo.box(12, 2, 18, 8)))); // (no pad in it)
    assertEquals("", Pours.sort(b, false).said());
    Pours.Sorted s = Pours.sort(b, true);
    assertEquals(b.pads.size() + 1, s.board().pads.size());
    Pad island = s.board().pads.get(s.board().pads.size() - 1);
    assertEquals(ISLE, island.netId);
    assertEquals(Set.of(0), island.layers);
    assertTrue(s.board().planeNets.isEmpty());
    assertTrue(s.said().contains("1 kept as their nets' copper (nothing else in them): ISLE"), s.said());
  }

  /** A neighbour's pad that sticks over a pour's border is cut out of it; one inside makes it a flood still. */
  @Test
  void aPadOverTheBorderIsCutOut() {
    Board b = board();
    b.pads.add(Pad.rect(7, 11.2, 5, 1, 1, OTHER, 0, "O3", Set.of(0))); // (0.3 mm into ISLE's pour)
    assertTrue(Pours.sort(b, false).said().contains("2 left to the fill"));
    Pours.Sorted s = Pours.sort(b, true);
    Pad island = s.board().pads.get(s.board().pads.size() - 1);
    assertEquals(ISLE, island.netId);
    assertTrue(island.shape.distance(b.pads.get(7).shape) >= 0.15 - 1e-3, "its clearance kept");
    assertTrue(island.shape.intersects(b.pads.get(0).shape) && island.shape.intersects(b.pads.get(1).shape));
    assertTrue(s.said().contains("1 left to the fill (other nets' pads in them; routed as if not there): FLOOD"), s.said());
  }

  /**
   * What two pads over the border leave between them, narrower than the zone's least width, is no
   * copper in the fill: the pour is two pieces, not one.
   */
  @Test
  void aNeckNarrowerThanTheZonesLeastWidthIsNoCopper() {
    for (double least : new double[] {0.1, 0.25}) {
      Board b = Board.rectangle(30, 20, new Rules(0.2, 0.2), List.of("F.Cu"));
      b.netNames = Map.of(ISLE, "ISLE", OTHER, "OTHER");
      b.pads.add(Pad.rect(0, 5, 10, 1, 1, ISLE, 0, "A", Set.of(0)));
      b.pads.add(Pad.rect(1, 15, 10, 1, 1, ISLE, 0, "B", Set.of(0)));
      // (the pour 8 to 12 high; between the two pads 0.55 is free, less 0.2 of clearance a side: 0.15)
      b.pads.add(Pad.rect(2, 10, 12, 1, 3.45, OTHER, 0, "O1", Set.of(0)));
      b.pads.add(Pad.rect(3, 10, 8, 1, 3.45, OTHER, 0, "O2", Set.of(0)));
      Pour pour = new Pour(ISLE, 0, Geo.box(3, 8.1, 17, 11.9), new Pour.Fill(0.0, least, 0.0, 0.0, Pour.Join.SOLID));
      assertEquals(least < 0.15 ? 1 : 2, Pours.cut(b, pour).size(), "least width " + least);
    }
  }

  /** The same where the pour is drawn with the narrow strip and no pad is cut out of it. */
  @Test
  void aStripDrawnNarrowerThanTheZonesLeastWidthIsNoCopper() {
    for (double least : new double[] {0.1, 0.2}) {
      Board b = Board.rectangle(30, 20, new Rules(0.2, 0.2), List.of("F.Cu"));
      b.netNames = Map.of(ISLE, "ISLE", OTHER, "OTHER");
      b.pads.add(Pad.rect(0, 5, 10, 1, 1, ISLE, 0, "A", Set.of(0)));
      b.pads.add(Pad.rect(1, 15, 10, 1, 1, ISLE, 0, "B", Set.of(0)));
      // (a strip of 0.15 joins the two halves)
      Polygon drawn = (Polygon) Geo.box(3, 8, 8, 12).union(Geo.box(7.9, 9.925, 12.1, 10.075)).union(Geo.box(12, 8, 17, 12));
      Pour pour = new Pour(ISLE, 0, drawn, new Pour.Fill(0.0, least, 0.0, 0.0, Pour.Join.SOLID));
      assertEquals(least < 0.15 ? 1 : 2, Pours.cut(b, pour).size(), "least width " + least);
    }
  }

  /** A pad walled in by its neighbours, closer than a trace needs: routed by way of its pour. */
  @Test
  void aWalledInPadIsRoutedThroughItsPour() {
    Board b = Board.rectangle(30, 20, new Rules(0.2, 0.2), List.of("F.Cu"));
    b.netNames = Map.of(ISLE, "ISLE", OTHER, "OTHER");
    b.pads.add(Pad.rect(0, 5, 10, 0.3, 1, ISLE, 0, "U-1", Set.of(0)));
    b.pads.add(Pad.rect(1, 25, 10, 1, 1, ISLE, 0, "R-1", Set.of(0)));
    b.pads.add(Pad.rect(2, 4.5, 10, 0.5, 3, -1, 0, "U-2", Set.of(0)));
    b.pads.add(Pad.rect(3, 5.5, 10, 0.5, 3, -1, 0, "U-3", Set.of(0)));
    b.pads.add(Pad.rect(4, 5, 9, 0.4, 0.4, -1, 0, "U-4", Set.of(0)));
    b.loosePours = new ArrayList<>(List.of(new Pour(ISLE, 0, Geo.box(4.9, 10.35, 5.1, 14))));
    assertEquals(Pours.JOIN ? 0 : 1, to.etc.rr.Router.routeBoard(b).stats.unreachable, "without the pour as copper (the switch off)");
    Board with = Pours.sort(b, true).board();
    to.etc.rr.RoutingResult r = to.etc.rr.Router.routeBoard(with);
    assertEquals(0, r.stats.unreachable);
    assertEquals(0, r.unrouted.size());
    assertTrue(r.violations.isEmpty(), r.violations::toString);
  }
}
