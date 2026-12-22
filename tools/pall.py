# pall.py SET_A SET_B [SET_C...]: perturbed sets (bench.Perturb's output directories) compared over ALL variants of every run (not only the kept result).
# Per board: variants run, variants complete (0 open, 0 violations), open summed over all variants,
# mean vias and copper of the complete variants (+- standard error of the mean).
import json,glob,os,collections,sys,math
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
import rundir
def load(d):
    r=collections.defaultdict(list)
    for f in rundir.sets(d):
        b=os.path.basename(f)[:-5].split('__')[0]
        st=json.load(open(f)).get('stats')
        if not st: continue
        for v in st.get('race',[]): r[b].append((v['open'],v['violations'],v['vias'],v['copper']))
    return r
def ms(x):
    if not x: return '-'
    m=sum(x)/len(x); s=math.sqrt(sum((a-m)**2 for a in x)/(len(x)-1)/len(x)) if len(x)>1 else 0
    return '%.1f +- %.1f'%(m,s)
S={d:load(d) for d in sys.argv[1:]}
for b in S[sys.argv[1]]:
    print(b)
    for d in sys.argv[1:]:
        v=S[d][b]; c=[x for x in v if x[0]==0 and x[1]==0]
        print('  %-16s variants %3d complete %3d open %5d viol %4d | complete: vias %-14s copper %s'%(os.path.basename(os.path.normpath(d)),len(v),len(c),sum(x[0] for x in v),sum(x[1] for x in v),ms([x[2] for x in c]),ms([x[3] for x in c])))
