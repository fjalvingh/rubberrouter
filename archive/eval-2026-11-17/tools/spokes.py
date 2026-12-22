# spokes.py RUNDIR/kicad BOARD [LIMIT] (2026-12-13, T23): for each of KiCad's starved_thermal pads, what stands in
# each of its four spokes' ways (the pad's own axes, a corridor of the spoke width plus the zone clearance, from
# the pad's edge out to the relief gap plus a spoke width): pads of other nets, tracks and vias by net.
import json, sys, re, collections, pcbnew, math
k, name = sys.argv[1], sys.argv[2]; limit = int(sys.argv[3]) if len(sys.argv) > 3 else 6
d = json.load(open(f'{k}/{name}.json' if False else f'{k}/drc.json')); b = pcbnew.LoadBoard(f'{k}/{name}.kicad_pcb')
pads = {}
for f in b.GetFootprints():
    for p in f.Pads(): pads[(f.GetReference(), p.GetNumber())] = p
tracks = list(b.GetTracks()); allpads = [p for f in b.GetFootprints() for p in f.Pads()]
mm = pcbnew.ToMM
def side_items(p, lid, gap, width, clr):
    c = p.GetPosition(); ang = math.radians(-p.GetOrientation().AsDegrees()) if hasattr(p.GetOrientation(), 'AsDegrees') else 0
    sx, sy = mm(p.GetSize().x) / 2, mm(p.GetSize().y) / 2; cx, cy = mm(c.x), mm(c.y)
    out = {}
    for name, (ux, uy, half) in {'+x': (1, 0, sx), '-x': (-1, 0, sx), '+y': (0, 1, sy), '-y': (0, -1, sy)}.items():
        # the corridor in the pad's frame: along (ux,uy) from half to half+gap+width, across +-(width/2+clr)
        def inside(x, y, r=0.0):
            dx, dy = x - cx, y - cy
            lx = dx * math.cos(ang) + dy * math.sin(ang); ly = -dx * math.sin(ang) + dy * math.cos(ang)
            along = lx * ux + ly * uy; across = abs(-lx * uy + ly * ux)
            return half - r <= along <= half + gap + width + r and across <= width / 2 + clr + r
        found = []
        for t in tracks:
            if t.GetClass() == 'PCB_VIA':
                q = t.GetPosition()
                if inside(mm(q.x), mm(q.y), mm(t.GetWidth(lid)) / 2 if hasattr(t, 'GetWidth') else 0.2):
                    found.append(('own' if t.GetNetname() == p.GetNetname() else 'other') + ' via')
            elif t.GetLayer() == lid:
                a, e = t.GetStart(), t.GetEnd(); w = mm(t.GetWidth()) / 2
                if any(inside(mm(a.x) + (mm(e.x) - mm(a.x)) * s / 10, mm(a.y) + (mm(e.y) - mm(a.y)) * s / 10, w) for s in range(11)):
                    found.append(('own' if t.GetNetname() == p.GetNetname() else 'other') + ' track ' + t.GetNetname().split('/')[-1])
        for q in allpads:
            if q is p or not q.IsOnLayer(lid): continue
            qc = q.GetPosition()
            if inside(mm(qc.x), mm(qc.y), max(mm(q.GetSize().x), mm(q.GetSize().y)) / 2):
                found.append(('own' if q.GetNetname() == p.GetNetname() else 'other') + ' pad ' + q.GetParentFootprint().GetReference())
        out[name] = sorted(set(found))
    return out
n = 0; kinds = collections.Counter()
for v in d['violations']:
    if v['type'] != 'starved_thermal': continue
    it = ' / '.join(i['description'] for i in v['items'])
    m = re.search(r'(?:Pad|PTH pad) (\S+) \[(.*?)\] of (\S+)', it); lay = re.search(r'layer (\S+);', v['description']).group(1)
    p = pads.get((m.group(3), m.group(1))) if m else None
    if p is None: continue
    sides = side_items(p, b.GetLayerID(lay), 0.4, 0.4, 0.11)
    key = tuple(sorted(('free' if not s else ' + '.join(sorted(set(x.split(' ')[0] + ' ' + x.split(' ')[1] for x in s)))) for s in sides.values()))
    kinds[key] += 1
    if n < limit:
        print(m.group(3), m.group(1), m.group(2), lay, 'size', round(mm(p.GetSize().x), 2), round(mm(p.GetSize().y), 2), sides)
    n += 1
print(n, 'pads; the four sides by what stands in them:')
for kk, c in kinds.most_common(10): print('  ', c, kk)
