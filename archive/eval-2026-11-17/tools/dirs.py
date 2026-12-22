"""Share of trace length per layer by direction: across (within 22.5 deg of x), up/down (of y), diagonal (rest).
Usage: dirs.py LABEL FILE [LABEL FILE ...]; FILE a .kicad_pcb (segments, arcs as chords) or a .ses (wire paths)."""
import math, re, sys
from collections import defaultdict

def segs_kicad(text):
    for m in re.finditer(r'\((segment|arc)\b(.*?)\(layer "?([^")\s]+)"?\)', text, re.S):
        body = m.group(2)
        s = re.search(r'\(start ([-\d.]+) ([-\d.]+)\)', body); e = re.search(r'\(end ([-\d.]+) ([-\d.]+)\)', body)
        if s and e:
            yield m.group(3), float(s[1]), float(s[2]), float(e[1]), float(e[2])

def segs_ses(text):
    res = re.search(r'\(resolution (\w+) (\d+)\)', text)
    unit = {'um': 1e-3, 'mm': 1.0, 'mil': 0.0254, 'inch': 25.4}[res[1]] / int(res[2]) if res else 1e-3
    for m in re.finditer(r'\(path\s+"?([^"\s]+)"?\s+[\d.]+\s+([-\d.\s]+)\)', text):
        v = [float(x) * unit for x in m.group(2).split()]
        for i in range(0, len(v) - 3, 2):
            yield m.group(1), v[i], v[i + 1], v[i + 2], v[i + 3]

def measure(path):
    text = open(path).read()
    segs = segs_ses(text) if path.endswith('.ses') else segs_kicad(text)
    out = defaultdict(lambda: [0.0, 0.0, 0.0])
    for layer, x0, y0, x1, y1 in segs:
        dx, dy = abs(x1 - x0), abs(y1 - y0); L = math.hypot(dx, dy)
        if L == 0: continue
        a = math.degrees(math.atan2(dy, dx))
        out[layer][0 if a <= 22.5 else 1 if a >= 67.5 else 2] += L
    return out

args = sys.argv[1:]
print(f"{'':28} {'layer':8} {'mm':>7} {'across':>7} {'up/down':>7} {'diag':>6}")
for label, path in zip(args[::2], args[1::2]):
    for layer, (h, v, d) in sorted(measure(path).items()):
        t = h + v + d
        if t < 1: continue
        print(f"{label:28} {layer:8} {t:7.0f} {100*h/t:6.0f}% {100*v/t:6.0f}% {100*d/t:5.0f}%")
