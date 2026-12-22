#!/bin/bash
# glown.sh NAME "PROPS" [SEED] (2026-12-10): Glasgow's 58 pair nets alone on the board with the designers' via
# and pair size (day10/glv), the pairs phase on; day10/rr-u.jar (83867b8 and the report of a kept pair), 4 GB.
cd REPO; E=build/eval-2026-11-17; N=$E/day10; O=$N/glown
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
/usr/bin/time -f "%e s %M KB" -o $O/$1.time $JAVA -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$N/hd -Dwe.pairs=true -Dwe.pairs.debug=true -Dfanout=true $2 \
  -cp $E/scratch-2026-12-06/u8/cls2:$N/rr-u.jar to.etc.rr.bench.RouteSome $O/$1.ses $N/glasgow-pairs.nets $N/glv/glasgow.dsn --workers 2 --portfolio 8 --seed ${3:-0} > $O/$1.log 2>&1
echo "$1 ($2): rc $? $(grep -E 'routed,' $O/$1.log | cut -d, -f1); $(grep -c '^  pair .*: routed as a pair;' $O/$1.log) of $(grep -c '^  pair ' $O/$1.log) routed as a pair; $(cat $O/$1.time)"
date > $O/$1.end
