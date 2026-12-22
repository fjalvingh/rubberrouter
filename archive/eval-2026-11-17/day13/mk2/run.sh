#!/bin/bash
# mk2 (2026-12-13): rr-c9 (also the map tables and sites in the checkpoint); was rr-c8 (a site replayed into its logged slot, the free slots in the checkpoint, the scratch
# map digests -Drr.ckdump). A: the mainboard from the start, stopped once routing 2's round 20 is written;
# B: gone on from A's checkpoints as they stood at its round 10, stopped once its round 20 is written.
cd REPO
E=build/eval-2026-11-17; O=$E/day13/mk2; JAR=$E/day13/rr-c9.jar
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
run() { # $1 A|B, $2 extra
  mkdir -p $O/$1/keep $O/$1/ck
  $J -Drr.ckdump=1 -Dwe.check.local=true -Dwe.pairs=true -Dwe.pairs.others=10 -Xmx5g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O \
     -cp $JAR to.etc.rr.bench.DumpRoute $O/$1/m.json boards-large/omnibone-mainboard.dsn -o $O/$1/m.ses \
     --portfolio 1 --workers 2 --seed 0 --checkpoints $O/$1/ck --checkpoint-every 10 $2 > $O/$1/m.log 2>&1 &
  PID=$!
  while kill -0 $PID 2>/dev/null; do
    if [ $1 = A ] && ! [ -d $O/A/at10 ] && grep -q "^checkpoint: routing 2, variant 0, round 10:" $O/A/m.log; then
      mkdir -p $O/A/at10; cp $O/A/ck/*.ckpt $O/A/at10/
    fi
    if grep -q "^checkpoint: routing 2, variant 0, round 20:" $O/$1/m.log; then
      cp $O/$1/ck/routing2-variant0.ckpt $O/$1/keep/r2-round_20.ckpt; kill $PID; break
    fi
    sleep 1
  done
  wait $PID 2>/dev/null
  echo "$(date +%T) $1 stopped"
}
run A "" &
while ! [ -f $O/A/at10/routing2-variant0.ckpt ]; do sleep 5; done
mkdir -p $O/B/ck; cp $O/A/at10/*.ckpt $O/B/ck/
run B --go-on
wait
grep -h "^ckdump" $O/A/m.log $O/B/m.log | grep "routing 2" > $O/dumps.txt
