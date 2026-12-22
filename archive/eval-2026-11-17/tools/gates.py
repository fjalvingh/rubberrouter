from common import *
import sys
G=json.load(open(sys.argv[1]))
print('pitch',G['pitch'])
best={}   # (pad a, pad b) -> narrowest free gate between them
kinds=collections.Counter()
for g in G['gates']:
    kinds[g['kind']]+=1
    if g['a']<0 or g['b']<0 or g['a']==g['b'] or g['kind']!=0: continue
    k=tuple(sorted((g['a'],g['b'])))
    if k not in best or g['width']<best[k]['width']: best[k]=g
print('edge kinds',dict(kinds))
orth=collections.Counter(); diag=collections.Counter(); ws=collections.defaultdict(list)
for (a,b),g in best.items():
    pa,pb=pads[a],pads[b]; (i1,j1),(i2,j2)=ij(pa),ij(pb)
    d=abs(i1-i2)+abs(j1-j2)
    if d==1:
        r=(ring(pa),ring(pb))
        tag='radial channel (same ring)' if r[0]==r[1] else 'between rings'
        orth[(tag,min(r),g['cap'])]+=1; ws[(tag)].append(g['width'])
    elif abs(i1-i2)==1 and abs(j1-j2)==1:
        diag[g['cap']]+=1; ws['diag'].append(g['width'])
print('orthogonal neighbours: (kind, ring, capacity): count')
for k in sorted(orth):
    if k[1]<=3: print('  ',k,orth[k])
tot=collections.Counter()
for k,v in orth.items(): tot[(k[0],k[2])]+=v
print('all rings',dict(tot))
print('diagonal neighbours capacity',dict(diag))
for k,v in ws.items(): print(k,'gate width min/median/max',round(min(v),4),round(sorted(v)[len(v)//2],4),round(max(v),4))
