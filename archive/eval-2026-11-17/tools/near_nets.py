# near_nets.py SES X Y R [LAYER] (2026-12-13, T9): the nets whose wires or vias in SES come within R mm of (X, Y)
# (on LAYER if given), one name a line: a subset round a place for RouteSome.
import re, sys, math
ses, X, Y, R = sys.argv[1], float(sys.argv[2]), float(sys.argv[3]), float(sys.argv[4]); lay = sys.argv[5] if len(sys.argv) > 5 else None
s = open(ses).read(); u = 1e-4  # resolution um 10 -> 0.1 um
def segd(px, py, ax, ay, bx, by):
    dx, dy = bx - ax, by - ay; L = dx * dx + dy * dy
    t = 0 if L == 0 else max(0, min(1, ((px - ax) * dx + (py - ay) * dy) / L))
    return math.hypot(px - ax - t * dx, py - ay - t * dy)
out = []
for m in re.finditer(r'\(net "((?:[^"\\]|\\.)*)"(.*?)\n      \)', s[s.index('(network_out'):], re.S):
    name, body = m.group(1), m.group(2); hit = False
    for w in re.finditer(r'\(path (\S+) (\d+) ([-\d ]+)\)', body):
        if lay and w.group(1) != lay: continue
        c = [int(v) * u for v in w.group(3).split()]; half = int(w.group(2)) * u / 2
        for i in range(0, len(c) - 2, 2):
            if segd(X, Y, c[i], c[i + 1], c[i + 2], c[i + 3]) - half <= R: hit = True; break
        if hit: break
    if not hit:
        for v in re.finditer(r'\(via "[^"]*" (-?\d+) (-?\d+)', body):
            if math.hypot(int(v.group(1)) * u - X, int(v.group(2)) * u - Y) <= R: hit = True; break
    if hit: out.append(name)
print('\n'.join(out))
