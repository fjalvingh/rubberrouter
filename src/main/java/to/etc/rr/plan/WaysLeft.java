package to.etc.rr.plan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.locationtech.jts.geom.Polygon;
import to.etc.rr.board.Board;
import to.etc.rr.board.Obstacle;
import to.etc.rr.board.Pad;

/**
 * The balls of area arrays that the pairs laid first shut in ({@code PairsFirst}, {@code
 * -Dwe.pairs.leaveWays}): those that have a way out ({@link Breakout}) or a dog-bone ({@link Dogbone})
 * on the board without the pairs, and neither with the pairs kept on it.
 */
public final class WaysLeft {
  private WaysLeft() {}

  /** A ball's way on the board without the pairs: the ball's name and the way's copper (a stub, and a dog-bone's via). */
  public record Way(String ball, List<Polygon> stub, int layer, Polygon via) {
    /** The way as copper of no net, which the pairs go round: the stub on its layer, the via on every layer. */
    public List<Obstacle> kept() {
      List<Obstacle> out = new ArrayList<>();
      for (Polygon p : stub) {
        out.add(new Obstacle(p, -1, Set.of(layer)));
      }
      if (via != null) {
        out.add(new Obstacle(via, -1, null));
      }
      for (Obstacle o : out) {
        o.copper = true;
      }
      return out;
    }
  }

  /** One board's ways: what {@link Breakout#place} and {@link Dogbone#place} give, as the router asks them. */
  private static List<Dogbone.Result> ways(Board board, Options options) {
    boolean bones = options.dogbone && options.vias;
    List<Dogbone.Result> out = new ArrayList<>();
    if (options.breakout) {
      Dogbone.Result r = Breakout.place(board, bones ? options.dogboneDepth : Integer.MAX_VALUE);
      out.add(r);
      board = r.board();
    }
    if (bones) {
      out.add(Dogbone.place(board, options.dogboneDepth));
    }
    return out;
  }

  /**
   * The ways on {@code without} of the balls that have none on {@code with} (the same board with the
   * pairs kept on it), in the order they are laid; none of the nets {@code not} (the pairs').
   */
  public static List<Way> shut(Board without, Board with, Options options, Set<Integer> not) {
    Set<Integer> have = new HashSet<>();
    for (Dogbone.Result r : ways(with, options)) {
      for (Dogbone.Bone b : r.bones()) {
        have.add(b.ball());
      }
    }
    List<Way> out = new ArrayList<>();
    for (Dogbone.Result r : ways(without, options)) {
      Map<Integer, Pad> byId = new HashMap<>();
      for (Pad p : r.board().pads) {
        byId.put(p.padId, p);
      }
      for (Dogbone.Bone b : r.bones()) {
        if (have.contains(b.ball()) || not.contains(b.net())) {
          continue;
        }
        Pad via = byId.get(b.via());
        out.add(
            new Way(
                byId.get(b.ball()).name,
                List.of(byId.get(b.stub()).shape),
                b.layer(),
                via != null && via.isVia ? via.shape : null));
      }
    }
    return out;
  }
}
