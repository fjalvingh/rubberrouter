import json,re
def rows(path):
  d=json.load(open(path)); out={}
  for r in d['stats']['race']:
    st={};reps=[]
    for s in r['stages']:
      m=re.match(r'(settled|drawn|repaired \d+|dropped|refined|finished|back to repair \d+) open (\d+) over (\d+)(?: violations (\d+))?',s)
      if m:
        k=m.group(1);o=int(m.group(2));v=int(m.group(4) or 0)
        if k.startswith('repaired'): reps.append((o,v))
        else: st[k]=(o,v)
    out[r['variant']]=(st,reps,r['open'],r.get('millis') or r.get('ms') or r.get('seconds'))
  return d,out
tot={'a':0,'b':0}
for s in (0,1):
  da,a=rows(f'night15/s{s}/mainboard.json'); db,b=rows(f'day15/t9/repsettle/s{s}/mainboard.json')
  print('seed',s,'keys',list(da['stats']['race'][0].keys()))
  for v in sorted(a):
    A=a[v];B=b[v]
    f=lambda x:' '.join('%d/%d'%r for r in x[1])
    g=lambda x,k:'%d/%d'%x[0][k] if k in x[0] else '-'
    print(f' v{v} night15 final {A[2]:3d} rep[{len(A[1])}] {f(A)} | drop {g(A,"dropped")} fin {g(A,"finished")}')
    print(f'    trial   final {B[2]:3d} rep[{len(B[1])}] {f(B)} | drop {g(B,"dropped")} fin {g(B,"finished")}')
    tot['a']+=A[2];tot['b']+=B[2]
  print(' best night15',min(x[2] for x in a.values()),'trial',min(x[2] for x in b.values()))
print(tot)
