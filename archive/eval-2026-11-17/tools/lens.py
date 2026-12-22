# lens.py REF.kicad_pcb RUN.json NAMES.txt [-v]: the trace length of each net as the designers routed it (the tracks of
# REF) beside ours (the router's own lines in RUN.json, which have no teardrops, no dog-bone stubs and no ways out;
# NAMES.txt from t24's NetNames: "id name" lines). Nets routed in both, and complete in ours. Totals, the spread of
# ours / theirs, per layer, and with -v the nets with the most more.
import pcbnew, sys, json, math, collections, statistics
ref, run, names = sys.argv[1:4]; verbose = '-v' in sys.argv
name = {}; layer = {}
for l in open(names):
    p = l.rstrip('\n').split(' ', 2)
    if p[0] == 'layer': layer[int(p[1])] = p[2]
    elif p[0] != 'plane': name[int(p[0])] = l.rstrip('\n').split(' ', 1)[1]
d = json.load(open(run))
wnet = dict(d['wire_net']); wlay = dict(d['wire_layer'])
ours = collections.Counter(); ours_l = collections.Counter(); ovias = collections.Counter()
for w, pts in d['lines']:
    L = sum(math.dist(pts[i], pts[i + 1]) for i in range(len(pts) - 1))
    n = name.get(wnet.get(w), '?'); ours[n] += L; ours_l[layer.get(wlay.get(w), '?')] += L
b = pcbnew.LoadBoard(ref)
theirs = collections.Counter(); theirs_l = collections.Counter(); tvias = collections.Counter()
for t in b.GetTracks():
    if t.GetClass() == 'PCB_VIA': tvias[t.GetNetname()] += 1; continue
    L = t.GetLength() / 1e6; theirs[t.GetNetname()] += L; theirs_l[t.GetLayerName()] += L
both = sorted(n for n in ours if ours[n] > 0 and theirs.get(n, 0) > 0)
so = sum(ours[n] for n in both); st = sum(theirs[n] for n in both)
print('all tracks: theirs %.0f mm in %d nets, ours %.0f mm in %d nets' % (sum(theirs.values()), sum(1 for n in theirs if theirs[n] > 0), sum(ours.values()), len(ours)))
print('the %d nets routed by both: theirs %.0f mm, ours %.0f mm: %.2f times' % (len(both), st, so, so / st))
r = sorted(ours[n] / theirs[n] for n in both)
q = lambda f: r[min(len(r) - 1, int(f * len(r)))]
print('ours / theirs by net: a tenth of the nets under %.2f, a quarter under %.2f, median %.2f, a quarter over %.2f, a tenth over %.2f, most %.2f' % (q(.1), q(.25), q(.5), q(.75), q(.9), r[-1]))
more = sum(max(0, ours[n] - theirs[n]) for n in both); less = sum(max(0, theirs[n] - ours[n]) for n in both)
print('nets longer in ours: %d, by %.0f mm in all; shorter: %d, by %.0f mm' % (sum(ours[n] > theirs[n] * 1.02 for n in both), more, sum(ours[n] < theirs[n] * 0.98 for n in both), less))
print('per layer, theirs / ours (all tracks): ' + ', '.join('%s %.0f / %.0f' % (l, theirs_l.get(l, 0), ours_l.get(l, 0)) for l in sorted(set(theirs_l) | set(ours_l))))
only = sorted((theirs[n], n) for n in theirs if theirs[n] > 0 and ours.get(n, 0) == 0)
print('routed by them and not by us (planes to us, or open): %d nets, %.0f mm; the longest: %s' % (len(only), sum(x for x, _ in only), ', '.join('%s %.0f' % (n, x) for x, n in only[-6:])))
if verbose:
    for n in sorted(both, key=lambda n: theirs[n] - ours[n])[:14]:
        print('  %-24s theirs %7.1f  ours %7.1f  (%.2f times, %+.1f mm)' % (n[-24:], theirs[n], ours[n], ours[n] / theirs[n], ours[n] - theirs[n]))
