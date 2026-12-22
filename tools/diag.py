# diag.py RUNDIR [RUNDIR2]: the first drawing's violations of a mainboard run made with -Dwe.t1.kinds -Dwe.t1.split -Dwe.t1.splitList=N,
# summed over the variants: by verdict and kind, by partner, and by place (inside U1's ball field, its rim, elsewhere)
import json,os,re,sys,collections
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
import rundir
U1=None
def u1box():
    # U1's balls from the DSN: the placement and the pin offsets are too much to parse here; use the session's stage lines instead
    return None
def load(run):
    d=json.load(open(rundir.dump(run)))
    V=[]; head=collections.Counter(); part=collections.Counter(); n=0; settled=0
    for vi,v in enumerate(d['stats']['race']):
        for l in v['stages']:
            l=str(l)
            m=re.match(r'drawn open (\d+) over \d+ violations (\d+) kinds \{(.*?)\} partners \{(.*?)\}',l)
            if m:
                n+=int(m.group(2))
                for kv in m.group(3).split(', '):
                    if '=' in kv: k,c=kv.rsplit('=',1); head[k]+=int(c)
                for kv in m.group(4).split(', '):
                    if '=' in kv: k,c=kv.rsplit('=',1); part[k]+=int(c)
            m=re.match(r'settled open (\d+)',l)
            if m: settled+=int(m.group(1))
            m=re.match(r'cut (\S+) (\S+) at ([-\d.]+),([-\d.]+) layer (\d+) short ([-\d.]+) wires \[(.*?)\](.*)',l)
            if m:
                pad=re.search(r'pad (\S+?)(?: \(via\))? own end',m.group(8)) or re.search(r'; pad (\S+)',m.group(8))
                V.append(dict(var=vi,verdict=m.group(1),kind=m.group(2),x=float(m.group(3)),y=float(m.group(4)),layer=int(m.group(5)),short=float(m.group(6)),pad=pad.group(1) if pad else None,rest=m.group(8)))
    return dict(n=n,head=head,part=part,V=V,settled=settled)
def place(v,box):
    x0,x1,y0,y1=box
    inside = x0<=v['x']<=x1 and y0<=v['y']<=y1
    rim = (x0-1.5<=v['x']<=x1+1.5 and y0-1.5<=v['y']<=y1+1.5)
    return 'U1 field' if inside and not (v['x']<x0+1.0 or v['x']>x1-1.0 or v['y']<y0+1.0 or v['y']>y1-1.0) else 'U1 rim (1 mm in to 1.5 mm out)' if rim else 'elsewhere'
if __name__=='__main__':
    box=tuple(float(a) for a in open(os.path.join(os.path.dirname(os.path.abspath(__file__)),'names','u1box.txt')).read().split())
    R=[load(r) for r in sys.argv[1:]]
    print('violations', [r['n'] for r in R], 'listed', [len(r['V']) for r in R], 'settled', [r['settled'] for r in R])
    for title,key in (('kind and shortfall','head'),('partner','part')):
        print('--',title)
        for k in sorted(set().union(*[r[key] for r in R])): print('  %-22s'%k, *['%5d'%r[key][k] for r in R])
    for title,f in (('verdict',lambda v:v['verdict']),('verdict and kind',lambda v:v['verdict']+' '+v['kind']),('place',lambda v:place(v,box)),('place and layer',lambda v:place(v,box)+' L%d'%v['layer']),('place and verdict',lambda v:place(v,box)+' '+v['verdict'])):
        print('--',title)
        C=[collections.Counter(f(v) for v in r['V']) for r in R]
        for k in sorted(set().union(*C)): print('  %-44s'%k, *['%5d'%c[k] for c in C])
    print('-- pads named most (clearance)')
    C=[collections.Counter(re.sub(r'-.*','',v['pad']) for v in r['V'] if v['pad']) for r in R]
    keys=sorted(set().union(*C), key=lambda k:-max(c[k] for c in C))[:14]
    for k in keys: print('  %-12s'%k, *['%5d'%c[k] for c in C])
    if len(R)==2:
        print('-- 10 mm cells (x, y of the cell\'s corner) with the largest difference; then per variant')
        C=[collections.Counter((int(v['x']//10)*10,int(v['y']//10)*10,v['layer']) for v in r['V']) for r in R]
        keys=sorted(set().union(*C), key=lambda k:-abs(C[1][k]-C[0][k]))[:16]
        for k in keys: print('  %-22s'%str(k), '%5d %5d'%(C[0][k],C[1][k]))
        P=[collections.Counter(v['var'] for v in r['V']) for r in R]
        for k in range(8): print('  variant %d'%k, '%5d %5d'%(P[0][k],P[1][k]))
