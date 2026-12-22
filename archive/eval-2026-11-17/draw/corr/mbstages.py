# mbstages.py RUNDIR...: per stage, open (violations) summed over a mainboard run's variants, last value carried forward
import json,re,sys
order=['settled','drawn']+[f'repaired {i}' for i in range(1,9)]+['dropped','refined','finished']
pat=re.compile(r'(settled|drawn|repaired \d+|dropped|refined|finished) open (\d+)(?: over \d+)?(?: violations (\d+))?$')
for d in sys.argv[1:]:
    race=json.load(open(d+'/mainboard.json'))['stats']['race']; vs=[]
    for x in race:
        v={}
        for s in x['stages']:
            m=pat.match(s)
            if m: v[m.group(1)]=(int(m.group(2)),int(m.group(3) or 0))
        vs.append(v)
    have=[k for k in order if any(k in v for v in vs)]; out=[]
    for k in have:
        o=w=0;n=0
        for v in vs:
            last=None
            for kk in have[:have.index(k)+1]:
                if kk in v: last=v[kk]
            o+=last[0]; w+=last[1]; n+=k in v
        out.append(f"{k}: {o}({w})"+(f"[{n}]" if n<len(vs) else ''))
    print(d.split('/')[-1].ljust(13),'  '.join(out))
