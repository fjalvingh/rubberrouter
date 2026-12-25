package to.etc.rr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import to.etc.rr.board.Board;
import to.etc.rr.board.Component;
import to.etc.rr.board.Locals;
import to.etc.rr.board.Pad;
import to.etc.rr.board.Rules;

/** T78, {@code we.ends.shared}: the nets of a row of fine pins, whose end areas are nearly the same, share one. */
class EndsSharedTest {
  private static final int PINS = 8;
  private static final double PITCH = 0.38;

  /**
   * Trace and clearance 0.2 mm. U1 and U2, 20 mm apart: a row of eight upright pins each, 0.2 mm wide at 0.38 mm, every pin a
   * net of its own that goes to a round pad far off. A trace as wide as the pin cannot leave it between its neighbours,
   * so each net gets an end area, and that runs on along the row. (Not at 0.4 mm: the gap is then the trace's width
   * exactly, and whether a pin's neighbours are "within the trace's width of it" is a matter of rounding.)
   */
  private static Board board() {
    Rules rules = new Rules(0.2, 0.2);
    rules.minWidth = 0.1;
    rules.addMargin(0.01);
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

  /** The end areas made: the nets of each. */
  private static List<Set<Integer>> areas(Board narrowed) {
    List<Set<Integer>> out = new ArrayList<>();
    for (var e : narrowed.rules.locals.ends.entrySet()) {
      out.add(new TreeSet<>(e.getValue().nets()));
    }
    return out;
  }

  @Test
  void aRowOfPinsHasOneAreaForAllItsNets() {
    Board board = board();
    Router.Necked each = Router.ends(board, false);
    Router.Necked one = Router.ends(board, true);
    assertEquals(2 * PINS, areas(each.board()).size(), "as it was: an area a net");
    Set<Integer> first = new TreeSet<>();
    Set<Integer> second = new TreeSet<>();
    for (int i = 0; i < PINS; i++) {
      first.add(i);
      second.add(PINS + i);
    }
    assertEquals(List.of(first, second), areas(one.board()), "one a row; the other part's row is no part of it");
    assertEquals(each.ends(), one.ends(), "what is said of each net is the same");
    assertEquals(each.said(), one.said());
  }

  /** Each net is as narrow at its pin as with an area of its own, and as wide away from the row. */
  @Test
  void theWidthsAreAsWithAnAreaEach() {
    Board board = board();
    Board each = Router.ends(board, false).board();
    Board one = Router.ends(board, true).board();
    for (int net = 0; net < 2 * PINS; net++) {
      double x = 10 + 20 * (net / PINS) + PITCH * (net % PINS);
      double at = each.rules.widthAt(net, 0, x, 10.6);
      assertTrue(at < 0.2 - 1e-9, "narrowed at its pin: " + at);
      assertEquals(at, one.rules.widthAt(net, 0, x, 10.6), 1e-9, "net " + net + " at its pin");
      assertEquals(0.2, one.rules.widthAt(net, 0, x, 14.0), 1e-9, "net " + net + " away from the row");
    }
  }

  /** The area the nets share holds every net's own. */
  @Test
  void theSharedAreaHoldsEachNetsOwn() {
    Board board = board();
    Locals each = Router.ends(board, false).board().rules.locals;
    Locals one = Router.ends(board, true).board().rules.locals;
    for (var e : each.ends.entrySet()) {
      int net = e.getValue().nets().iterator().next();
      for (var s : one.ends.entrySet()) {
        if (s.getValue().nets().contains(net)) {
          assertTrue(one.areas.get(s.getKey()).shape.buffer(1e-6).covers(each.areas.get(e.getKey()).shape), "net " + net);
          assertEquals(e.getValue().width(), s.getValue().width(), 1e-9);
        }
      }
    }
  }

  /** A net of another width at the row keeps an area of its own: an area has one width. */
  @Test
  void anotherWidthIsAnotherArea() {
    Board board = board();
    board.rules.netWidth.put(3, 0.5);
    List<Set<Integer>> got = areas(Router.ends(board, true).board());
    assertTrue(got.contains(Set.of(3)), got::toString);
    assertEquals(3, got.size(), got::toString);
  }
}
