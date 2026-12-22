import json,re,sys
for f in sys.argv[1:]:
    j=json.load(open(f)); r=j['stats']['race']; dr=[]; why=[]
    for v in r:
        for s in v['stages']:
            m=re.match(r'drawn open \d+ over \d+ violations (\d+)',s)
            if m: dr.append(int(m.group(1)))
        fin=[s for s in v['stages'] if s.startswith('finished')]
        why.append((fin[-1] if fin else '')+' | '+' ; '.join(re.findall(r'\[([^\]]*)\]',' '.join(s for s in v['stages'] if 'relax why' in s))[:1]))
    print(f, 'routed',j['stats']['routed'],'drawn',dr,sum(dr))
    for w in why: print('   ',w[:300])
