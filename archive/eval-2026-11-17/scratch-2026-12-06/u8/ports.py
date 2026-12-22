# ports.py RUN LAYERNAME LAYERINDEX OUT.png: the U8 corner of a corner run (u8/RUN.ses, RUN.log with -Dwe.pairs.debug):
# the pads on that layer (grey), its traces (pairs and their leads blue, others green), all vias (plane nets orange,
# others purple), the pairs' ports (red) and fan-in spots (teal). Window x 149.5..163.5, y -119..-106.
import re, sys
from PIL import Image, ImageDraw
run, lname, li, out = sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4]
E='build/eval-2026-11-17'; S=E+'/scratch-2026-12-06/u8'
x0,x1,y0,y1=149.5,163.5,-119.0,-106.0; sc=90
W=int((x1-x0)*sc); H=int((y1-y0)*sc)
X=lambda x:(x-x0)*sc
Y=lambda y:(y1-y)*sc
im=Image.new('RGB',(W,H),'white'); d=ImageDraw.Draw(im)
for l in open(E+'/t27/gl/pads.txt'):
    p=l.split()
    if p[0]!='pad': continue
    pts=[tuple(map(float,q.split(','))) for q in p[4:] if re.fullmatch(r'-?[\d.]+,-?[\d.]+',q)]
    on = '*' in p[4] or re.search(r'\[(\d+, )*'+li+r'[\],]', l) is not None
    if not pts or not on or not any(x0<a<x1 and y0<b<y1 for a,b in pts): continue
    d.polygon([(X(a),Y(b)) for a,b in pts], fill=(205,205,205), outline=(120,120,120))
    cx=sum(a for a,b in pts)/len(pts); cy=sum(b for a,b in pts)/len(pts)
    d.text((X(cx)-12,Y(cy)-5), p[2].split('-')[-1] if p[2][:3] in ('U8-','J6-') else p[2], fill=(40,40,40))
cur=None
for m in re.finditer(r'\(net "?([^"\n)]+)"?|\(wire \(path (\S+) (\d+) ([-\d ]+)\)|\(via "?[^"\s]+"? (-?\d+) (-?\d+)', open(S+'/'+run+'.ses').read()):
    if m[1] is not None: cur=m[1].strip()
    elif m[2]:
        if m[2]!=lname: continue
        v=list(map(int,m[4].split())); pts=[(X(v[i]/10000),Y(v[i+1]/10000)) for i in range(0,len(v),2)]
        d.line(pts, fill=(60,90,220) if cur and 'LVDS/Z' in cur else (90,170,90), width=max(2,int(int(m[3])/10000*sc)))
    else:
        x=int(m[5])/10000; y=int(m[6])/10000; r=0.225*sc
        col=(230,140,0) if cur in ('+3V3','GND','+1V8','+1V1') or 'VIO' in (cur or '') else ((60,90,220) if 'LVDS/Z' in (cur or '') else (150,80,180))
        d.ellipse((X(x)-r,Y(y)-r,X(x)+r,Y(y)+r), outline=col, width=3)
for l in open(S+'/'+run+'.log'):
    m=re.match(r'pair .*LVDS/(\S+) end (\S+) (\w+) mid \[([-\d.]+), ([-\d.e-]+)\].* P \S+ at \[([-\d.]+), ([-\d.]+)\] N \S+ at \[([-\d.]+), ([-\d.]+)\]',l)
    if m and m[3] in('port','fanned'):
        col=(255,0,0) if m[3]=='port' else (0,150,150)
        mx,my=float(m[4]),float(m[5])
        d.rectangle((X(mx)-7,Y(my)-7,X(mx)+7,Y(my)+7), outline=col, width=3)
        d.text((X(mx)+9,Y(my)-16), m[1]+(' port' if m[3]=='port' else ' fan'), fill=col)
        if m[3]=='port':
            for a,b in ((6,7),(8,9)):
                px,py=float(m[a]),float(m[b]); d.ellipse((X(px)-5,Y(py)-5,X(px)+5,Y(py)+5), fill=col)
im.save(out)
