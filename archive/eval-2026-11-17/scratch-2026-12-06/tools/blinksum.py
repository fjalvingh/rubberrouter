import json,glob,re,sys
for s in sys.argv[1:]:
    n=0; fin=0; neg=0; comp=0; kept=[]; rounds=0; vias=[]
    for f in sorted(glob.glob(f'build/perturb/{s}/blinkSP1__*.json')):
        j=json.load(open(f)); kept.append(j['stats']['connections']-j['stats']['routed'])
        for v in j['stats']['race']:
            n+=1; st=v['stages']; i=next(k for k,x in enumerate(st) if x.startswith('negotiated'))
            neg+=int(re.search(r'open (\d+)',st[i]).group(1)); fin+=v['open']; comp+=v['open']==0 and v['violations']==0
            rounds+=len([x for x in st[:i] if x.startswith('round')])
            if v['open']==0: vias.append(v['vias'])
    print(f"{s:11} variants {n:3}  complete {comp:3}  open a variant: negotiated {neg/n:.2f}, finished {fin/n:.2f}  main rounds {rounds/n:.1f}  kept results open {kept}  vias (complete) {sum(vias)/max(1,len(vias)):.1f}")
