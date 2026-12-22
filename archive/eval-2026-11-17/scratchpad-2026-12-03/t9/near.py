import json,math,itertools,sys
j=json.load(open(sys.argv[1])); ask=float(sys.argv[2])
net=dict(j['wire_net']); lay=dict(j['wire_layer']); lines=dict((w,p) for w,p in j['lines'])
def pd(p,a,b):
    ax,ay=a;bx,by=b;px,py=p;dx=bx-ax;dy=by-ay;L=dx*dx+dy*dy
    t=0 if L==0 else max(0,min(1,((px-ax)*dx+(py-ay)*dy)/L)); return math.hypot(px-ax-t*dx,py-ay-t*dy)
def segd(a,b,c,d):
    return min((pd(a,c,d),a),(pd(b,c,d),b),(pd(c,a,b),c),(pd(d,a,b),d))
for w,p in lines.items():
    L=sum(math.hypot(p[i+1][0]-p[i][0],p[i+1][1]-p[i][1]) for i in range(len(p)-1)); D=math.hypot(p[-1][0]-p[0][0],p[-1][1]-p[0][1])
    print(f'wire {w} net {net[w]} layer {lay[w]} len {L:.2f} (straight {D:.2f}) ({p[0][0]:.2f}, {p[0][1]:.2f}) -> ({p[-1][0]:.2f}, {p[-1][1]:.2f}) pts {len(p)}')
for (w1,p1),(w2,p2) in itertools.combinations(lines.items(),2):
    if net[w1]==net[w2] or lay[w1]!=lay[w2]: continue
    best=(9e9,None)
    for i in range(len(p1)-1):
        for k in range(len(p2)-1):
            r=segd(p1[i],p1[i+1],p2[k],p2[k+1])
            if r[0]<best[0]: best=r
    if best[0]<ask: print(f'TOO CLOSE: wires {w1} (net {net[w1]}) and {w2} (net {net[w2]}): centres {best[0]:.4f} apart at ({best[1][0]:.3f}, {best[1][1]:.3f})')
