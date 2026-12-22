#!/bin/bash
# bench2.sh (2026-12-17): after cp.sh, the nine bench boards with rr-f1.jar (all trials, switches off) against
# bench/old (night19/rr.jar, from bench.sh): the SES byte for byte. 6 GB, one at a time.
cd ~/git/routing/WeaveEngine-java; D=build/eval-2026-11-17/day17; B=$D/bench; mkdir -p $B/f1
while kill -0 $(cat $D/cp.pid) 2>/dev/null; do sleep 30; done
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
for n in ALU Micromouse2026PCB "RAM Selector Tree" "Word of RAM" blinkSP1 km11g-big km11g-small omnibone-bareboard ulx3s; do
  $JAVA -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D/hd -cp $D/rr-f1.jar to.etc.rr.bench.DumpRoute "$B/f1/$n.json" "boards/$n.dsn"     -o "$B/f1/$n.ses" --workers 4 --portfolio 8 --quiet > "$B/f1/$n.log" 2>&1 < /dev/null
  cmp -s "$B/old/$n.ses" "$B/f1/$n.ses" && echo "$(date +%T) $n: same" || echo "$(date +%T) $n: DIFFERS"
done
echo done
