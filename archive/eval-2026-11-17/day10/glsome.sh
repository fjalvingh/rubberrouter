#!/bin/bash
# glsome.sh NAME JAR NETSFILE "PROPS" [SEED] (2026-12-10): some of Glasgow's pair nets alone on the board with
# the designers' via and pair size (day10/glv), the pairs phase on with its trial switches; 4 GB.
cd REPO; E=build/eval-2026-11-17; N=$E/day10; O=$N/glown
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
/usr/bin/time -f "%e s %M KB" -o $O/$1.time $JAVA -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$N/hd -Dwe.pairs=true -Dwe.pairs.debug=true -Dfanout=true \
  -Dwe.pairs.loose=true -Dwe.pairs.boneFirst=true -Dwe.pairs.viaAhead=-0.5 $4 \
  -cp $E/scratch-2026-12-06/u8/cls2:$2 to.etc.rr.bench.RouteSome $O/$1.ses $3 $N/glv/glasgow.dsn --workers 2 --portfolio 8 --seed ${5:-0} > $O/$1.log 2>&1
echo "$1 ($4): rc $? $(grep -E 'routed,' $O/$1.log | cut -d, -f1); $(grep -c '^  pair .*: routed as a pair' $O/$1.log) of $(grep -c '^  pair ' $O/$1.log) routed as a pair; $(cat $O/$1.time)"
grep '^  pair ' $O/$1.log | cut -c1-200
$JAVA -Xmx2g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$N/hd -cp $E/day9/tools:$2 to.etc.rr.cli.Recheck $N/glv/glasgow.dsn $O/$1.ses 2>&1 | tail -1 | cut -c1-500
date > $O/$1.end
