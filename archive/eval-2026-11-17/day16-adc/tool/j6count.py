# j6count.py SES...: per Z pair at J6, the vias, the layers, whether it goes round an end of the near row on F.Cu,
# and its copper length (scratch, 2026-12-16)
import re, sys, math
NX = 150.6; TOP = -100.95; BOT = -115.45; L = 23.0
ends = [((NX, TOP), (NX, TOP + L)), ((NX, BOT), (NX, BOT - L))]
def side(a, b, p): return (b[0]-a[0])*(p[1]-a[1]) - (b[1]-a[1])*(p[0]-a[0])
def cross(p, q, r, s):
    d1, d2, d3, d4 = side(r, s, p), side(r, s, q), side(p, q, r), side(p, q, s)
    return d1*d2 < 0 and d3*d4 < 0
for f in sys.argv[1:]:
    net = None; st = {}
    for line in open(f):
        m = re.match(r'\s*\(net "([^"]*)"', line)
        if m: net = m.group(1); continue
        if not net or 'LVDS/Z' not in net: continue
        z = net.split('LVDS/')[1].rsplit('_', 1)[0]
        d = st.setdefault(z, {'vias': 0, 'ch': 0, 'round': 0, 'other': 0, 'layers': set(), 'len': 0.0})
        m = re.match(r'\s*\(wire \(path (\S+) (\d+) (.*?)\)\)', line)
        if m:
            v = list(map(int, m.group(3).split())); pts = [(v[i]/1e4, v[i+1]/1e4) for i in range(0, len(v), 2)]
            d['layers'].add(m.group(1))
            for a, b in zip(pts, pts[1:]):
                d['len'] += math.dist(a, b) / 2
                if any(cross(a, b, r, s) for r, s in ends): d['round' if m.group(1) == 'F.Cu' else 'other'] += 1
            continue
        m = re.match(r'\s*\(via "[^"]*" (-?\d+) (-?\d+)', line)
        if m:
            x, y = int(m.group(1))/1e4, int(m.group(2))/1e4
            d['vias'] += 1
            if 147.8 < x < 149.8 and -116 < y < -100: d['ch'] += 1
    rnd = [z for z in st if st[z]['round']]
    oth = sorted([z for z in st if st[z]['other']], key=lambda z: int(z[1:]))
    print(f"{f.split('/')[-1]}: round an end {len(rnd)} {sorted(rnd, key=lambda z: int(z[1:]))}, on another layer {oth}; vias {sum(d['vias'] for d in st.values())}, in the channel {sum(d['ch'] for d in st.values())}; length {sum(d['len'] for d in st.values()):.0f} mm (a side)")
