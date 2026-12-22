import re,math,sys
from PIL import Image,ImageDraw
ORIG='/home/USER/git/routing/examples/glasgow/hardware/boards/glasgow/revD1/glasgow.kicad_pcb'
pcb=open(ORIG).read()
def fp(ref):
    i=pcb.find(f'(property "Reference" "{ref}"'); s=pcb.rfind('(footprint ',0,i); e=pcb.find('\n\t(footprint ',s+10)
    return pcb[s:e if e>0 else len(pcb)]
def pads(ref):
    f=fp(ref); at=re.search(r'\(at ([-\d.]+) ([-\d.]+)\s*([-\d.]*)\)',f); X,Y=float(at.group(1)),float(at.group(2)); R=float(at.group(3) or 0)
    out=[]
    for m in re.finditer(r'\(pad "([^"]*)" (\w+) (\w+)\s*\(at ([-\d.]+) ([-\d.]+)[^)]*\)\s*\(size ([-\d.]+) ([-\d.]+)\)(.*?)\n\t\t\)',f,re.S):
        dx,dy=float(m.group(4)),float(m.group(5)); a=math.radians(-R)
        x=X+dx*math.cos(a)-dy*math.sin(a); y=Y+dx*math.sin(a)+dy*math.cos(a)
        w,h=float(m.group(6)),float(m.group(7)); n=re.search(r'\(net "([^"]*)"\)',m.group(8))
        lay='F.Cu' if '"F.Cu"' in m.group(8) or '*.Cu' in m.group(8) else 'B.Cu'
        out.append((m.group(1),x,y,w,h,(R+0)%180,n.group(1) if n else '',lay))
    return out,(X,Y,R)
X0,Y0,X1,Y1=[float(v) for v in sys.argv[1:5]]; S=float(sys.argv[5]); OUT=sys.argv[6]; runs=sys.argv[7:]
COL={'F.Cu':(220,0,0),'In2.Cu':(230,140,0),'In3.Cu':(0,150,0),'B.Cu':(0,0,220)}
PALE={'F.Cu':(255,190,190),'In2.Cu':(250,215,160),'In3.Cu':(170,220,170),'B.Cu':(190,190,255)}
ispair=lambda n: bool(re.search(r'(/Z\d+|A\d|USB|Vin)[_+-]?[PN+-]?$',n)) and bool(re.search(r'(_P|_N|\+|-)$',n))
def base():
    im=Image.new('RGB',(int((X1-X0)*S),int((Y1-Y0)*S)),'white'); return im,ImageDraw.Draw(im)
P=lambda x,y:((x-X0)*S,(y-Y0)*S)
def drawpads(d,refs):
    for ref in refs:
        ps,_=pads(ref)
        for name,x,y,w,h,r,n,lay in ps:
            if r%180==90: w,h=h,w
            col=(60,60,60) if not re.search(r'/Z\d+_[PN]$',n) else (150,0,150)
            d.rectangle([P(x-w/2,y-h/2),P(x+w/2,y+h/2)],outline=col,width=1)
            if ref=='J6' and name in ('30','31','MP','1','27','28','9','10'): d.text(P(x+w/2+0.05,y),name,fill='black')
panels=[]
# the designers
im,d=base()
for m in re.finditer(r'\(segment\s*\(start ([-\d.]+) ([-\d.]+)\)\s*\(end ([-\d.]+) ([-\d.]+)\)\s*\(width ([-\d.]+)\)\s*\(layer "([^"]+)"\)\s*\(net "([^"]*)"\)',pcb):
    x1,y1,x2,y2,w=map(float,m.group(1,2,3,4,5)); lay=m.group(6); n=m.group(7)
    if max(x1,x2)<X0 or min(x1,x2)>X1 or max(y1,y2)<Y0 or min(y1,y2)>Y1: continue
    pr=bool(re.search(r'/Z\d+_[PN]$',n))
    d.line([P(x1,y1),P(x2,y2)],fill=(COL if pr else PALE).get(lay,(120,120,120)),width=max(1,int(w*S)))
for m in re.finditer(r'\(via\s*\(at ([-\d.]+) ([-\d.]+)\)\s*\(size ([-\d.]+)\).*?\(net "([^"]*)"\)',pcb,re.S):
    x,y,sz=map(float,m.group(1,2,3))
    if X0<=x<=X1 and Y0<=y<=Y1:
        pr=bool(re.search(r'/Z\d+_[PN]$',m.group(4))); r=sz/2*S; xx,yy=P(x,y); d.ellipse([xx-r,yy-r,xx+r,yy+r],fill=(0,120,0) if pr else (160,210,160))
drawpads(d,['J6','U8']); d.text((5,5),'designers',fill='black'); panels.append(im)
for r in runs:
    im,d=base(); t=open(r).read()
    for m in re.finditer(r'\(net "([^"]+)"\n',t):
        n=m.group(1); end=t.find('(net "',m.end()); blk=t[m.end(): end if end>0 else len(t)]
        pr=bool(re.search(r'/Z\d+_[PN]$',n))
        for w in re.finditer(r'\(path (\S+) (\d+)([-\d\s]+)\)',blk):
            lay=w.group(1); wd=int(w.group(2))/10000; c=list(map(int,w.group(3).split()))
            pts=[P(c[k]/10000,-c[k+1]/10000) for k in range(0,len(c)-1,2)]
            d.line(pts,fill=(COL if pr else PALE).get(lay,(120,120,120)),width=max(1,int(wd*S)))
        for v in re.finditer(r'\(via "([^"]+)" (-?\d+) (-?\d+)\)',blk):
            xx,yy=P(int(v.group(2))/10000,-int(v.group(3))/10000); rr=0.15*S
            d.ellipse([xx-rr,yy-rr,xx+rr,yy+rr],fill=(0,120,0) if pr else (160,210,160))
    drawpads(d,['J6','U8']); d.text((5,5),r.split('/')[-1],fill='black'); panels.append(im)
W=sum(p.width for p in panels)+10*(len(panels)-1); out=Image.new('RGB',(W,panels[0].height),'white'); x=0
for p in panels: out.paste(p,(x,0)); x+=p.width+10
out.save(OUT); print(out.size, pads('J6')[1], pads('U8')[1])
