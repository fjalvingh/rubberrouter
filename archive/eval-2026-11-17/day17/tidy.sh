#!/bin/bash
# tidy.sh PID (2026-12-17, pere): behind PID, we.tidy on the nine bench boards off (byte for byte bench/def) and on, 6 GB, two at a time;
# then the mainboard's pairs stage, seed 0, on (against out/mb-on-s0: the same pairs); then the whole test suite
cd REPO; D=build/eval-2026-11-17/day17; B=$D/bench; mkdir -p $B/tdoff $B/tdon
while kill -0 $1 2>/dev/null; do sleep 5; done
echo "$(date '+%F %T') bench start"
one() { for n in ALU Micromouse2026PCB "RAM Selector Tree" "Word of RAM" blinkSP1 km11g-big km11g-small omnibone-bareboard ulx3s; do
  ~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D/hd -Dwe.tidy=$2 -cp $D/rr-tidy2.jar to.etc.rr.bench.DumpRoute "$B/$1/$n.json" "boards/$n.dsn" -o "$B/$1/$n.ses" --workers 4 --portfolio 8 --quiet > "$B/$1/$n.log" 2>&1 < /dev/null
  cmp -s "$B/def/$n.ses" "$B/$1/$n.ses" && echo "$(date +%T) $1 $n: same" || echo "$(date +%T) $1 $n: DIFFERS $(grep -h '^tidy' "$B/$1/$n.log" | tail -1)"
done; }
one tdoff false & one tdon true & wait
python3 - <<'P'
import json
B='build/eval-2026-11-17/day17/bench/'
for n in ["ALU","Micromouse2026PCB","RAM Selector Tree","Word of RAM","blinkSP1","km11g-big","km11g-small","omnibone-bareboard","ulx3s"]:
    r=[]
    for d in ("def","tdon"):
        j=json.load(open(B+d+'/'+n+'.json')); s=j['stats']; r.append(f"{s['routed']}/{s['connections']} variants {sum(x['open'] for x in s['race'])} vias {s.get('vias')} violations {len(j['violations'])} ok {j['measured'].get('ok')} {j['wall']:.0f}s")
    print(n,'|',' | '.join(r))
P
echo "$(date '+%F %T') mainboard pairs stage start"
bash $D/st1.sh mb-tidy-s0 omnibone-mainboard $D/rr-tidy2.jar "-Dwe.tidy=true" --seed 0
echo "$(date '+%F %T') tests start"
./gradlew -q test --rerun > $D/tidy-tests.out 2>&1; echo "tests rc $?"
python3 - <<'P'
import glob,re
t=f=0
for x in glob.glob('build/test-results/test/*.xml'):
    m=re.search(r'tests="(\d+)" skipped="\d+" failures="(\d+)" errors="(\d+)"',open(x).read()); t+=int(m[1]); f+=int(m[2])+int(m[3])
print('tests',t,'failed',f)
P
echo "$(date '+%F %T') done"
