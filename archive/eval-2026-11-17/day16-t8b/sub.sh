#!/bin/bash
# sub.sh NAME NETS "PROPS" (2026-12-16, T8b): Glasgow's stage 1 for the nets of NETS alone (RouteSome, day16-t8b/rr.jar, seed 0)
cd REPO; D=build/eval-2026-11-17/day16-t8b; O=$D/out
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
/usr/bin/time -f "%e s %M KB" -o $O/$1.time $JAVA -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D/hd \
  -Dwe.pairs.only=true $3 -cp $D/cls:${JAR:-$D/rr.jar} to.etc.rr.bench.RouteSome \
  $O/$1.ses $2 boards-large/glasgow.dsn --workers 4 --portfolio 8 --seed 0 > $O/$1.log 2>&1 < /dev/null
echo "$(date '+%F %T') $1 ($3): $(cat $O/$1.time) | $(grep -o 'laid alone first: [0-9]* of [0-9]*' $O/$1.log | head -1)"
