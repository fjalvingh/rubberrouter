# cell.py RUNDIR X0 X1 Y0 Y1 [LAYER]: the first-drawing violations of a diagnostic run inside a box: per variant, kinds, verdicts, the nets named
import os,sys,collections,re
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
import diag
r=diag.load(sys.argv[1]); x0,x1,y0,y1=map(float,sys.argv[2:6]); L=int(sys.argv[6]) if len(sys.argv)>6 else None
V=[v for v in r['V'] if x0<=v['x']<=x1 and y0<=v['y']<=y1 and (L is None or v['layer']==L)]
print(sys.argv[1],len(V),'in the box')
print(' per variant',sorted(collections.Counter(v['var'] for v in V).items()))
print(' verdict',collections.Counter(v['verdict'] for v in V).most_common())
print(' kind',collections.Counter(v['kind'] for v in V).most_common())
print(' 1 mm cells',collections.Counter((round(v['x']),round(v['y'])) for v in V).most_common(8))
for v in V[:int(sys.argv[7]) if len(sys.argv)>7 else 4]: print('  ',v['var'],v['verdict'],v['kind'],v['x'],v['y'],v['short'],v['rest'][:230])
