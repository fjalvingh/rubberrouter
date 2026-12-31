"""The laid pairs' copper of each stored laying: lay/N/r.json -> cu/N.cu, and cu/none.cu."""
import json,math,os,subprocess,sys
J=os.path.expanduser('~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java')
B={'bb':'wide/buildbotics-controller','cm5io-s0':'wide/cm5io','glasgow':'boards-large/glasgow','kintex':'wide/kintex-pcie','mb-s0':'boards-large/omnibone-mainboard','seven':'wide/seven'}
open('cu/none.cu','w').close(); bl=open('boards.txt','w')
for n in sorted(os.listdir('lay')):
    if not os.path.isdir('lay/'+n): continue
    if not json.load(open(f'lay/{n}/r.json'))['pairs']: continue
    dsn='../../'+B.get(n,'boards/'+n)+'.dsn'
    names=subprocess.run([J,'-cp','cls:rr.jar:../../build/classes/java/test','to.etc.rr.plan.Score',dsn,'names'],capture_output=True,text=True).stdout
    ID={l.split('\t')[1]:int(l.split('\t')[0]) for l in names.splitlines()}
    j=json.load(open(f'lay/{n}/r.json')); t=j['printed']; nets={}; k=0
    for p in j['pairs']:
        if ('routed as a pair, ' in p['said'] or 'routed as a pair; ' in p['said']) and 'routed as a pair, open' not in p['said'] and 'routed as a pair, but' not in p['said'] and p['p']['length']>0 and p['n']['length']>0:
            k+=1
            for s in 'pn': nets[ID[p[s]['net']]]=p['width']
    wn=dict(j['wire_net']); wl=dict(j['wire_layer']); out=[]; ends={}
    for w,l in j['lines']:
        if wn[w] in nets:
            for a,b in zip(l,l[1:]): out.append(f"L {wl[w]} {wn[w]} {nets[wn[w]]/2} {a[0]} {a[1]} {b[0]} {b[1]}")
            for e in (l[0],l[-1]): ends.setdefault(wn[w],[]).append(e)
    nv=0
    for v in j['vias']:
        for net,q in ends.items():
            if any(math.hypot(v[1]-x,v[2]-y)<2e-3 for x,y in q): out.append(f"V {net} {v[1]} {v[2]}"); nv+=1; break
    open(f'cu/{n}.cu','w').write('\n'.join(out)+'\n'); print(n,len(names.splitlines()),'nets;',k,'of',len(j['pairs']),'pairs laid,',nv,'vias,',len(out)-nv,'pieces'); bl.write(f'{n} {dsn}\n')
