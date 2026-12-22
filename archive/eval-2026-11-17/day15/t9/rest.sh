#!/bin/bash
# rest.sh NAME JAR "PROPS" SEEDS... (2026-12-15, T9): the mainboard as night15 (pairs on, --portfolio 8 --heat 8,
# here --workers 4 under -Xmx12g), gone on from each variant's repair round 1 checkpoint of routing 2 (go-sN, links
# into night15/sN): the repair and the rest of the routing on each variant's first drawing; against night15's ends.
cd REPO
E=build/eval-2026-11-17; O=$E/day15/t9/$1; JAR=$2; P=$3; shift 3
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
mkdir -p $O
for s in "$@"; do
  D=$O/s$s; mkdir -p $D
  /usr/bin/time -v -o $D/time.txt $J -Dwe.check.local=true -Dwe.pairs=true $P -Xmx12g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D \
    -Xlog:gc:file=$D/gc.log -cp $JAR to.etc.rr.bench.DumpRoute $D/mainboard.json boards-large/omnibone-mainboard.dsn -o $D/mainboard.ses \
    --portfolio 8 --workers 4 --heat 8 --seed $s --go-on-from $E/day15/t9/go-s$s > $D/mainboard.log 2>&1 < /dev/null
  echo "$(date +%T) seed $s end $?: $(grep -m1 'connections routed' $D/mainboard.log | cut -c1-40)" >> $O/ends.txt
done
