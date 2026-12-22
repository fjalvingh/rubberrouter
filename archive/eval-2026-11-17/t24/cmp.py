# cmp.py < output of planes.sh : per plane net "ours / KiCad" open, and the totals
import sys,re
ours={}; kc={}
for l in sys.stdin:
    m=re.match(r'  (\S+): (\d+) pads?(?: in (\d+) groups)?',l)
    if m: ours[m.group(1)]=int(m.group(3))-1 if m.group(3) else 0
    m=re.match(r'    (\S+) (\d+) open',l)
    if m: kc[m.group(1)]=int(m.group(2))
tot_o=sum(ours.values()); tot_k=sum(kc.get(n,0) for n in ours)
print('ours %d, KiCad %d | %s' % (tot_o, tot_k, ', '.join('%s %d/%d' % (n, ours[n], kc.get(n,0)) for n in ours if ours[n] or kc.get(n,0))))
