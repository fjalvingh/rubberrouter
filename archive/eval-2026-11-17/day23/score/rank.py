import re,glob,os,collections
real=collections.defaultdict(list); first={}
for l in open('layings.txt'):
    n=l.split()[0]; h=re.search(r'laying (\w+)',l)[1]; first.setdefault(h,n); real[first[h]].append(float(re.search(r'variant +([\d.]+)',l)[1]))
laid={l.split()[0]:int(l.split()[2]) for l in open('layings.txt')}
rows=[]
for n,r in real.items():
    t=open(f'out/{n}.txt').read(); g=lambda p:int(re.search(p,t)[1])
    al=dict((k,int(v)) for k,v in re.findall(r'(\w+)=(\d+)',t)); 
    rows.append((sum(r)/len(r),n,dict(noway=sum(v for k,v in al.items() if k!='FITS'),walled=al.get('WALLED',0),commit=g(r'commit open (\d+)'),cover=g(r'commit open \d+ over (\d+)'),neg=g(r'neg\+5 open (\d+)'),over=g(r'neg\+5 open \d+ over (\d+)'),viol=g(r'viol (\d+)'),settled=g(r'settled (\d+)'),laid=-laid[n]),re.findall(r'\((\d+)s\)',t)))
rows.sort(); K=list(rows[0][2])
print(f"{'laying':9}{'real':>6} "+' '.join(f'{k:>7}' for k in K)+'  seconds')
for r,n,d,s in rows: print(f"{n:9}{r:6.1f} "+' '.join(f'{d[k]:7}' for k in K)+'  '+'/'.join(s))
def rk(v):
    s=sorted(v); return [s.index(x)+(s.count(x)-1)/2 for x in v]
def rho(a,b):
    a,b=rk(a),rk(b); m=(len(a)-1)/2; c=sum((x-m)*(y-m) for x,y in zip(a,b)); q=lambda v:sum((x-m)**2 for x in v)
    return c/(q(a)*q(b))**.5 if q(a)*q(b) else 0
for name,f in (('all 15',lambda n:1),('off+nofix (11, same rules)',lambda n:n[0] in'on' and n[:2]in('of','no')),('off (5)',lambda n:n.startswith('off')),('nofix (6)',lambda n:n.startswith('nofix'))):
    R=[x for x in rows if f(x[1])]
    pr=lambda k:sum((a[2][k]-b[2][k])*(a[0]-b[0])>0 for i,a in enumerate(R) for b in R[:i] if abs(a[0]-b[0])>5)
    tot=sum(abs(a[0]-b[0])>5 for i,a in enumerate(R) for b in R[:i])
    print(name,{k:(round(rho([x[0] for x in R],[x[2][k] for x in R]),2),f'{pr(k)}/{tot}') for k in K})
    print('   best by settled:',min(R,key=lambda x:x[2]['settled'])[1],'best by neg:',min(R,key=lambda x:x[2]['neg'])[1],'really best:',R[0][1])
