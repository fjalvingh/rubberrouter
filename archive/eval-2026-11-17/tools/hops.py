# hops.py RUN.json NAMES.txt LAYERS [-v]: for every trace more than twice the straight line between its ends and 10 mm
# longer: what crosses that straight line on each routed layer (LAYERS: indexes, e.g. 0,3), and the fewest changes
# of layer a trace would need to follow the line, never on a layer where another net's trace crosses it. A rough
# measure of whether more vias could have made it straight (0 to 2), or the board as routed leaves no such way.
import sys, json, math, collections
from shapely.geometry import LineString
from shapely.strtree import STRtree
run, names = sys.argv[1], sys.argv[2]; layers = [int(x) for x in sys.argv[3].split(',')]; verbose = '-v' in sys.argv
nm = {}
for l in open(names):
    p = l.rstrip('\n').split(' ', 1)
    if p[0] not in ('layer', 'plane'): nm[int(p[0])] = p[1]
d = json.load(open(run)); wn = dict(d['wire_net']); wl = dict(d['wire_layer'])
by = {l: [] for l in layers}
for w, p in d['lines']:
    if len(p) >= 2 and wl.get(w) in by: by[wl[w]].append((w, LineString(p)))
trees = {l: STRtree([g for _, g in v]) for l, v in by.items() if v}
rows = []
for w, p in d['lines']:
    if len(p) < 2: continue
    L = sum(math.dist(p[i], p[i + 1]) for i in range(len(p) - 1)); A = math.dist(p[0], p[-1])
    if not (A > 1 and L > 2 * A and L - A > 10): continue
    seg = LineString([p[0], p[-1]]); net = wn.get(w); ev = []
    for l in layers:
        if l not in trees: continue
        for i in trees[l].query(seg):
            ow, g = by[l][i]
            if wn.get(ow) == net: continue
            x = g.intersection(seg)
            if not x.is_empty:
                for pt in (x.geoms if hasattr(x, 'geoms') else [x]): ev.append((seg.project(pt.centroid), l))
    ev.sort()
    cost = {l: 0 for l in layers}                 # fewest changes so far, ending on layer l
    for t, blocked in ev:
        best = min(cost.values())
        cost = {l: (math.inf if l == blocked else min(cost[l], best + 1)) for l in layers}
    hops = min(cost.values())
    rows.append((hops, L - A, w, L, A, len(ev)))
rows.sort()
c = collections.Counter('0 to 2' if h <= 2 else '3 to 6' if h <= 6 else '7 to 20' if h <= 20 else 'more than 20' for h, *_ in rows)
ex = collections.Counter(); 
for h, e, *_ in rows: ex['0 to 2' if h <= 2 else '3 to 6' if h <= 6 else '7 to 20' if h <= 20 else 'more than 20'] += e
print('%s: %d traces more than twice their straight line; changes of layer the straight line would need:' % (run.replace('build/eval-2026-11-17/', ''), len(rows)))
for k in ('0 to 2', '3 to 6', '7 to 20', 'more than 20'): print('   %-13s %3d traces, %5.0f mm beyond their straight lines' % (k, c[k], ex[k]))
if verbose:
    for h, e, w, L, A, n in rows: print('     wire %d %-26s %.0f mm for %.0f straight: %d traces cross the line, %s changes' % (w, nm.get(wn.get(w), '?')[-26:], L, A, n, h))
