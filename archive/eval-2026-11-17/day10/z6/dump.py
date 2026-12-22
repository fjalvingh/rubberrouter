import pcbnew, json, sys
b = pcbnew.LoadBoard(sys.argv[1])
X0, X1, Y0, Y1 = 149.5, 160.2, 108.8, 115.2
mm = pcbnew.ToMM
out = {'pads': [], 'tracks': [], 'vias': []}
for fp in b.GetFootprints():
    for p in fp.Pads():
        pos = p.GetPosition(); x, y = mm(pos.x), mm(pos.y)
        if X0 < x < X1 and Y0 < y < Y1 and p.IsOnLayer(pcbnew.F_Cu):
            s = p.GetSize(pcbnew.F_Cu) if hasattr(p, 'GetSize') else None
            try: sx, sy = mm(s.x), mm(s.y)
            except Exception: sx = sy = 0.3
            out['pads'].append({'ref': fp.GetReference(), 'num': p.GetNumber(), 'x': x, 'y': y, 'sx': sx, 'sy': sy,
                                'shape': int(p.GetShape(pcbnew.F_Cu)), 'rot': p.GetOrientationDegrees(), 'net': p.GetNetname()})
for t in b.GetTracks():
    if t.GetClass() == 'PCB_VIA':
        pos = t.GetPosition(); x, y = mm(pos.x), mm(pos.y)
        if X0 < x < X1 and Y0 < y < Y1:
            out['vias'].append({'x': x, 'y': y, 'd': mm(t.GetWidth(pcbnew.F_Cu)), 'net': t.GetNetname()})
    elif t.GetLayer() == pcbnew.F_Cu:
        a, e = t.GetStart(), t.GetEnd()
        if (X0 < mm(a.x) < X1 and Y0 < mm(a.y) < Y1) or (X0 < mm(e.x) < X1 and Y0 < mm(e.y) < Y1):
            out['tracks'].append({'x1': mm(a.x), 'y1': mm(a.y), 'x2': mm(e.x), 'y2': mm(e.y), 'w': mm(t.GetWidth()), 'net': t.GetNetname(), 'arc': t.GetClass() == 'PCB_ARC'})
json.dump(out, open(sys.argv[2], 'w'))
print(len(out['pads']), 'pads', len(out['tracks']), 'tracks', len(out['vias']), 'vias')
