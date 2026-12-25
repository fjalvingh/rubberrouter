# place_check.py JAR OUTDIR BOARD.kicad_pcb: rr --place tried on a finished board, on a copy.
# Every part but connectors, switches, holes, locked ones and those over the edge is placed anew (--move), the session imported by
# KiCad, and the result checked by KiCad against the board as it was. One line: the signal nets' length against the designer's, time,
# memory, parts not where the session says; then what is new in KiCad's check, and the parts without room.
# In OUTDIR/NAME: p.ses; placed/NAME.kicad_pcb and, without tracks, placed/NAME.dsn, to route. A copy of the jar, if it may be rebuilt meanwhile.
import pcbnew,sys,os,re,subprocess,shutil
jar,out,src=sys.argv[1:4]; n=os.path.basename(src)[:-10]; d=out+'/'+n; os.makedirs(d,exist_ok=True)
for e in ('kicad_pcb','kicad_pro','kicad_dru'):
    if os.path.exists(src[:-9]+e): shutil.copy2(src[:-9]+e,d)
p=d+'/'+n+'.kicad_pcb'
o=subprocess.run(['java','-Xmx1g','-jar',jar,'--place','--list',p],capture_output=True,text=True).stdout
now=re.search(r'signal nets now: (\d+)',o)[1]
def names(k): m=re.search(re.escape(k)+r'[^:]*: \d+ \(([^)]*)\)',o); return m[1].split() if m else []
over=set(names('note: stay, though partly'))
refs=[r for r in names('stay, on the board') if r not in over and re.match(r'(U|IC|C|R|RN|L|D|Q|Y|X|FB|RV|LED|K|T|F)\d',r)]
ses=d+'/p.ses'
r=subprocess.run(['/usr/bin/time','-f','%e s %M kB','java','-Xmx2g','-XX:+HeapDumpOnOutOfMemoryError','-XX:HeapDumpPath='+d,'-jar',jar,'--place','--move',','.join(refs),'-o',ses,p],capture_output=True,text=True)
if not os.path.exists(ses): print(n,'FAILED',r.stdout[-300:],r.stderr[-1500:]); sys.exit()
b=pcbnew.LoadBoard(p)
for t in list(b.GetTracks()): pass
want={}
for l in open(ses):
    m=re.match(r'\s+\(place "([^"]+)" (-?\d+) (-?\d+) (\w+) (\S+)\)',l)
    if m: want[m[1]]=(int(m[2])/1e4,-int(m[3])/1e4,m[4])
ang={f.GetReference():(f.GetOrientationDegrees(),f.IsFlipped()) for f in b.GetFootprints()}
ok=pcbnew.ImportSpecctraSES(b,ses); bad=0
for f in b.GetFootprints():
    w=want.get(f.GetReference())
    if w:
        if abs(pcbnew.ToMM(f.GetPosition().x)-w[0])>1e-3 or abs(pcbnew.ToMM(f.GetPosition().y)-w[1])>1e-3 or f.IsFlipped()!=ang[f.GetReference()][1]: bad+=1
os.makedirs(d+'/placed',exist_ok=True); q=d+'/placed/'+n+'.kicad_pcb'
pcbnew.SaveBoard(q,b)
for e in ('kicad_pro','kicad_dru'):
    if os.path.exists(d+'/'+n+'.'+e): shutil.copy2(d+'/'+n+'.'+e,d+'/placed')
o2=subprocess.run(['java','-Xmx1g','-jar',jar,'--place','--list',q],capture_output=True,text=True).stdout
back=re.search(r'signal nets now: (\d+)',o2)[1]
def courts(f):
    import json
    subprocess.run(['kicad-cli','pcb','drc','--severity-all','--refill-zones','--format','json','-o',f+'.json',f],capture_output=True)
    return {(v['type'],tuple(sorted(i['description'] for i in v['items']))) for v in json.load(open(f+'.json'))['violations'] if v['type'] in ('courtyards_overlap','shorting_items','clearance','copper_edge_clearance','hole_clearance')}
import collections
new=courts(q)-courts(p); c=dict(collections.Counter(k[0] for k in new)); ex=[' / '.join(x[:48] for x in k[1]) for k in sorted(new)[:3]]
for t in list(b.GetTracks()): b.Remove(t)
for z in list(b.Zones()):
    if z.GetIsRuleArea() and not (z.GetDoNotAllowTracks() or z.GetDoNotAllowVias() or z.GetDoNotAllowPads()): b.Remove(z)
pcbnew.ExportSpecctraDSN(b,d+'/placed/'+n+'.dsn')
said=re.search(r'signal nets placed: (\d+)',r.stdout)[1]
left=re.findall(r'not placed[^\n]{0,120}|note: the board is full[^\n]{0,100}',r.stdout)
print(f'{n}: {len(refs)} taken, {len(want)} placed, designer {now} mm, rr {said} mm (read back {back}), {100*int(said)//int(now)} %, {r.stderr.split(chr(10))[-2]}, import {ok} misplaced {bad}\n    new in KiCad: {c} {ex} {left}',flush=True)
os._exit(0)
