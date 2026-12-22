import json,math,itertools,sys,re
j=json.load(open(sys.argv[1])); ses=open(sys.argv[2]).read(); clr=float(sys.argv[3])
net=dict(j['wire_net']); lay=dict(j['wire_layer']); lines=dict((w,p) for w,p in j['lines'])
# widths from the session: (net NAME (wire (path LAYER WIDTH x y ...
netw={}
for m in re.finditer(r'\(net "?([^\s")]+)"?\s*((?:\s*\(wire\s*\(path [^)]*\)\s*(?:\(type \w+\))?\s*\))+)',ses):
    for pm in re.finditer(r'\(path (\S+) (\d+(?:\.\d+)?) ([-\d. \n]+)\)',m.group(2)):
        xy=[float(v) for v in pm.group(3).split()]; netw.setdefault(m.group(1),[]).append((float(pm.group(2))/10000.0,xy[0]/10000.0,xy[1]/10000.0))
def width(p):
    best=None
    for name,ws in netw.items():
        for w,x,y in ws:
            d=min(math.hypot(x-p[0][0],y-p[0][1]),math.hypot(x-p[-1][0],y-p[-1][1]))
            if best is None or d<best[0]: best=(d,w,name)
    return best
W={w:width(p) for w,p in lines.items()}
def pd(p,a,b):
    ax,ay=a;bx,by=b;px,py=p;dx=bx-ax;dy=by-ay;L=dx*dx+dy*dy
    t=0 if L==0 else max(0,min(1,((px-ax)*dx+(py-ay)*dy)/L)); return math.hypot(px-ax-t*dx,py-ay-t*dy)
def segd(a,b,c,d): return min((pd(a,c,d),a),(pd(b,c,d),b),(pd(c,a,b),c),(pd(d,a,b),d))
for w,p in lines.items():
    L=sum(math.hypot(p[i+1][0]-p[i][0],p[i+1][1]-p[i][1]) for i in range(len(p)-1)); D=math.hypot(p[-1][0]-p[0][0],p[-1][1]-p[0][1])
    print(f'wire {w} {W[w][2]} width {W[w][1]:.3f} layer {lay[w]} len {L:.2f} (straight {D:.2f}) ({p[0][0]:.2f}, {p[0][1]:.2f}) -> ({p[-1][0]:.2f}, {p[-1][1]:.2f}) pts {len(p)}')
for (w1,p1),(w2,p2) in itertools.combinations(lines.items(),2):
    if net[w1]==net[w2] or lay[w1]!=lay[w2]: continue
    best=(9e9,None)
    for i in range(len(p1)-1):
        for k in range(len(p2)-1):
            r=segd(p1[i],p1[i+1],p2[k],p2[k+1])
            if r[0]<best[0]: best=r
    ask=clr+(W[w1][1]+W[w2][1])/2
    if best[0]<ask-0.0005: print(f'TOO CLOSE: wires {w1} ({W[w1][2]}) and {w2} ({W[w2][2]}): centres {best[0]:.4f} apart where {ask:.4f} is asked, short by {ask-best[0]:.4f}, at ({best[1][0]:.3f}, {best[1][1]:.3f})')
