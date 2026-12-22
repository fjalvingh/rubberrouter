"""Ours from the router's own lines (RUN.json: no teardrops, stubs or ways out); layer index -> name from the DSN's layer list.
Usage: ours.py RUN.json BOARD.dsn LABEL"""
import json, math, re, sys
from collections import defaultdict
d = json.load(open(sys.argv[1])); names = re.findall(r'^\s*\(layer "?([^"\s)]+)"?', open(sys.argv[2]).read(), re.M)
wl = dict(d['wire_layer']); lay = defaultdict(lambda: [0.0, 0.0, 0.0])
for w, pts in d['lines']:
    for a, b in zip(pts, pts[1:]):
        dx, dy = abs(b[0]-a[0]), abs(b[1]-a[1]); L = math.hypot(dx, dy)
        if L: ang = math.degrees(math.atan2(dy, dx)); lay[wl.get(w)][0 if ang <= 22.5 else 1 if ang >= 67.5 else 2] += L
for i, (h, v, g) in sorted(lay.items()):
    t = h+v+g; print(f"   {sys.argv[3]:22} {names[i] if i is not None and i < len(names) else i:8} {t:6.0f} mm  across {100*h/t:3.0f}%  up/down {100*v/t:3.0f}%  diagonal {100*g/t:3.0f}%")
