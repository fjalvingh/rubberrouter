# look.py RUN.json PADS.txt OUT.png X0 Y0 X1 Y1 [LAYER] [x,y ...]: a window of a routed board to scale: the pads (grey, own
# names), the traces at their widths with a thin line down the middle and their wire ids, vias, and the points given
# as red rings (the places of violations). PADS.txt from t27's PadsOf. LAYER: an index (default 0).
import sys, json, math
from PIL import Image, ImageDraw
run, padsf, out = sys.argv[1:4]; x0, y0, x1, y1 = map(float, sys.argv[4:8])
layer = int(sys.argv[8]) if len(sys.argv) > 8 and ',' not in sys.argv[8] else 0
marks = [tuple(map(float, a.split(','))) for a in sys.argv[8:] if ',' in a]
width = {}; pads = []
for l in open(padsf):
    p = l.split()
    if p[0] == 'net': width[int(p[1])] = float(p[2])
    elif p[0] in ('pad', 'obstacle'):
        lay = p[4]
        if lay != '*' and str(layer) not in lay.strip('[]').split(','): continue
        pts = [tuple(map(float, q.split(','))) for q in p[5:]]
        pads.append((p[0], p[2], int(p[3]), pts))
d = json.load(open(run)); wnet = dict(d['wire_net']); wlay = dict(d['wire_layer'])
sc = min(1500 / (x1 - x0), 1100 / (y1 - y0)); W = int((x1 - x0) * sc); H = int((y1 - y0) * sc)
im = Image.new('RGB', (W, H), 'white'); dr = ImageDraw.Draw(im, 'RGBA')
X = lambda x: (x - x0) * sc; Y = lambda y: (y1 - y) * sc
inwin = lambda pts: any(x0 - 1 <= x <= x1 + 1 and y0 - 1 <= y <= y1 + 1 for x, y in pts)
for kind, name, net, pts in pads:
    if inwin(pts) and len(pts) >= 3:
        dr.polygon([(X(x), Y(y)) for x, y in pts], fill=(190, 190, 190, 255) if kind == 'pad' else (230, 210, 150, 255), outline=(90, 90, 90, 255))
PAL = [(220, 0, 0), (0, 90, 220), (0, 150, 0), (240, 140, 0), (150, 0, 180), (0, 160, 160), (130, 80, 30), (200, 0, 120)]
for w, pts in d['lines']:
    if wlay.get(w) != layer or not inwin(pts): continue
    col = PAL[wnet.get(w, 0) % len(PAL)]; wd = width.get(wnet.get(w), 0.2)
    dr.line([(X(x), Y(y)) for x, y in pts], fill=col + (110,), width=max(1, int(wd * sc)), joint='curve')
    for x, y in (pts[0], pts[-1]): dr.ellipse([X(x) - wd * sc / 2, Y(y) - wd * sc / 2, X(x) + wd * sc / 2, Y(y) + wd * sc / 2], fill=col + (110,))
    dr.line([(X(x), Y(y)) for x, y in pts], fill=col + (255,), width=1)
    mid = pts[len(pts) // 2]
    if x0 <= mid[0] <= x1 and y0 <= mid[1] <= y1: dr.text((X(mid[0]) + 3, Y(mid[1]) + 2), str(w), fill=col + (255,))
for v in d['vias']:
    if x0 <= v[1] <= x1 and y0 <= v[2] <= y1: dr.ellipse([X(v[1]) - 0.3 * sc, Y(v[2]) - 0.3 * sc, X(v[1]) + 0.3 * sc, Y(v[2]) + 0.3 * sc], outline=(0, 0, 0, 255), width=2)
for kind, name, net, pts in pads:
    if kind == 'pad' and inwin(pts) and name != '-':
        cx = sum(x for x, _ in pts) / len(pts); cy = sum(y for _, y in pts) / len(pts)
        if x0 <= cx <= x1 and y0 <= cy <= y1: dr.text((X(cx) - 12, Y(cy) - 5), name, fill=(0, 0, 0, 255))
for x, y in marks: dr.ellipse([X(x) - 9, Y(y) - 9, X(x) + 9, Y(y) + 9], outline=(255, 0, 0, 255), width=3)
im.save(out)
