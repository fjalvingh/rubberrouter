import re,collections,sys
order=['settled','drawn','repaired 1','repaired 2','repaired 3','repaired 4','dropped','refined','finished']
for n in sys.argv[1:]:
    tot=collections.OrderedDict()
    for s in (0,1,2):
        try: f=open(f'runs/{n}/level-s{s}/out.log')
        except: continue
        for line in f:
            m=re.match(r'\s+(settled|drawn|repaired \d|dropped|refined|finished) open (\d+)(?: over \d+)?(?: violations (\d+))?',line)
            if m:
                k=m.group(1); tot.setdefault(k,[0,0]); tot[k][0]+=int(m.group(2)); tot[k][1]+=int(m.group(3) or 0)
    print(n.ljust(7),'  '.join(f"{k}: {tot[k][0]}"+(f"({tot[k][1]})" if tot[k][1] else '') for k in order if k in tot))
