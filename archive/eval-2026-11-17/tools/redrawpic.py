# redrawpic.py LINES.tsv X Y HALF OUT.png [LAYER] (2026-12-13, T9): the redraw's lines (DSN coordinates) round
# (X, Y), HALF mm each way, over the mainboard's pads (from the KiCad copy, y turned); violations of the log
# marked if REDRAW_LOG is set. Net names written at each wire's middle.
import sys, os, re, math, pcbnew
from PIL import Image, ImageDraw
lines, X, Y, H, OUT = sys.argv[1], float(sys.argv[2]), float(sys.argv[3]), float(sys.argv[4]), sys.argv[5]
LAY = sys.argv[6] if len(sys.argv) > 6 else None
S = 1600 / (2 * H); X0, Y0 = X - H, Y - H
P = lambda x, y: ((x - X0) * S, ((-y) - (-Y - H)) * S)  # DSN y up -> picture y down
im = Image.new('RGB', (1600, 1600), 'white'); d = ImageDraw.Draw(im)
b = pcbnew.LoadBoard(os.path.join(os.path.dirname(__file__), '../../../boards-large/omnibone-mainboard.kicad_pcb'))
mm = pcbnew.ToMM
for f in b.GetFootprints():
    for p in f.Pads():
        c = p.GetPosition(); x, y = mm(c.x), -mm(c.y)
        if abs(x - X) > H + 3 or abs(y - Y) > H + 3: continue
        if LAY and not p.IsOnLayer(b.GetLayerID(LAY)): continue
        poly = p.GetEffectivePolygon(pcbnew.F_Cu if (not LAY or LAY == 'F.Cu') else pcbnew.B_Cu, pcbnew.ERROR_INSIDE)
        o = poly.Outline(0); pts = [P(mm(o.CPoint(i).x), -mm(o.CPoint(i).y)) for i in range(o.PointCount())]
        if len(pts) > 2: d.polygon(pts, outline=(80, 80, 80), fill=(235, 235, 235))
        d.text(P(x, y), f.GetReference() + '-' + p.GetNumber(), fill=(120, 120, 120))
COL = {'F.Cu': (220, 0, 0), 'B.Cu': (0, 0, 220)}
for t in open(lines):
    f = t.rstrip('\n').split('\t'); w, net, lay = f[0], f[1], f[2]
    if w == 'via':
        vx, vy = map(float, f[3].split()); r = float(f[4]) / 2
        if abs(vx - X) < H + 1 and abs(vy - Y) < H + 1:
            xx, yy = P(vx, vy); d.ellipse([xx - r * S, yy - r * S, xx + r * S, yy + r * S], outline=(0, 140, 0), fill=(200, 240, 200), width=2)
            d.text((xx + r * S, yy), net.split('/')[-1], fill=(0, 120, 0))
        continue
    if LAY and lay != LAY: continue
    pts = [tuple(map(float, q.split())) for q in f[3:]]
    if not any(abs(px - X) < H and abs(py - Y) < H for px, py in pts): continue
    d.line([P(px, py) for px, py in pts], fill=COL.get(lay, (0, 150, 0)), width=2)
    for px, py in pts: d.ellipse([P(px, py)[0] - 2, P(px, py)[1] - 2, P(px, py)[0] + 2, P(px, py)[1] + 2], fill=COL.get(lay, (0, 150, 0)))
    m = pts[len(pts) // 2]; d.text(P(*m), net.split('/')[-1] + ' w' + w, fill=COL.get(lay, (0, 150, 0)))
log = os.environ.get('REDRAW_LOG')
if log:
    for t in open(log):
        m = re.match(r'  (\w+) (\S+) ([-\d.]+) ([-\d.]+) ', t)
        if m and (not LAY or m.group(2) == LAY):
            x, y = float(m.group(3)), float(m.group(4)); xx, yy = P(x, y)
            d.ellipse([xx - 8, yy - 8, xx + 8, yy + 8], outline=(255, 140, 0), width=3)
im.save(OUT); print(OUT)
