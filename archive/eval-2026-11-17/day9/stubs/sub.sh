#!/bin/bash
# sub.sh NAME "PROPS" SEED NETS [ARGS]: a part of the mainboard with the plane vias (T10's trial, 2026-12-09),
# day9/rr-i.jar (the tree with plan.PlaneStubs), 4 GB, the state check on.
cd REPO; E=build/eval-2026-11-17; D=$E/day9; O=$D/stubs
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
/usr/bin/time -f "%e s %M KB" -o $O/$1.time $JAVA -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D/hd -Dwe.check.local=true -Dfanout=true $2 \
  -cp $E/scratch-2026-12-06/u8/cls2:${JAR:-$D/rr-i.jar} to.etc.rr.bench.RouteSome $O/$1.ses $4 boards-large/omnibone-mainboard.dsn --workers 2 --portfolio 8 --seed $3 $5 > $O/$1.log 2>&1
echo "$1 ($2 $5, seed $3): rc $? $(grep -E 'routed,' $O/$1.log | cut -d, -f1); $(grep -E '^fanout vias' $O/$1.log); $(cat $O/$1.time)"
date > $O/$1.end
