#!/bin/bash
# st1.sh NAME BOARD JAR "PROPS" [ARGS] (2026-12-17): stage 1 alone (-Dwe.pairs.only) of boards-large/BOARD, 8 GB
cd REPO; D=build/eval-2026-11-17/day17; O=$D/out; N=$1; B=$2; JAR=$3; P=$4; shift 4
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
/usr/bin/time -f "%e s %M KB" -o $O/$N.time $JAVA -Xmx8g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D/hd \
  -Dwe.pairs.only=true $P -cp $JAR to.etc.rr.bench.DumpRoute $O/$N.json boards-large/$B.dsn -o $O/$N.ses \
  --workers 4 --portfolio 8 "$@" > $O/$N.log 2>&1 < /dev/null
echo "$(date '+%F %T') $N ($B $P $*): $(cat $O/$N.time) | $(grep -o 'laid alone first: [0-9]* of [0-9]*' $O/$N.log | head -1) | not laid: $(grep -o '^  [^ ][^(]* ([^)]*): not laid' $O/$N.log | sed 's/ (.*//' | tr '\n' ',')"
