# chips.py: for every chip (30 pads or more, not a connector) of each board, what lies under it on the other side and
# within 3 mm on its own side, in the designer's placement and in the placer's
import pcbnew, math, os, sys
mm = pcbnew.ToMM
def box(f):
    b = (f.GetCourtyard(pcbnew.B_CrtYd) if f.IsFlipped() else f.GetCourtyard(pcbnew.F_CrtYd)).BBox()
    if b.GetWidth() == 0: b = f.GetBoundingBox(False)
    return mm(b.GetLeft()), mm(b.GetTop()), mm(b.GetRight()), mm(b.GetBottom())
def dist(f, bx):
    d = 1e9
    for q in f.Pads():
        x, y = mm(q.GetPosition().x), mm(q.GetPosition().y)
        d = min(d, math.hypot(max(bx[0] - x, x - bx[2], 0), max(bx[1] - y, y - bx[3], 0)))
    return d
def look(path):
    b = pcbnew.LoadBoard(path); fs = {f.GetReference(): f for f in b.GetFootprints()}; out = {}
    for r, u in fs.items():
        if u.GetPadCount() < 30 or r[0] == 'J' or r.startswith('EXT') or r.startswith('SW'): continue
        bx = box(u); under = []; near = []
        for s, f in fs.items():
            if s == r or f.GetPadCount() == 0 or f.GetPadCount() > 60 and f.IsFlipped() == u.IsFlipped(): continue
            d = dist(f, bx)
            if f.IsFlipped() != u.IsFlipped():
                if d == 0: under.append(s)
            elif d < 3: near.append((round(d, 1), s))
        out[r] = (u.GetPadCount(), sorted(under), sorted(near))
    return out
for n in sys.argv[1:]:
    d = look('boards/%s.kicad_pcb' % n); p = look('runs/place-8/%s/placed/%s.kicad_pcb' % (n, n))
    for r in sorted(d):
        for w, o in (('designer', d), ('placed  ', p)):
            c, under, near = o[r]
            sig = [s for s in under if s[0] != 'C']
            print('%-18s %-4s %3d pads  %s  under: %2d, not capacitors %2d %s | within 3 mm: %2d, nearest %s' % (
                n, r, c, w, len(under), len(sig), ','.join(sig)[:40], len(near), ' '.join('%s %.1f' % (s, x) for x, s in near[:4])))
sys.stdout.flush(); os._exit(0)
