#!/bin/bash
# s1.sh (2026-12-11, T8 step 1): stage 1 in the router (-Dwe.pairs.only) against the old routing of the 18 pair
# nets alone (RouteSome, -Dwe.pairs.alone=false), the mainboard, seed 0, the neck as the night's own/pN; 4 GB each.
cd REPO; E=build/eval-2026-11-17; T=$E/day11/t8
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
P="-Dwe.pairs=true -Dwe.pairs.neck=true"
/usr/bin/time -f "%e s %M KB" -o $T/old.time $JAVA -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$T/hd $P -Dwe.pairs.alone=false -Dfanout=true \
  -cp $T/cls:$T/rr-b.jar to.etc.rr.bench.RouteSome $T/old.ses $E/scratch-2026-12-06/round/mb18.nets boards-large/omnibone-mainboard.dsn --workers 2 --portfolio 8 --seed 0 > $T/old.log 2>&1 &
/usr/bin/time -f "%e s %M KB" -o $T/s1.time $JAVA -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$T/hd $P -Dwe.pairs.only=true \
  -cp $T/rr-b.jar to.etc.rr.bench.DumpRoute $T/s1.json boards-large/omnibone-mainboard.dsn -o $T/s1.ses --workers 2 --portfolio 8 --seed 0 > $T/s1.log 2>&1 &
wait
echo "old: $(grep -E 'routed,' $T/old.log | cut -d, -f1) $(cat $T/old.time)"; echo "s1: $(tail -3 $T/s1.log | head -1 | cut -c1-200) $(cat $T/s1.time)"
date > $T/s1.end
