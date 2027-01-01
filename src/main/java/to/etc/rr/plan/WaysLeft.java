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

  /**
   * mm: how much more than its copper a kept place is. A pair pulled taut round it stands at the
   * rule exactly, and its copper, once fixed on the board, is drawn up to 0.003 mm fuller at its
   * joints: the place kept free was then refused to the very ball it was kept for (ulx3s's U1-A17,
   * 0.1262 where 0.128 is asked, 2026-12-17).
   */
  static final double SPARE = 0.005;

  /**
   * A ball's way on the board without the pairs: the ball's name and the way's copper (a stub, and a dog-bone's via).
   * {@code pad}: for the place round a pad that is no ball ({@link #round}) the pad, else -1.
   */
  public record Way(String ball, List<Polygon> stub, int layer, Polygon via, int pad) {
    public Way(String ball, List<Polygon> stub, int layer, Polygon via) {
      this(ball, stub, layer, via, -1);
    }

    /**
     * The way as copper of no net, which the pairs go round: the stub on its layer, the via on every
     * layer, each larger by {@link #SPARE}.
     */
    public List<Obstacle> kept() {
      List<Obstacle> out = new ArrayList<>();
      for (Polygon p : stub) {
        out.add(new Obstacle((Polygon) to.etc.rr.geom.Geo.buffer(p, SPARE), -1, Set.of(layer)));
      }
      if (via != null) {
        out.add(new Obstacle((Polygon) to.etc.rr.geom.Geo.buffer(via, SPARE), -1, null));
      }
      for (Obstacle o : out) {
        o.copper = true;
      }
      return out;
    }
  }

  /**
   * T109: what is kept free round a pad that a trace of its net does not get away from: the pad and a trace's width round
   * it, so that a trace runs along the pad with its clearance to what passes, a way on each layer the pad is on.
   */
  public static List<Way> round(Board board, Pad pad) {
    double more = board.rules.width(pad.netId) + Math.max(0.0, board.rules.clearance(pad.netId) - board.rules.clearance(-1));
    List<Way> out = new ArrayList<>();
    for (int layer = 0; layer < board.layers.size(); layer++) {
      if ((pad.layers == null || pad.layers.contains(layer)) && board.traces(layer, pad.netId)) {
        out.add(new Way(pad.name + (out.isEmpty() ? "" : " on " + board.layers.get(layer)), to.etc.rr.geom.Geo.polygons(to.etc.rr.geom.Geo.buffer(pad.shape, more)), layer, null, pad.padId));
      }
    }
    return out;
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
   * pairs kept on it), in the order they are laid; none of the nets {@code not} (the pairs'). A way
   * out's place reaches past its end ({@link #onward}).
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
        boolean bone = via != null && via.isVia;
        out.add(
            new Way(
                byId.get(b.ball()).name,
                bone ? (b.stub() >= 0 ? List.of(byId.get(b.stub()).shape) : List.of()) : onward(r.board().rules, b),
                b.layer(),
                bone ? via.shape : null));
      }
    }
    return out;
  }

  /**
   * A way out's copper, longer at its end by a trace and its clearance. The ways out of a side end on
   * one line, and what passes just in front of them closes the ball's end in between it and the next
   * ball's: with this much more kept free, a trace gets on past that end (ulx3s's U1-A17: 0.342 mm
   * between the pair and U1-B17's end where 0.383 is asked, 2026-12-17).
   */
  static List<Polygon> onward(to.etc.rr.board.Rules rules, Dogbone.Bone b) {
    List<double[]> line = new ArrayList<>(b.line());
    double[] end = line.get(line.size() - 1);
    double[] from = line.get(line.size() - 2);
    boolean local = rules.local();
    double w = local ? rules.drawnIn(b.net(), b.layer(), rules.maskAt(end[0], end[1], b.layer())) : rules.drawn(b.net());
    double more = (w + rules.clearance(b.net())) / Math.hypot(end[0] - from[0], end[1] - from[1]);
    line.set(line.size() - 1, new double[] {end[0] + more * (end[0] - from[0]), end[1] + more * (end[1] - from[1])});
    return to.etc.rr.geom.Geo.polygons(Room.stub(rules, local, b.net(), b.layer(), line, w / 2.0));
  }
}
