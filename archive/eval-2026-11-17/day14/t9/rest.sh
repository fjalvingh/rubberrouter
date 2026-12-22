#!/bin/bash
# rest.sh NAME JAR "PROPS" (2026-12-14, T9): the mainboard as day14/base (pairs on, --portfolio 8 --heat 8, here
# --workers 4 under -Xmx12g), seeds 0 then 1, gone on from the repair round 1 checkpoints of routing 2 (go-s0, go-s1):
# the drawing, its repair and the rest of the routing on each variant's settled state; against day14/base's ends.
cd REPO
E=build/eval-2026-11-17; O=$E/day14/t9/$1; JAR=$2
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
mkdir -p $O
for s in 0 1; do
  D=$O/s$s; mkdir -p $D
  /usr/bin/time -v -o $D/time.txt $J -Dwe.check.local=true -Dwe.pairs=true $3 -Xmx12g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D \
    -Xlog:gc:file=$D/gc.log -cp $JAR to.etc.rr.bench.DumpRoute $D/mainboard.json boards-large/omnibone-mainboard.dsn -o $D/mainboard.ses \
    --portfolio 8 --workers 4 --heat 8 --seed $s --go-on-from $E/day14/t9/go-s$s > $D/mainboard.log 2>&1 < /dev/null
  echo "$(date +%T) seed $s end $?: $(grep -m1 'connections routed' $D/mainboard.log | cut -c1-40)"
done
