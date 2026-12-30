"""The laid pairs' copper of a run that ended after the pairs (we.pairs.only): RUN -> cu/RUN.cu."""
import json,math,sys
ID={l.rstrip('\n').split('\t')[1]:int(l.split('\t')[0]) for l in open('names.txt')}
for run in sys.argv[1:]:
    j=json.load(open(f'../{run}/cm5io.json')); t=j['printed']; nets={}; n=0
    for p in j['pairs']:
        k=f"    {p['name']}: "
        if k in t:
            l=t.split(k,1)[1].split('\n',1)[0]
            if l.startswith('routed as a pair') and 'OPEN' not in l and ', open' not in l and 'not reached' not in l:
                n+=1
                for q in 'pn': nets[ID[p[q]['net']]]=p['width']
    wn=dict(j['wire_net']); wl=dict(j['wire_layer']); out=[]; ends={}
    for w,l in j['lines']:
        if wn[w] in nets:
            for a,b in zip(l,l[1:]): out.append(f"L {wl[w]} {wn[w]} {nets[wn[w]]/2} {a[0]} {a[1]} {b[0]} {b[1]}")
            for q in (l[0],l[-1]): ends.setdefault(wn[w],[]).append(q)
    nv=0
    for v in j['vias']:
        for net,q in ends.items():
            if any(math.hypot(v[1]-x,v[2]-y)<2e-3 for x,y in q): out.append(f"V {net} {v[1]} {v[2]}"); nv+=1; break
    open(f'cu/run-{run}.cu','w').write('\n'.join(out)+'\n'); print(run,n,'pairs',nv,'vias')
