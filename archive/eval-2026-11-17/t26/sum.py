# sum.py RUN... : ulx3s runs (directories under ulx3s/) side by side: routed, joins, the trace length per layer from the
# run's own lines, vias, the +3V3 fill's pieces and the cut-off groups before the joins (first variant kept), KiCad's open count
import json, math, collections, sys, re
E='build/eval-2026-11-17/'
lay={}
for l in open(E+'tools/names/ulx3s.txt'):
    p=l.split(' ',2)
    if p[0]=='layer': lay[int(p[1])]=p[2].strip()
for run in sys.argv[1:]:
    d=json.load(open(E+'ulx3s/'+run+'/ulx3s.json')); wl=dict(d['wire_layer']); st=d['stats']
    c=collections.Counter()
    for w,pts in d['lines']:
        c[lay.get(wl.get(w),'?')]+=sum(math.dist(pts[i],pts[i+1]) for i in range(len(pts)-1))
    cut=[]
    for r in st['race']:
        for s in r['stages']:
            m=re.search(r'plane joins 1: (\d+) groups cut off',str(s))
            if m: cut.append(int(m.group(1)))
    pl={p['net']:p for p in d.get('planes',[])}
    k=open(E+'ulx3s/'+run+'/kicad_check.out').read()
    rat=re.search(r'ratsnest \d+ connections, (\d+) open',k)
    t=open(E+'ulx3s/'+run+'/time.txt').read(); el=re.search(r'Elapsed.*: (\S+)',t)
    print('%-16s routed %d/%d, vias %d, %s | F %d, In1 %d, In2 %d, B %d = %d mm | cut off before the joins, by variant: %s | +3V3 fill %s pieces, our count %d open | KiCad %s open' % (
        run, st['routed'], st['connections'], st['vias'], el.group(1) if el else '?', c['F.Cu'], c['In1.Cu'], c['In2.Cu'], c['B.Cu'], sum(c.values()),
        cut, pl.get('+3V3',{}).get('pieces',{}).get('In1.Cu','?'), sum(max(0,p['groups']-1) for p in pl.values()), rat.group(1) if rat else '?'))
