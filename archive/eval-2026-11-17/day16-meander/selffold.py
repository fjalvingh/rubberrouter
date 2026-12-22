#!/usr/bin/env python3
"""selffold.py SES [NET-SUBSTRING...]: wires of a net that come back onto themselves (two points of one wire
closer than the trace's width plus GAP while far apart along it). Prints one line per fold found."""
import re,sys,math
from shapely.geometry import LineString
txt=open(sys.argv[1]).read(); want=sys.argv[2:]
res=float(re.search(r'\(resolution um (\d+)\)',txt).group(1))
def nets(t):
    for m in re.finditer(r'\(net "([^"]+)"',t):
        name=m.group(1); i=m.end(); depth=1
        while depth: 
            c=t[i]; depth+= (c=='(') - (c==')'); i+=1
        yield name,t[m.end():i]
n_w=0; bad=0
for name,body in nets(txt):
    if want and not any(w in name for w in want): continue
    for wm in re.finditer(r'\(path\s+(\S+)\s+(\d+)\s+([-\d\s]+)\)',body):
        layer=wm.group(1); w=int(wm.group(2))/res/1000; v=list(map(int,wm.group(3).split()))
        pts=[(v[k]/res/1000,v[k+1]/res/1000) for k in range(0,len(v),2)]
        n_w+=1
        if len(pts)<3: continue
        acc=[0.0]
        for a,b in zip(pts,pts[1:]): acc.append(acc[-1]+math.dist(a,b))
        segs=[LineString([a,b]) for a,b in zip(pts,pts[1:])]
        for i in range(len(segs)):
            for j in range(i+2,len(segs)):
                along=acc[j]-acc[i+1]
                if along < math.pi*w*1.5: continue   # a bend's own pieces
                d=segs[i].distance(segs[j])
                if d < w: 
                    bad+=1; print(f"{name} {layer} w {w:.3f}: pieces {i} and {j} {d:.3f} mm apart, {along:.2f} mm apart along the wire, at {pts[i+1]}"); break
print(f"{n_w} wires checked, {bad} folds", file=sys.stderr)
