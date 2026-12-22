from common import *
from shapely.strtree import STRtree
from shapely.ops import unary_union
import numpy as np, shapely
L=json.load(open('left2.json'))
shape={i:wkt.loads(p['wkt']) for i,p in pads.items()}
ids=list(shape); geoms=[shape[i] for i in ids]; tree=STRtree(geoms)
obs=[(wkt.loads(o['wkt']),o) for o in P['obstacles']]; otree=STRtree([g for g,_ in obs])
pours=collections.defaultdict(list)
for q in P['pours']: pours[q['net']].append((q['layer'],wkt.loads(q['wkt'])))
r=P['via_diameter']/2; cl=P['clearance']
outline=wkt.loads(P['outline']).buffer(-(0.31+r))
def nearest_via_spot(i,reach=4.0,step=0.1):
    p=pads[i]; g=shape[i]; ls=set(p['layers'] or range(4))
    inner=[gg.buffer(-r) for l,gg in pours[p['net']] if l not in ls]
    if not inner: return None,None
    inner=unary_union(inner)
    box=g.buffer(reach+r)
    foreign=[geoms[k] for k in tree.query(box) if pads[ids[k]]['net']!=p['net']]
    foreign+=[obs[k][0] for k in otree.query(box) if obs[k][1]['net']!=p['net']]
    block=unary_union([f.buffer(cl+r) for f in foreign]) if foreign else None
    own=[geoms[k] for k in tree.query(box) if pads[ids[k]]['net']==p['net'] and ids[k]!=i]
    x0,y0,x1,y1=box.bounds
    X,Y=np.meshgrid(np.arange(x0,x1,step),np.arange(y0,y1,step))
    pts=shapely.points(X.ravel(),Y.ravel())
    ok=shapely.contains(inner,pts)&shapely.contains(outline,pts)
    if block is not None: ok&=~shapely.intersects(block,pts)
    d=shapely.distance(g,pts)-r
    ok&=(d>=0.05)&(d<=reach)
    if not ok.any(): return None,len(own)
    return float(d[ok].min()),len(own)
for tag in ('struct','squeezed'):
    h=collections.Counter(); ex=collections.defaultdict(list)
    for i in L[tag]:
        d,own=nearest_via_spot(i)
        k='no via spot within 4 mm' if d is None else 'via spot within 0.5 mm' if d<=0.5 else 'via spot 0.5-2 mm' if d<=2 else 'via spot 2-4 mm'
        h[k]+=1; ex[k].append(pads[i]['name'])
    print(tag,len(L[tag]))
    for k in sorted(h): print('  ',k,h[k],'e.g.',sorted(ex[k])[:8])
