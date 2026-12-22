# redrawpic2.py LINES.tsv X Y HALF OUT.png [LAYER] (2026-12-14, T9): as redrawpic.py, with each trace drawn at a
# width (WIDTHS env: "NET=mm,NET=mm", else 0.2), a colour a net, its points dotted, the wire id at its middle;
# violations from REDRAW_LOG ringed.
import sys, os, re, math, zlib, pcbnew
from PIL import Image, ImageDraw
lines, X, Y, H, OUT = sys.argv[1], float(sys.argv[2]), float(sys.argv[3]), float(sys.argv[4]), sys.argv[5]
LAY = sys.argv[6] if len(sys.argv) > 6 else 'F.Cu'
WID = {}
for kv in os.environ.get('WIDTHS', '').split(','):
    if '=' in kv: k, v = kv.split('='); WID[k] = float(v)
S = 1600 / (2 * H); X0 = X - H
P = lambda x, y: ((x - X0) * S, ((-y) - (-Y - H)) * S)
im = Image.new('RGB', (1600, 1600), 'white'); d = ImageDraw.Draw(im, 'RGBA')
b = pcbnew.LoadBoard(os.path.join(os.path.dirname(__file__), '../../../boards-large/omnibone-mainboard.kicad_pcb'))
mm = pcbnew.ToMM
lid = b.GetLayerID(LAY)
for f in b.GetFootprints():
    for p in f.Pads():
        c = p.GetPosition(); x, y = mm(c.x), -mm(c.y)
        if abs(x - X) > H + 3 or abs(y - Y) > H + 3 or not p.IsOnLayer(lid): continue
        poly = p.GetEffectivePolygon(lid, pcbnew.ERROR_INSIDE)
        o = poly.Outline(0); pts = [P(mm(o.CPoint(i).x), -mm(o.CPoint(i).y)) for i in range(o.PointCount())]
        if len(pts) > 2: d.polygon(pts, outline=(80, 80, 80), fill=(225, 225, 225))
        d.text(P(x, y), f.GetReference() + '-' + p.GetNumber() + ' ' + p.GetNetname().split('/')[-1], fill=(90, 90, 90))
def col(net):
    h = zlib.crc32(net.encode()); return ((h & 0xff) * 3 // 4, ((h >> 8) & 0xff) * 3 // 4, ((h >> 16) & 0xff) * 3 // 4)
for t in open(lines):
    f = t.rstrip('\n').split('\t'); w, net, lay = f[0], f[1], f[2]
    if w in ('via', 'end'):
        vx, vy = map(float, f[3].split()); r = float(f[4]) / 2
        if abs(vx - X) < H + 1 and abs(vy - Y) < H + 1:
            xx, yy = P(vx, vy); d.ellipse([xx - r * S, yy - r * S, xx + r * S, yy + r * S], outline=(0, 140, 0), fill=(200, 240, 200, 160), width=2)
            d.text((xx + r * S, yy), net.split('/')[-1], fill=(0, 120, 0))
        continue
    if lay != LAY: continue
    pts = [tuple(map(float, q.split())) for q in f[3:]]
    if not any(abs(x - X) < H + 1 and abs(y - Y) < H + 1 for x, y in pts): continue
    c = col(net); wd = WID.get(net.split('/')[-1], 0.2)
    pp = [P(x, y) for x, y in pts]
    d.line(pp, fill=c + (90,), width=max(1, int(wd * S)), joint='curve')
    d.line(pp, fill=c + (255,), width=1)
    for q in pp: d.ellipse([q[0] - 2, q[1] - 2, q[0] + 2, q[1] + 2], fill=c)
    inside = [q for q, (x, y) in zip(pp, pts) if abs(x - X) < H and abs(y - Y) < H]
    if inside: d.text(inside[len(inside) // 2], net.split('/')[-1] + ' w' + w, fill=c)
if os.environ.get('REDRAW_LOG'):
    for t in open(os.environ['REDRAW_LOG']):
        m = re.match(r'\s+(\w+) (\S+) ([-\d.]+) ([-\d.]+) ', t)
        if m and m.group(2) == LAY:
            xx, yy = P(float(m.group(3)), float(m.group(4))); d.ellipse([xx - 9, yy - 9, xx + 9, yy + 9], outline=(255, 120, 0), width=3)
im.save(OUT); print(OUT)
