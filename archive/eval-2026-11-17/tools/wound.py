# wound.py RUN.json... : the traces that go round something more than they need. For each trace the running sum of
# its turns, left positive and right negative (points that repeat are dropped first); its swing is the largest
# minus the smallest of that sum: a trace that curls 300 degrees one way and comes back has a swing of 300, one
# that only weaves left and right past a row of vias stays small. Per run: how many swing over 270, 360 and 540
# degrees, and the worst with wire id and length.
import sys, json, math
def swing(p):
    q = [p[0]]
    for x in p[1:]:
        if math.dist(x, q[-1]) > 0.02: q.append(x)   # (a curl of a micrometre at an end is no loop)
    s = lo = hi = 0.0
    for i in range(1, len(q) - 1):
        a = math.atan2(q[i][1] - q[i - 1][1], q[i][0] - q[i - 1][0]); b = math.atan2(q[i + 1][1] - q[i][1], q[i + 1][0] - q[i][0])
        s += (b - a + math.pi) % (2 * math.pi) - math.pi
        lo = min(lo, s); hi = max(hi, s)
    return math.degrees(hi - lo)
for run in sys.argv[1:]:
    d = json.load(open(run)); T = sorted(((swing(p), w, sum(math.dist(p[i], p[i + 1]) for i in range(len(p) - 1))) for w, p in d['lines'] if len(p) >= 3), reverse=True)
    print('%s: %d traces; swinging over 270: %d, over 360: %d, over 540: %d; the most: %s' % (
        run.replace('build/eval-2026-11-17/', ''), len(d['lines']), sum(t > 270 for t, _, _ in T), sum(t > 360 for t, _, _ in T), sum(t > 540 for t, _, _ in T),
        ', '.join('%d deg (wire %d, %.0f mm)' % (t, w, L) for t, w, L in T[:4])))
