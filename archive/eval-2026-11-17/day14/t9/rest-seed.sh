#!/bin/bash
# rest-seed.sh NAME JAR SEED "PROPS" (2026-12-14, T9): as rest.sh, one seed.
cd REPO
E=build/eval-2026-11-17; O=$E/day14/t9/$1; JAR=$2; s=$3
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
D=$O/s$s; mkdir -p $D
/usr/bin/time -v -o $D/time.txt $J -Dwe.check.local=true -Dwe.pairs=true $4 -Xmx12g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D \
  -Xlog:gc:file=$D/gc.log -cp $JAR to.etc.rr.bench.DumpRoute $D/mainboard.json boards-large/omnibone-mainboard.dsn -o $D/mainboard.ses \
  --portfolio 8 --workers 4 --heat 8 --seed $s --go-on-from $E/day14/t9/go-s$s > $D/mainboard.log 2>&1 < /dev/null
echo "$(date +%T) seed $s end $?: $(grep -m1 'connections routed' $D/mainboard.log | cut -c1-40)"
