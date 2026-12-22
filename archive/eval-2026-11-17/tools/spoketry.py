# spoketry.py RUNDIR/kicad BOARD OUT.json [LMAX_MM] : spokeroom.py, and the traces it finds room for written to OUT.json (for spokeadd.py). T38's
# deciding experiment, 2026-12-19. What follows is spokeroom.py's own text.
# spokeroom.py RUNDIR/kicad BOARD [LMAX_MM] : T38's first look (2026-12-19). For each of KiCad's starved_thermal errors: is there room for a
# short straight trace of the pad's net from the pad's centre into the zone's fill, over the thermal gap where no spoke is, clear of every other
# net's copper on that layer? KiCad counts as a spoke every track with one end in the pad and the other in the fill
# (DRC_TEST_PROVIDER_ZONE_CONNECTIONS), so such a trace mends the count; only traces that add copper (not laid over a spoke) are counted here.
# Directions every 15 degrees, the trace as wide as the zone's spokes (at most the pad's small side), at most LMAX (1.5 mm) beyond the pad's rim,
# two traces of a pad at least 40 degrees apart.
import json, sys, re, math, collections, pcbnew
from shapely.geometry import Polygon, Point, LineString
from shapely.ops import unary_union
from shapely.strtree import STRtree
from shapely.prepared import prep

k, name = sys.argv[1], sys.argv[2]
OUTJ = sys.argv[3]; found = []
LMAX = float(sys.argv[4]) if len(sys.argv) > 4 else 1.5
WCAP = float(sys.argv[5]) if len(sys.argv) > 5 else 9.9  # (the trace at most so wide)
d = json.load(open(f'{k}/drc.json')); b = pcbnew.LoadBoard(f'{k}/{name}.kicad_pcb')
MM = 1e-6

def polys(sps):
    out = []
    for i in range(sps.OutlineCount()):
        o = sps.Outline(i); ext = [(o.CPoint(j).x * MM, o.CPoint(j).y * MM) for j in range(o.PointCount())]
        holes = []
        for h in range(sps.HoleCount(i)):
            hh = sps.Hole(i, h); pts = [(hh.CPoint(j).x * MM, hh.CPoint(j).y * MM) for j in range(hh.PointCount())]
            if len(pts) >= 3: holes.append(pts)
        if len(ext) >= 3:
            p = Polygon(ext, holes)
            out.append(p if p.is_valid else p.buffer(0))
    return out

def padpoly(p, lid):
    s = pcbnew.SHAPE_POLY_SET(); p.TransformShapeToPolygon(s, lid, 0, pcbnew.FromMM(0.005), pcbnew.ERROR_INSIDE)
    ps = polys(s)
    return unary_union(ps) if ps else Point(p.GetPosition().x * MM, p.GetPosition().y * MM).buffer(0.05)

pads = {}; zones = {}
for f in b.GetFootprints():
    for p in f.Pads(): pads[p.m_Uuid.AsString()] = p
for z in b.Zones(): zones[z.m_Uuid.AsString()] = z

# the starved pads, by layer
todo = collections.defaultdict(list)
for v in d['violations']:
    if v['type'] != 'starved_thermal': continue
    lay = re.search(r'layer (\S+);', v['description']).group(1)
    m = re.search(r'min spoke count (\d+); actual (\d+)', v['description'])
    isl = re.search(r'(\d+) spokes connected to isolated island', v['description'])
    z = p = None
    for it in v['items']:
        if it['uuid'] in zones: z = zones[it['uuid']]
        if it['uuid'] in pads: p = pads[it['uuid']]
    todo[lay].append((p, z, int(m.group(1)) - int(m.group(2)) if m else 1, 'island' if isl else 'count', v['description']))

res = collections.Counter(); lens = []; why = collections.Counter(); kinds = collections.Counter(); spared = 0; total = 0
for lay, items in sorted(todo.items()):
    lid = b.GetLayerID(lay)
    # every other net's copper on this layer, by net
    other = []  # (geometry, net)
    for t in b.GetTracks():
        if t.GetClass() == 'PCB_VIA':
            c = Point(t.GetPosition().x * MM, t.GetPosition().y * MM)
            r = (t.GetWidth(lid) if t.IsOnLayer(lid) else t.GetDrillValue()) * MM / 2
            other.append((c.buffer(r), t.GetNetCode()))
        elif t.GetLayer() == lid:
            g = LineString([(t.GetStart().x * MM, t.GetStart().y * MM), (t.GetEnd().x * MM, t.GetEnd().y * MM)]).buffer(t.GetWidth() * MM / 2)
            other.append((g, t.GetNetCode()))
    for q in pads.values():
        if q.IsOnLayer(lid): other.append((padpoly(q, lid), q.GetNetCode()))
        elif q.GetDrillSize().x > 0:
            other.append((Point(q.GetPosition().x * MM, q.GetPosition().y * MM).buffer(q.GetDrillSize().x * MM / 2), q.GetNetCode()))
    fills = {}
    for zz in b.Zones():
        if zz.IsOnLayer(lid) and not zz.GetIsRuleArea():
            fills[zz.m_Uuid.AsString()] = polys(zz.GetFilledPolysList(lid))
            for g in fills[zz.m_Uuid.AsString()]: other.append((g, zz.GetNetCode()))
    tree = STRtree([g for g, n in other])
    for p, z, missing, kind, desc in items:
        total += 1
        if p is None or z is None: res['pad or zone not found'] += 1; continue
        net = p.GetNetCode(); pp = padpoly(p, lid); c = Point(p.GetPosition().x * MM, p.GetPosition().y * MM)
        fill = fills[z.m_Uuid.AsString()]
        if kind == 'island': fill = [g for g in fill if not g.intersects(pp.buffer(0.01))]  # (the trace must reach another piece of the fill)
        near = [g for g in fill if g.distance(c) < 8.0]
        if not near: res[kind + ': no fill near'] += 1; continue
        fu = unary_union(near); fp = prep(fu)
        bb = p.GetBoundingBox()
        w = min(z.GetThermalReliefSpokeWidth() * MM, min(p.GetSize(lid).x, p.GetSize(lid).y) * MM, WCAP)
        clr = max(p.GetOwnClearance(lid) * MM, 0.1)
        ok = []; hits = {}; anyfill = False; blocked = collections.Counter()
        for i in range(24):
            a = math.radians(15 * i); ux, uy = math.cos(a), math.sin(a)
            far = LineString([(c.x, c.y), (c.x + 50 * ux, c.y + 50 * uy)]).intersection(pp)
            rim = max((math.hypot(x - c.x, y - c.y) for g in (far.geoms if hasattr(far, 'geoms') else [far]) for x, y in g.coords), default=0.0)
            gap = 0.0; s = rim; hit = None
            while s <= rim + LMAX:
                pt = Point(c.x + s * ux, c.y + s * uy)
                if fp.contains(pt.buffer(w / 2 * 0.9)): hit = s; break
                if not fp.contains(pt): gap += 0.05
                s += 0.05
            if hit is None: continue
            if gap < 0.1: continue  # (laid over a spoke or the fill itself: no copper added)
            anyfill = True
            body = LineString([(c.x, c.y), (c.x + hit * ux, c.y + hit * uy)]).buffer(w / 2 + clr)
            bad = [other[j][1] for j in tree.query(body) if other[j][1] != net and other[j][0].intersects(body)]
            if bad: blocked[len(set(bad))] += 1; continue
            ok.append((hit - rim, 15 * i)); hits[15 * i] = hit
        ok.sort(); chosen = []
        for L, ang in ok:
            if all(min(abs(ang - a2), 360 - abs(ang - a2)) >= 40 for _, a2 in chosen): chosen.append((L, ang))
        kindp = ('through-hole' if p.GetAttribute() == pcbnew.PAD_ATTRIB_PTH else 'surface')
        if len(chosen) >= missing:
            res[kind + ': room for all it lacks'] += 1; spared += 1; found += [dict(pad=p.m_Uuid.AsString(), ref=p.GetParentFootprint().GetReference() + '-' + p.GetNumber(), layer=lay, net=p.GetNetname(), x=c.x, y=c.y, angle=a_, reach=hits[a_] + 0.05, width=w, kind=kind, lacks=missing) for _, a_ in chosen[:missing]]; lens += [L for L, _ in chosen[:missing]]; kinds[(kindp, lay, 'room')] += 1
        elif chosen:
            res[kind + ': room for some, not all'] += 1; kinds[(kindp, lay, 'some')] += 1
        else:
            res[kind + ': no room'] += 1; kinds[(kindp, lay, 'none')] += 1
            why['fill within reach, other copper in the way' if anyfill else 'no fill within %.1f mm beyond a gap' % LMAX] += 1
print(total, 'starved thermals;', spared, 'would go')
for kk, n in sorted(res.items()): print('  ', n, kk)
print('no room because:')
for kk, n in why.most_common(): print('  ', n, kk)
if lens:
    lens.sort(); print('trace beyond the rim, mm: median %.2f, longest %.2f, %d traces' % (lens[len(lens) // 2], lens[-1], len(lens)))
print('by pad kind and layer:')
for kk, n in sorted(kinds.items()): print('  ', n, kk)

json.dump(found, open(OUTJ, 'w'), indent=1); print(len(found), 'traces written to', OUTJ)
