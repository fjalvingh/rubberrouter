#!/bin/bash
# redraw.sh NAME CKDIR [JAR] ["PROPS"] (2026-12-13, T9): the mainboard as mb-ck1 (seed 0, one variant), gone on from
# the checkpoints in CKDIR with -Dwe.t9.redraw: the first drawing again on the settled state, its violations listed.
cd REPO
E=build/eval-2026-11-17; O=$E/day13/t9; JAR=${3:-$E/day13/rr-r1.jar}
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
mkdir -p $O/$1
/usr/bin/time -f "%e s %M KB" -o $O/$1/time $J -Dwe.t9.redraw=true -Dwe.check.local=true -Dwe.pairs=true -Dwe.pairs.others=10 $4 -Xmx5g \
  -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $JAR to.etc.rr.bench.DumpRoute $O/$1/m.json \
  boards-large/omnibone-mainboard.dsn -o $O/$1/m.ses --portfolio 1 --workers 2 --seed 0 --go-on-from $2 > $O/$1/m.log 2>&1 < /dev/null
echo "$1: $(cat $O/$1/time) | $(grep '^redraw' $O/$1/m.log)"
