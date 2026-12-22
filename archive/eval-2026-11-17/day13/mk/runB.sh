#!/bin/bash
# mk.sh A|B (2026-12-13): the whole mainboard as mb-ck1 on rr-c7, every checkpoint kept (copied as it is
# written). A: from the start. B: gone on from a copy of A's checkpoints as they stood at A's round 10 of
# routing 2 (C: from A's routing 1 after its repair only, routing 2 from the start). The kept checkpoints of A and B are then compared one by one (CkDiff).
cd REPO
E=build/eval-2026-11-17; O=$E/day13/mk; JAR=$E/day13/rr-c7.jar; W=$1
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
mkdir -p $O/$W/keep
if [ $W = B ]; then
  while ! [ -f $O/A/at10/routing2-variant0.ckpt ]; do sleep 20; done
  cp $O/A/at10/*.ckpt $O/B/ck/ 2>/dev/null || { mkdir -p $O/B/ck; cp $O/A/at10/*.ckpt $O/B/ck/; }
  extra=--go-on
fi
if [ $W = C ]; then
  # routing 1 gone on from after its repair, routing 2 from the start: whether the handoff alone differs
  mkdir -p $O/C/ck; cp $O/A/keep/r1-after_the_repair.ckpt $O/C/ck/routing1-variant0.ckpt
  extra=--go-on
fi
$J -Dwe.check.local=true -Dwe.pairs=true -Dwe.pairs.others=10 -Xmx5g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O \
   -cp $JAR to.etc.rr.bench.DumpRoute $O/$W/m.json boards-large/omnibone-mainboard.dsn -o $O/$W/m.ses \
   --portfolio 1 --workers 2 --seed 0 --checkpoints $O/$W/ck --checkpoint-every 10 $extra > $O/$W/m.log 2>&1 &
PID=$!
seen=0
while kill -0 $PID 2>/dev/null; do
  n=$(grep -c "^checkpoint:" $O/$W/m.log)
  while [ $n -gt $seen ]; do
    seen=$((seen+1))
    line=$(grep "^checkpoint:" $O/$W/m.log | sed -n ${seen}p)
    r=$(echo "$line" | sed -E 's/checkpoint: routing ([0-9]+), variant ([0-9]+), ([^:]*):.*/r\1-\3/; s/ /_/g')
    f=$O/$W/ck/routing$(echo $r | sed -E 's/r([0-9]+)-.*/\1/')-variant0.ckpt
    cp $f $O/$W/keep/$r.ckpt
    if [ $W = A ] && [ "$r" = "r2-round_10" ]; then mkdir -p $O/A/at10; cp $O/A/ck/*.ckpt $O/A/at10/; fi
  done
  sleep 1
done
wait $PID; echo "$(date +%T) $W ended $?"
