package to.etc.weaveengine;

import java.io.PrintStream;
import java.util.*;
import to.etc.weaveengine.board.*;
import to.etc.weaveengine.cli.Cli;

/** PoursOf BOARD.dsn NET: the pours of a net as read: layer, bounds, area, fill settings; and the fixed items of other nets in a window. */
public final class PoursOf {
  public static void main(String[] argv) throws Exception {
    Cli.Prepared p = Cli.prepare(Cli.parse(List.of(argv[0], "--quiet")), new PrintStream(java.io.OutputStream.nullOutputStream()));
    Board b = p.design().board;
    int net = -1;
    for (var e : b.netNames.entrySet()) if (e.getValue().equals(argv[1])) net = e.getKey();
    for (Pour q : b.pours) {
      if (q.net() != net) continue;
      var en = q.outline().getEnvelopeInternal();
      System.out.printf("pour on %s: x %.2f..%.2f y %.2f..%.2f area %.2f, %d polygons, %d holes, fill %s%n", b.layers.get(q.layer()), en.getMinX(), en.getMaxX(), en.getMinY(), en.getMaxY(),
          q.outline().getArea(), q.outline().getNumGeometries(), q.outline() instanceof org.locationtech.jts.geom.Polygon pg ? pg.getNumInteriorRing() : -1, q.fill());
    }
    if (argv.length >= 7) {
      int layer = Integer.parseInt(argv[2]);
      double x0 = Double.parseDouble(argv[3]), x1 = Double.parseDouble(argv[4]), y0 = Double.parseDouble(argv[5]), y1 = Double.parseDouble(argv[6]);
      var win = to.etc.weaveengine.geom.Geo.box(x0, y0, x1, y1);
      for (Pad q : b.padsOn(layer)) if (q.netId != net && q.shape.intersects(win)) { var en = q.shape.getEnvelopeInternal(); System.out.printf("pad %s net %s x %.2f..%.2f y %.2f..%.2f%n", q.name, b.netNames.get(q.netId), en.getMinX(), en.getMaxX(), en.getMinY(), en.getMaxY()); }
      for (Obstacle o : b.obstaclesOn(layer)) if (o.netId != net && o.shape.intersects(win)) { var en = o.shape.getEnvelopeInternal(); System.out.printf("obstacle net %s copper %s x %.2f..%.2f y %.2f..%.2f%n", b.netNames.get(o.netId), o.copper, en.getMinX(), en.getMaxX(), en.getMinY(), en.getMaxY()); }
      System.out.println("clearance of the net " + b.rules.clearance(net) + ", margin " + b.rules.margin + ", base " + b.rules.baseClearance());
    }
  }
}
