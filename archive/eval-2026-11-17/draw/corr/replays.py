import re,collections,sys
run=sys.argv[1]
cfg=collections.OrderedDict()
for s in (0,1,2):
    for line in open(f'runs/{run}/level-s{s}/out.log'):
        m=re.match(r'\s+replay (\S+) \(([\d.]+) s\) open (\d+) violations (\d+): (.*)',line)
        if m:
            n=m.group(1); d=cfg.setdefault(n,collections.defaultdict(int)); d['n']+=1; d['secs']+=float(m.group(2)); d['end']+=int(m.group(3))
            for part in m.group(5).split(' | '):
                mm=re.match(r'(repaired \d+|dropped|refined|finished) open (\d+)(?: over \d+)?(?: violations (\d+))?',part)
                if mm:
                    d[mm.group(1)+' open']+=int(mm.group(2)); d[mm.group(1)+' viol']+=int(mm.group(3) or 0)
for n,d in cfg.items():
    ks=sorted((k for k in d if k.startswith('repaired') and k.endswith('open')),key=lambda k:int(k.split()[1]))
    print(n.ljust(7),'var',d['n'],'time %.0f'%d['secs'],' '.join(f"r{k.split()[1]}:{d[k]}({d[k[:-5]+' viol']})" for k in ks),'| dropped',d['dropped open'],'refined',d.get('refined open','-'),'finished',d.get('finished open','-'),'end',d['end'])
