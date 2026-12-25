import pcbnew,math,os,sys,collections
D='boards/rp2350-pico2-bb48.kicad_pcb'; P='runs/place-8/rp2350-pico2-bb48/placed/rp2350-pico2-bb48.kicad_pcb'
mm=pcbnew.ToMM
bd=pcbnew.LoadBoard(D); bp=pcbnew.LoadBoard(P)
d={x.GetReference():x for x in bd.GetFootprints()}; p={x.GetReference():x for x in bp.GetFootprints()}
e=bd.GetBoardEdgesBoundingBox(); print('board %.1f %.1f %.1f %.1f'%(mm(e.GetLeft()),mm(e.GetTop()),mm(e.GetRight()),mm(e.GetBottom())))
def at(f): q=f.GetPosition(); return mm(q.x),mm(q.y)
for r in sorted(d):
    a,b=at(d[r]),at(p[r]); m=math.dist(a,b); n=d[r].GetPadCount()
    if n>=5 or m<1e-3: print(r,d[r].GetValue()[:16],'pads',n,'BF'[not d[r].IsFlipped()],'%.1f %.1f %.0f'%(*a,d[r].GetOrientationDegrees()),'-> %.1f %.1f %.0f'%(*b,p[r].GetOrientationDegrees()) if m>1e-3 else 'stays')
def near(fs):
    u=fs['U3']; box=u.GetCourtyard(pcbnew.F_CrtYd).BBox() if not u.IsFlipped() else u.GetCourtyard(pcbnew.B_CrtYd).BBox()
    out=[]
    for r,f in fs.items():
        if r=='U3' or f.GetPadCount()==0: continue
        dd=1e9
        for q in f.Pads():
            x,y=mm(q.GetPosition().x),mm(q.GetPosition().y)
            dx=max(mm(box.GetLeft())-x,x-mm(box.GetRight()),0); dy=max(mm(box.GetTop())-y,y-mm(box.GetBottom()),0)
            dd=min(dd,math.hypot(dx,dy))
        if dd<4: out.append((round(dd,1),r,'BF'[not f.IsFlipped()],f.GetPadCount()))
    return sorted(out)
for n,fs in (('designer',d),('placed',p)): print(n,len(near(fs)),near(fs))
# airwires of U3's nets: MST-less: each U3 signal pad to nearest other pad of its net; crossings of these straight lines
def lines(b,fs):
    pw={'GND','+3.3V','/+1V1','VSYS'}; pads=collections.defaultdict(list)
    for f in fs.values():
        for q in f.Pads():
            if q.GetNetname() and q.GetNetname() not in pw: pads[q.GetNetname()].append((f.GetReference(),mm(q.GetPosition().x),mm(q.GetPosition().y)))
    L=[]
    for n,l in pads.items():
        rest=l[1:]; t=[l[0]]
        while rest:
            a,c=min(((x,y) for x in t for y in rest),key=lambda z:math.dist(z[0][1:],z[1][1:])); L.append((n,a,c)); t.append(c); rest.remove(c)
    return L
def cross(L):
    o=lambda a,b,c:(b[0]-a[0])*(c[1]-a[1])-(b[1]-a[1])*(c[0]-a[0]); k=0;byu=0
    for i in range(len(L)):
        for j in range(i):
            if L[i][0]==L[j][0]: continue
            a,b,c,e=L[i][1][1:],L[i][2][1:],L[j][1][1:],L[j][2][1:]
            if o(a,b,c)*o(a,b,e)<0 and o(c,e,a)*o(c,e,b)<0: k+=1; byu+= any('U3' in (z[1][0],z[2][0]) for z in (L[i],L[j]))
    return k,byu
for n,b,fs in (('designer',bd,d),('placed',bp,p)):
    L=lines(b,fs); print(n,'airwires',len(L),'%.0f mm'%sum(math.dist(x[1][1:],x[2][1:]) for x in L),'crossings (all, with a U3 line)',cross(L))
sys.stdout.flush(); os._exit(0)
