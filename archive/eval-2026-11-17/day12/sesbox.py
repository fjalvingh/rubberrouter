import re, sys
# sesbox.py SES OUT.svg X0 Y0 X1 Y1 [NET...]: the wires and vias of a session inside a box; named nets in colour
ses, out = sys.argv[1], sys.argv[2]
x0, y0, x1, y1 = map(float, sys.argv[3:7]); named = sys.argv[7:]
txt = open(ses).read()
i = txt.index('(network_out')
blocks = re.split(r'\(net ', txt[i:])[1:]
cols = ['#d62728', '#1f77b4', '#2ca02c', '#9467bd']
layer_dash = {'F.Cu': '', 'B.Cu': 'stroke-dasharray="0.3,0.2"'}
S = 20.0
def X(x): return (x - x0) * S
def Y(y): return (y1 - y) * S
parts = []
for b in blocks:
    name = b.split()[0].strip('"')
    c = cols[named.index(name) % 4] if name in named else '#bbbbbb'
    for w in re.finditer(r'\(path (\S+) (\d+) ([-\d\s]+)\)', b):
        p = [int(v) / 1e4 for v in w.group(3).split()]
        pts = list(zip(p[0::2], p[1::2]))
        if not any(x0 <= x <= x1 and y0 <= y <= y1 for x, y in pts):
            continue
        d = ' '.join('%.2f,%.2f' % (X(x), Y(y)) for x, y in pts)
        parts.append('<polyline points="%s" fill="none" stroke="%s" stroke-width="%.2f" %s opacity="0.8"/>' % (d, c, int(w.group(2)) / 1e4 * S, layer_dash.get(w.group(1), '')))
    for v in re.finditer(r'\(via \S+ ([-\d]+) ([-\d]+)', b):
        x, y = int(v.group(1)) / 1e4, int(v.group(2)) / 1e4
        if x0 <= x <= x1 and y0 <= y <= y1:
            parts.append('<circle cx="%.2f" cy="%.2f" r="%.2f" fill="none" stroke="%s" stroke-width="2"/>' % (X(x), Y(y), 0.25 * S, c))
W, H = (x1 - x0) * S, (y1 - y0) * S
open(out, 'w').write('<svg xmlns="http://www.w3.org/2000/svg" width="%d" height="%d"><rect width="100%%" height="100%%" fill="white"/>%s</svg>' % (W, H, '\n'.join(parts)))
