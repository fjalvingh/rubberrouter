# place1.py JAR VALUE BOARD: what rr --place says of a finished board's parts placed anew (VALUE: off, or pl.askew)
import subprocess,re,os,sys,time
J=os.environ['JAVA']; jar,v,src=sys.argv[1:4]; n=os.path.basename(src)[:-10]
def names(o,k):
    m=re.search(re.escape(k)+r'[^:]*: \d+ \(([^)]*)\)',o); return m[1].split() if m else []
o=subprocess.run([J,'-jar',jar,'--place','--list',src],capture_output=True,text=True).stdout
over=set(names(o,'note: stay, though partly'))
refs=[r for r in names(o,'stay, on the board') if r not in over and re.match(r'(U|IC|C|R|RN|L|D|Q|Y|X|FB|RV|LED|K|T|F)\d',r)]
t=time.time()
sw=[] if v=='def' else ['-Dpl.noalign=true'] if v=='off' else ['-Dpl.askew='+v]
r=subprocess.run([J,*sw,'-jar',jar,'--place','--move',','.join(refs),'-o',f'{os.environ.get("OUT",".")}/{n}-{v}.ses',src],capture_output=True,text=True)
print(n,v,f'{time.time()-t:.0f}s',[l for l in r.stdout.splitlines() if l.startswith(('chips','not placed','signal nets'))],r.stderr[-300:],flush=True)
