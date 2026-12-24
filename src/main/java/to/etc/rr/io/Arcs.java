package to.etc.rr.io;

import java.util.ArrayList;
import java.util.List;

/**
 * T40: the curves of a drawn line found again, to be written as arcs ({@code -Dwe.ses.arcs}).
 *
 * <p>The drawing holds a curve as chords: a rounded corner and the turn round an obstacle are both
 * cut into pieces that turn alike, at most 6 degrees each, their corners on a circle a little
 * larger than the curve's, so that every chord touches the true arc at its middle and the straight
 * piece before the first corner and after the last touches it half a chord from that corner. Here a
 * run of two or more such corners is taken for the arc it was cut from: its centre, its radius, and
 * the two points where it leaves the straight pieces. The arc lies between the chords and the
 * centre, never farther from the chords than their corners stand off it; a run whose corners
 * stand off more than {@link #MOST_OFF}, or whose radius is under {@link #LEAST_RADIUS} or over
 * {@link #MOST_RADIUS}, stays as it is drawn. An arc is given in pieces of at most a quarter turn.
 */
public final class Arcs {
  private Arcs() {}

  /** A corner of a curve turns at most this much (the drawing's step is 6 degrees). */
  static final double MOST_TURN = Math.toRadians(6.5);

  /** A corner that turns less is no corner of a curve. */
  static final double LEAST_TURN = Math.toRadians(0.05);

  /** mm: a tighter curve stays as drawn (a hair's turn at a point; an arc of it would be a dot). */
  static final double LEAST_RADIUS = 0.05;

  /**
   * mm: a flatter curve stays as drawn. KiCad holds an arc's radius at 2^30 nm, 1073.74 mm, and takes a
   * flatter arc for one of that radius, whose copper is somewhere else (cm5io: two corners of 0.1 degree on a
   * pair, an arc of 1147 mm, 64 shorts reported).
   */
  static final double MOST_RADIUS = 100.0;

  /** mm: the most the chords' corners may stand off the true arc for it to take their place. */
  static final double MOST_OFF = 0.001;

  /** The corners of one curve turn alike, and its chords are as long, within this part. */
  static final double ALIKE = 1e-4;

  /** An arc is written in pieces of at most this (an arc past a half turn is read the short way round). */
  static final double MOST_SPAN = Math.PI / 2.0;

  /** mm: the most a chord of an arc read back lies off it. */
  static final double READ_OFF = 2e-4;

  /** mm: two points nearer than this are one. */
  private static final double SAME = 1e-9;

  /** mm: how exactly the corners must lie on one circle. */
  private static final double ON_CIRCLE = 1e-6;

  /**
   * A stretch of a line: straight pieces ({@code path}, two points or more), or an arc of at most a
   * quarter turn from {@code from} to {@code to} round {@code centre} ({@code path} null).
   */
  record Piece(List<double[]> path, double[] from, double[] to, double[] centre) {
    boolean arc() {
      return path == null;
    }
  }

  /** {@code line} as straight stretches and arcs, in order, each beginning where the one before ends. */
  static List<Piece> pieces(List<double[]> line) {
    return pieces(line, MOST_OFF);
  }

  /**
   * {@code line} with the curves whose corners stand off more than {@link #MOST_OFF}, and at most {@code
   * most}, cut finer, so that they are written as arcs; null where it has none. The new corners lie
   * between the old chords and the true arc: up to {@code most} nearer to what is inside the curve, which
   * the caller must allow.
   */
  public static List<double[]> finer(List<double[]> line, double most) {
    List<double[]> out = new ArrayList<>();
    boolean any = false;
    for (Piece p : pieces(line, most)) {
      if (!p.arc()) {
        p.path().forEach(q -> add(out, q));
        continue;
      }
      double[] c = p.centre();
      double r = dist(p.from(), c);
      double a0 = Math.atan2(p.from()[1] - c[1], p.from()[0] - c[0]);
      double sweep = Math.atan2(p.to()[1] - c[1], p.to()[0] - c[0]) - a0;
      sweep -= 2.0 * Math.PI * Math.floor((sweep + Math.PI) / (2.0 * Math.PI));
      // (as many corners as stand off a fifth of what the writer allows, no fewer than the drawing's step asks)
      double step = Math.min(MOST_TURN * 0.9, 2.0 * Math.acos(r / (r + MOST_OFF / 5.0)));
      int n = Math.max(2, (int) Math.ceil(Math.abs(sweep) / step));
      double big = r / Math.cos(Math.abs(sweep) / n / 2.0);
      add(out, p.from());
      for (int k = 0; k < n; k++) {
        double a = a0 + sweep * (k + 0.5) / n;
        add(out, new double[] {c[0] + big * Math.cos(a), c[1] + big * Math.sin(a)});
      }
      add(out, p.to());
      any = true;
    }
    return any && pieces(line, MOST_OFF).stream().filter(Piece::arc).count() < pieces(line, most).stream().filter(Piece::arc).count() ? out : null;
  }

  /**
   * {@code line} with every arc it is written with drawn in chords whose corners stand off that arc by {@code off} at most:
   * what is measured against it is then measured against what is written. The line itself where it has no arc.
   */
  public static List<double[]> exact(List<double[]> line, double off) {
    List<Piece> pieces = pieces(line);
    if (pieces.stream().noneMatch(Piece::arc)) {
      return line;
    }
    List<double[]> out = new ArrayList<>();
    for (Piece p : pieces) {
      if (!p.arc()) {
        p.path().forEach(q -> add(out, q));
        continue;
      }
      double[] c = p.centre();
      double r = dist(p.from(), c);
      double a0 = Math.atan2(p.from()[1] - c[1], p.from()[0] - c[0]);
      double sweep = Math.atan2(p.to()[1] - c[1], p.to()[0] - c[0]) - a0;
      sweep -= 2.0 * Math.PI * Math.floor((sweep + Math.PI) / (2.0 * Math.PI));
      int n = Math.max(2, (int) Math.ceil(Math.abs(sweep) / Math.min(MOST_TURN * 0.9, 2.0 * Math.acos(r / (r + off)))));
      double big = r / Math.cos(Math.abs(sweep) / n / 2.0);
      add(out, p.from());
      for (int k = 0; k < n; k++) {
        double a = a0 + sweep * (k + 0.5) / n;
        add(out, new double[] {c[0] + big * Math.cos(a), c[1] + big * Math.sin(a)});
      }
      add(out, p.to());
    }
    return out;
  }

  /** The arcs {@code line} is written with: of each its centre and radius. */
  public static List<double[]> circles(List<double[]> line) {
    return pieces(line).stream().filter(Piece::arc).map(p -> new double[] {p.centre()[0], p.centre()[1], dist(p.from(), p.centre())}).toList();
  }

  /** How many straight pieces and arcs {@code line} is written as. */
  public static int count(List<double[]> line) {
    return pieces(line).stream().mapToInt(p -> p.arc() ? 1 : p.path().size() - 1).sum();
  }

  private static List<Piece> pieces(List<double[]> line, double most) {
    List<double[]> p = new ArrayList<>(line.size());
    for (double[] q : line) {
      if (p.isEmpty() || dist(p.get(p.size() - 1), q) > SAME) {
        p.add(q);
      }
    }
    List<Piece> out = new ArrayList<>();
    int m = p.size() - 1; // (pieces; piece i runs from point i to point i + 1)
    if (m < 3) {
      if (m >= 1) {
        out.add(new Piece(p, null, null, null));
      }
      return out;
    }
    double[] len = new double[m];
    double[] ux = new double[m];
    double[] uy = new double[m];
    for (int i = 0; i < m; i++) {
      len[i] = dist(p.get(i), p.get(i + 1));
      ux[i] = (p.get(i + 1)[0] - p.get(i)[0]) / len[i];
      uy[i] = (p.get(i + 1)[1] - p.get(i)[1]) / len[i];
    }
    double[] turn = new double[m + 1]; // (at point i, 1 to m - 1; counter-clockwise positive)
    for (int i = 1; i < m; i++) {
      turn[i] = Math.atan2(ux[i - 1] * uy[i] - uy[i - 1] * ux[i], ux[i - 1] * ux[i] + uy[i - 1] * uy[i]);
    }
    List<double[]> cur = new ArrayList<>();
    cur.add(p.get(0));
    int i = 1;
    while (i <= m) {
      Found f = i < m ? find(p, len, ux, uy, turn, m, i, cur.get(cur.size() - 1), most) : null;
      if (f == null) {
        add(cur, p.get(i));
        i++;
        continue;
      }
      if (!f.fromFirst()) {
        add(cur, p.get(i)); // (the piece before is too short to hold the arc's start: this corner stays)
      }
      add(cur, f.from());
      if (cur.size() >= 2) {
        out.add(new Piece(cur, null, null, null));
      }
      int n = Math.max(1, (int) Math.ceil(f.span() / MOST_SPAN - 1e-9));
      double a0 = Math.atan2(f.from()[1] - f.cy(), f.from()[0] - f.cx());
      double[] was = f.from();
      for (int k = 1; k <= n; k++) {
        double a = a0 + f.way() * f.span() * k / n;
        double[] to = k == n ? f.to() : new double[] {f.cx() + f.r() * Math.cos(a), f.cy() + f.r() * Math.sin(a)};
        out.add(new Piece(null, was, to, new double[] {f.cx(), f.cy()}));
        was = to;
      }
      cur = new ArrayList<>();
      cur.add(f.to());
      i = f.next();
    }
    if (cur.size() >= 2) {
      out.add(new Piece(cur, null, null, null));
    }
    return out;
  }

  /**
   * An arc found: round ({@code cx}, {@code cy}) at {@code r}, from {@code from} turning {@code way}
   * (1 counter-clockwise, -1 clockwise) by {@code span} to {@code to}; {@code fromFirst}: its first
   * corner is part of it (else that corner stays in the line); {@code next}: the point the line goes
   * on with after {@code to}.
   */
  private record Found(double cx, double cy, double r, double[] from, double[] to, double way, double span, boolean fromFirst, int next) {}

  /** The arc whose first corner is point {@code a}, or null; {@code last} is where the line stands. */
  private static Found find(
      List<double[]> p, double[] len, double[] ux, double[] uy, double[] turn, int m, int a, double[] last, double most) {
    double t = turn[a];
    double at = Math.abs(t);
    if (at < LEAST_TURN || at > MOST_TURN) {
      return null;
    }
    double c = len[a]; // (the chord from corner a to the next)
    int b = a;
    while (b + 1 < m
        && turn[b + 1] * t > 0.0
        && Math.abs(turn[b + 1] - t) <= ALIKE * at
        && Math.abs(len[b] - c) <= ALIKE * c) {
      b++;
    }
    if (b == a) {
      return null; // (one corner is a corner)
    }
    double h = c / 2.0;
    double r = h / Math.tan(at / 2.0);
    double big = h / Math.sin(at / 2.0); // (the circle the corners are on)
    if (r < LEAST_RADIUS || r > MOST_RADIUS || big - r > most) {
      return null;
    }
    double cx = 0.0;
    double cy = 0.0;
    for (int k = a; k <= b; k++) {
      double nx = ux[k] - ux[k - 1]; // (towards the centre: the way the line turns)
      double ny = uy[k] - uy[k - 1];
      double nl = Math.hypot(nx, ny);
      cx += p.get(k)[0] + big * nx / nl;
      cy += p.get(k)[1] + big * ny / nl;
    }
    cx /= b - a + 1;
    cy /= b - a + 1;
    for (int k = a; k <= b; k++) {
      if (Math.abs(Math.hypot(p.get(k)[0] - cx, p.get(k)[1] - cy) - big) > ON_CIRCLE * Math.max(1.0, big)) {
        return null;
      }
    }
    // from: half a chord before the first corner, on the piece that leads to it; where that piece
    // has less left, the middle of the first chord (and the first corner stays)
    boolean fromFirst = dist(last, p.get(a)) >= h - 1e-7;
    double[] from;
    if (!fromFirst) {
      from = mid(p.get(a), p.get(a + 1));
    } else if (Math.abs(dist(last, p.get(a)) - h) <= 1e-7) {
      from = last;
    } else {
      from = new double[] {p.get(a)[0] - ux[a - 1] * h, p.get(a)[1] - uy[a - 1] * h};
    }
    // to: half a chord after the last corner, or the middle of the last chord
    boolean toLast = len[b] >= h - 1e-7;
    double[] to;
    if (!toLast) {
      to = mid(p.get(b - 1), p.get(b));
    } else if (Math.abs(len[b] - h) <= 1e-7) {
      to = p.get(b + 1);
    } else {
      to = new double[] {p.get(b)[0] + ux[b] * h, p.get(b)[1] + uy[b] * h};
    }
    int corners = (toLast ? b : b - 1) - (fromFirst ? a : a + 1) + 1;
    if (corners < 1) {
      return null;
    }
    double off = ON_CIRCLE * Math.max(1.0, r) + 1e-7;
    if (Math.abs(Math.hypot(from[0] - cx, from[1] - cy) - r) > off || Math.abs(Math.hypot(to[0] - cx, to[1] - cy) - r) > off) {
      return null;
    }
    return new Found(cx, cy, r, from, to, t > 0.0 ? 1.0 : -1.0, corners * at, fromFirst, toLast ? b + 1 : b);
  }

  private static void add(List<double[]> to, double[] q) {
    if (to.isEmpty() || dist(to.get(to.size() - 1), q) > SAME) {
      to.add(q);
    }
  }

  private static double[] mid(double[] a, double[] b) {
    return new double[] {(a[0] + b[0]) / 2.0, (a[1] + b[1]) / 2.0};
  }

  private static double dist(double[] a, double[] b) {
    return Math.hypot(a[0] - b[0], a[1] - b[1]);
  }

  /**
   * The arc from {@code from} to {@code to} round {@code centre}, the short way round, as a line of
   * chords of at most a degree, no farther than {@link #READ_OFF} from the arc, with its corners on it: how a reader that has no arcs takes one.
   */
  static List<double[]> chords(double[] from, double[] to, double[] centre) {
    double r0 = dist(from, centre);
    double r1 = dist(to, centre);
    double a0 = Math.atan2(from[1] - centre[1], from[0] - centre[0]);
    double sweep = Math.atan2(to[1] - centre[1], to[0] - centre[0]) - a0;
    sweep = sweep - 2.0 * Math.PI * Math.floor((sweep + Math.PI) / (2.0 * Math.PI)); // (-pi to pi)
    double step = Math.min(Math.toRadians(1.0), 2.0 * Math.acos(Math.max(0.0, 1.0 - READ_OFF / Math.max(r0, READ_OFF))));
    int n = Math.max(1, (int) Math.ceil(Math.abs(sweep) / step));
    List<double[]> out = new ArrayList<>(n + 1);
    out.add(from);
    for (int k = 1; k < n; k++) {
      double a = a0 + sweep * k / n;
      double r = r0 + (r1 - r0) * k / n;
      out.add(new double[] {centre[0] + r * Math.cos(a), centre[1] + r * Math.sin(a)});
    }
    out.add(to);
    return out;
  }
}
