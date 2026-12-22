# pwcmp.py BASE RUN: two PCBWorld runs board by board (KiCad's errors and open count, the router's routed count, the time)
import json,sys
def load(r): return {x['id'][:4]:x for x in json.load(open('build/eval-2026-11-17/pw/%s/score.json'%r))}
def routes(r):
    out={}
    for l in open('build/eval-2026-11-17/pw/%s/routes.txt'%r):
        p=l.split()
        if len(p)>=5: out[p[0][:4]]=(p[4],float(p[3][:-1]))
    return out
A,B=sys.argv[1],sys.argv[2]; a=load(A); b=load(B); ra,rb=routes(A),routes(B)
print(A,sum(x['cleanPass'] for x in a.values()),'clean, open',sum(x['drc']['unconnected'] for x in a.values()),'|',B,sum(x['cleanPass'] for x in b.values()),'clean, open',sum(x['drc']['unconnected'] for x in b.values()),'errors',sum(x['drc']['errors'] for x in b.values()))
for k in sorted(a):
    da,db=a[k]['drc'],b[k]['drc']
    if da!=db or not a[k]['cleanPass'] or not b[k]['cleanPass']:
        print(' ',k,'base open',da['unconnected'],'errors',da['errors'],ra.get(k,('?',))[0],'| run open',db['unconnected'],'errors',db['errors'],db['errorsByType'] or '',rb.get(k,('?',))[0])
print('  time %.0f s -> %.0f s'%(sum(v[1] for v in ra.values()),sum(v[1] for v in rb.values())))
