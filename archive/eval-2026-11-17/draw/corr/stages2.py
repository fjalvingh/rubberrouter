# stages2.py RUN...: per stage, open (violations) summed over every variant of level-s0..2, each variant's
# last value carried forward to a stage it skipped (a repair that ended early, no drop)
import re,sys
order=['settled','drawn','repaired 1','repaired 2','repaired 3','repaired 4','repaired 5','repaired 6','repaired 7','repaired 8','dropped','refined','finished']
pat=re.compile(r'\s+(committed|settled|drawn|repaired \d+|dropped|refined|finished) open (\d+)(?: over \d+)?(?: violations (\d+))?')
for n in sys.argv[1:]:
    vs=[]
    for s in (0,1,2):
        try: f=open(f'runs/{n}/level-s{s}/out.log')
        except OSError: continue
        for line in f:
            m=pat.match(line)
            if not m: continue
            if m.group(1)=='committed': vs.append({}); continue
            vs[-1][m.group(1)]=(int(m.group(2)),int(m.group(3) or 0))
    have=[k for k in order if any(k in v for v in vs)]
    tot={k:[0,0] for k in have}
    for v in vs:
        last=(0,0)
        for k in have:
            if k in v: last=v[k]
            elif k=='dropped' or k.startswith('repaired'): last=(last[0],last[1])
            tot[k][0]+=last[0]; tot[k][1]+=last[1] if k in v else 0
    print(n.ljust(7),len(vs),'variants: ','  '.join(f"{k}: {tot[k][0]}"+(f"({tot[k][1]})" if tot[k][1] else '') for k in have))
