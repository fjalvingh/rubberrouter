from common import *
from shapely.strtree import STRtree
import sys
R='REPO/build/mainboard-runs/'
def analyse(tag):
    wires,vias=read_ses(tag if tag.endswith('.ses') else R+tag+'/mainboard.ses')
    x0,x1,y0,y1=xs[0]-1.5,xs[-1]+1.5,ys[0]-1.5,ys[-1]+1.5
    segs=[];meta=[]
    for net,ws in wires.items():
        for layer,w,pts in ws:
            if layer!='F.Cu': continue
            ls=LineString(pts)
            b=ls.bounds
            if b[2]<x0 or b[0]>x1 or b[3]<y0 or b[1]>y1: continue
            segs.append(ls); meta.append((net,w))
    tree=STRtree(segs)
    # channels between adjacent balls, by ring of the outer... channel ring = min ring of its two balls
    cnt=collections.Counter(); tot=collections.Counter(); widths=collections.Counter()
    for (i,j),p in ball_at.items():
        for di,dj in ((1,0),(0,1)):
            q=ball_at.get((i+di,j+dj))
            if not q: continue
            r1,r2=ring(p),ring(q)
            if r1!=r2: continue   # channel between two balls of the same ring = radial channel
            ch=LineString([p['c'],q['c']])
            hits=[k for k in tree.query(ch) if segs[k].intersects(ch) and meta[k][0] not in (names.get(p['net']),names.get(q['net']))]
            tot[r1]+=1; cnt[(r1,len(hits))]+=1
            for k in hits: widths[round(meta[k][1],3)]+=1
    print(tag,'radial channels on F.Cu by ring: (ring, traces through): count')
    for r in range(1,6):
        print('  ring',r,'channels',tot[r],{n:cnt[(r,n)] for n in range(0,4) if cnt[(r,n)]})
    print('  widths of traces through channels',dict(widths))
    # how each signal ball is reached: any F.Cu wire end at the ball centre / via nearby
    res=collections.Counter()
    allv=[v for vs in vias.values() for v in vs]
    for p in u1:
        if p['net'] in plane or p['net'] not in routed: continue
        nm=names[p['net']]; c=p['c']; got=False; lay=set()
        for layer,w,pts in wires.get(nm,[]):
            for e in (pts[0],pts[-1]):
                if math.hypot(e[0]-c[0],e[1]-c[1])<0.26: got=True; lay.add(layer)
        res[(min(ring(p),4),'wire at ball' if got else 'NO wire at ball')]+=1
    for k in sorted(res): print('  ',k,res[k])
    return wires,vias
if __name__=='__main__':
    for t in sys.argv[1:]: analyse(t)
