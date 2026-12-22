#!/bin/bash
# s1.sh NAME "PROPS" [ARGS] (2026-12-16, T8b): Glasgow's stage 1 whole (-Dwe.pairs.only, day16-t8b/rr.jar), 6 GB
cd REPO; D=build/eval-2026-11-17/day16-t8b; O=$D/out; N=$1; P=$2; shift 2
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
/usr/bin/time -f "%e s %M KB" -o $O/$N.time $JAVA -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D/hd \
  -Dwe.pairs.only=true $P -cp ${JAR:-$D/rr.jar} to.etc.rr.bench.DumpRoute \
  $O/$N.json boards-large/glasgow.dsn -o $O/$N.ses --workers 4 --portfolio 8 "$@" > $O/$N.log 2>&1 < /dev/null
echo "$(date '+%F %T') $N ($P $*): $(cat $O/$N.time) | $(grep -o 'laid alone first: [0-9]* of [0-9]*' $O/$N.log | head -1) | $(grep -o 'LVDS/Z[0-9]*: routed as a pair, open' $O/$N.log | sed 's/: .*//' | tr '\n' ' ')"
