#!/bin/bash
# bench.sh (2026-12-17): after mb1.sh, the nine bench boards with night19/rr.jar (old) and rr-o6.jar (the trials,
# switches off): the SES byte for byte. 6 GB, one at a time.
cd ~/git/routing/WeaveEngine-java; D=build/eval-2026-11-17/day17; B=$D/bench; mkdir -p $B/old $B/new
while kill -0 $(cat $D/mb1.pid) 2>/dev/null; do sleep 30; done
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
for n in ALU Micromouse2026PCB "RAM Selector Tree" "Word of RAM" blinkSP1 km11g-big km11g-small omnibone-bareboard ulx3s; do
  for v in old new; do
    J=$D/rr-o6.jar; [ $v = old ] && J=build/eval-2026-11-17/night19/rr.jar
    $JAVA -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D/hd -cp $J to.etc.rr.bench.DumpRoute "$B/$v/$n.json" "boards/$n.dsn"       -o "$B/$v/$n.ses" --workers 4 --portfolio 8 --quiet > "$B/$v/$n.log" 2>&1 < /dev/null
  done
  cmp -s "$B/old/$n.ses" "$B/new/$n.ses" && echo "$(date +%T) $n: same" || echo "$(date +%T) $n: DIFFERS"
done
echo done
