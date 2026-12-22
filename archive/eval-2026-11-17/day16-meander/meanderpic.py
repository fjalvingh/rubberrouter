#!/usr/bin/env python3
"""meanderpic.py SES PAIR OUT.svg [W_MM H_MM [CX CY]] (CX CY: the centre, mm as in the SES, y up; else found): the meander of pair PAIR (its nets PAIR_P and PAIR_N, the name as
in the SES without _P/_N) drawn as an SVG: P in red, N in amber, the other nets' traces on that layer in grey,
a 1 mm bar. The window (W x H mm, 4 x 3 by default) is centred where a trace of the pair turns most in 2 mm."""
import re,sys,math
ses,pair,out=sys.argv[1:4]; W=float(sys.argv[4]) if len(sys.argv)>4 else 4.0; H=float(sys.argv[5]) if len(sys.argv)>5 else 3.0
txt=open(ses).read(); res=float(re.search(r'\(resolution um (\d+)\)',txt).group(1))
def nets(t):
    for m in re.finditer(r'\(net "([^"]+)"',t):
        i=m.end(); d=1
        while d: d+=(t[i]=='(')-(t[i]==')'); i+=1
        yield m.group(1),t[m.end():i]
wires=[]
for name,body in nets(txt):
    for wm in re.finditer(r'\(path\s+(\S+)\s+(\d+)\s+([-\d\s]+)\)',body):
        v=list(map(int,wm.group(3).split()))
        wires.append((name,wm.group(1),int(wm.group(2))/res/1000,[(v[k]/res/1000,-v[k+1]/res/1000) for k in range(0,len(v),2)]))
P,N=pair+'_P',pair+'_N'
best=(0,None,None)
for name,layer,w,pts in wires:
    if name not in (P,N) or len(pts)<3: continue
    acc=[0.0]; turn=[0.0]
    for i in range(1,len(pts)):
        acc.append(acc[-1]+math.dist(pts[i-1],pts[i]))
        if i>=2:
            a1=math.atan2(pts[i-1][1]-pts[i-2][1],pts[i-1][0]-pts[i-2][0]); a2=math.atan2(pts[i][1]-pts[i-1][1],pts[i][0]-pts[i-1][0])
            d=abs((a2-a1+math.pi)%(2*math.pi)-math.pi); turn.append(turn[-1]+d)
        else: turn.append(0.0)
    j=0
    for i in range(len(pts)):
        while acc[i]-acc[j]>2.0: j+=1
        if turn[i]-turn[j]>best[0]: best=(turn[i]-turn[j],layer,pts[(i+j)//2])
if best[1] is None: sys.exit('no wire of '+pair)
tot,layer,c=best
if len(sys.argv)>7: c=(float(sys.argv[6]),-float(sys.argv[7]))
x0,y0=c[0]-W/2,c[1]-H/2; S=200.0  # px a mm
def P2(p): return f"{(p[0]-x0)*S:.1f},{(p[1]-y0)*S:.1f}"
o=[f'<svg xmlns="http://www.w3.org/2000/svg" width="{W*S/2:.0f}" height="{H*S/2:.0f}" viewBox="0 0 {W*S:.0f} {H*S:.0f}"><rect width="100%" height="100%" fill="#101010"/>']
for name,l,w,pts in sorted(wires,key=lambda x:x[0] in (P,N)):
    if l!=layer: continue
    if not any(x0-1<=x<=x0+W+1 and y0-1<=y<=y0+H+1 for x,y in pts): continue
    col={'P':'#d23c3c','N':'#e0a030'}.get(name[-1],'#6a6a6a') if name in (P,N) else '#6a6a6a'
    o.append(f'<polyline points="{" ".join(P2(p) for p in pts)}" fill="none" stroke="{col}" stroke-opacity="0.9" stroke-width="{w*S:.1f}" stroke-linecap="round" stroke-linejoin="round"/>')
bx,by=W*S-40-S,H*S-30
o.append(f'<line x1="{bx:.0f}" y1="{by:.0f}" x2="{bx+S:.0f}" y2="{by:.0f}" stroke="#e8e8e8" stroke-width="5"/><text x="{bx+S/2:.0f}" y="{by-12:.0f}" fill="#e8e8e8" font-family="sans-serif" font-size="26" text-anchor="middle">1 mm</text></svg>')
open(out,'w').write('\n'.join(o)+'\n')
print(f"{pair} on {layer}: turning {tot/math.pi:.1f} half-turns in 2 mm at ({c[0]:.3f}, {-c[1]:.3f})")
