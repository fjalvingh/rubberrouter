# kplot.py BOARD LAYER X Y OUT.svg [HALF]: KiCad's fill (green), tracks (GND orange, other purple), pads (blue / grey) round (X, Y), KiCad's coordinates
import sys, pcbnew
b = pcbnew.LoadBoard(sys.argv[1]); lid = b.GetLayerID(sys.argv[2]); X, Y = float(sys.argv[3]), float(sys.argv[4]); H = float(sys.argv[6]) if len(sys.argv) > 6 else 3.0
S = 100.0
def mm(v): return v / 1e6
def P(x, y): return f"{(x - X + H) * S:.1f},{(y - Y + H) * S:.1f}"
out = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{2*H*S:.0f}" height="{2*H*S:.0f}"><rect width="100%" height="100%" fill="white"/>']
def poly(ps, fill, op=1.0):
    for i in range(ps.OutlineCount()):
        o = ps.Outline(i); d = 'M' + ' L'.join(P(mm(o.CPoint(j).x), mm(o.CPoint(j).y)) for j in range(o.PointCount())) + ' Z'
        out.append(f'<path d="{d}" fill="{fill}" fill-opacity="{op}"/>')
for z in b.Zones():
    if z.GetIsRuleArea() or not z.IsOnLayer(lid): continue
    poly(z.GetFilledPolysList(lid), '#7fd07f' if z.GetNetname() == 'GND' else '#d0d0a0', 0.9)
for f in b.GetFootprints():
    for p in f.Pads():
        if not p.IsOnLayer(lid): continue
        c = p.GetPosition()
        if abs(mm(c.x) - X) > H + 2 or abs(mm(c.y) - Y) > H + 2: continue
        ps = pcbnew.SHAPE_POLY_SET(); p.TransformShapeToPolygon(ps, lid, 0, pcbnew.FromMM(0.005), pcbnew.ERROR_INSIDE)
        poly(ps, '#5070e0' if p.GetNetname() == 'GND' else '#909090', 0.8)
for t in b.GetTracks():
    if t.GetClass() == 'PCB_VIA':
        c = t.GetPosition(); out.append(f'<circle cx="{P(mm(c.x), mm(c.y)).split(",")[0]}" cy="{P(mm(c.x), mm(c.y)).split(",")[1]}" r="{mm(t.GetWidth(lid))/2*S:.1f}" fill="{"#e08000" if t.GetNetname()=="GND" else "#704090"}"/>')
    elif t.GetLayer() == lid:
        out.append(f'<path d="M{P(mm(t.GetStart().x), mm(t.GetStart().y))} L{P(mm(t.GetEnd().x), mm(t.GetEnd().y))}" stroke="{"#e08000" if t.GetNetname()=="GND" else "#704090"}" stroke-width="{max(1.0, mm(t.GetWidth())*S):.1f}" stroke-linecap="round"/>')
out.append('</svg>'); open(sys.argv[5], 'w').write('\n'.join(out))
