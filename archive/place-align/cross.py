# cross.py: for each placement routed, by the straight lines (a spanning tree a net, signal nets): how often lines of two nets cross, the length, beside what stayed open
import pcbnew,sys,os,re,glob,math
import numpy as np
GROUND=re.compile(r'(.*[/_])?[A-Z]*(GND|VSS)[A-Z0-9]*$'); SUP=re.compile(r'(.*/)?([+-]\d.*|\d+V\d*|VCC.*|VDD.*|VEE.*|VBUS.*|VBAT.*|VIN|VOUT|V\d.*)$')
def tree(p):
    n=len(p); d=np.hypot(p[:,None,0]-p[None,:,0],p[:,None,1]-p[None,:,1]); inn=[0]; best=d[0].copy(); fr=np.zeros(n,int); done=np.zeros(n,bool); done[0]=True; out=[]
    for _ in range(n-1):
        b=np.where(done,1e18,best); j=int(b.argmin()); out.append((p[fr[j]],p[j])); done[j]=True
        m=d[j]<best; best[m]=d[j][m]; fr[m]=j
    return out
def look(f):
    b=pcbnew.LoadBoard(f); nets={}
    for p in b.GetPads():
        n=p.GetNetname()
        if n: nets.setdefault(n,[]).append((p.GetPosition().x/1e6,p.GetPosition().y/1e6))
    S=[];N=[]
    for k,(n,l) in enumerate(sorted(nets.items())):
        if len(l)<2 or GROUND.match(n.upper()) or (len(l)>=5 and SUP.match(n.upper())): continue
        for a,c in tree(np.array(l)):
            S.append((*a,*c)); N.append(k)
    S=np.array(S);N=np.array(N); a=S[:,None,:2];b_=S[:,None,2:];c=S[None,:,:2];d=S[None,:,2:]
    o=lambda p,q,r:(q[...,0]-p[...,0])*(r[...,1]-p[...,1])-(q[...,1]-p[...,1])*(r[...,0]-p[...,0])
    X=(o(a,b_,c)*o(a,b_,d)<0)&(o(c,d,a)*o(c,d,b_)<0)&(N[:,None]!=N[None,:])
    L=np.hypot(S[:,0]-S[:,2],S[:,1]-S[:,3])
    return int(X.sum()//2),L.sum(),np.abs(S[:,0]-S[:,2]).sum(),np.abs(S[:,1]-S[:,3]).sum()
res={tuple(l.split(';')[0].split()):re.search(r'(\d+) open',l)[1]+' open '+re.search(r'(\d+) vias',l)[1]+' vias' for l in open('../../archive/place-align/results.txt') if ' open in' in l}
for (n,v,s),o in sorted(res.items()):
    f=f'r4/{v}-{s}/{n}/placed/{n}.kicad_pcb'
    if os.path.exists(f):
        x=look(f); print(f'{n:16}{v:>4} {s}  {o:18} crossings {x[0]:5}  tree {x[1]:6.0f} mm  across {x[2]:5.0f} down {x[3]:5.0f}',flush=True)
os._exit(0)
