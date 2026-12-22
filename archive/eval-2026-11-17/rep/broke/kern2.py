# usage: kern2.py LOG LINE(0-based index of a PULLROW line) [lo hi] [old]   -- replays one captured row with the kernel's rules (new, or the Python's with "old")
import math, sys
sys.path.insert(0, __file__.rsplit('/',1)[0])
import kern
from kern import heading, blocked, inside, lifts
NEW = 'old' not in sys.argv
def cuts(x,y,r,a,c,q):
    if r[q]==0: return False
    if (x[c]-x[a])**2+(y[c]-y[a])**2-(r[c]-r[a])**2<=0: return False
    hx,hy=heading(x,y,r,a,c)
    if hx==0 and hy==0: return False
    ax=x[a]+r[a]*hy; ay=y[a]-r[a]*hx
    run=(x[c]+r[c]*hy-ax)*hx+(y[c]-r[c]*hx-ay)*hy
    qx=x[q]-ax; qy=y[q]-ay; along=qx*hx+qy*hy
    if along>run: qx-=run*hx; qy-=run*hy
    if along<0 or along>run: return qx*qx+qy*qy<r[q]*r[q]-1e-12
    return abs(qy*hx-qx*hy)<abs(r[q])-1e-12
def held(x,y,r,left,most,a,b,c):
    if r[b]==0: return False
    ax,ay=heading(x,y,r,a,b); bx,by=heading(x,y,r,b,c)
    turn=ax*by-ay*bx; ahead=ax*bx+ay*by
    if not left[b]: turn=-turn
    if abs(turn)<=1e-12 and ahead>=0: return False
    return (math.atan2(turn,ahead)%(2*math.pi))>most[b] and cuts(x,y,r,a,c,b)
def behind(x,y,r,left,most,a,b,c):
    if left[b]!=left[c] or r[b]==0 or r[c]==0: return False
    dx=x[c]-x[b]; dy=y[c]-y[b]; reach=abs(r[b])+abs(r[c])
    return dx*dx+dy*dy<reach*reach and held(x,y,r,left,most,a,b,c)
def drops(x,y,r,left,most,a,b,c):
    return lifts(x,y,r,left,most,a,b,c) and not (NEW and held(x,y,r,left,most,a,b,c))
TR=False
def reach(x,y,r,left,most,mine,other,c,last):
    if inside(x,y,r,left,c,mine[-1]):
        if TR: print('   ',c,'inside',mine[-1])
        return mine,other
    mine=list(mine); other=list(other)
    while len(mine)>1 and lifts(x,y,r,left,most,mine[-2],mine[-1],c):
        if NEW and held(x,y,r,left,most,mine[-2],mine[-1],c):
            if behind(x,y,r,left,most,mine[-2],mine[-1],c) and not last:
                if TR: print('   ',c,'behind',mine[-1],': skipped')
                return mine,other
            if TR: print('   ',mine[-1],'held for',c)
            break
        if TR: print('   pop',mine[-1],'for',c)
        mine.pop()
    same=0
    while same<len(mine) and same<len(other) and mine[same]==other[same]: same+=1
    if inside(x,y,r,left,c,mine[-1]):
        if TR: print('   ',c,'inside',mine[-1])
        return mine,other
    own=len(mine)>same
    for j in range(same,len(other)):
        if (last or left[other[j]]!=left[c]) and blocked(x,y,r,mine[-1],c,other[j],left[other[j]]) and (not NEW or not own or cuts(x,y,r,mine[-1],c,other[j])):
            if TR: print('   string',mine[-1],'->',c,'blocked by other',other[j],': take other string',other)
            mine=list(other)
            while len(mine)>1 and drops(x,y,r,left,most,mine[-2],mine[-1],c):
                if TR: print('   pop',mine[-1],'for',c)
                mine.pop()
            while same<len(mine) and same<len(other) and mine[same]==other[same]: same+=1
            break
    mine.append(c)
    until=0 if last else len(other)
    for jj in range(max(same,1),until):
        j=jj
        if blocked(x,y,r,other[j-1],other[j],c,left[c]):
            if NEW: other=other[:j]+[q for q in other[j:] if left[q]!=left[c]]
            while j<len(other)-1 and drops(x,y,r,left,most,c,other[j],other[j+1]): j+=1
            if TR: print('   other string',other,'blocked by',c,'from its disc',jj,'; hangs from',c,'with',other[j:])
            other=mine+other[j:]
            break
    return mine,other
L=open(sys.argv[1]).read().split('\n')
row=L[int(sys.argv[2])].split(':',1)[1].split()
q=[t.split(',') for t in row]
x=[float(t[0]) for t in q]; y=[float(t[1]) for t in q]; r=[float(t[2]) for t in q]
left=[t[3]=='1' for t in q]; most=[float(t[4]) for t in q]
nums=[a for a in sys.argv[3:] if a.lstrip('-').isdigit()]
lo=int(nums[0]) if nums else 10**9; hi=int(nums[1]) if len(nums)>1 else -1
port=[0]; star=[0]; N=len(x)
for c in range(1,N):
    TR=lo<=c<=hi
    if left[c] or c==N-1: port,star=reach(x,y,r,left,most,port,star,c,c==N-1)
    else: star,port=reach(x,y,r,left,most,star,port,c,False)
    if TR: print(c,'L' if left[c] else 'R','(%.3f, %.3f) r %.3f'%(x[c],y[c],r[c]),'port',port,'star',star)
print('touched:',port)
