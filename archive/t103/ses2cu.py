"""The copper of a pairs-only session as Score reads it: ses2cu.py SES NAMES OUT"""
import re,sys,math
ses,names,out=sys.argv[1:]; ID={l.split('\t')[1]:int(l.split('\t')[0]) for l in open(names).read().splitlines()}
LAY={'F.Cu':0,'In1.Cu':1,'In2.Cu':2,'B.Cu':3}; res=[]; net=None; seen=set()
s=open(ses).read(); s=s[s.index('(network_out'):]
for line in s.split('\n'):
    m=re.match(r'\s*\(net (?:"([^"]+)"|(\S+?))\s*$',line)
    if m: net=ID[m.group(1) or m.group(2)]; seen.add(net); continue
    m=re.search(r'\(via "?\S+?"? (-?[\d.]+) (-?[\d.]+)',line)
    if m: res.append(f"V {net} {float(m.group(1))/1e4} {float(m.group(2))/1e4}"); continue
    m=re.search(r'\((path|qarc) (\S+) (\d+)((?:\s+-?[\d.]+)+)',line)
    if not m: continue
    v=[float(x)/1e4 for x in m.group(4).split()]; p=[(v[i],v[i+1]) for i in range(0,len(v),2)]
    if m.group(1)=='qarc':
        a,b,c=p; r=math.dist(a,c); t0=math.atan2(a[1]-c[1],a[0]-c[0]); d=(math.atan2(b[1]-c[1],b[0]-c[0])-t0+math.pi)%(2*math.pi)-math.pi; k=max(1,int(abs(d)/0.2)+1)
        p=[a]+[(c[0]+r*math.cos(t0+d*i/k),c[1]+r*math.sin(t0+d*i/k)) for i in range(1,k)]+[b]
    for a,b in zip(p,p[1:]): res.append(f"L {LAY[m.group(2)]} {net} {int(m.group(3))/2e4} {a[0]} {a[1]} {b[0]} {b[1]}")
open(out,'w').write('\n'.join(res)+'\n'); print(out,len(seen),'nets',sum(r[0]=='V' for r in res),'vias',sum(r[0]=='L' for r in res),'pieces')
