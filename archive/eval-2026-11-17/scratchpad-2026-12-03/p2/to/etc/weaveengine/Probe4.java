package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.List;
import to.etc.weaveengine.board.Board;
import to.etc.weaveengine.board.Obstacle;
import to.etc.weaveengine.board.Pad;
import to.etc.weaveengine.cli.Cli;

public final class Probe4 {
  public static void main(String[] a) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(a[0], "--quiet")), new PrintStream(System.out));
    Board b = p.design().board;
    double cx = Double.parseDouble(a[1]), cy = Double.parseDouble(a[2]), r = Double.parseDouble(a[3]);
    System.out.println("obstacles " + b.obstacles.size());
    for (Obstacle o : b.obstacles) {
      var e = o.shape.getEnvelopeInternal();
      if (e.getMinX() < cx + r && e.getMaxX() > cx - r && e.getMinY() < cy + r && e.getMaxY() > cy - r) {
        System.out.printf("  obstacle net %d copper %s layers %s clearance %.3f: x %.3f..%.3f y %.3f..%.3f (%d points, area %.3f)%n", o.netId, o.copper, o.layers, o.clearance, e.getMinX(), e.getMaxX(), e.getMinY(), e.getMaxY(), o.shape.getNumPoints(), o.shape.getArea());
      }
    }
    for (Pad q : b.pads) {
      var e = q.shape.getEnvelopeInternal();
      if (e.getMinX() < cx + r && e.getMaxX() > cx - r && e.getMinY() < cy + r && e.getMaxY() > cy - r) {
        System.out.printf("  pad %s net %s layers %s: x %.3f..%.3f y %.3f..%.3f%n", q.name, b.netNames.getOrDefault(q.netId, "" + q.netId), q.layers, e.getMinX(), e.getMaxX(), e.getMinY(), e.getMaxY());
      }
    }
  }
}
