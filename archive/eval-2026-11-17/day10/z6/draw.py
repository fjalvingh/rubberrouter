import json, sys
d = json.load(open(sys.argv[1]))
P, N = '/FPGA/RAM + LVDS/Z6_P', '/FPGA/RAM + LVDS/Z6_N'
def panel(x0, y0, x1, y1, k, ox, oy, title, labels):
    o = []
    X = lambda x: ox + (x - x0) * k
    Y = lambda y: oy + (y - y0) * k
    w, h = (x1 - x0) * k, (y1 - y0) * k
    o.append(f'<clipPath id="c{ox}"><rect x="{ox}" y="{oy}" width="{w}" height="{h}"/></clipPath>')
    o.append(f'<rect x="{ox}" y="{oy}" width="{w}" height="{h}" fill="#fbfaf7" stroke="#888"/>')
    o.append(f'<g clip-path="url(#c{ox})">')
    for p in d['pads']:
        own = p['net'] in (P, N)
        fill = '#f3b0a8' if p['net'] == P else '#a8c4f3' if p['net'] == N else '#d9c79a'
        if p['shape'] == 0 or abs(p['sx'] - p['sy']) < 1e-6 and p['ref'] == 'U8':
            o.append(f'<circle cx="{X(p["x"])}" cy="{Y(p["y"])}" r="{p["sx"]/2*k}" fill="{fill}" stroke="#7a6a3a" stroke-width="0.6"/>')
        else:
            sx, sy = (p['sx'], p['sy']) if int(round(p['rot'])) % 180 == 0 else (p['sy'], p['sx'])
            o.append(f'<rect x="{X(p["x"]-sx/2)}" y="{Y(p["y"]-sy/2)}" width="{sx*k}" height="{sy*k}" fill="{fill}" stroke="#7a6a3a" stroke-width="0.6"/>')
        if labels and (p['ref'] == 'U8' or own):
            o.append(f'<text x="{X(p["x"])}" y="{Y(p["y"])+4}" font-size="{11 if k>100 else 8}" text-anchor="middle" fill="#333">{p["num"]}</text>')
    for pas in (0, 1):
        for t in d['tracks']:
            own = t['net'] in (P, N)
            if own != (pas == 1): continue
            col = '#d02818' if t['net'] == P else '#1858d0' if t['net'] == N else '#9a9a9a'
            o.append(f'<line x1="{X(t["x1"])}" y1="{Y(t["y1"])}" x2="{X(t["x2"])}" y2="{Y(t["y2"])}" stroke="{col}" stroke-width="{t["w"]*k}" stroke-linecap="round" opacity="{1 if own else 0.75}"/>')
    for v in d['vias']:
        o.append(f'<circle cx="{X(v["x"])}" cy="{Y(v["y"])}" r="{v["d"]/2*k}" fill="none" stroke="#555" stroke-width="1.2"/>')
    o.append('</g>')
    o.append(f'<text x="{ox}" y="{oy-8}" font-size="14" fill="#111">{title}</text>')
    return o
o = ['<svg xmlns="http://www.w3.org/2000/svg" width="1500" height="640" font-family="sans-serif"><rect width="1500" height="640" fill="white"/>']
o += panel(149.8, 109.2, 159.8, 114.6, 82, 20, 40, "Glasgow, pair Z6 as its designers laid it (front copper): the connector J6 at the left, the FPGA U8 at the right", False)
o += panel(157.2, 112.1, 159.6, 114.6, 230, 880, 40, "At the FPGA: P (red) from ball P1 goes round N's ball R1", True)
o.append('<text x="20" y="520" font-size="14" fill="#d02818">red: Z6_P</text><text x="120" y="520" font-size="14" fill="#1858d0">blue: Z6_N</text><text x="220" y="520" font-size="14" fill="#777">grey: other nets; rings: vias</text>')
o.append('</svg>')
open(sys.argv[2], 'w').write('\n'.join(o))
