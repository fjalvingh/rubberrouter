# zoneclr.py board.kicad_pcb [NET]: what clearance KiCad's fill really keeps: per zone (net, layer, its local clearance and
# least width), the smallest gap between the filled copper and the vias and tracks of other nets inside its outline
import pcbnew, sys, collections
from shapely.geometry import Polygon, Point, LineString
from shapely.ops import unary_union
from shapely.strtree import STRtree
b = pcbnew.LoadBoard(sys.argv[1]); only = sys.argv[2] if len(sys.argv) > 2 else None
tracks = collections.defaultdict(list)
for t in b.GetTracks():
    if t.GetClass() == 'PCB_VIA':
        p = t.GetPosition()
        for l in b.GetEnabledLayers().CuStack():
            tracks[l].append((Point(p.x / 1e6, p.y / 1e6), t.GetWidth(l) / 2e6, t.GetNetname(), 'via'))
    else:
        s, e = t.GetStart(), t.GetEnd()
        if s == e: continue
        tracks[t.GetLayer()].append((LineString([(s.x / 1e6, s.y / 1e6), (e.x / 1e6, e.y / 1e6)]), t.GetWidth() / 2e6, t.GetNetname(), 'track'))
for z in b.Zones():
    if z.GetIsRuleArea() or (only and z.GetNetname() != only): continue
    for l in z.GetLayerSet().Seq():
        fp = z.GetFilledPolysList(l); polys = []
        for i in range(fp.OutlineCount()):
            o = fp.Outline(i); ext = [(o.CPoint(k).x / 1e6, o.CPoint(k).y / 1e6) for k in range(o.PointCount())]
            holes = [[(fp.Hole(i, h).CPoint(k).x / 1e6, fp.Hole(i, h).CPoint(k).y / 1e6) for k in range(fp.Hole(i, h).PointCount())] for h in range(fp.HoleCount(i))]
            pg = Polygon(ext, holes)
            polys.append(pg if pg.is_valid else pg.buffer(0))
        if not polys: continue
        fill = unary_union(polys)
        best = collections.defaultdict(lambda: 9.0); n = collections.Counter()
        for g, half, net, kind in tracks[l]:
            if net == z.GetNetname(): continue
            d = fill.distance(g)
            if d > 1.0 or d == 0.0: continue
            n[kind] += 1; best[kind] = min(best[kind], d - half)
        lc = z.GetLocalClearance()
        print('%-10s %-8s local clearance %s, least width %.3f, %d pieces: smallest gap to a via %s (%d near), to a track %s (%d near)' % (
            z.GetNetname(), b.GetLayerName(l), '%.3f' % (lc / 1e6) if isinstance(lc, int) else lc, z.GetMinThickness() / 1e6, len(polys),
            '%.3f' % best['via'] if n['via'] else '-', n['via'], '%.3f' % best['track'] if n['track'] else '-', n['track']))
