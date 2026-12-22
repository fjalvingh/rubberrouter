import json, re, collections, math
from shapely import wkt
from shapely.geometry import Point, LineString
SP='/tmp/claude-1000/-REPO/8c54e0cf-c42e-4a97-83ea-e9e5a029f8f6/scratchpad'
P=json.load(open(SP+'/eval/plan.json'))
pads={p['id']:p for p in P['pads']}
names={int(k):v for k,v in P['net_names'].items()}
plane=set(P['plane_nets']); routed=set(P['routed_nets'])
comp_of={}
for c in P['components']:
    for i in c['pads']: comp_of[i]=c['ref']
u1=[pads[i] for c in P['components'] if c['ref']=='U1' for i in c['pads']]
xs=sorted({round(p['c'][0],3) for p in u1}); ys=sorted({round(p['c'][1],3) for p in u1})
NX,NY=len(xs),len(ys)
def ij(p): return xs.index(round(p['c'][0],3)), ys.index(round(p['c'][1],3))
def ring(p):
    i,j=ij(p); return 1+min(i,NX-1-i,j,NY-1-j)
ball_at={ij(p):p for p in u1}
def read_ses(path):
    """net name -> wires [(layer, width mm, [(x,y)..])], vias [(x,y)]"""
    wires=collections.defaultdict(list); vias=collections.defaultdict(list); net=None
    for line in open(path):
        m=re.match(r'\s*\(net "?([^"\n]*?)"?\s*$',line)
        if m: net=m.group(1); continue
        m=re.match(r'\s*\(wire \(path (\S+) (\d+) ([-\d ]+)\)',line)
        if m:
            v=[int(x)/10000 for x in m.group(3).split()]
            wires[net].append((m.group(1),int(m.group(2))/10000,list(zip(v[0::2],v[1::2])))); continue
        m=re.match(r'\s*\(via "[^"]*" (-?\d+) (-?\d+)',line)
        if m: vias[net].append((int(m.group(1))/10000,int(m.group(2))/10000))
    return wires,vias
