import re,sys,math
def wires(f):
    cur=None
    for l in open(f):
        m=re.match(r'\s*\(net (?:"([^"]+)"|(\S+))',l)
        if m: cur=m.group(1) or m.group(2)
        m=re.search(r'\(path (\S+) (\S+) ([^)]*)\)',l)
        if m:
            v=list(map(float,m.group(3).split())); yield cur,m.group(1),float(m.group(2))/1e4,[(v[i]/1e4,-v[i+1]/1e4) for i in range(0,len(v),2)]
        m=re.search(r'\(via (\S+) (\S+) ([-\d.]+)',l)
        if m: yield cur,'via',m.group(1),[(float(m.group(2))/1e4,-float(m.group(3))/1e4)]
f,net,x,y,r=sys.argv[1],sys.argv[2],*map(float,sys.argv[3:6])
def sd(p,a,b):
    dx,dy=b[0]-a[0],b[1]-a[1]; l=dx*dx+dy*dy; t=0 if l==0 else max(0,min(1,((p[0]-a[0])*dx+(p[1]-a[1])*dy)/l)); return math.hypot(a[0]+t*dx-p[0],a[1]+t*dy-p[1])
for n,l,w,p in wires(f):
    if net not in('*',n): continue
    d=min([sd((x,y),a,b) for a,b in zip(p,p[1:])] or [math.hypot(p[0][0]-x,p[0][1]-y)])
    if d<r: print(n,l,w,len(p),[(round(a,4),round(b,4)) for a,b in (p if len(p)<7 else p[:3]+p[-3:])],'%.3f'%d)
