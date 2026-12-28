package to.etc.rr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Geometry;
import to.etc.rr.board.Board;
import to.etc.rr.board.Component;
import to.etc.rr.board.Locals;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;
import to.etc.rr.geom.Geo;

/**
 * T78, {@code we.ends.toNeck}: a part most of whose pads are only pinched is left to the neck inside its courtyard, and
 * gets its end areas only where no neck comes.
 */
class EndsToNeckTest {
  private static final int PINS = 8;
  private static final double PITCH = 0.38;

  /**
   * Trace and clearance 0.2 mm. U1 with a courtyard and U2 without: a row of eight upright pins each, 0.2 mm wide at
   * 0.38 mm, every pin a net of its own that goes to a round pad far off: each pin is as wide as the trace and pinched.
   */
  private static Board board() {
    Rules rules = new Rules(0.2, 0.2);
    rules.minWidth = 0.1;
    rules.addMargin(0.01);
    rules.locals = new Locals();
    rules.locals.courtyards.put("U1", new Geometry[] {Geo.box(9.5, 9.0, 13.2, 11.0), null});
    Board board = Board.rectangle(60, 30, rules, null);
    int id = 0;
    for (int part = 0; part < 2; part++) {
      Component c = new Component("U" + (part + 1));
      for (int i = 0; i < PINS; i++) {
        int net = part * PINS + i;
        board.netNames.put(net, "N" + net);
        board.pads.add(Pad.rect(id, 10 + 20 * part + PITCH * i, 10, 0.2, 0.9, net, 0.0, c.reference + "-" + (i + 1), Set.of(0)));
        c.pads.add(id++);
        board.pads.add(Pad.circle(id++, 8 + 20 * part + 2.5 * i, 24, 0.5, net));
      }
      board.components.add(c);
    }
    return board;
  }

  /**
   * A row whose gap is the trace's width exactly (0.2 mm pins at 0.4 mm, the trace 0.2): the end area of every pin
   * reaches over the whole row. The distance between two pins comes out a little under or over 0.2 by where they stand.
   */
  @Test
  void aRowWhoseGapIsTheTracesWidthIsBesideEveryPin() {
    Rules rules = new Rules(0.2, 0.2);
    rules.minWidth = 0.1;
    rules.addMargin(0.01);
    Board board = Board.rectangle(60, 30, rules, null);
    Component c = new Component("U1");
    for (int i = 0; i < PINS; i++) {
      board.netNames.put(i, "N" + i);
      board.pads.add(Pad.rect(i, 10 + 0.4 * i, 10, 0.2, 0.9, i, 0.0, "U1-" + (i + 1), Set.of(0)));
      c.pads.add(i);
    }
    board.components.add(c);
    for (Pad pad : board.pads) {
      Geometry zone = Router.endZone(board, pad, 0.2);
      for (Pad other : board.pads) {
        assertTrue(zone.contains(other.shape), "the area of " + pad.name + " reaches over " + other.name);
      }
    }
  }

  /** The pads of U1: the even ids below 16. */
  private static Set<Integer> pinsOfU1() {
    Set<Integer> out = new TreeSet<>();
    for (int i = 0; i < PINS; i++) {
      out.add(2 * i);
    }
    return out;
  }

  @Test
  void thePartWithACourtyardIsLeftToItsNeck() {
    Board board = board();
    Map<Integer, Double> left = Router.leftToNeck(board);
    assertEquals(pinsOfU1(), new TreeSet<>(left.keySet()), "U1's pins; U2 has no courtyard, so no neck can come");
    for (double end : left.values()) {
      assertTrue(end < 0.2 - 1e-9 && end >= 0.1, "the width its end needs: " + end);
    }
    Router.Necked n = Router.ends(board, true, left.keySet(), null);
    Set<Integer> nets = new TreeSet<>();
    for (Router.EndNarrowed e : n.ends()) {
      nets.add(e.net());
    }
    assertEquals(Set.of(8, 9, 10, 11, 12, 13, 14, 15), nets, "end areas for U2's nets only");
    assertEquals(0.2, n.board().rules.widthAt(0, 0, 10, 10.6), 1e-9, "no end area at U1");
  }

  /** One pinched pin among many that are not: the part is not necked for its sake, the pin keeps its end area. */
  @Test
  void aPartWithFewSuchPadsKeepsItsEndAreas() {
    Board board = board();
    Component u1 = board.components.get(0);
    for (int i = 0; i < PINS + 1; i++) {
      int id = 100 + i;
      board.netNames.put(id, "W" + i);
      board.pads.add(Pad.rect(id, 10 + 2.0 * i, 6, 0.5, 0.9, id, 0.0, "U1-" + (20 + i), Set.of(0)));
      u1.pads.add(id);
    }
    assertEquals(Map.of(), Router.leftToNeck(board), "eight of seventeen");
  }

  /** A pad left out is given its end area after all unless a neck holds it and is narrow enough. */
  @Test
  void aPadNoNeckNarrowsEnoughGetsItsEndArea() {
    Board board = board();
    Map<Integer, Double> left = Router.leftToNeck(board);
    assertEquals(pinsOfU1(), Router.notNecked(board, left), "no neck at all");
    Set<Integer> nets = Set.of(0, 1, 2, 3, 4, 5, 6, 7);
    // (the pins stand 0.18 mm apart where 0.21 is asked: their ends are 0.135 mm)
    Board necked = withNeck(board, nets, 0.12);
    assertEquals(Set.of(), Router.notNecked(necked, left), "the neck is narrower than their ends");
    assertEquals(pinsOfU1(), Router.notNecked(withNeck(board, nets, 0.16), left), "a neck wider than their ends");
    assertEquals(Set.of(6), Router.notNecked(withNeck(board, Set.of(0, 1, 2, 4, 5, 6, 7), 0.12), left), "a neck that is not its net's");
    // and those get their areas, they alone
    Router.Necked n = Router.ends(board, true, Set.of(), Set.of(6));
    assertEquals(1, n.ends().size());
    assertEquals(3, n.ends().get(0).net());
  }

  private static Board withNeck(Board board, Set<Integer> nets, double width) {
    Board out = board.shallowCopy();
    out.rules = board.rules.copy();
    Locals l = board.rules.locals.copy();
    int bit = l.area("neck-down of U1", board.rules.locals.courtyards.get("U1")[0], null);
    l.ends.put(bit, new Locals.End(nets, width));
    out.rules.locals = l;
    return out;
  }
}
