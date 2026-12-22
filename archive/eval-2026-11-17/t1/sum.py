import sys,re,glob,os,statistics as S
root=sys.argv[1]
for name in sorted(os.listdir(root)):
    for sub in ['ring12-plus2','level']:
        opens=[];keys=[];rounds=[];secs=[];kept=[]
        for d in sorted(glob.glob(f'{root}/{name}/{sub}-s*')):
            try: log=open(d+'/out.log').read()
            except: continue
            o=[int(x) for x in re.findall(r'^  variant \d+: open (\d+)',log,re.M)]
            k=[int(x) for x in re.findall(r'best key (\d+) at',log)]
            r=[int(x) for x in re.findall(r'negotiation (\d+) rounds',log)]
            if len(o)<8: continue
            opens.append(sum(o)); keys+=k; rounds+=r; kept.append(min(o))
            secs.append(float(open(d+'/time.txt').read().split()[-1]))
        if opens: print(f"{name:10} {sub:13} seeds {len(opens)}  open/variant-sum {opens} mean {S.mean(opens):.1f}  kept {kept}  best key mean {S.mean(keys):.1f} max {max(keys)}  rounds mean {S.mean(rounds):.1f}  s {S.mean(secs):.0f}")
