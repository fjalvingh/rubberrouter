import sys,re,glob,os,statistics as S
root='runs'
for name in sys.argv[1:]:
    for sub in ['ring12-plus2','level','union']:
        sums=[];kept=[];secs=[];rounds=[];neg=[];sett=[]
        for d in sorted(glob.glob(f'{root}/{name}/{sub}-s*')):
            try: log=open(d+'/out.log').read(); t=float(open(d+'/time.txt').read().split()[-1])
            except: continue
            o=[int(x) for x in re.findall(r'^  variant \d+: open (\d+)',log,re.M)]
            if len(o)<8: continue
            sums.append(sum(o)); kept.append(min(o)); secs.append(t)
            for blk in re.split(r'^  variant \d+:',log,flags=re.M)[1:]:
                r=re.findall(r'round (\d+) open',blk.split('negotiated')[0]); rounds.append(int(r[-1]) if r else 0)
                m=re.search(r'negotiated open (\d+) over (\d+)',blk); neg.append(int(m[1])) if m else None
                m=re.search(r'settled open (\d+)',blk); sett.append(int(m[1])) if m else None
        if sums: print(f"{name:9} {sub:13} variant sums {sums} mean {S.mean(sums):.1f}  kept {kept}  negotiated {S.mean(neg) if neg else 0:.1f} settled {S.mean(sett) if sett else 0:.1f}  last round {S.mean(rounds):.1f}  s {S.mean(secs):.0f}")
