#!/bin/bash
# redraw.sh NAME GODIR [JAR] ["PROPS"] (2026-12-14, T9): the mainboard as day14/base (pairs on, --portfolio 8 --heat 8),
# gone on from GODIR (routing 1's checkpoints after the repair, routing 2's at repair round 1) with -Dwe.t9.redraw,
# one variant at a time (--workers 1): routing 2's first variant draws again, lists its violations and ends.
cd REPO
E=build/eval-2026-11-17; O=$E/day14/t9; JAR=${3:-$E/day14/base/rr.jar}
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
mkdir -p $O/$1
/usr/bin/time -f "%e s %M KB" -o $O/$1/time $J -Dwe.t9.redraw=true -Dwe.check.local=true -Dwe.pairs=true $4 -Xmx8g \
  -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $JAR to.etc.rr.bench.DumpRoute $O/$1/m.json \
  boards-large/omnibone-mainboard.dsn -o $O/$1/m.ses --portfolio 8 --workers 1 --heat 8 --seed 0 --go-on-from $2 > $O/$1/m.log 2>&1 < /dev/null
echo "$1: $(cat $O/$1/time) | $(grep '^redraw at' $O/$1/m.log)"
