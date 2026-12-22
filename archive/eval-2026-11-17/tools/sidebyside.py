# sidebyside.py RUNDIR/kicad BOARD : T39's first look (2026-12-19). Two traces of one net that leave the same pad (or via) on the same layer and
# run side by side: nearer to each other than two nets' traces may be (centre lines within both half widths and the clearance), from the pad's rim
# outward. Counted by the length they stay so beyond the rim; the copper that one trace in place of two would save is that length.
import sys, math, collections, pcbnew
from shapely.geometry import Polygon, Point, LineString
from shapely.ops import unary_union

k, name = sys.argv[1], sys.argv[2]
SHOW = int(sys.argv[3]) if len(sys.argv) > 3 else 0
NEAR = float(sys.argv[4]) if len(sys.argv) > 4 else 1.0  # (times the nearness two nets may have)
b = pcbnew.LoadBoard(f'{k}/{name}.kicad_pcb'); MM = 1e-6

def polys(sps):
    out = []
    for i in range(sps.OutlineCount()):
        o = sps.Outline(i); ext = [(o.CPoint(j).x * MM, o.CPoint(j).y * MM) for j in range(o.PointCount())]
        if len(ext) >= 3:
            p = Polygon(ext); out.append(p if p.is_valid else p.buffer(0))
    return out

def padpoly(p, lid):
    s = pcbnew.SHAPE_POLY_SET(); p.TransformShapeToPolygon(s, lid, 0, pcbnew.FromMM(0.005), pcbnew.ERROR_INSIDE)
    ps = polys(s)
    return unary_union(ps) if ps else Point(p.GetPosition().x * MM, p.GetPosition().y * MM).buffer(0.05)

# the run's own lines (its JSON beside the session: no teardrops), y as the DSN has it (KiCad's negated): by (net id, layer index)
import json, glob
J = json.load(open(glob.glob(f'{k}/../{name}.json')[0]))
wnet = dict(J['wire_net']); wlay = dict(J['wire_layer'])
lines = collections.defaultdict(list)  # (layer index) -> [(wire, net id, points in KiCad's mm)]
for wid, pts in J['lines']:
    if len(pts) >= 2: lines[wlay[wid]].append((wid, wnet[wid], [(x, -y) for x, y in pts]))

def arms(layer, shape):
    """The lines on the layer that end inside shape, from that end outward: [(points, net id)]."""
    out = []
    for wid, net, pts in lines.get(layer, []):
        a = shape.contains(Point(pts[0])); e = shape.contains(Point(pts[-1]))
        if a and not e: out.append((pts, net))
        elif e and not a: out.append((pts[::-1], net))
    return out

def together(A, wa, B, wb, shape, clr):
    """How far along A, beyond shape's rim, A stays within both half widths and clr of B."""
    la = LineString(A); lb = LineString(B); lim = NEAR * ((wa + wb) / 2 + clr)
    s = 0.0; out = None; L = 0.0
    while s <= la.length:
        p = la.interpolate(s)
        if out is None:
            if not shape.contains(p): out = s
        if out is not None:
            if lb.distance(p) >= lim: break
            L = s - out
        s += 0.05
    return L

rows = []  # (length, net, where, layer)
cu = [l for l in b.GetEnabledLayers().CuStack()]
def look(shape, lids, where, clr, w):
    for lid in lids:
        ar = arms(cu.index(lid), shape)
        for i in range(len(ar)):
            for j in range(i + 1, len(ar)):
                if ar[i][1] != ar[j][1]: continue
                L = min(together(ar[i][0], w, ar[j][0], w, shape, clr), together(ar[j][0], w, ar[i][0], w, shape, clr))
                if L > 0: rows.append((L, where, b.GetLayerName(lid)))

widths = collections.defaultdict(collections.Counter)
for t in b.GetTracks():
    if t.GetClass() != 'PCB_VIA': widths[t.GetNetCode()][t.GetWidth()] += 1
def netw(code):
    """The net's trace width: the commonest of its tracks on the board (0.2 mm if it has none)."""
    return widths[code].most_common(1)[0][0] * MM if widths[code] else 0.2
npads = nvias = 0
for f in b.GetFootprints():
    for p in f.Pads():
        if p.GetNetCode() <= 0: continue
        lids = [l for l in cu if p.IsOnLayer(l)]
        if not lids: continue
        npads += 1
        look(padpoly(p, lids[0]), lids, 'pad %s-%s %s' % (f.GetReference(), p.GetNumber(), p.GetNetname()), max(p.GetOwnClearance(lids[0]) * MM, 0.1),
             netw(p.GetNetCode()))
for t in b.GetTracks():
    if t.GetClass() != 'PCB_VIA' or t.GetNetCode() <= 0: continue
    nvias += 1
    c = Point(t.GetPosition().x * MM, t.GetPosition().y * MM)
    lids = [l for l in cu if t.IsOnLayer(l)]
    look(c.buffer(t.GetWidth(lids[0]) * MM / 2), lids, 'via at %.2f, %.2f %s' % (c.x, c.y, t.GetNetname()), max(t.GetOwnClearance(lids[0]) * MM, 0.1),
         netw(t.GetNetCode()))

print(npads, 'pads,', nvias, 'vias of a net;', sum(len(v) for v in lines.values()), 'traces')
for what in ('pad', 'via'):
    r = [x for x in rows if x[1].startswith(what)]
    print('two traces of a net side by side from a %s: ' % what + ', '.join('%d of %.1f mm or more' % (sum(1 for x in r if x[0] >= t), t) for t in (0.5, 1.0, 2.0, 5.0))
          + '; copper to save (those of 0.5 mm or more) %.1f mm' % sum(x[0] for x in r if x[0] >= 0.5))
rows.sort(reverse=True)
for L, where, lay in rows[:SHOW]: print('   %.2f mm  %s  %s' % (L, where, lay))
