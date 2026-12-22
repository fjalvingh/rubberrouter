#!/usr/bin/env python3
# usage: exits.py session.ses [ring ...]   How the signal balls of U1's given rings (default 2) leave the array:
# along a trace on the ball's layer past the outer row, by a via inside the array, or not at all.
import re, sys, collections, math
L='A B C D E F G H J K L M N P R T U V W Y AA AB'.split()
X0, Y0 = 139.5, 137.5          # ball A1 (KiCad mm, y down); pitch 1.0
planes={'+1V0','+3V3','+5V','/power/EXT_IN','BUS_5V','GND','MGTAVTT'}
def pos(b):
    m=re.match(r'([A-Z]+)(\d+)$', b); return (X0+int(m.group(2))-1, Y0+L.index(m.group(1)))
def ring(b):
    m=re.match(r'([A-Z]+)(\d+)$', b); r=L.index(m.group(1))+1; c=int(m.group(2)); return min(r,c,23-r,23-c)
import os
root=os.path.dirname(os.path.abspath(__file__))+'/../../../'
dsn=open(root+'boards-large/omnibone-mainboard.dsn').read()
ballnet={}
for m in re.finditer(r'\(net\s+("[^"]+"|\S+)\s*\(pins([^)]*)\)', dsn):
    n=m.group(1).strip('"')
    for p in m.group(2).split():
        p=p.strip('"')
        if p.startswith('U1-'): ballnet[p[3:]]=n
ses=open(sys.argv[1]).read()
res=float(re.search(r'\(resolution\s+\w+\s+(\d+)\)', ses).group(1)); unit=re.search(r'\(resolution\s+(\w+)', ses).group(1)
k={'um':1000.0,'mm':1.0,'mil':1/0.0254}[unit]*res
wires=collections.defaultdict(list); vias=collections.defaultdict(list)
for m in re.finditer(r'\(net\s+("[^"]+"|\S+)(.*?)\n\s*\)\s*(?=\(net|\)\s*\)\s*\)\s*$)', ses, re.S):
    n=m.group(1).strip('"'); body=m.group(2)
    for w in re.finditer(r'\(path\s+(\S+)\s+(\S+)\s+([-\d.\s]+)\)', body):
        v=[float(t) for t in w.group(3).split()]
        wires[n].append((w.group(1), float(w.group(2))/k, [(v[i]/k, -v[i+1]/k) for i in range(0,len(v),2)]))
    for w in re.finditer(r'\(via\s+("[^"]+"|\S+)\s+([-\d.]+)\s+([-\d.]+)', body):
        vias[n].append((float(w.group(2))/k, -float(w.group(3))/k))
rings=[int(a) for a in sys.argv[2:]] or [2]
inside=lambda p: X0-0.5 < p[0] < X0+21.5 and Y0-0.5 < p[1] < Y0+21.5
tot=collections.Counter(); rows=[]
for b,n in sorted(ballnet.items()):
    if n in planes or n.startswith('unconnected') or ring(b) not in rings: continue
    p=pos(b)
    # walk F.Cu copper of the net from the ball
    segs=[(a,c) for (ly,w,pts) in wires[n] if ly=='F.Cu' for a,c in zip(pts,pts[1:])]
    seen={p}; front=[p]; how='none' if not any(math.dist(p,e)<0.02 for s in segs for e in s) else 'stub'
    out=False; via=None
    while front:
        q=front.pop()
        if not inside(q): out=True
        for v in vias[n]:
            if math.dist(q,v)<0.03 and inside(v): via=v
        for a,c in segs:
            for u,t in ((a,c),(c,a)):
                if math.dist(q,u)<0.02 and t not in seen: seen.add(t); front.append(t)
    how = 'trace out' if out else ('via inside' if via else how)
    tot[how]+=1; rows.append((b,n,how))
print(dict(tot))
for h in ('none','stub'):
    print(h, [b for b,n,x in rows if x==h])
