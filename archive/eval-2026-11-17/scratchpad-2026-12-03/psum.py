import json,glob,os,collections,sys
def load(d):
    r=collections.defaultdict(list)
    for f in sorted(glob.glob('build/perturb/%s/*.json'%d)):
        n=os.path.basename(f)[:-5]; b=n.split('__')[0]
        j=json.load(open(f))
        st=j.get('stats')
        if not st: continue
        c=st['copper']
        r[b].append((st['connections']-st['routed'], st['vias'], c if isinstance(c,(int,float)) else 0))
    return r
A=load(sys.argv[1]); B=load(sys.argv[2])
for b in A:
    oa=sum(x[0] for x in A[b]); ob=sum(x[0] for x in B[b]); va=sum(x[1] for x in A[b]); vb=sum(x[1] for x in B[b])
    ca=sum(x[2] for x in A[b]); cb=sum(x[2] for x in B[b])
    print('%-20s runs %d/%d open %4d -> %4d  vias %5d -> %5d  copper %+.2f%%'%(b,len(A[b]),len(B[b]),oa,ob,va,vb,(cb/ca-1)*100 if ca else 0))
