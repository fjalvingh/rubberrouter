#!/bin/bash
# own2.sh JAR NAME SEED (2026-12-10): the mainboard's 18 pair nets alone, as day10/own/pN was made (pairs, the
# neck, fanout), with another jar; 4 GB.
cd REPO; E=build/eval-2026-11-17; N=$E/day10; O=$N/own2
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
/usr/bin/time -f "%e s %M KB" -o $O/$2.time $JAVA -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$N/hd -Dwe.pairs=true -Dwe.pairs.debug=true -Dwe.pairs.neck=true -Dfanout=true \
  -cp $E/scratch-2026-12-06/u8/cls2:$1 to.etc.rr.bench.RouteSome $O/$2.ses $E/scratch-2026-12-06/round/mb18.nets boards-large/omnibone-mainboard.dsn --workers 2 --portfolio 8 --seed $3 > $O/$2.log 2>&1
echo "$2: rc $? $(grep -E 'routed,' $O/$2.log | cut -d, -f1); $(grep -c '^  pair .*: routed as a pair' $O/$2.log) of $(grep -c '^  pair ' $O/$2.log) routed as a pair; $(cat $O/$2.time); same session as own/p$3: $(cmp -s $O/$2.ses $N/own/p$3.ses && echo yes || echo NO)"
$JAVA -Xmx2g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$N/hd -cp $E/day9/tools:$1 to.etc.rr.cli.Recheck boards-large/omnibone-mainboard.dsn $O/$2.ses 2>&1 | tail -1 | cut -c1-400
date > $O/$2.end
