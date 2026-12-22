#!/bin/bash
# bench-cc.sh (2026-12-17, pere): the nine bench boards with rr-cc2.jar, we.t9.cutCopper off (byte for byte bench/def) and on; 6 GB, two at a time
cd REPO; D=build/eval-2026-11-17/day17; B=$D/bench; mkdir -p $B/ccoff $B/ccon
one() { for n in ALU Micromouse2026PCB "RAM Selector Tree" "Word of RAM" blinkSP1 km11g-big km11g-small omnibone-bareboard ulx3s; do
  ~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D/hd -Dwe.t9.cutCopper=$2 -cp $D/rr-cc2.jar to.etc.rr.bench.DumpRoute "$B/$1/$n.json" "boards/$n.dsn" -o "$B/$1/$n.ses" --workers 4 --portfolio 8 --quiet > "$B/$1/$n.log" 2>&1 < /dev/null
  cmp -s "$B/def/$n.ses" "$B/$1/$n.ses" && echo "$(date +%T) $1 $n: same" || echo "$(date +%T) $1 $n: DIFFERS"
done; }
one ccoff false & one ccon true & wait
python3 - <<'P'
import json
B='build/eval-2026-11-17/day17/bench/'
for n in ["ALU","Micromouse2026PCB","RAM Selector Tree","Word of RAM","blinkSP1","km11g-big","km11g-small","omnibone-bareboard","ulx3s"]:
    r=[]
    for d in ("def","ccon"):
        j=json.load(open(B+d+'/'+n+'.json')); s=j['stats']; r.append(f"{s['routed']}/{s['connections']} variants {sum(x['open'] for x in s['race'])} vias {s.get('vias')} {j['wall']:.0f}s")
    print(n,'|',' | '.join(r))
P
