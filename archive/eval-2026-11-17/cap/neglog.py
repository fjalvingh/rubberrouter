"""neglog.py DIR: per variant, how the main negotiation's over-full gates persist round to round."""
import sys,glob,collections,re
for f in sorted(glob.glob(sys.argv[1]+'/neg-v*.txt')):
    rounds=[]
    for line in open(f):
        p=line.split(); r=int(p[1]); gates={}
        for g in p[2:]:
            L,e,x,y,load,cap,w=g.split(':',6); gates[(int(L),int(e))]=(float(x),float(y),float(load),float(cap),w)
        rounds.append((r,gates))
    n=len(rounds); cnt=collections.Counter(k for _,g in rounds for k in g)
    last=rounds[-1][1]
    stay=[len(set(a[1])&set(b[1]))/max(1,len(b[1])) for a,b in zip(rounds,rounds[1:])]
    tail=rounds[n//2:]
    chronic=[k for k in cnt if sum(k in g for _,g in tail)>=0.8*len(tail)]
    print(f.split('/')[-1],'rounds',n,'over per round',[len(g) for _,g in rounds][:3],'...',[len(g) for _,g in rounds][-5:],
          '| kept from previous round (median, 2nd half)',round(sorted(stay[n//2:])[len(stay[n//2:])//2],2) if stay[n//2:] else '-',
          '| distinct gates ever',len(cnt),'| chronic (>=80% of 2nd half)',len(chronic),'of last',len(last),
          '| excess of last: sum',round(sum(v[2]-v[3] for v in last.values()),1))
