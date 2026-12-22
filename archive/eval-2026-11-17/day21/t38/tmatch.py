# tmatch.py BASE.ses RUN.ses TRACES.json : the run's added wires against the script's traces (spokeadd.py JSON), with a tolerance
import json,re,math,subprocess,sys
out=subprocess.run(f"diff <(grep '(wire\\|(via' {sys.argv[1]} | sort) <(grep '(wire\\|(via' {sys.argv[2]} | sort) | grep '^>'",shell=True,executable='/bin/bash',capture_output=True,text=True).stdout
ses=[]
for l in out.splitlines():
    m=re.search(r'path (\S+) \d+ (-?\d+) (-?\d+) (-?\d+) (-?\d+)',l); v=[int(t)/10000 for t in m.groups()[1:]]
    ses.append((m[1],v[0],-v[1],v[2],-v[3]))
T=[]
for t in json.load(open(sys.argv[3])):
    a=math.radians(t['angle']); T.append((t['layer'],t['x'],t['y'],t['x']+t['reach']*math.cos(a),t['y']+t['reach']*math.sin(a),t['pad']))
used=set(); only_t=[]
for t in T:
    hit=[i for i,s in enumerate(ses) if s[0]==t[0] and i not in used and max(abs(s[1]-t[1]),abs(s[2]-t[2]),abs(s[3]-t[3]),abs(s[4]-t[4]))<0.002]
    if hit: used.add(hit[0])
    else: only_t.append(t)
print(len(T),'script,',len(ses),'session;',len(T)-len(only_t),'alike')
print('script only', only_t); print('session only', [s for i,s in enumerate(ses) if i not in used])
