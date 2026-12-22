# drawn.py JSON: per variant the stage counts, and the first drawing's violations by kind, verdict and how short
import json,re,sys,collections
d=json.load(open(sys.argv[1])); st=d.get('stats',d)
for vi,v in enumerate(st['race']):
    S=[str(s) for s in v['stages']]
    head=[re.sub(r' @.*','',s)[:90] for s in S if s.startswith(('negotiated','settled','drawn'))]
    print('variant',vi,' | '.join(head))
    kinds=collections.Counter(); depth=collections.Counter(); n=0
    for l in S:
        m=re.match(r'cut (\S+) (\S+) at ([-\d.]+),([-\d.]+) layer (\d+) short ([-\d.]+)',l)
        if m:
            n+=1; kinds[m.group(1)+' '+m.group(2)]+=1
            s=float(m.group(6))*1000
            b='<=0.1um' if s<=0.1 else '<=0.5um' if s<=0.5 else '<=1um' if s<=1 else '<=5um' if s<=5 else '<=20um' if s<=20 else '>20um'
            depth[m.group(2)+' '+b]+=1
    print('   listed',n,dict(kinds)); print('   short by',dict(sorted(depth.items())))
