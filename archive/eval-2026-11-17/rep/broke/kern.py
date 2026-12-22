import math, sys
TWO_PI = 2*math.pi
def heading(x,y,r,a,b):
    dx=x[b]-x[a]; dy=y[b]-y[a]; n2=dx*dx+dy*dy
    if n2<1e-18: return 0.0,0.0
    turn=r[b]-r[a]; l2=n2-turn*turn
    if l2<=0.0:
        n=math.sqrt(n2) if turn>0 else -math.sqrt(n2)
        return dy/n,-dx/n
    run=math.sqrt(l2)
    return (run*dx+turn*dy)/n2,(run*dy-turn*dx)/n2
def blocked(x,y,r,a,c,q,onLeft):
    hx,hy=heading(x,y,r,a,c)
    ax=x[a]+r[a]*hy; ay=y[a]-r[a]*hx
    run=(x[c]+r[c]*hy-ax)*hx+(y[c]-r[c]*hx-ay)*hy
    qx=x[q]-ax; qy=y[q]-ay
    along=qx*hx+qy*hy
    if hx==0 and hy==0: return False
    if along<0: return (r[a]>0)==onLeft and r[a]!=0 and qx*qx+qy*qy<r[q]*r[q]-1e-12
    if along>run:
        qx-=run*hx; qy-=run*hy
        return qx*qx+qy*qy<r[q]*r[q]-1e-12
    side=qy*hx-qx*hy
    return side<r[q]-1e-12 if onLeft else side>r[q]+1e-12
def inside(x,y,r,left,a,b):
    if left[a]!=left[b] or abs(r[a])>abs(r[b]): return False
    dx=x[b]-x[a]; dy=y[b]-y[a]; gap=abs(r[b])-abs(r[a])
    return dx*dx+dy*dy<=gap*gap+1e-18
def lifts(x,y,r,left,most,a,b,c):
    if inside(x,y,r,left,b,c): return True
    ax,ay=heading(x,y,r,a,b); bx,by=heading(x,y,r,b,c)
    turn=ax*by-ay*bx; ahead=ax*bx+ay*by
    if not left[b]: turn=-turn
    if abs(turn)<=1e-12 and ahead>=0: return ahead>0
    return (math.atan2(turn,ahead)%TWO_PI)>most[b]
TR=False
def reach(x,y,r,left,most,mine,other,c,last,name=''):
    n=len(mine); m=len(other)
    if inside(x,y,r,left,c,mine[-1]): return mine,other
    mine=list(mine); other=list(other)
    while len(mine)>1 and lifts(x,y,r,left,most,mine[-2],mine[-1],c):
        if TR: print('   pop',mine[-1],'for',c)
        mine.pop()
    same=0
    while same<len(mine) and same<len(other) and mine[same]==other[same]: same+=1
    if inside(x,y,r,left,c,mine[-1]): return mine,other
    for j in range(same,len(other)):
        if (last or left[other[j]]!=left[c]) and blocked(x,y,r,mine[-1],c,other[j],left[other[j]]):
            if TR: print('   string',mine[-1],'->',c,'blocked by other',other[j],': take other string',other)
            mine=list(other)
            while len(mine)>1 and lifts(x,y,r,left,most,mine[-2],mine[-1],c):
                if TR: print('   pop',mine[-1],'for',c)
                mine.pop()
            while same<len(mine) and same<len(other) and mine[same]==other[same]: same+=1
            break
    mine.append(c)
    until=0 if last else len(other)
    for jj in range(max(same,1),until):
        j=jj
        if blocked(x,y,r,other[j-1],other[j],c,left[c]):
            while j<len(other)-1 and lifts(x,y,r,left,most,c,other[j],other[j+1]): j+=1
            if TR: print('   other string',other,'blocked by',c,'at',j)
            other=mine+other[j:]
            break
    return mine,other
def pull(x,y,r,left,most):
    port=[0]; star=[0]
    N=len(x)
    for c in range(1,N):
        if left[c] or c==N-1:
            port,star=reach(x,y,r,left,most,port,star,c,c==N-1)
        else:
            star,port=reach(x,y,r,left,most,star,port,c,False)
        if TR: print(c,'L' if left[c] else 'R','port',port,'star',star)
    return port
if __name__=='__main__':
    d={}
    for l in open(sys.argv[1]):
        k,rest=l.strip().split(':',1); d[k.split()[0]]=rest.split()
    discs=[tuple(float(v) for v in t.split(',')) for t in d['ALLDISCS']]
    raw=[tuple(float(v) for v in t.split(',')) for t in d['ALLRAW']]
    x=[raw[0][0]]+[q[0] for q in discs]+[raw[-1][0]]
    y=[raw[0][1]]+[q[1] for q in discs]+[raw[-1][1]]
    r=[0.0]+[q[2] if q[3] else -q[2] for q in discs]+[0.0]
    left=[False]+[bool(q[3]) for q in discs]+[False]
    most=[math.pi]+[max(0.0,q[4]-math.pi)+math.pi/2 for q in discs]+[math.pi]
    lo=int(sys.argv[2]) if len(sys.argv)>2 else 10**9
    hi=int(sys.argv[3]) if len(sys.argv)>3 else -1
    port=[0]; star=[0]; N=len(x)
    for c in range(1,N):
        TR = lo<=c<=hi
        if left[c] or c==N-1:
            port,star=reach(x,y,r,left,most,port,star,c,c==N-1)
        else:
            star,port=reach(x,y,r,left,most,star,port,c,False)
        if TR: print(c,'(place',c-1,')','L' if left[c] else 'R','port',port,'star',star)
    print('touched (index = place+1):',port)
