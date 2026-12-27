# cross2.py: measures that see which way chips stand, on the routed placements:
#  rows: how often a net's straight line passes through a row of pads of a part it does not end on; own: through the row or body of its own part (leaves on the wrong side)
#  away: mm that lines run back over the part they leave (the way out of a pad against the way to the other end)
import os,sys,re
import numpy as np
exec(open('cross.py').read().split('res={')[0])
def look2(f):
    b=pcbnew.LoadBoard(f); nets={}; parts={}; 
    for k,fp in enumerate(b.GetFootprints()):
        P=[(p.GetPosition().x/1e6,p.GetPosition().y/1e6,p.GetNetname()) for p in fp.Pads() if p.GetNumber()]
        if len(P)>=5: parts[k]=P
        for x,y,n in P:
            if n: nets.setdefault(n,[]).append((x,y,k))
    S=[]
    for n,l in sorted(nets.items()):
        if len(l)<2 or GROUND.match(n.upper()) or (len(l)>=5 and SUP.match(n.upper())): continue
        A=np.array(l); own={(x,y):k for x,y,k in l}
        for a,c in tree(A[:,:2].astype(float)): S.append((a[0],a[1],c[0],c[1],own[tuple(a)],own[tuple(c)]))
    rows=own_=0; away=0.0
    for k,P in parts.items():
        xs=[p[0] for p in P]; ys=[p[1] for p in P]; x0,x1,y0,y1=min(xs),max(xs),min(ys),max(ys)
        if not str(b.GetFootprints()[k].GetReference()).startswith(('U','RN')): continue
        # the two long rows
        cx=sorted(set(round(x,1) for x in xs)); cy=sorted(set(round(y,1) for y in ys)); flat=len(cy)<len(cx)
        for s in S:
            a,c=s[:2],s[2:4]; mine=k in s[4:]
            for r in ((y0,y1) if flat else (x0,x1)):
                i=1 if flat else 0; u,v=a[i]-r,c[i]-r
                if u*v<-1e-6:
                    t=u/(u-v); w=a[1-i]+t*(c[1-i]-a[1-i]); lo,hi=((x0,x1) if flat else (y0,y1))
                    if lo<=w<=hi:
                        if mine: own_+=1
                        else: rows+=1
            if mine:
                for (p,q,kk) in ((a,c,s[4]),(c,a,s[5])):
                    if kk==k:
                        i=1 if flat else 0; m=((y0+y1) if flat else (x0+x1))/2; out=1 if p[i]>m else -1
                        away+=max(0.0,-out*(q[i]-p[i]))
    return rows,own_,away
res={tuple(l.split(';')[0].split()):re.search(r'(\d+) open',l)[1]+' open '+re.search(r'(\d+) vias',l)[1]+' vias' for l in open('../../archive/place-align/results.txt') if ' open in' in l}
D={('0.6','0'):'BR',('0.6','3'):'BR',('0.6','4'):'BR',('0.6','1'):'BL',('0.6','2'):'BL',('1','0'):'BL'}
for (n,v,s),o in sorted(res.items(),key=lambda t:(t[0][0],D.get(t[0][1:],'')  )):
    f=f'r4/{v}-{s}/{n}/placed/{n}.kicad_pcb'
    if n.startswith('km11g') and os.path.exists(f):
        r=look2(f); print(f'{n:12} {v:>4} {s} {D.get((v,s),"free") if n.endswith("small") else "":5}{o:18} rows passed {r[0]:4}  own {r[1]:4}  back over the part {r[2]:6.0f} mm',flush=True)
os._exit(0)
