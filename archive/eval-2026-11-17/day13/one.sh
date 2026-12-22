#!/bin/bash
# one.sh NAME NETS "PROPS" (2026-12-13): Glasgow's stage 1 for the nets of NETS alone (RouteSome, rr-o5, pairs.loose, price 10, seed 0)
cd REPO; E=build/eval-2026-11-17; N=$E/day13; O=$N/j6
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
/usr/bin/time -f "%e s %M KB" -o $O/$1.time $JAVA -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$N/hd \
  -Dwe.pairs=true -Dwe.pairs.only=true -Dwe.pairs.loose=true -Dwe.pairs.others=10 $3 -cp ${CLS:-$N/cls}:${JAR:-$E/day12/rr-o5.jar} to.etc.rr.bench.RouteSome \
  $O/$1.ses $2 boards-large/glasgow.dsn --workers 4 --portfolio 8 --seed 0 > $O/$1.log 2>&1 < /dev/null
echo "$(date '+%F %T') $1 ($3): $(cat $O/$1.time) | $(grep -E 'LVDS/Z[0-9]+:' $O/$1.log | sed 's/.*LVDS.//' | cut -c1-120)"
