package to.etc.rr.topo;

import java.util.Map;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import to.etc.rr.board.Locals;
import to.etc.rr.geom.Geo;
import to.etc.rr.util.IntList;

/**
 * Whether a new via has room at a point of a triangle, reckoned as the gates it makes there will be: the gate from the via
 * to a corner of the triangle carries the wires that cut that corner ({@link TopoState#tallyCut}), and holds what its width
 * leaves ({@link Sites#capacityOf}): the way to the corner, or to the copper the corner is of where that is nearer, less the
 * keep-off of the new via and of a via at the corner, in wires as the local rules there count them. For one search on one
 * layer: it reads the map and the wires as they are and keeps nothing past them.
 */
public final class ViaRoom {
  /** The segments of an obstacle's outline looked at together. */
  private static final int CHUNK = 8;

  private final PlanarMap pmap;
  private final TopoState state;
  private final int net;
  private final double least;

  /** What the new via takes of a gate's width measured from its middle. */
  private final double mine;

  private final double[] vKeep;

  /** Per vertex the net of the copper it is of. */
  private final int[] nets;

  /** The triangle {@link #load} is of. */
  private int of = -1;

  private final double[] load = new double[3];

  /** What is known of the points asked before, null: nothing is kept. */
  private final Spot[] spots;

  /** What is known by triangle of a search's points, null: nothing is kept. */
  private final Tri[] tris;

  /** The same for the nets that have copper or a wire at the triangle themselves. */
  private final Tri[] ownTris;

  /** The words for this kind of via, null: nothing is kept. */
  private final long[] words;

  /** The bit of this net in a word, 0 for no net. */
  private final long netBit;

  /** The entry {@link #entry} last gave, and its triangle. */
  private Tri last;

  private int lastOf = -1;

  /** What {@link #coef} last gave, and what for: the place, the corner's base and what the map leaves open there. */
  private Coef asked;

  private Locals.Place askedAt;
  private double askedBase;
  private double askedOff;

  /** {@code keep}: the via's keep-off; {@code least}: how far the point is from the triangle's edges at least. */
  public ViaRoom(PlanarMap pmap, TopoState state, int net, double keep, double least) {
    this.pmap = pmap;
    this.state = state;
    this.net = net;
    this.least = least;
    // (the gate begins at a vertex of the via's hole, which may be the hole's radius nearer the corner than the middle)
    this.mine = keep - Sites.atRule(pmap) + Sites.SITE_RADIUS;
    this.vKeep = Sites.vertexKeep(pmap);
    this.nets = pmap.vertexNets();
    this.spots = pmap.spots();
    this.tris = pmap.tris();
    this.ownTris = pmap.ownTris();
    Words w = pmap.words(mine, least);
    this.words = w == null ? null : w.by;
    this.netBit = net < 0 ? 0L : bit(net);
  }

  /**
   * What is known by triangle for one kind of via, a word each: two bits for each of its five points (0 not known, 1 it
   * holds, 2 it does not), a bit for every net that has copper or a wire at a corner of it (some nets share one), and
   * {@link #MADE}. The answers are those of a net that has nothing there: for all but the few that have, they are the
   * same. A word stands until something at its triangle changes ({@link PlanarMap#roomGone}), so that a search, which asks
   * of every triangle it reached and changes nothing, has five answers for one read. (On a large board about 145,000
   * points are asked of for every via that is made, and between two connections almost nothing changes: to look at each
   * asking whether an answer still held was a quarter of a run, 2026-12-29.) The threads of a search share the words
   * without a lock: two that write one at once may lose the answers of one of them, which are then found once more.
   */
  static final class Words {
    /** As many kinds of via as are kept. */
    static final int MOST = 8;

    /** The five answers of a word. */
    static final long ANSWERS = 0x3FFL;

    /** All five answers are no. */
    static final long NONE = 0x2AAL;

    /** The word holds the nets at the triangle. */
    static final long MADE = 1L << 63;

    /** The triangle's {@link Tri} of a net that has nothing there was made, or compared with the wires, since something changed. */
    static final long STANDS = 1L << 62;

    private static final int NETS = 52;

    final double mine;
    final double least;
    final long[] by;

    Words(double mine, double least, long[] by) {
      this.mine = mine;
      this.least = least;
      this.by = by;
    }
  }

  private static final java.lang.invoke.VarHandle WORD = java.lang.invoke.MethodHandles.arrayElementVarHandle(long[].class);

  /** The bit of a net in a word. */
  private static long bit(int net) {
    return 1L << 10 + (int) ((net * 0x9E3779B9L & 0xFFFFFFFFL) * Words.NETS >>> 32);
  }

  /**
   * The five answers of triangle t, two bits each ({@link Words}), as far as they are known without looking at anything else;
   * 0 where they are not or this net has something there itself.
   */
  public long word(int t) {
    long[] words = this.words;
    if (words == null || t >= words.length) {
      return 0L;
    }
    long w = (long) WORD.getAcquire(words, t);
    if ((w & netBit) != 0L) {
      return 0L;
    }
    if (CHECK && (w & Words.ANSWERS) != 0L) {
      check(t, w);
    }
    return w & Words.ANSWERS;
  }

  /** For finding faults ({@code -Dwe.check.viaRoom=true}): every answer of a word is worked out again; one that differs stops the run. */
  static final boolean CHECK = Boolean.getBoolean("we.check.viaRoom");

  /** How many answers {@link #CHECK} has compared. */
  static final java.util.concurrent.atomic.LongAdder CHECKED = new java.util.concurrent.atomic.LongAdder();

  static {
    if (CHECK) {
      Runtime.getRuntime().addShutdownHook(new Thread(() -> System.err.println("we.check.viaRoom: " + CHECKED.sum() + " kept answers worked out again, no difference")));
    }
  }

  private void check(int t, long w) {
    ViaRoom anew = new ViaRoom(pmap, state, net, 0.0, least, mine);
    for (int k = 0; k < 5; k++) {
      long known = w >>> 2 * k & 3L;
      if (known != 0L) {
        double[] p = point(t, k);
        CHECKED.increment();
        if (anew.reckoned(t, p[0], p[1]) != (known == 1L)) {
          throw new IllegalStateException("the kept room at point " + k + " of triangle " + t + " for net " + net + " is not what it is now");
        }
      }
    }
  }

  /** Point k of triangle t, as {@link Kernel#viaPoints} has it. */
  private double[] point(int t, int k) {
    double[] vx = pmap.vx;
    double[] vy = pmap.vy;
    int a = pmap.triV[3 * t];
    int b = pmap.triV[3 * t + 1];
    int d = pmap.triV[3 * t + 2];
    if (k == 1) {
      return new double[] {(vx[a] + vx[b] + vx[d]) / 3.0, (vy[a] + vy[b] + vy[d]) / 3.0};
    }
    double[] in = Sites.incentre(pmap, t);
    if (k == 0) {
      return in;
    }
    int v = pmap.triV[3 * t + k - 2];
    return new double[] {(vx[v] + in[0]) / 2.0, (vy[v] + in[1]) / 2.0};
  }

  /** For {@link #check}: nothing kept is used. */
  private ViaRoom(PlanarMap pmap, TopoState state, int net, double unused, double least, double mine) {
    this.pmap = pmap;
    this.state = state;
    this.net = net;
    this.least = least;
    this.mine = mine;
    this.vKeep = Sites.vertexKeep(pmap);
    this.nets = pmap.vertexNets();
    this.spots = null;
    this.tris = null;
    this.ownTris = null;
    this.words = null;
    this.netBit = 0L;
  }

  /** The nets at triangle t, a bit each: of the copper of its corners and of the wires that cut them. */
  private long netsAt(int t) {
    long bits = 0L;
    for (int k = 0; k < 3; k++) {
      int a = pmap.triV[3 * t + k];
      if (nets[a] >= 0) {
        bits |= bit(nets[a]);
      }
      int cnt = state.corner[3 * t + k];
      if (cnt > 0) {
        int e = pmap.triE[3 * t + (k + 2) % 3];
        IntList row = state.gateOrder.get(e);
        int n = row.size();
        boolean fromU = a == pmap.edgeU(e);
        for (int i = 0; i < Math.min(cnt, n); i++) {
          int its = state.netOf(row.get(fromU ? i : n - 1 - i));
          if (its >= 0) {
            bits |= bit(its);
          }
        }
      }
    }
    return bits;
  }

  /** {@link #holds} of each point in its triangle. */
  public boolean[] hold(int[] tris, double[] px, double[] py) {
    boolean[] out = new boolean[tris.length];
    for (int i = 0; i < tris.length; i++) {
      out[i] = holdsMore(tris[i], px[i], py[i]);
    }
    return out;
  }

  /** What a gate needs at a place for a load of w wires: w times each less first. */
  private record Coef(double each, double first) {}

  /**
   * What is known of a point asked of, whatever the wires and the net: what its gates need for a load, and up to what need
   * they are known to hold, as far as that was asked. The same points are asked again and again (four of five on a large
   * board), and the local rules there and the way to the copper are most of the work. Threads and copies of the map share
   * a table of them without a lock: a spot says itself what it is of, and each figure written later stands alone and is
   * true whoever wrote it last (0: not known, or not seen yet by another thread).
   */
  static final class Spot {
    final double x;
    final double y;

    /** The corners. */
    final int a;
    final int b;
    final int c;

    /** Bit k: corner k is a via site's; 8: the point is too near an edge. */
    final int kind;

    /** Where the corners stand, if one is a via site's: those come and go, the copper's do not (else null). */
    private final double[] at;

    /** By corner: what its gate needs (for one point always the same). */
    private Coef coef0;
    private Coef coef1;
    private Coef coef2;

    /** By corner of copper: the gate holds for a need of this much, and does not for one of this much. */
    private double ok0;
    private double no0;
    private double ok1;
    private double no1;
    private double ok2;
    private double no2;

    Spot(PlanarMap m, int t, double x, double y, int kind) {
      a = m.triV[3 * t];
      b = m.triV[3 * t + 1];
      c = m.triV[3 * t + 2];
      at = (kind & 7) == 0 ? null : new double[] {m.vx[a], m.vy[a], m.vx[b], m.vy[b], m.vx[c], m.vy[c]};
      this.x = x;
      this.y = y;
      this.kind = kind;
    }

    /** Whether the corners still stand where they stood. */
    boolean stands(double[] vx, double[] vy) {
      return at == null || at[0] == vx[a] && at[1] == vy[a] && at[2] == vx[b] && at[3] == vy[b] && at[4] == vx[c] && at[5] == vy[c];
    }

    Coef coef(int k) {
      return k == 0 ? coef0 : k == 1 ? coef1 : coef2;
    }

    void coef(int k, Coef c) {
      if (k == 0) {
        coef0 = c;
      } else if (k == 1) {
        coef1 = c;
      } else {
        coef2 = c;
      }
    }

    double ok(int k) {
      return k == 0 ? ok0 : k == 1 ? ok1 : ok2;
    }

    double no(int k) {
      return k == 0 ? no0 : k == 1 ? no1 : no2;
    }

    /** The gate at corner k was found to hold, or not, for a need of so much. */
    void found(int k, double need, boolean holds) {
      if (holds) {
        if (k == 0) {
          ok0 = need;
        } else if (k == 1) {
          ok1 = need;
        } else {
          ok2 = need;
        }
      } else {
        if (k == 0) {
          no0 = need;
        } else if (k == 1) {
          no1 = need;
        } else {
          no2 = need;
        }
      }
    }
  }

  /**
   * The answers for the points asked of one triangle, for one net's via and the wires as they cut its corners: the same few
   * points are asked of every triangle a search reached, find after find ({@link Kernel#viaPoints}: five that follow from
   * the corners; {@link #hold}: the points of the other layers that fall in it), and all an answer is made of besides the
   * point is the corners, the three loads and what the via takes. So a triangle whose loads are as they were answers at
   * once, from one entry that lies with the map's own tables, where {@link Spot} has an entry a point at a scattered place
   * (the reads of those were two fifths of a large board's run, measured 2026-12-29). The corners of copper do not move; of
   * a corner that is a via site's the entry holds all that is read of it. The threads of a search share the entries without
   * a lock: what an entry is of is never written again, and each answer written later stands alone and is true whoever
   * wrote it.
   */
  static final class Tri {
    /** The points of a triangle {@link Kernel#viaPoints} asks of. */
    static final int POINTS = 5;

    /** What is kept of a via site's corner: where it stands, its keep-off, its base, its obstacle and its site's middle. */
    static final int AT = 7;

    final int a;
    final int b;
    final int c;
    final double mine;
    final double load0;
    final double load1;
    final double load2;

    /** Bit k: corner k is a via site's. */
    final int sites;

    /** {@link #AT} figures for each corner that is a via site's, in the corners' order; null: all are of copper. */
    final double[] at;

    /** By point of the five: 0 not known, 1 it holds, 2 it does not. */
    private byte p0;
    private byte p1;
    private byte p2;
    private byte p3;
    private byte p4;

    /** The other points asked of it, null: none yet. */
    private More more;

    Tri(int a, int b, int c, double mine, double[] load, int sites, double[] at) {
      this.a = a;
      this.b = b;
      this.c = c;
      this.mine = mine;
      this.load0 = load[0];
      this.load1 = load[1];
      this.load2 = load[2];
      this.sites = sites;
      this.at = at;
    }

    /** What is known of the five, two bits each ({@link Words}). */
    long answers() {
      return p0 | p1 << 2 | p2 << 4 | p3 << 6 | p4 << 8;
    }

    byte known(int k) {
      return k == 0 ? p0 : k == 1 ? p1 : k == 2 ? p2 : k == 3 ? p3 : p4;
    }

    void found(int k, boolean holds) {
      byte v = (byte) (holds ? 1 : 2);
      if (k == 0) {
        p0 = v;
      } else if (k == 1) {
        p1 = v;
      } else if (k == 2) {
        p2 = v;
      } else if (k == 3) {
        p3 = v;
      } else {
        p4 = v;
      }
    }
  }

  /**
   * Points of a triangle other than its five, with the answer for each (0 not known, 1 it holds, 2 it does not). The points
   * are never written again: one more point is a new list (two threads that each add one may lose one of the two, which
   * is then only asked the long way once more).
   */
  static final class More {
    /** As many points as a triangle keeps: the few that other layers' searches bring again and again. */
    static final int MOST = 24;

    final double[] xy;
    final byte[] known;

    More(More had, double x, double y) {
      int n = had == null ? 0 : had.known.length;
      xy = new double[2 * n + 2];
      known = new byte[n + 1];
      if (had != null) {
        System.arraycopy(had.xy, 0, xy, 0, 2 * n);
        System.arraycopy(had.known, 0, known, 0, n);
      }
      xy[2 * n] = x;
      xy[2 * n + 1] = y;
    }
  }

  /** What is read of corner v, a via site's, into at from o on ({@link Tri#AT} figures). */
  private void siteAt(int v, double[] at, int o) {
    Site site = pmap.siteOfVertex.get(v);
    at[o] = pmap.vx[v];
    at[o + 1] = pmap.vy[v];
    at[o + 2] = vKeep[v];
    at[o + 3] = pmap.vBase == null ? 0.0 : pmap.vBase[v];
    at[o + 4] = pmap.vObs[v];
    at[o + 5] = site.centre[0];
    at[o + 6] = site.centre[1];
  }

  /** Whether corner v, a via site's, is as at holds it from o on. */
  private boolean siteIs(int v, double[] at, int o) {
    if (at[o] != pmap.vx[v] || at[o + 1] != pmap.vy[v] || at[o + 2] != vKeep[v] || at[o + 4] != pmap.vObs[v]
        || pmap.vBase != null && Double.doubleToLongBits(at[o + 3]) != Double.doubleToLongBits(pmap.vBase[v])) {
      return false;
    }
    Site site = pmap.siteOfVertex.get(v);
    return at[o + 5] == site.centre[0] && at[o + 6] == site.centre[1];
  }

  /**
   * The entry of triangle t, corners a b c, for this via and the wires as they are, made anew if the one there is of
   * another state of it; {@link #load} is of t after it.
   */
  private Tri entry(Tri[] tris, int t, int a, int b, int c) {
    if (t == lastOf) {
      return last; // (the points of one triangle are asked one after the other, and nothing changes under a search)
    }
    Tri r;
    long[] words = this.words;
    if (words == null || t >= words.length) {
      r = entryNow(tris, t, a, b, c);
    } else {
      long w = (long) WORD.getAcquire(words, t);
      if (w == 0L) {
        w = Words.MADE | netsAt(t);
        WORD.setRelease(words, t, w);
      }
      if ((w & netBit) != 0L) {
        r = entryNow(ownTris, t, a, b, c); // (its loads are this net's alone: kept apart, so that no other net takes it for its own)
      } else {
        r = (w & Words.STANDS) == 0L ? null : tris[t];
        if (r == null || r.mine != mine) { // (the other kinds of via have their entry in the same place)
          r = entryNow(tris, t, a, b, c);
          WORD.setRelease(words, t, w | Words.STANDS | r.answers()); // (after the entry, for the threads beside this one)
        }
      }
    }
    last = r;
    lastOf = t;
    return r;
  }

  private Tri entryNow(Tri[] tris, int t, int a, int b, int c) {
    if (of != t) {
      loads(t);
    }
    int sites = (vKeep[a] > 0.0 ? 1 : 0) | (vKeep[b] > 0.0 ? 2 : 0) | (vKeep[c] > 0.0 ? 4 : 0);
    Tri r = tris[t];
    if (r != null && r.a == a && r.b == b && r.c == c && r.sites == sites && r.mine == mine && r.load0 == load[0] && r.load1 == load[1]
        && r.load2 == load[2]) {
      if (sites == 0) {
        return r;
      }
      int o = 0;
      boolean same = true;
      if ((sites & 1) != 0) {
        same = siteIs(a, r.at, o);
        o += Tri.AT;
      }
      if (same && (sites & 2) != 0) {
        same = siteIs(b, r.at, o);
        o += Tri.AT;
      }
      if (same && (sites & 4) != 0) {
        same = siteIs(c, r.at, o);
      }
      if (same) {
        return r;
      }
    }
    double[] at = null;
    if (sites != 0) {
      at = new double[Tri.AT * Integer.bitCount(sites)];
      int o = 0;
      if ((sites & 1) != 0) {
        siteAt(a, at, o);
        o += Tri.AT;
      }
      if ((sites & 2) != 0) {
        siteAt(b, at, o);
        o += Tri.AT;
      }
      if ((sites & 4) != 0) {
        siteAt(c, at, o);
      }
    }
    r = new Tri(a, b, c, mine, load, sites, at);
    tris[t] = r;
    return r;
  }

  /**
   * What is known of point k of triangle t ({@link #holds(int, int, double, double)}) without working it out: 1 it holds,
   * 2 it does not, 0 not known. For a caller with other tests to make, to make the dearer ones only where they can still
   * matter.
   */
  public int known(int t, int k) {
    Tri[] tris = this.tris;
    if (tris == null || t >= tris.length) {
      return 0;
    }
    return entry(tris, t, pmap.triV[3 * t], pmap.triV[3 * t + 1], pmap.triV[3 * t + 2]).known(k);
  }

  /**
   * {@link #holds} for point k of triangle t as {@link Kernel#viaPoints} numbers a triangle's points: x y must be that point,
   * which the corners alone decide.
   */
  public boolean holds(int t, int k, double x, double y) {
    Tri[] tris = this.tris;
    if (tris == null || t >= tris.length) {
      return holds(t, x, y);
    }
    Tri r = entry(tris, t, pmap.triV[3 * t], pmap.triV[3 * t + 1], pmap.triV[3 * t + 2]);
    byte known = r.known(k);
    if (known != 0) {
      return known == 1;
    }
    boolean holds = holds(t, x, y);
    r.found(k, holds);
    long[] words = this.words;
    if (words != null && t < words.length) {
      long w = (long) WORD.getAcquire(words, t);
      if ((w & Words.STANDS) != 0L && (w & netBit) == 0L) {
        WORD.setRelease(words, t, w | (holds ? 1L : 2L) << 2 * k);
      }
    }
    return holds;
  }

  /** {@link #holds} of a point of triangle t that is not one of its five: kept with the triangle's entry while it has room. */
  private boolean holdsMore(int t, double x, double y) {
    Tri[] tris = this.tris;
    if (tris == null || t >= tris.length) {
      return holds(t, x, y);
    }
    Tri r = entry(tris, t, pmap.triV[3 * t], pmap.triV[3 * t + 1], pmap.triV[3 * t + 2]);
    More more = r.more;
    int n = more == null ? 0 : more.known.length;
    for (int i = 0; i < n; i++) {
      if (more.xy[2 * i] == x && more.xy[2 * i + 1] == y) {
        byte known = more.known[i];
        if (CHECK && known != 0) {
          CHECKED.increment();
          if (new ViaRoom(pmap, state, net, 0.0, least, mine).reckoned(t, x, y) != (known == 1)) {
            throw new IllegalStateException("the kept room at " + x + " " + y + " in triangle " + t + " for net " + net + " is not what it is now");
          }
        }
        if (known != 0) {
          return known == 1;
        }
        boolean holds = holds(t, x, y);
        more.known[i] = (byte) (holds ? 1 : 2);
        return holds;
      }
    }
    boolean holds = holds(t, x, y);
    if (n < More.MOST) {
      more = new More(more, x, y);
      more.known[n] = (byte) (holds ? 1 : 2);
      r.more = more;
    }
    return holds;
  }

  /** The table for a map of so many triangles: some fifty places to a triangle (the variants of a race share it), and at most two million. */
  static Spot[] spots(int triangles) {
    return new Spot[Math.min(1 << 21, Integer.highestOneBit(Math.max(triangles, 128)) << 6)];
  }

  /** Whether a via at x y, in triangle t, has every gate to the triangle's corners within its capacity. */
  public boolean holds(int t, double x, double y) {
    if (spots == null) {
      return reckoned(t, x, y);
    }
    int a = pmap.triV[3 * t];
    int b = pmap.triV[3 * t + 1];
    int c = pmap.triV[3 * t + 2];
    double[] vx = pmap.vx;
    double[] vy = pmap.vy;
    int sites = (vKeep[a] > 0.0 ? 1 : 0) | (vKeep[b] > 0.0 ? 2 : 0) | (vKeep[c] > 0.0 ? 4 : 0);
    // (the triangle too: the variants of a race have different triangles round one point)
    long h = Double.doubleToLongBits(x) * 0x9E3779B97F4A7C15L + Double.doubleToLongBits(y) * 0xBF58476D1CE4E5B9L + ((a * 31L + b) * 0x100000001B3L + c) * 0xC2B2AE3D27D4EB4FL;
    int slot = (int) ((h ^ (h >>> 32)) * 0x94D049BB133111EBL >>> 40) & (spots.length - 1);
    Spot s = spots[slot];
    if (s == null || s.x != x || s.y != y || s.a != a || s.b != b || s.c != c || (s.kind & 7) != sites
        || !s.stands(vx, vy)) {
      s = new Spot(pmap, t, x, y, nearEdge(t, x, y) ? sites | 8 : sites);
      spots[slot] = s;
    }
    if ((s.kind & 8) != 0) {
      return false;
    }
    if (of != t) {
      loads(t);
    }
    return corner(s, 0, a, x, y) && corner(s, 1, b, x, y) && corner(s, 2, c, x, y);
  }

  /** {@link #reckoned}'s test of corner k, vertex a, with what is known of the point. */
  private boolean corner(Spot s, int k, int a, double x, double y) {
    if (load[k] < 0.0) {
      return true;
    }
    Coef c = s.coef(k);
    if (c == null) {
      c = coef(a, x, y, pmap.view == null ? null : pmap.view.at(x, y, pmap.layer));
      s.coef(k, c);
    }
    double need = load[k] * c.each - c.first + mine + vKeep[a];
    boolean copper = (s.kind & 1 << k) == 0;
    if (copper) {
      if (need <= s.ok(k)) {
        return true; // (as it is for a need of nothing)
      }
      double no = s.no(k);
      if (no > 0.0 && need >= no) {
        return false;
      }
    }
    double dx = pmap.vx[a] - x;
    double dy = pmap.vy[a] - y;
    boolean holds = !(dx * dx + dy * dy < need * need && need > 0.0) && clear(a, x, y, need - Sites.SITE_RADIUS);
    if (copper) {
      s.found(k, need, holds);
    }
    return holds;
  }

  /** Whether x y is nearer than {@link #least} to an edge of triangle t. */
  private boolean nearEdge(int t, double x, double y) {
    double[] vx = pmap.vx;
    double[] vy = pmap.vy;
    int[] triV = pmap.triV;
    for (int k = 0; k < 3; k++) {
      int a = triV[3 * t + k];
      int b = triV[3 * t + (k + 1) % 3];
      double ex = vx[b] - vx[a];
      double ey = vy[b] - vy[a];
      if ((ex * (y - vy[a]) - ey * (x - vx[a])) / Math.max(Math.sqrt(ex * ex + ey * ey), 1e-12) < least) {
        return true;
      }
    }
    return false;
  }

  /** {@link #load} of triangle t. */
  private void loads(int t) {
    int[] triV = pmap.triV;
    for (int k = 0; k < 3; k++) {
      int cnt = state.corner[3 * t + k];
      load[k] = cnt == 0 && !(net >= 0 && nets[triV[3 * t + k]] == net) ? 0.0 : state.tallyCut(pmap.triE[3 * t + (k + 2) % 3], triV[3 * t + k], cnt, net, mine - Sites.SITE_RADIUS);
    }
    of = t;
  }

  /** {@link #holds} without what is kept: what the kept figures stand for, and what says it where they cannot. */
  public boolean reckoned(int t, double x, double y) {
    if (nearEdge(t, x, y)) {
      return false;
    }
    double[] vx = pmap.vx;
    double[] vy = pmap.vy;
    int[] triV = pmap.triV;
    if (of != t) {
      loads(t);
    }
    Locals.Place here = pmap.view == null ? null : pmap.view.at(x, y, pmap.layer);
    for (int k = 0; k < 3; k++) {
      if (load[k] < 0.0) {
        continue; // (its net's own wires, between two pieces of its net's copper)
      }
      int a = triV[3 * t + k];
      Coef c = coef(a, x, y, here);
      double need = load[k] * c.each - c.first + mine + vKeep[a];
      double dx = vx[a] - x;
      double dy = vy[a] - y;
      if (dx * dx + dy * dy < need * need && need > 0.0) {
        return false;
      }
      if (!clear(a, x, y, need - Sites.SITE_RADIUS)) {
        return false;
      }
    }
    return true;
  }

  /** What the gate from corner a to a via at x y needs of width, less the keep-offs at its ends, for its load. */
  private Coef coef(int a, double x, double y, Locals.Place here) {
    boolean site = vKeep[a] > 0.0; // (awake or asleep: a vertex of no site has nothing)
    double off = pmap.open != 0.0 && !site && pmap.vObs[a] >= 0 ? pmap.open - PlanarMap.SNAP : 0.0; // (PlanarMap.atRule: the via awake)
    if (pmap.view == null) {
      if (asked == null || askedOff != off) {
        asked = new Coef(pmap.gatePitch, pmap.gatePitch - off); // (as PlanarMap.capacity counts it)
        askedOff = off;
      }
      return asked;
    }
    Locals.View view = pmap.view;
    Locals.Place place = view.gate(pmap.vx[a], pmap.vy[a], site ? view.at(pmap.vx[a], pmap.vy[a], pmap.layer) : pmap.placeOf(a), x, y, here, pmap.layer);
    double base = pmap.vBase == null ? Double.NaN : pmap.vBase[a];
    // (what the place gives is asked of the view once for the same place and base after one another, as they mostly are)
    if (asked == null || !askedAt.equals(place) || Double.compare(base, askedBase) != 0 || askedOff != off) {
      double via = pmap.vBase == null ? Double.NaN : pmap.siteBase;
      asked = new Coef(view.scale(place) * pmap.gatePitch, -view.widthFor(0.0, place, pmap.gatePitch, base, via) - off);
      askedAt = place;
      askedBase = base;
      askedOff = off;
    }
    return asked;
  }

  /** Whether the copper corner a is of is nowhere nearer to x y than {@code far}. */
  private boolean clear(int a, double x, double y, double far) {
    if (far <= 0.0 || pmap.vObs[a] < 0) {
      return true;
    }
    if (vKeep[a] > 0.0) {
      Site site = pmap.siteOfVertex.get(a); // (no more than the hole's radius about its middle)
      return Geo.hypot(site.centre[0] - x, site.centre[1] - y) - Sites.SITE_RADIUS >= far;
    }
    int pos = place(a);
    if (pos != NOWHERE) {
      return walk(pmap.ring(pmap.vObs[a]), pos - 1, x, y) >= far * far;
    }
    return pmap.outline(pmap.vObs[a]).clear(x, y, far);
  }

  /** Where corner a stands in the convex outline it is of, + 1, or {@link #NOWHERE}. */
  private int place(int a) {
    int[] at = pmap.ringAt;
    int pos = at != null && a < at.length ? at[a] : NOWHERE;
    if (pos == 0) {
      pos = position(pmap.ring(pmap.vObs[a]), pmap.vx[a], pmap.vy[a]);
      at[a] = pos;
    }
    return pos;
  }

  /**
   * An outline, and for a long one (the board's edge with all that has grown into it has thousands of sides) a grid of how
   * near it comes to each cell at the least, worked out when a cell is first asked for: what is further off than that needs
   * no look at the sides. The answers are those of the sides alone.
   */
  static final class Outline {
    private static final int LONG = 400;
    private static final int CELLS = 4_000_000;

    final double[] chunks;
    private final float[] least; // (0: not worked out; else a hair more than the bound, negative where there is none)
    private double x0;
    private double y0;
    private double cell;
    private int nx;
    private int ny;

    Outline(double[] chunks) {
      this.chunks = chunks;
      if (chunks.length < LONG) {
        least = null;
        return;
      }
      double x1 = Double.NEGATIVE_INFINITY;
      double y1 = Double.NEGATIVE_INFINITY;
      x0 = y0 = Double.POSITIVE_INFINITY;
      for (int at = 0; at < chunks.length; at -= (int) chunks[at + 4]) { // (the groups, which hold the rest)
        x0 = Math.min(x0, chunks[at]);
        y0 = Math.min(y0, chunks[at + 1]);
        x1 = Math.max(x1, chunks[at + 2]);
        y1 = Math.max(y1, chunks[at + 3]);
      }
      cell = Math.max(0.1, Math.sqrt((x1 - x0) * (y1 - y0) / CELLS));
      nx = (int) ((x1 - x0) / cell) + 1;
      ny = (int) ((y1 - y0) / cell) + 1;
      least = new float[nx * ny];
    }

    /** Whether it is nowhere nearer to x y than {@code far}. */
    boolean clear(double x, double y, double far) {
      return bound(x, y) - 1e-5 >= far || ViaRoom.clear(chunks, x, y, far * far);
    }

    /** What it is off at the least everywhere in the cell of x y (negative: not known). */
    private double bound(double x, double y) {
      if (least == null || !(x >= x0) || !(y >= y0)) {
        return -1.0;
      }
      int i = (int) ((x - x0) / cell);
      int j = (int) ((y - y0) / cell);
      if (i >= nx || j >= ny) {
        return -1.0;
      }
      float bound = least[i * ny + j];
      if (bound == 0.0f) {
        // (the middle's distance less half the cell's diagonal, and a hair for the rounding to float)
        double d = Math.sqrt(near2(chunks, x0 + (i + 0.5) * cell, y0 + (j + 0.5) * cell)) - 0.7072 * cell - 1e-4;
        bound = d > 0.0 ? (float) d : -1.0f;
        least[i * ny + j] = bound;
      }
      return bound;
    }
  }

  /** How near an outline comes to x y, squared. */
  private static double near2(double[] ring, double x, double y) {
    double d2 = Double.POSITIVE_INFINITY;
    for (int at = 0; at < ring.length; ) {
      int n = (int) ring[at + 4];
      double bx = Math.max(Math.max(ring[at] - x, x - ring[at + 2]), 0.0);
      double by = Math.max(Math.max(ring[at + 1] - y, y - ring[at + 3]), 0.0);
      boolean nearer = bx * bx + by * by < d2;
      if (n < 0) {
        at += nearer ? 5 : -n;
        continue;
      }
      for (int i = 0; nearer && i < n; i++) {
        int s = at + 5 + 4 * i;
        d2 = Math.min(d2, segment2(ring[s], ring[s + 1], ring[s + 2], ring[s + 3], x, y));
      }
      at += 5 + 4 * n;
    }
    return d2;
  }

  /** For {@code PlanarMap.ringAt}: the vertex is of no convex outline (0: not looked at yet; else its place + 1). */
  static final int NOWHERE = -1;

  /** Where the point stands in a convex outline, + 1. */
  private static int position(double[] ring, double x, double y) {
    for (int i = 0; i < ring.length; i += 2) {
      if (Math.abs(ring[i] - x) < 1e-9 && Math.abs(ring[i + 1] - y) < 1e-9) {
        return i / 2 + 1;
      }
    }
    return NOWHERE;
  }

  /**
   * How near, squared, a convex outline (counter-clockwise, x and y by turns) comes to a point outside it, from a corner
   * that is seen from the point: along the sides that face the point the distance falls to the nearest place and rises
   * after it, so the way that falls is followed to where it no longer does.
   */
  static double walk(double[] ring, int from, double x, double y) {
    int n = ring.length / 2;
    double dx = ring[2 * from] - x;
    double dy = ring[2 * from + 1] - y;
    double best = dx * dx + dy * dy;
    for (int way = 1; way >= -1; way -= 2) {
      int i = from;
      for (int step = 0; step < n; step++) {
        int j = (i + way + n) % n;
        double ax = ring[2 * i];
        double ay = ring[2 * i + 1];
        double ex = ring[2 * j] - ax;
        double ey = ring[2 * j + 1] - ay;
        if (way * (ex * (y - ay) - ey * (x - ax)) > 0.0) {
          break; // (this side looks away from the point)
        }
        double f = ((x - ax) * ex + (y - ay) * ey) / (ex * ex + ey * ey);
        if (!(f > 0.0)) {
          break;
        }
        f = Math.min(f, 1.0);
        dx = ax + f * ex - x;
        dy = ay + f * ey - y;
        best = Math.min(best, dx * dx + dy * dy);
        if (f < 1.0) {
          break;
        }
        i = j;
      }
    }
    return best;
  }

  /** The outline as {@link #walk} reads it, or an empty one if it is not one convex ring. */
  static double[] convex(Map<Integer, Geometry> geoms, int obstacle) {
    Geometry g = geoms.get(obstacle);
    if (g == null || g.getNumGeometries() != 1) {
      return new double[0];
    }
    Coordinate[] c = g.getCoordinates();
    int n = c.length - 1;
    if (n < 3 || !c[0].equals2D(c[n])) {
      return new double[0];
    }
    double area = 0.0;
    for (int i = 0; i < n; i++) {
      area += (c[i].x - c[0].x) * (c[i + 1].y - c[0].y) - (c[i + 1].x - c[0].x) * (c[i].y - c[0].y);
    }
    double turned = 0.0;
    for (int i = 0; i < n; i++) {
      Coordinate p = c[i];
      Coordinate q = c[i + 1];
      Coordinate r = c[(i + 2) % n];
      double ux = q.x - p.x;
      double uy = q.y - p.y;
      double vx = r.x - q.x;
      double vy = r.y - q.y;
      double cross = (ux * vy - uy * vx) * Math.signum(area);
      if (cross < 0.0 || ux * ux + uy * uy == 0.0) {
        return new double[0];
      }
      turned += Math.atan2(cross, ux * vx + uy * vy);
    }
    if (Math.abs(turned - 2 * Math.PI) > 1e-6) {
      return new double[0];
    }
    double[] out = new double[2 * n];
    for (int i = 0; i < n; i++) {
      Coordinate p = c[area > 0 ? i : n - 1 - i];
      out[2 * i] = p.x;
      out[2 * i + 1] = p.y;
    }
    return out;
  }

  /** Whether an outline ({@link #chunks}) is nowhere nearer to x y than the root of {@code d2}. */
  static boolean clear(double[] ring, double x, double y, double d2) {
    for (int at = 0; at < ring.length; ) {
      // a chunk: its box, how many segments (below zero: none, a group, whose chunks end that many places on), the segments
      int n = (int) ring[at + 4];
      double bx = Math.max(Math.max(ring[at] - x, x - ring[at + 2]), 0.0);
      double by = Math.max(Math.max(ring[at + 1] - y, y - ring[at + 3]), 0.0);
      if (n < 0) {
        at += bx * bx + by * by < d2 ? 5 : -n;
        continue;
      }
      if (bx * bx + by * by < d2) {
        for (int i = 0; i < n; i++) {
          int s = at + 5 + 4 * i;
          if (segment2(ring[s], ring[s + 1], ring[s + 2], ring[s + 3], x, y) < d2) {
            return false;
          }
        }
      }
      at += 5 + 4 * n;
    }
    return true;
  }

  static double segment2(double ax, double ay, double bx, double by, double x, double y) {
    double dx = bx - ax;
    double dy = by - ay;
    double l2 = dx * dx + dy * dy;
    double f = l2 > 0.0 ? Math.min(1.0, Math.max(0.0, ((x - ax) * dx + (y - ay) * dy) / l2)) : 0.0;
    double ex = ax + f * dx - x;
    double ey = ay + f * dy - y;
    return ex * ex + ey * ey;
  }

  /** An outline as {@link #clear} reads it: chunks of segments, each with its box in front, and a box before every eight of them. */
  static double[] chunks(Map<Integer, Geometry> geoms, int obstacle) {
    double[] flat = flat(geoms, obstacle);
    double[] out = new double[2 * flat.length + 5];
    int to = 0;
    for (int at = 0; at < flat.length; ) {
      int head = to;
      to += 5;
      out[head] = out[head + 1] = Double.POSITIVE_INFINITY;
      out[head + 2] = out[head + 3] = Double.NEGATIVE_INFINITY;
      for (int i = 0; i < CHUNK && at < flat.length; i++) {
        int size = 5 + 4 * (int) flat[at + 4];
        System.arraycopy(flat, at, out, to, size);
        out[head] = Math.min(out[head], flat[at]);
        out[head + 1] = Math.min(out[head + 1], flat[at + 1]);
        out[head + 2] = Math.max(out[head + 2], flat[at + 2]);
        out[head + 3] = Math.max(out[head + 3], flat[at + 3]);
        at += size;
        to += size;
      }
      out[head + 4] = head - to;
    }
    return java.util.Arrays.copyOf(out, to);
  }

  private static double[] flat(Map<Integer, Geometry> geoms, int obstacle) {
    Geometry g = geoms.get(obstacle);
    if (g == null) {
      return new double[0];
    }
    int segments = 0;
    int boxes = 0;
    for (int i = 0; i < g.getNumGeometries(); i++) {
      int n = Math.max(1, g.getGeometryN(i).getNumPoints() - 1);
      segments += n;
      boxes += (n + CHUNK - 1) / CHUNK;
    }
    double[] out = new double[5 * boxes + 4 * segments];
    int at = 0;
    for (int i = 0; i < g.getNumGeometries(); i++) {
      Coordinate[] c = g.getGeometryN(i).getCoordinates();
      int n = Math.max(1, c.length - 1);
      for (int from = 0; from < n; from += CHUNK) {
        int m = Math.min(CHUNK, n - from);
        out[at] = out[at + 1] = Double.POSITIVE_INFINITY;
        out[at + 2] = out[at + 3] = Double.NEGATIVE_INFINITY;
        out[at + 4] = m;
        for (int j = 0; j < m; j++) {
          Coordinate p = c[from + j];
          Coordinate q = c[Math.min(from + j + 1, c.length - 1)];
          int s = at + 5 + 4 * j;
          out[s] = p.x;
          out[s + 1] = p.y;
          out[s + 2] = q.x;
          out[s + 3] = q.y;
          out[at] = Math.min(out[at], Math.min(p.x, q.x));
          out[at + 1] = Math.min(out[at + 1], Math.min(p.y, q.y));
          out[at + 2] = Math.max(out[at + 2], Math.max(p.x, q.x));
          out[at + 3] = Math.max(out[at + 3], Math.max(p.y, q.y));
        }
        at += 5 + 4 * m;
      }
    }
    return out;
  }
}
