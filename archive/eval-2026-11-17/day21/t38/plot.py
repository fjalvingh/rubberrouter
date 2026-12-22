# plot.py WKT KICAD_PCB LAYERNAME OUT.png : the router's fill (green), its holes (red), the pad (blue) against KiCad's fill (black outline)
import sys, pcbnew
from shapely import wkt
from shapely.geometry import Polygon, box
from shapely.ops import unary_union
from shapely.affinity import scale
g = {}
for line in open(sys.argv[1]):
    _, name, lay, kind, text = line.split(" ", 4)
    if lay == sys.argv[5]: g[kind] = wkt.loads(text)
b = pcbnew.LoadBoard(sys.argv[2]); lid = b.GetLayerID(sys.argv[3])
def mm(v): return v/1e6
win = g['region'].envelope
F = []
for z in b.Zones():
    if z.GetNetname() != 'GND' or z.GetIsRuleArea() or not z.IsOnLayer(lid): continue
    ps = z.GetFilledPolysList(lid)
    for i in range(ps.OutlineCount()):
        o = ps.Outline(i); F.append(Polygon([(mm(o.CPoint(j).x), -mm(o.CPoint(j).y)) for j in range(o.PointCount())]).buffer(0))
KF = unary_union(F).intersection(win)

x0, y0, x1, y1 = win.bounds; S = 120.0
def P(x, y): return f"{(x-x0)*S:.1f},{(y1-y)*S:.1f}"
def path(geom):
    d = ''
    for p in getattr(geom, 'geoms', [geom]):
        if p.geom_type != 'Polygon': continue
        for r in [p.exterior] + list(p.interiors): d += 'M' + ' L'.join(P(*c) for c in r.coords) + ' Z '
    return d
out = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{(x1-x0)*S:.0f}" height="{(y1-y0)*S:.0f}"><rect width="100%" height="100%" fill="white"/>']
if 'holes' in g: out.append(f'<path d="{path(g["holes"].intersection(win))}" fill="#f4b0b0" fill-rule="evenodd"/>')
out.append(f'<path d="{path(g["fill"])}" fill="#7fd07f" fill-opacity="0.8" fill-rule="evenodd"/>')
out.append(f'<path d="{path(g["pad"])}" fill="#5070e0"/>')
out.append(f'<path d="{path(KF)}" fill="none" stroke="black" stroke-width="1.5" fill-rule="evenodd"/>')
for t in b.GetTracks():
    if t.GetClass() == 'PCB_TRACK' and t.GetLayer() == lid:
        out.append(f'<path d="M{P(mm(t.GetStart().x), -mm(t.GetStart().y))} L{P(mm(t.GetEnd().x), -mm(t.GetEnd().y))}" stroke="{"orange" if t.GetNetname()=="GND" else "purple"}" stroke-width="{mm(t.GetWidth())*S:.1f}" stroke-opacity="0.5" stroke-linecap="round"/>')
out.append('</svg>')
open(sys.argv[4].replace('.png', '.svg'), 'w').write('\n'.join(out))
