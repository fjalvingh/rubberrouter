import os
# draw.py SES PADS OUT X0 Y0 X1 Y1: a window of a routing (scratch, 2026-12-16)
import re, sys
ses, pads, out = sys.argv[1:4]; x0, y0, x1, y1 = map(float, sys.argv[4:8])
S = 900 / max(x1 - x0, y1 - y0)
def P(x, y): return ((x - x0) * S, (y1 - y) * S)
col = {'F.Cu': '#e0483c', 'In1.Cu': '#999', 'In2.Cu': '#35b56a', 'In3.Cu': '#c9a227', 'In4.Cu': '#999', 'B.Cu': '#3c7be0'}
el = []
for line in open(pads):
    f = line.rstrip('\n').split('\t')
    if f[0] != 'PAD': continue
    pts = [tuple(map(float, q.split())) for q in re.findall(r'(-?[\d.]+ -?[\d.]+)', f[4])]
    if not any(x0 - 1 < x < x1 + 1 and y0 - 1 < y < y1 + 1 for x, y in pts): continue
    lay = f[3]
    c = '#f4b0a8' if lay == '[0]' else '#a8c4f4' if lay == '[5]' else '#ccc'
    el.append('<polygon points="%s" fill="%s" stroke="#555" stroke-width="0.5"/>' % (' '.join('%.1f,%.1f' % P(x, y) for x, y in pts), c))
    cx = sum(p[0] for p in pts) / len(pts); cy = sum(p[1] for p in pts) / len(pts)
    if f[2].startswith('/ADC/A') or 'U7-' in f[1] or 'J6-' in f[1]:
        el.append('<text x="%.1f" y="%.1f" font-size="9">%s %s</text>' % (*P(cx, cy), f[1], f[2].replace('/ADC/', '')))
net = None
for line in open(ses):
    m = re.match(r'\s*\(net "([^"]*)"', line)
    if m: net = m.group(1); continue
    m = re.match(r'\s*\(wire \(path (\S+) (\d+) (.*?)\)\)', line)
    if m:
        lay, w = m.group(1), int(m.group(2)) / 1e4
        v = list(map(int, m.group(3).split())); pts = [(v[i] / 1e4, v[i + 1] / 1e4) for i in range(0, len(v), 2)]
        if not any(x0 - 2 < x < x1 + 2 and y0 - 2 < y < y1 + 2 for x, y in pts): continue
        import os; pair = any(h in net for h in os.environ.get('HL', '/ADC/A2,/ADC/A3').split(','))
        if os.environ.get('ONLY') and not pair: continue
        el.append('<polyline points="%s" fill="none" stroke="%s" stroke-width="%.1f" stroke-linecap="round" opacity="%s"/>' % (' '.join('%.1f,%.1f' % P(x, y) for x, y in pts), col.get(lay, '#000'), w * S, '0.95' if pair else '0.55'))
        if pair: el.append('<polyline points="%s" fill="none" stroke="#000" stroke-width="0.6" stroke-dasharray="3,2"/>' % ' '.join('%.1f,%.1f' % P(x, y) for x, y in pts))
        continue
    m = re.match(r'\s*\(via "[^"]*" (-?\d+) (-?\d+)', line)
    if m:
        x, y = int(m.group(1)) / 1e4, int(m.group(2)) / 1e4
        if x0 < x < x1 and y0 < y < y1 and not (os.environ.get('ONLY') and not any(h in net for h in os.environ.get('HL', '').split(','))):
            el.append('<circle cx="%.1f" cy="%.1f" r="%.1f" fill="#fff" stroke="#000" stroke-width="1"/>' % (*P(x, y), 0.15 * S))
            el.append('<text x="%.1f" y="%.1f" font-size="7">%s</text>' % (*P(x, y), net.replace('/ADC/', '').replace('/FPGA/RAM + LVDS/', '')[:12]))
W = (x1 - x0) * S; H = (y1 - y0) * S
open(out, 'w').write('<svg xmlns="http://www.w3.org/2000/svg" width="%d" height="%d"><rect width="100%%" height="100%%" fill="#fff"/>%s</svg>' % (W, H, '\n'.join(el)))
