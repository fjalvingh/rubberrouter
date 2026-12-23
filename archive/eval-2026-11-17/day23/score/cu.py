"""The kept pairs' copper of every stored run, as text: L layer net half x1 y1 x2 y2 / V net x y; and the runs with the same laying."""
import json,glob,hashlib,math,os,sys
B=os.path.dirname(os.path.abspath(__file__))+'/../cm/'
runs=[('off-s0','off-s0')]+[(f'off-s{i}',f'st/t45-s{i}') for i in range(1,6)]+[(f'nofix-s{i}',f'st/nofix-s{i}') for i in range(6)]+[(f'own-s{i}',f'own/own-s{i}') for i in range(6)]+[(f'vias-s{i}',f'own/vias-s{i}') for i in range(6)]
ID={l.rstrip('\n').split('\t')[1]:int(l.split('\t')[0]) for l in open(os.path.dirname(os.path.abspath(__file__))+'/names.txt')}
seen={}
for n,d in runs:
    j=json.load(open(B+d+'/cm5io.json')); t=j['printed']
    names={p['name']:p for p in j['pairs'] if p['routed'] and f"    {p['name']}: routed as a pair" in t and 'laid alone first and kept' in t.split(f"    {p['name']}: ",1)[1].split('\n',1)[0]}
    # nets by a pair's own record
    nets={}
    for p in names.values():
        for k in('p','n','p_net','n_net'):
            if k in('p','n'): nets[ID[p[k]['net']]]=p['width']
    wn=dict(j['wire_net']); wl=dict(j['wire_layer']); out=[]; ends={}
    for w,l in j['lines']:
        if wn[w] in nets:
            for a,b in zip(l,l[1:]): out.append(f"L {wl[w]} {wn[w]} {nets[wn[w]]/2} {a[0]} {a[1]} {b[0]} {b[1]}")
            for q in(l[0],l[-1]): ends.setdefault(wn[w],[]).append(q)
    nv=0
    for v in j['vias']:
        for net,q in ends.items():
            if any(math.hypot(v[1]-x,v[2]-y)<2e-3 for x,y in q): out.append(f"V {net} {v[1]} {v[2]}"); nv+=1; break
    h=hashlib.md5('\n'.join(sorted(f"{' '.join(x.split()[:3])} {' '.join(f'{float(c):.2f}' for c in x.split()[4:])}" for x in out)).encode()).hexdigest()[:6]
    r=[x['open'] for x in j['stats']['race']]; first=seen.setdefault(h,n)
    open(f'{os.path.dirname(os.path.abspath(__file__))}/{n}.cu','w').write('\n'.join(out)+'\n')
    print(f"{n:9} laid {len(names)} nets {len(nets)} vias {nv} laying {h} {'' if first==n else '= '+first:12} open a variant {sum(r)/len(r):5.1f} best {min(r)}")
