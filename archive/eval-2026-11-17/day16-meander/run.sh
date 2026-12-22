#!/bin/bash
# run.sh NAME ROUND (2026-12-16): the mainboard's nine pairs alone (stage 1 only, pairs.only) (RouteSome, mb18.nets), pairs on, the current jar
cd REPO; D=build/eval-2026-11-17/day16-meander
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
/usr/bin/time -f "%e s %M KB" -o $D/$1.time $JAVA -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D/hd \
  -Dwe.pairs=true -Dwe.pairs.only=true -Dwe.pairs.tune.round=$2 -cp $D/cls:$D/rr.jar to.etc.rr.bench.RouteSome \
  $D/$1.ses $D/mb18.nets boards-large/omnibone-mainboard.dsn --workers 4 --portfolio 8 --seed 0 > $D/$1.log 2>&1 < /dev/null
echo "$(date '+%F %T') $1: $(cat $D/$1.time)"
