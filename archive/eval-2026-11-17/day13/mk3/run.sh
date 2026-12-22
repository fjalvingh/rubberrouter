#!/bin/bash
# mk3 (2026-12-13 21:10): rr-c10. A: the mainboard (as mb-ck1), never stopped, a copy of the checkpoint directory
# kept at each checkpoint written. B: gone on from A's copy at routing 2's round 20; C: from A's copy at repair
# round 2. Each keeps its checkpoints too; then the SES and the checkpoints are compared with A's.
cd REPO
E=build/eval-2026-11-17; O=$E/day13/mk3; JAR=$E/day13/rr-c10.jar
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
run() { # $1 name, $2 extra
  mkdir -p $O/$1/keep $O/$1/ck
  $J -Dwe.check.local=true -Dwe.pairs=true -Dwe.pairs.others=10 -Xmx5g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O \
     -cp $JAR to.etc.rr.bench.DumpRoute $O/$1/m.json boards-large/omnibone-mainboard.dsn -o $O/$1/m.ses \
     --portfolio 1 --workers 2 --seed 0 --checkpoints $O/$1/ck --checkpoint-every 10 $2 > $O/$1/m.log 2>&1 &
  local pid=$! seen=0
  while kill -0 $pid 2>/dev/null; do
    n=$(grep -c "^checkpoint: routing" $O/$1/m.log)
    while [ $seen -lt $n ]; do
      seen=$((seen+1))
      tag=$(grep "^checkpoint: routing" $O/$1/m.log | sed -n "${seen}p" | sed 's/^checkpoint: //; s/:.*//; s/[ ,]\+/_/g')
      mkdir -p $O/$1/keep/$tag; cp $O/$1/ck/*.ckpt $O/$1/keep/$tag/
    done
    sleep 1
  done
  wait $pid; echo "$(date +%T) $1 end $?"
}
start_from() { # $1 name, $2 tag of A's copy
  while ! [ -d $O/A/keep/$2 ]; do sleep 5; done; sleep 10
  mkdir -p $O/$1/ck; cp $O/A/keep/$2/*.ckpt $O/$1/ck/
  echo "$(date +%T) $1 starts from A's $2"; run $1 --go-on
}
echo "$(date +%T) start"
run A "" &
start_from B routing_2_variant_0_round_20 &
start_from C routing_2_variant_0_repair_round_2 &
wait
for x in B C; do cmp -s $O/$x/m.ses $O/A/m.ses && echo "$x: SES THE SAME" || echo "$x: SES DIFFER"; done
cmp -s $O/A/m.ses $E/mb-ck1/mainboard.ses && echo "A = mb-ck1" || echo "A differs from mb-ck1"
