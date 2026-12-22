#!/bin/bash
# sum.sh RUN...: per mainboard run: routed, per variant, vias, length, KiCad open; the three long nets; detours; wound; directions
cd REPO; E=build/eval-2026-11-17; N=$E/tools/names/omnibone-mainboard.txt
for R in "$@"; do O=$E/$R; echo "== $R ($(cat $O/props.txt 2>/dev/null))"
  grep -E 'connections routed' $O/mainboard.log | sed 's/ -> .*//' | cut -c1-140
  python3 - $O/mainboard.json $N <<'PY'
import json,sys,math
d=json.load(open(sys.argv[1])); st=d['stats']; r=st['race']
nm={}
for l in open(sys.argv[2]):
    p=l.rstrip('\n').split(' ',1)
    if p[0] not in('layer','plane'): nm[int(p[0])]=p[1]
wn=dict(d['wire_net']); per={}
for w,pts in d['lines']:
    L=sum(math.dist(a,b) for a,b in zip(pts,pts[1:])); n=nm.get(wn.get(w),'?'); per[n]=per.get(n,0)+L
print(f"   per variant {sum(x['open'] for x in r)} {[x['open'] for x in r]}, vias {st['vias']}, length {st['length']:.0f} mm")
print("   " + ", ".join(f"{k} {per.get(k,0):.0f} mm" for k in ('MEM-START-L','FPGA_MODE_SLAVE','/mpu/MPU_SPI0_MOSI')))
PY
  grep -E '^error|ratsnest' $O/kicad_check.out | tr -s ' ' | tr '\n' ';' | sed 's/^/   KiCad: /'; echo
  python3 $E/tools/hops.py $O/mainboard.json $N 0,3 2>&1 | head -1 | sed 's/^.*json: /   /'
  python3 $E/tools/hops.py $O/mainboard.json $N 0,3 2>&1 | awk 'NR>1{split($0,a,"traces,"); n+=$(NF-5); }' >/dev/null
  python3 $E/tools/wound.py $O/mainboard.json 2>&1 | tail -1 | sed 's/^.*json: /   /' | cut -c1-80
  python3 $E/tools/dirs_ours.py $O/mainboard.json boards-large/omnibone-mainboard.dsn "$R" 2>&1 | grep -E 'F.Cu|B.Cu'
done
