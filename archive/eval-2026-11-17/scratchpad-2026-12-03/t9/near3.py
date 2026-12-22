# near3.py SES CLEARANCE: every trace of a session (net, layer, width, points) and the pairs of two nets drawn
# nearer than CLEARANCE between their copper.
import math,itertools,sys,re
t=open(sys.argv[1]).read(); clr=float(sys.argv[2])
m=re.search(r'\(resolution (\w+) (\d+)\)',t); unit={'um':1000.0,'mm':1.0,'mil':39.37}[m.group(1)]*float(m.group(2))
paths=[]
chunks=re.split(r'\(net\s+',t)[1:]
for c in chunks:
    name=re.match(r'("[^"]*"|\S+)',c).group(1).strip('"')
    for pm in re.finditer(r'\(path\s+(\S+)\s+([\d.]+)((?:\s+-?[\d.]+)+)\s*\)',c):
        xy=[float(v)/unit for v in pm.group(3).split()]
        pts=list(zip(xy[0::2],xy[1::2])); paths.append((name,pm.group(1),float(pm.group(2))/unit,pts))
def pd(p,a,b):
    ax,ay=a;bx,by=b;px,py=p;dx=bx-ax;dy=by-ay;L=dx*dx+dy*dy
    u=0 if L==0 else max(0,min(1,((px-ax)*dx+(py-ay)*dy)/L)); return math.hypot(px-ax-u*dx,py-ay-u*dy)
def segd(a,b,c,d): return min((pd(a,c,d),a),(pd(b,c,d),b),(pd(c,a,b),c),(pd(d,a,b),d))
print(len(paths),'paths; widths by net:',{n:sorted({round(w,3) for nn,l,w,p in paths if nn==n}) for n in sorted({x[0] for x in paths})})
seen=[]
for (n1,l1,w1,p1),(n2,l2,w2,p2) in itertools.combinations(paths,2):
    if n1==n2 or l1!=l2: continue
    best=(9e9,None)
    for i in range(len(p1)-1):
        for k in range(len(p2)-1):
            r=segd(p1[i],p1[i+1],p2[k],p2[k+1])
            if r[0]<best[0]: best=r
    gap=best[0]-(w1+w2)/2
    if gap<clr-0.0005: seen.append((gap,n1,w1,n2,w2,best[1]))
for gap,n1,w1,n2,w2,at in sorted(seen):
    print(f'TOO CLOSE: {n1} ({w1:.3f} wide) and {n2} ({w2:.3f} wide): {gap:.4f} between their copper where {clr} is asked, at ({at[0]:.3f}, {at[1]:.3f})')
