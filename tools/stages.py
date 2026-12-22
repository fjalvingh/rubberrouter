# stages.py RUNDIR...: a run's stage sums over its variants:
# negotiated open / settled open / first-drawing violations / finished open
import json,os,re,sys
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
import rundir
for r in sys.argv[1:]:
    try: race=json.load(open(rundir.dump(r)))['stats']['race']
    except Exception as e: print(r,'-',e); continue
    t={'negotiated':0,'settled':0,'drawn':0,'finished':0}
    for v in race:
        seen=set()
        for s in v['stages']:
            m=re.match(r'(negotiated|settled|finished) open (\d+)',s)
            if m and m.group(1) not in seen: t[m.group(1)]+=int(m.group(2)); seen.add(m.group(1))
            m=re.match(r'drawn open \d+ over \d+ violations (\d+)',s)
            if m and 'drawn' not in seen: t['drawn']+=int(m.group(1)); seen.add('drawn')
    print('%-16s negotiated %4d settled %4d first-drawing violations %4d finished %4d'%(rundir.name(r),t['negotiated'],t['settled'],t['drawn'],t['finished']))
