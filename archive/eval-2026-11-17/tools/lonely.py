from common import *
from shapely.ops import unary_union
F=json.load(open('fanout-empty.json'))
D=json.load(open('REPO/build/mainboard-runs/depth2/mainboard.json'))
pours=collections.defaultdict(list)
for q in P['pours']: pours[q['net']].append((q['layer'],wkt.loads(q['wkt'])))
print('pours:',[(names[n],[(l,round(g.area)) for l,g in v]) for n,v in pours.items()])
r=P['via_diameter']/2
shape={i:wkt.loads(p['wkt']) for i,p in pads.items()}
def cause(i):
    p=pads[i]; g=shape[i]; ls=set(p['layers'] or range(4))
    other=[gg for l,gg in pours[p['net']] if l not in ls]
    if not other: return 'no plane of its net on another layer'
    near=[gg for gg in other if gg.buffer(-r).distance(g)<=2.0+r]
    if not near: return 'its plane is more than 2 mm away'
    return 'plane within reach, no room for via or stub'
struct=set(F['2']['left'])
c=collections.Counter(); byc=collections.defaultdict(list)
for i in struct:
    k=cause(i); c[(k,names[pads[i]['net']])]+=1; byc[k].append(pads[i]['name'])
print('STRUCTURAL (empty board, depth 2):',len(struct))
for k in sorted(c): print('  ',k,c[k])
for k,v in byc.items():
    refs=collections.Counter(re.match(r'[A-Za-z]+',n.split('-')[0]).group(0) for n in v)
    print('  ',k,'by part kind',dict(refs.most_common(8)),'e.g.',sorted(v)[:10])
# the routed run: which lonely pads got a fanout trace
lonely=set(P['depths']['2']['lonely'])
nfan=len(D['lines'])-D['stats']['wires']-266
fan=D['lines'][-nfan:]
wnet=dict(D['wire_net']); wlay=dict(D['wire_layer'])
served=set()
bynet=collections.defaultdict(list)
for i in lonely: bynet[pads[i]['net']].append(i)
for w,pts in fan:
    s=Point(pts[0])
    hit=[i for i in bynet[wnet[w]] if shape[i].distance(s)<1e-3 and (pads[i]['layers'] is None or wlay[w] in pads[i]['layers'])]
    free=[i for i in hit if i not in served]
    if free: served.add(min(free,key=lambda i:Point(pads[i]['c']).distance(s)))
    elif not hit: print('unmatched fanout trace',w)
left=lonely-served
print('routed depth 2: lonely',len(lonely),'fanout traces',nfan,'served',len(served),'left',len(left))
sq=left-struct
print('left in routed run but fine on the empty board (squeezed out by routing):',len(sq),'; structural and left:',len(left&struct),'; structural but served in routed run:',len(struct-left))
c=collections.Counter((re.match(r'[A-Za-z]+',pads[i]['name']).group(0),names[pads[i]['net']]) for i in sq)
print('squeezed by part kind/net',c.most_common(12))
json.dump({'left':sorted(left),'struct':sorted(struct),'squeezed':sorted(sq)},open('left2.json','w'))
