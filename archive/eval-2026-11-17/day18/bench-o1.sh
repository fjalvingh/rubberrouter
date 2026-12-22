#!/bin/bash
# the bench with jar o1: $1 = off|on (-Dwe.planes.offPads), against bench/d2
cd REPO; D=build/eval-2026-11-17/day18; O=$D/bench/o1$1; SW=false; [ "$1" = on ] && SW=true
for f in boards/*.dsn; do n=$(basename "$f" .dsn)
  ~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java -Dwe.planes.offPads=$SW -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D/hd -cp $D/rr-o1.jar to.etc.rr.bench.DumpRoute "$O/$n.json" "$f" -o "$O/$n.ses" --workers 4 --portfolio 8 --quiet > "$O/$n.log" 2>&1 < /dev/null
  cmp -s "$D/bench/d2/$n.ses" "$O/$n.ses" && echo "$1 $n: same as d2" || echo "$1 $n: differs from d2"
done
echo "$1 done $(date +%H:%M)"
