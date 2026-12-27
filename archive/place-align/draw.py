# draw.py BOARD.kicad_pcb OUT.svg: bodies and pads; small capacitors of a supply red
import pcbnew,sys,os
exec(open('caps.py').read().split('def look')[0])
b=pcbnew.LoadBoard(sys.argv[1]); bb=b.GetBoardEdgesBoundingBox(); X,Y,W,H=[v/1e6 for v in (bb.GetLeft(),bb.GetTop(),bb.GetWidth(),bb.GetHeight())]
o=[f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{X-1} {Y-1} {W+2} {H+2}" width="1500"><rect x="{X}" y="{Y}" width="{W}" height="{H}" fill="white" stroke="black" stroke-width=".2"/>']
for fp in b.GetFootprints():
    r=fp.GetReference(); v=farad(fp.GetValue()) if r.startswith('C') else None
    c='red' if v and v<=1.05e-6 else 'orange' if r.startswith('C') else '#36c' if r.startswith(('U','RN')) else 'gray'
    if fp.IsFlipped(): c='purple' if c=='red' else 'lightgray'
    for p in fp.Pads():
        x0,y0,x1,y1=box(p); one=r.startswith('U') and p.GetNumber()=='1'
        o.append(f'<rect x="{x0}" y="{y0}" width="{x1-x0}" height="{y1-y0}" fill="{"black" if one else c}" opacity=".8"/>')
    if r.startswith(('J','H')): continue
    e=fp.GetCourtyard(pcbnew.B_CrtYd if fp.IsFlipped() else pcbnew.F_CrtYd).BBox()
    o.append(f'<rect x="{e.GetLeft()/1e6}" y="{e.GetTop()/1e6}" width="{e.GetWidth()/1e6}" height="{e.GetHeight()/1e6}" fill="none" stroke="{c}" stroke-width=".12"/><text x="{e.GetCenter().x/1e6}" y="{e.GetCenter().y/1e6+.4}" font-size="{W/90}" text-anchor="middle">{r}</text>')
open(sys.argv[2],'w').write('\n'.join(o)+'</svg>'); os._exit(0)
