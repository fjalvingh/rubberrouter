#!/usr/bin/env python3
"""usage: meander.py RUN.json NET PARTNER X Y W H OUT.svg [WIDTH]
A window of a run's traces, W by H mm round (X, Y) (the run's coordinates, y up), traces to their width: net NET and
its PARTNER bright, the rest grey. For the documentation's pictures of a pair's meander."""
import json, sys
run, net, partner, x, y, w, h, out = sys.argv[1:9]
net, partner, x, y, w, h = int(net), int(partner), float(x), float(y), float(w), float(h)
j = json.load(open(run)); S = 640 / w
nets = dict(j['wire_net']); layer = dict(j['wire_layer'])
def at(p): return f"{(p[0] - x + w / 2) * S:.1f},{(y + h / 2 - p[1]) * S:.1f}"
on = {layer[i] for i, l in j['lines'] if nets[i] == net and any(abs(p[0] - x) < w / 2 and abs(p[1] - y) < h / 2 for p in l)}
o = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{w * S / 2:.0f}" height="{h * S / 2:.0f}" viewBox="0 0 {w * S:.0f} {h * S:.0f}"><rect width="100%" height="100%" fill="#101010"/>']
near = {}
for i, l in j['lines']:
    if layer[i] in on and any(abs(p[0] - x) < w and abs(p[1] - y) < h for p in l): near.setdefault(nets[i], []).append(l)
wide = float(sys.argv[9]) if len(sys.argv) > 9 else 0.205
for n in sorted(near, key=lambda n: n in (net, partner)):
    c = '#ffb040' if n == net else '#60b0ff' if n == partner else '#6a6a6a'
    for l in near[n]:
        o.append(f'<polyline points="{" ".join(at(p) for p in l)}" fill="none" stroke="{c}" stroke-width="{wide * S:.1f}" stroke-linecap="round" stroke-linejoin="round"/>')
open(out, 'w').write('\n'.join(o) + '\n</svg>\n')
