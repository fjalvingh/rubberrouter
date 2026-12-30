package to.etc.rr.geom;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.LongAdder;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.CoordinateSequence;
import org.locationtech.jts.geom.CoordinateSequenceFilter;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.TopologyException;
import org.locationtech.jts.operation.overlay.snap.SnapIfNeededOverlayOp;
import org.locationtech.jts.operation.overlayng.OverlayNG;
import org.locationtech.jts.operation.overlayng.OverlayNGRobust;
import org.locationtech.jts.operation.union.UnaryUnionOp;
import org.locationtech.jts.operation.union.UnionStrategy;

/**
 * The union of many shapes, as {@code UnaryUnionOp.union} gives it, with the steps of the unions before it kept (T72).
 *
 * <p>JTS joins the shapes two by two along a tree of their places. The maps of one board are built many times over with
 * little changed between them (the pairs laid again with another neck, one pair laid again among the others), and most of
 * those steps join the same two shapes as the time before. A step whose two shapes are the same, corner for corner in the
 * same order, gives the same result: that is taken from what is kept. So the answer is JTS's own to the last bit.
 */
public final class Unions {
  private Unions() {}

  /** The most corners kept, of all shapes together (some 100 MB); the steps longest unused go first. */
  private static final long MOST = 2_000_000;

  /** Two shapes joined. */
  private record Step(Geometry a, Geometry b, int hash) {
    @Override
    public int hashCode() {
      return hash;
    }

    @Override
    public boolean equals(Object o) {
      return o instanceof Step s && s.hash == hash && same(a, s.a) && same(b, s.b);
    }

    long corners() {
      return a.getNumPoints() + b.getNumPoints();
    }
  }

  private static final Map<Step, Geometry> KEPT = new LinkedHashMap<>(1024, 0.75f, true);
  private static long corners;

  /** Steps taken from what is kept, and steps joined: a measure, for the tests. */
  static final LongAdder taken = new LongAdder();

  static final LongAdder joined = new LongAdder();

  private static final UnionStrategy KEEPING =
      new UnionStrategy() {
        @Override
        public Geometry union(Geometry a, Geometry b) {
          Step s = new Step(a, b, 31 * hash(a) + hash(b));
          synchronized (KEPT) {
            Geometry had = KEPT.get(s);
            if (had != null) {
              taken.increment();
              return had;
            }
          }
          Geometry u = join(a, b);
          joined.increment();
          long its = s.corners() + u.getNumPoints();
          synchronized (KEPT) {
            if (its <= MOST / 4 && KEPT.putIfAbsent(s, u) == null) {
              corners += its;
              var it = KEPT.entrySet().iterator();
              while (corners > MOST && it.hasNext()) {
                var e = it.next();
                corners -= e.getKey().corners() + e.getValue().getNumPoints();
                it.remove();
              }
            }
          }
          return u;
        }

        @Override
        public boolean isFloatingPrecision() {
          return true;
        }
      };

  /** What {@code UnaryUnionOp.union(shapes)} gives. */
  public static Geometry of(Collection<? extends Geometry> shapes) {
    UnaryUnionOp op = new UnaryUnionOp(shapes);
    op.setUnionFunction(KEEPING);
    return op.union();
  }

  /** One step as JTS makes it ({@code CascadedPolygonUnion.CLASSIC_UNION}, which it does not give out). */
  private static Geometry join(Geometry a, Geometry b) {
    try {
      return SnapIfNeededOverlayOp.union(a, b);
    } catch (TopologyException e) {
      return OverlayNGRobust.overlay(a, b, OverlayNG.UNION);
    }
  }

  /** The same shape to the bit: its kind, its parts and their rings in their order, and every corner. */
  private static boolean same(Geometry a, Geometry b) {
    return a == b || (a.getNumPoints() == b.getNumPoints() && a.equalsExact(b) && java.util.Arrays.equals(bits(a), bits(b)));
  }

  private static double[] bits(Geometry g) {
    Coordinate[] c = g.getCoordinates();
    double[] out = new double[2 * c.length];
    for (int i = 0; i < c.length; i++) {
      out[2 * i] = c[i].x;
      out[2 * i + 1] = c[i].y;
    }
    return out; // (Arrays.equals tells 0.0 from -0.0, which equalsExact does not)
  }

  private static int hash(Geometry g) {
    long[] h = {g.getNumGeometries()};
    g.apply(
        new CoordinateSequenceFilter() {
          @Override
          public void filter(CoordinateSequence seq, int i) {
            h[0] = (h[0] * 31 + Double.doubleToLongBits(seq.getX(i))) * 0x9E3779B97F4A7C15L + Double.doubleToLongBits(seq.getY(i));
            h[0] ^= h[0] >>> 29;
          }

          @Override
          public boolean isDone() {
            return false;
          }

          @Override
          public boolean isGeometryChanged() {
            return false;
          }
        });
    return (int) (h[0] ^ h[0] >>> 32);
  }
}
