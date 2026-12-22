# detour.py REF.kicad_pcb RUN.json NAMES.txt OUTDIR [N] : the N nets (default 10) whose trace of ours is longest against
# the designers' (at least 1.5 times and 15 mm more), each with its pads' spanning-tree length, both lengths, layers and
# vias, and a picture OUTDIR/<k>-<net>.png: the designers' tracks dashed, ours solid, by layer; other nets' pads grey.
import pcbnew, sys, json, math, collections, os, re
from PIL import Image, ImageDraw
ref, run, names, out = sys.argv[1:5]; N = int(sys.argv[5]) if len(sys.argv) > 5 else 10
os.makedirs(out, exist_ok=True)
name = {}; layer = {}
for l in open(names):
    p = l.rstrip('\n').split(' ', 2)
    if p[0] == 'layer': layer[int(p[1])] = p[2]
    elif p[0] != 'plane': name[int(p[0])] = l.rstrip('\n').split(' ', 1)[1]
d = json.load(open(run)); wnet = dict(d['wire_net']); wlay = dict(d['wire_layer'])
ours = collections.defaultdict(list)
for w, pts in d['lines']:
    ours[name.get(wnet.get(w), '?')].append((layer.get(wlay.get(w), '?'), pts))
olen = {n: sum(sum(math.dist(p[i], p[i + 1]) for i in range(len(p) - 1)) for _, p in v) for n, v in ours.items()}
b = pcbnew.LoadBoard(ref)
theirs = collections.defaultdict(list); tvia = collections.defaultdict(list)
for t in b.GetTracks():
    if t.GetClass() == 'PCB_VIA': tvia[t.GetNetname()].append((t.GetPosition().x / 1e6, -t.GetPosition().y / 1e6)); continue
    s, e = t.GetStart(), t.GetEnd()
    theirs[t.GetNetname()].append((t.GetLayerName(), [(s.x / 1e6, -s.y / 1e6), (e.x / 1e6, -e.y / 1e6)], t.GetLength() / 1e6))
tlen = {n: sum(x[2] for x in v) for n, v in theirs.items()}
pads = collections.defaultdict(list); allpads = []
for f in b.GetFootprints():
    for p in f.Pads():
        q = p.GetPosition(); bb = p.GetBoundingBox()
        rec = (q.x / 1e6, -q.y / 1e6, bb.GetWidth() / 1e6, bb.GetHeight() / 1e6, f.GetReference() + '-' + p.GetNumber(), p.GetNetname())
        allpads.append(rec)
        if p.GetNetname(): pads[p.GetNetname()].append(rec)
ovia = [(v[1], v[2]) for v in d['vias']]
def mst(pts):
    if len(pts) < 2: return 0.0
    inn = {0}; total = 0.0; dist = [math.dist(pts[0], p) for p in pts]
    while len(inn) < len(pts):
        j = min((i for i in range(len(pts)) if i not in inn), key=lambda i: dist[i]); total += dist[j]; inn.add(j)
        for i in range(len(pts)):
            if i not in inn: dist[i] = min(dist[i], math.dist(pts[j], pts[i]))
    return total
cand = [n for n in olen if tlen.get(n, 0) > 0 and olen[n] >= 1.5 * tlen[n] and olen[n] - tlen[n] >= 15]
cand.sort(key=lambda n: olen[n] / tlen[n], reverse=True)
COL = {'F.Cu': 'red', 'B.Cu': 'blue', 'In1.Cu': 'green', 'In2.Cu': 'orange', 'In3.Cu': 'purple', 'In4.Cu': 'brown'}
print('%d nets of ours are at least 1.5 times the designers\' and 15 mm more; the %d with the largest ratio:' % (len(cand), min(N, len(cand))))
for k, n in enumerate(cand[:N]):
    pp = [(x, y) for x, y, *_ in pads[n]]; m = mst(pp)
    ol = collections.Counter(); tl = collections.Counter()
    for lay, p in ours[n]: ol[lay] += sum(math.dist(p[i], p[i + 1]) for i in range(len(p) - 1))
    for lay, p, L in theirs[n]: tl[lay] += L
    ends = {(round(p[0][0], 2), round(p[0][1], 2)) for _, p in ours[n]} | {(round(p[-1][0], 2), round(p[-1][1], 2)) for _, p in ours[n]}
    ov = [v for v in ovia if (round(v[0], 2), round(v[1], 2)) in ends]
    print('%2d %-26s %d pads, tree %.1f mm | theirs %.1f (%s; %d vias) | ours %.1f (%s; %d vias) = %.1f times theirs, %.1f times the tree' % (
        k + 1, n[-26:], len(pp), m, tlen[n], ', '.join('%s %.0f' % (a.replace('.Cu', ''), v) for a, v in sorted(tl.items())), len(tvia[n]),
        olen[n], ', '.join('%s %.0f' % (a.replace('.Cu', ''), v) for a, v in sorted(ol.items())), len(ov), olen[n] / tlen[n], olen[n] / m if m else 0))
    xs = [x for _, p in ours[n] for x, _ in p] + [x for _, p, _ in theirs[n] for x, _ in p]; ys = [y for _, p in ours[n] for _, y in p] + [y for _, p, _ in theirs[n] for _, y in p]
    x0, x1, y0, y1 = min(xs) - 2, max(xs) + 2, min(ys) - 2, max(ys) + 2
    sc = min(1500 / (x1 - x0), 1100 / (y1 - y0), 60); W = int((x1 - x0) * sc) + 1; H = int((y1 - y0) * sc) + 1
    im = Image.new('RGB', (W, H + 22), 'white'); dr = ImageDraw.Draw(im, 'RGBA')
    X = lambda x: (x - x0) * sc; Y = lambda y: 22 + (y1 - y) * sc
    RGB = {'red': (220, 0, 0), 'blue': (0, 60, 220), 'green': (0, 150, 0), 'orange': (240, 140, 0), 'purple': (150, 0, 180), 'brown': (130, 80, 30), 'k': (0, 0, 0)}
    col = lambda lay, a=255: RGB[COL.get(lay, 'k')] + (a,)
    for x, y, w, h, nm, net in allpads:
        if x0 <= x <= x1 and y0 <= y <= y1 and net != n:
            dr.rectangle([X(x - w / 2), Y(y + h / 2), X(x + w / 2), Y(y - h / 2)], fill=(205, 205, 205, 255))
    for other, v in ours.items():      # our other traces, faint
        if other == n: continue
        for lay, p in v:
            if any(x0 <= x <= x1 and y0 <= y <= y1 for x, y in p):
                dr.line([(X(x), Y(y)) for x, y in p], fill=col(lay, 70), width=1)
    for lay, p, _ in theirs[n]:        # the designers': wide and pale
        dr.line([(X(x), Y(y)) for x, y in p], fill=col(lay, 90), width=9)
    for lay, p in ours[n]:
        dr.line([(X(x), Y(y)) for x, y in p], fill=col(lay), width=3)
    for x, y, w, h, nm, net in pads[n]:
        dr.rectangle([X(x - w / 2), Y(y + h / 2), X(x + w / 2), Y(y - h / 2)], fill=(0, 0, 0, 255)); dr.text((X(x) + 6, Y(y) - 12), nm, fill=(0, 0, 0, 255))
    for x, y in ov: dr.ellipse([X(x) - 5, Y(y) - 5, X(x) + 5, Y(y) + 5], fill=(0, 0, 0, 255))
    for x, y in tvia[n]: dr.ellipse([X(x) - 8, Y(y) - 8, X(x) + 8, Y(y) + 8], outline=(0, 0, 0, 255), width=2)
    dr.text((4, 4), '%s: ours %.0f mm thin (dots: our vias), the designers %.0f mm wide and pale (rings: their vias); red F, blue B, orange In2, purple In3' % (n, olen[n], tlen[n]), fill=(0, 0, 0, 255))
    im.save(os.path.join(out, '%02d-%s.png' % (k + 1, re.sub(r'[^A-Za-z0-9]+', '_', n))))
