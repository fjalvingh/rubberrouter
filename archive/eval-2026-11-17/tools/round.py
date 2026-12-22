# round.py RUN.json PADS.txt [MIN] [-v]: what each wound trace goes round. For every trace whose swing (tools/wound.py)
# is over MIN degrees (default 270): the stretch of it over which the turn swings most, closed into a loop, and what
# lies inside: pads and vias of its own net, of other nets, or nothing. Summed by kind; -v lists each.
import sys, json, math, collections
from shapely.geometry import Polygon, Point, LineString
args = [a for a in sys.argv[1:] if a != '-v']; verbose = '-v' in sys.argv
run, padsf = args[0], args[1]; MIN = float(args[2]) if len(args) > 2 else 270.0
pads = []
for l in open(padsf):
    p = l.split()
    if p[0] == 'pad':
        pts = [tuple(map(float, q.split(','))) for q in p[5:]]
        lay = None if p[4] == '*' else {int(x) for x in p[4].strip('[]').split(',') if x}
        pads.append((sum(x for x, _ in pts) / len(pts), sum(y for _, y in pts) / len(pts), int(p[3]), lay, p[2]))
d = json.load(open(run)); wnet = dict(d['wire_net']); wlay = dict(d['wire_layer']); L = dict(d['lines'])
ends = collections.defaultdict(set)
for w, p in d['lines']:
    for q in (p[0], p[-1]): ends[(round(q[0], 3), round(q[1], 3))].add(wnet.get(w))
vias = [(v[1], v[2], ends.get((round(v[1], 3), round(v[2], 3)), set())) for v in d['vias']]
def stretch(p):
    q = [p[0]]
    for x in p[1:]:
        if math.dist(x, q[-1]) > 0.02: q.append(x)   # (a curl of a micrometre at an end is no loop)
    s = 0.0; run = [0.0]
    for i in range(1, len(q) - 1):
        a = math.atan2(q[i][1] - q[i - 1][1], q[i][0] - q[i - 1][0]); b = math.atan2(q[i + 1][1] - q[i][1], q[i + 1][0] - q[i][0])
        s += (b - a + math.pi) % (2 * math.pi) - math.pi; run.append(s)
    if len(run) < 2: return 0.0, q
    lo = min(range(len(run)), key=lambda i: run[i]); hi = max(range(len(run)), key=lambda i: run[i])
    a, b = sorted((lo, hi))
    return math.degrees(run[hi] - run[lo]), q[a:b + 3]
kinds = collections.Counter(); rows = []
for w, p in d['lines']:
    if len(p) < 3: continue
    sw, part = stretch(p)
    if sw <= MIN or len(part) < 3: continue
    net = wnet.get(w); lay = wlay.get(w)
    loop = Polygon(part).buffer(0)
    length = sum(math.dist(p[i], p[i + 1]) for i in range(len(p) - 1)); plen = sum(math.dist(part[i], part[i + 1]) for i in range(len(part) - 1))
    own = other = 0; names = []
    if not loop.is_empty:
        probe = loop.buffer(-0.05) if loop.area > 0.05 else loop
        for x, y, n, pl, nm in pads:
            if (pl is None or lay in pl) and probe.contains(Point(x, y)):
                if n == net: own += 1; names.append(nm)
                else: other += 1
        for x, y, ns in vias:
            if probe.contains(Point(x, y)):
                if net in ns and math.dist((x, y), p[0]) > 1e-3 and math.dist((x, y), p[-1]) > 1e-3: own += 1; names.append('via')
                elif net not in ns: other += 1
    kind = 'round a pad or via of its own net' if own else ('round one pad or via of another net' if other == 1 else 'round %s of other nets' % ('2 to 5' if other <= 5 else 'more than 5') if other else 'round nothing (the loop is empty)')
    kinds[kind] += 1; rows.append((sw, w, length, plen, kind, own, other, part[len(part) // 2], lay))
print('%s: %d traces swing over %d degrees' % (run.replace('build/eval-2026-11-17/', ''), len(rows), MIN))
for k, n in kinds.most_common(): print('  %3d %s' % (n, k))
print('  the loops are %.0f mm of %.0f mm of these traces' % (sum(r[3] for r in rows), sum(r[2] for r in rows)))
if verbose:
    for sw, w, length, plen, kind, own, other, mid, lay in sorted(rows, reverse=True):
        print('    wire %d layer %s swing %d: %.0f mm, the loop %.0f mm, %s (own %d, other %d) near %.2f,%.2f' % (w, lay, sw, length, plen, kind, own, other, mid[0], mid[1]))
