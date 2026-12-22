# tmatch2.py RUN.ses TRACES.json : every script trace (spokeadd JSON) looked for among the run's two-point wires (no diff against a base, so arcs do not matter)
import json,re,math,sys
ses=[]
for l in open(sys.argv[1]):
    m=re.search(r'path (\S+) \d+ (-?\d+) (-?\d+) (-?\d+) (-?\d+)\)',l)
    if m: v=[int(t)/10000 for t in m.groups()[1:]]; ses.append((m[1],v[0],-v[1],v[2],-v[3]))
miss=[]
for t in json.load(open(sys.argv[2])):
    a=math.radians(t['angle']); x2,y2=t['x']+t['reach']*math.cos(a),t['y']+t['reach']*math.sin(a)
    if not any(s[0]==t['layer'] and max(abs(s[1]-t['x']),abs(s[2]-t['y']),abs(s[3]-x2),abs(s[4]-y2))<0.002 for s in ses): miss.append(t['pad'])
n=len(json.load(open(sys.argv[2]))); print(f'{n-len(miss)} of {n} script traces in the session; missing {miss}')
