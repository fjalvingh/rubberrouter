#!/bin/bash
# run1.sh V REF: route each bench board with $B/V.jar into $B/V and compare with $B/REF
cd REPO
B=${B:-build/eval-2026-11-17/scratch-2026-12-06/bench-cb}; V=$1; R=$2
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
for NAME in ALU Micromouse2026PCB "RAM Selector Tree" "Word of RAM" blinkSP1 km11g-big km11g-small omnibone-bareboard ulx3s; do
  $J -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$B/$V -cp $B/$V.jar to.etc.rr.bench.DumpRoute "$B/$V/$NAME.json" "boards/$NAME.dsn" -o "$B/$V/$NAME.ses" --workers 4 --portfolio 8 --quiet > "$B/$V/$NAME.log" 2>&1
  if cmp -s "$B/$R/$NAME.ses" "$B/$V/$NAME.ses"; then echo "$NAME same"; else echo "$NAME DIFFERS"; fi
done
echo bench done
