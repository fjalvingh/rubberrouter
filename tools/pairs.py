# pairs.py board.kicad_pcb [-v] | pairs.py RUN.json NAMES.txt board.kicad_pcb [-v] : the differential pairs as they are routed.
# With a run's JSON the traces are the router's own lines (NAMES.txt: tools/names/<board>.txt, "id name" lines; the
# board only gives the net classes). A board of ours read through pcbnew has every teardrop in it as a fan of
# tracks, which makes its nets look up to twice as long: for our runs always give the JSON.
# A pair = two nets that differ only in a trailing _P/_N, P/N after a digit or +/- (as board.Pair.named does, a little wider).
# Per pair: each net's track length, layers and vias; the skew (difference of the lengths); and the share of the
# pair's length that runs coupled: a point of one net's track counts as coupled when the other net's track lies on
# the same layer with at most 1.5 x the class's pair gap of copper between them (the gap from the net class;
# where the class has none, its clearance); as "together" when it lies within 5 gaps (side by side, not at the gap).
# One summary line at the end; -v lists every pair.
import pcbnew, sys, math, collections, statistics
from shapely.geometry import LineString, Point
from shapely.strtree import STRtree

args = [a for a in sys.argv[1:] if a != '-v']; verbose = '-v' in sys.argv
run = args[0] if args[0].endswith('.json') else None
path = args[2] if run else args[0]
b = pcbnew.LoadBoard(path)
MM = 1e-6
ENDS = [('_P', '_N'), ('+', '-'), ('P', 'N')]

names = {n.GetNetname() for n in b.GetNetInfo().NetsByName().values() if n.GetNetname()}
pairs = []
for n in sorted(names):
    for a, c in ENDS:
        if n.endswith(a) and len(n) > len(a):
            base = n[:-len(a)]
            if a == 'P' and not (base[-1:].isdigit() or base[-1:] in '_-'):
                continue
            if base + c in names:
                pairs.append((base, n, base + c))
            break

segs = collections.defaultdict(list)   # net -> [(layer, LineString, width)]
vias = collections.Counter()
if run:
    import json
    nm = {}; lay = {}
    for l in open(args[1]):
        q = l.rstrip('\n').split(' ', 2)
        if q[0] == 'layer': lay[int(q[1])] = q[2]
        elif q[0] != 'plane': nm[int(q[0])] = l.rstrip('\n').split(' ', 1)[1]
    d = json.load(open(run)); wnet = dict(d['wire_net']); wlay = dict(d['wire_layer'])
    names = set(nm.values())
    for pr in d.get('pairs', []):
        for side in ('p', 'n'): vias[pr[side]['net']] = pr[side].get('vias', 0)
    for w, pts in d['lines']:
        if len(pts) >= 2 and w in wnet:
            net = nm.get(wnet[w], '?')
            try: width = b.GetDesignSettings().m_NetSettings.GetEffectiveNetClass(net).GetTrackWidth() * MM
            except Exception: width = 0.15
            segs[net].append((lay.get(wlay.get(w), '?'), LineString(pts), width))
for t in ([] if run else b.GetTracks()):
    net = t.GetNetname()
    if t.GetClass() == 'PCB_VIA':
        vias[net] += 1
        continue
    s, e = t.GetStart(), t.GetEnd()
    pts = [(s.x * MM, s.y * MM)]
    if t.GetClass() == 'PCB_ARC':
        m = t.GetMid(); pts.append((m.x * MM, m.y * MM))
    pts.append((e.x * MM, e.y * MM))
    if pts[0] == pts[-1]:
        continue
    segs[net].append((t.GetLayerName(), LineString(pts), t.GetWidth() * MM))

def gap_of(net):
    try:
        nc = b.GetDesignSettings().m_NetSettings.GetEffectiveNetClass(net)
        g = nc.GetDiffPairGap() * MM if nc.HasDiffPairGap() else 0.0
        if g <= 0:
            g = nc.GetClearance() * MM
        return g, nc.GetName()
    except Exception:
        return 0.2, '?'

def coupled(a, bnet, limit):
    """Length of net a's tracks, and the part of it that has net b's track beside it within `limit` of copper."""
    by = collections.defaultdict(list)
    for lay, line, w in segs[bnet]:
        by[lay].append((line, w))
    trees = {lay: (STRtree([l for l, _ in v]), v) for lay, v in by.items()}
    total = near = loose = 0.0; gaps = []
    for lay, line, w in segs[a]:
        n = max(1, int(math.ceil(line.length / 0.05)))
        step = line.length / n
        total += line.length
        if lay not in trees:
            continue
        tree, items = trees[lay]
        for i in range(n):
            p = line.interpolate((i + 0.5) * step)
            best = None
            for j in tree.query(p.buffer(w / 2 + 5 * limit / 1.5 + 1.0)):
                l2, w2 = items[j]
                d = p.distance(l2) - w / 2 - w2 / 2
                if best is None or d < best:
                    best = d
            if best is not None and best <= limit:
                near += step; gaps.append(best)
            if best is not None and best <= 5 * limit / 1.5:
                loose += step
    return total, near, gaps, loose

rows = []
for base, p, n in pairs:
    if not segs[p] and not segs[n]:
        continue
    gap, cls = gap_of(p)
    lp, cp, g1, tp = coupled(p, n, 1.5 * gap)
    ln, cn, g2, tn = coupled(n, p, 1.5 * gap)
    length = (lp + ln) / 2
    share = (cp + cn) / (lp + ln) if lp + ln > 0 else 0.0
    tog = (tp + tn) / (lp + ln) if lp + ln > 0 else 0.0
    layers_p = sorted({l for l, _, _ in segs[p]}); layers_n = sorted({l for l, _, _ in segs[n]})
    med = statistics.median(g1 + g2) if g1 or g2 else float('nan')
    rows.append(dict(base=base, lp=lp, ln=ln, share=share, tog=tog, skew=abs(lp - ln), vp=vias[p], vn=vias[n],
                     same=layers_p == layers_n and vias[p] == vias[n], layers=(layers_p, layers_n), gap=gap, med=med, cls=cls,
                     length=length))
if verbose:
    for r in rows:
        print('%-22s %6.1f / %6.1f mm  skew %6.2f  coupled %3.0f %%  together %3.0f %%  median gap %.3f (class %s gap %.3f)  vias %d / %d  layers %s / %s' % (
            r['base'][-22:], r['lp'], r['ln'], r['skew'], 100 * r['share'], 100 * r['tog'], r['med'], r['cls'], r['gap'], r['vp'], r['vn'],
            ','.join(x.replace('.Cu', '') for x in r['layers'][0]), ','.join(x.replace('.Cu', '') for x in r['layers'][1])))
if not rows:
    print('%s: no pair with tracks (%d pairs by name)' % (path.split('/')[-1], len(pairs)))
else:
    tot = sum(r['length'] for r in rows)
    print('%d pairs, %.0f mm a net: coupled %.0f %% of the length, together %.0f %% (coupled by pair: median %.0f %%, %d of %d at 80 %% or more, %d under 20 %%); '
          'same layers and via count in %d; skew median %.2f mm, most %.2f; vias %d' % (
              len(rows), tot, 100 * sum(r['share'] * r['length'] for r in rows) / tot, 100 * sum(r['tog'] * r['length'] for r in rows) / tot,
              100 * statistics.median(r['share'] for r in rows), sum(r['share'] >= 0.8 for r in rows), len(rows),
              sum(r['share'] < 0.2 for r in rows), sum(r['same'] for r in rows),
              statistics.median(r['skew'] for r in rows), max(r['skew'] for r in rows), sum(r['vp'] + r['vn'] for r in rows)))
