"""The kept pairs' copper of pairs-s0, whole and with each pair left out (cu.py of 2026-12-23 for one run)."""
import json,math,re
ID={l.rstrip('\n').split('\t')[1]:int(l.split('\t')[0]) for l in open('names.txt')}
j=json.load(open('../pairs-s0/cm5io.json')); t=j['printed']
P={p['name']:p for p in j['pairs'] if p['routed'] and f"    {p['name']}: routed as a pair" in t and 'laid alone first and kept' in t.split(f"    {p['name']}: ",1)[1].split('\n',1)[0]}
wn=dict(j['wire_net']); wl=dict(j['wire_layer'])
def cu(names,f):
    nets={ID[p[k]['net']]:p['width'] for n,p in names.items() for k in 'pn'}; out=[]; ends={}
    for w,l in j['lines']:
        if wn[w] in nets:
            for a,b in zip(l,l[1:]): out.append(f"L {wl[w]} {wn[w]} {nets[wn[w]]/2} {a[0]} {a[1]} {b[0]} {b[1]}")
            for q in (l[0],l[-1]): ends.setdefault(wn[w],[]).append(q)
    nv=0
    for v in j['vias']:
        for net,q in ends.items():
            if any(math.hypot(v[1]-x,v[2]-y)<2e-3 for x,y in q): out.append(f"V {net} {v[1]} {v[2]}"); nv+=1; break
    open(f'cu/{f}.cu','w').write('\n'.join(out)+'\n'); return len(nets),nv
print('all',cu(P,'all')); print('none',cu({},'none'))
for n in P: print(n,cu({k:v for k,v in P.items() if k!=n},'without-'+re.sub('.*/','',n)))
G={'DPHY':'DPHY','HDMI':'HDMI','USB3':'USB3','TRD':'TRD'}
for g,k in G.items():
    print('no',g,cu({n:v for n,v in P.items() if k not in n},'group-no-'+g)); print('only',g,cu({n:v for n,v in P.items() if k in n},'group-only-'+g))
print(cu({n:v for n,v in P.items() if 'DPHY' not in n and 'USB3' not in n},'group-no-DPHY-USB3'))
