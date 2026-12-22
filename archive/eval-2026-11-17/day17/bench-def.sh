#!/bin/bash
# bench-def.sh (2026-12-17, pere): the nine bench boards with rr-def.jar (the four pair switches the default)
# diagnosis) against bench/old (night19/rr.jar, chatelet): the SES byte for byte. 6 GB, one at a time.
cd REPO; D=build/eval-2026-11-17/day17; B=$D/bench
for n in ALU Micromouse2026PCB "RAM Selector Tree" "Word of RAM" blinkSP1 km11g-big km11g-small omnibone-bareboard ulx3s; do
  ~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D/hd -cp $D/rr-def.jar to.etc.rr.bench.DumpRoute "$B/def/$n.json" "boards/$n.dsn" -o "$B/def/$n.ses" --workers 4 --portfolio 8 --quiet > "$B/def/$n.log" 2>&1 < /dev/null
  cmp "$B/old/$n.ses" "$B/def/$n.ses" && echo "$(date +%T) $n: same" || echo "$(date +%T) $n: DIFFERS"
done
echo done
