#!/bin/bash
# sub.sh NAME "PROPS" (2026-12-16): Glasgow's ADC nets alone, whole routing (RouteSome, seed 0)
cd REPO; D=build/eval-2026-11-17/day16-adc; O=$D/out
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
/usr/bin/time -f "%e s %M KB" -o $O/$1.time $JAVA -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D/hd \
  $2 -cp build/eval-2026-11-17/day16-t8b/cls:${JAR:-build/eval-2026-11-17/day16-t8b/rr.jar} to.etc.rr.bench.RouteSome \
  $O/$1.ses $D/adc.nets boards-large/glasgow.dsn --workers 4 --portfolio 8 --seed 0 > $O/$1.log 2>&1 < /dev/null
echo "$(date '+%F %T') $1 ($2): $(cat $O/$1.time) | $(grep -E '^routed|routed [0-9]+ ?/' $O/$1.log | tail -1)"
