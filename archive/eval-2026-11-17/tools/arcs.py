# arcs.py RUN.json... : T40's first look (2026-12-19). In a run's own lines (no teardrops): which pieces are chords of a curve. A curve is drawn as
# chords of at most 6 degrees (Relax.ARC_STEP, Smooth.ARC_STEP): here a run of two or more corners in a row that each turn the same way by 0.5 to
# 8 degrees, with chords alike in length (within a third). Counted: the pieces in all, those that are chords, the curves, the turning they hold of
# all the turning, and how many tracks the lines would be with each curve as arcs of at most 90 degrees.
import json, sys, math
for f in sys.argv[1:]:
    J = json.load(open(f)); pieces = chords = curves = arcs = 0; turn_all = turn_arc = 0.0; spans = []
    for wid, pts in J['lines']:
        p = [pts[0]] + [q for a, q in zip(pts, pts[1:]) if math.hypot(q[0] - a[0], q[1] - a[1]) > 1e-9]
        n = len(p) - 1
        if n < 1: continue
        pieces += n
        d = [math.atan2(p[i + 1][1] - p[i][1], p[i + 1][0] - p[i][0]) for i in range(n)]
        L = [math.hypot(p[i + 1][0] - p[i][0], p[i + 1][1] - p[i][1]) for i in range(n)]
        t = [(d[i + 1] - d[i] + math.pi) % (2 * math.pi) - math.pi for i in range(n - 1)]   # the turn at corner i+1
        turn_all += sum(abs(x) for x in t)
        lo, hi = math.radians(0.5), math.radians(8.0)
        i = 0
        while i < len(t):
            j = i
            while j < len(t) and lo < abs(t[j]) < hi and t[j] * t[i] > 0 and (j == i or abs(L[j] - L[j - 1]) <= max(L[j], L[j - 1]) / 3 + 1e-6): j += 1
            # corners i..j-1 turn alike: the chords are the j-i-1 pieces between them
            if j - i >= 2:
                span = sum(abs(x) for x in t[i:j]); curves += 1; chords += j - i - 1; turn_arc += span; spans.append(math.degrees(span))
                arcs += max(1, math.ceil(span / (math.pi / 2) - 1e-9))
                i = j
            else: i += 1
    after = pieces - chords + arcs  # (a curve's chords, the pieces between its corners, become its arcs; the piece it runs into at each end stays)
    spans.sort()
    print('%s: %d lines, %d pieces, %d of them chords of %d curves (%.0f %%); the curves hold %.0f %% of all turning; median curve %.0f degrees, widest %.0f;'
          ' as arcs of at most 90 degrees: %d arcs, about %d tracks in all (%.0f %% of now)' % (f.split('/')[-2], len(J['lines']), pieces, chords, curves,
          100.0 * chords / max(1, pieces), 100.0 * turn_arc / max(1e-9, turn_all), spans[len(spans) // 2] if spans else 0, spans[-1] if spans else 0, arcs, after,
          100.0 * after / max(1, pieces)))
