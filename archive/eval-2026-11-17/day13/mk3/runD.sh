#!/bin/bash
# D (2026-12-13 22:30): rr-c11 (the sites put back in the checkpoint's order), gone on from A's repair round 2 with
# --go-on-from (another jar), its checkpoints kept; its SES against A's.
cd REPO
E=build/eval-2026-11-17; O=$E/day13/mk3; JAR=$E/day13/rr-c11.jar; X=D
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
mkdir -p $O/$X/keep $O/$X/ck
$J -Dwe.check.local=true -Dwe.pairs=true -Dwe.pairs.others=10 -Xmx5g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O \
   -cp $JAR to.etc.rr.bench.DumpRoute $O/$X/m.json boards-large/omnibone-mainboard.dsn -o $O/$X/m.ses \
   --portfolio 1 --workers 2 --seed 0 --checkpoints $O/$X/ck --checkpoint-every 10 \
   --go-on-from $O/A/keep/routing_2_variant_0_repair_round_2 > $O/$X/m.log 2>&1 &
pid=$! seen=0
while kill -0 $pid 2>/dev/null; do
  n=$(grep -c "^checkpoint: routing" $O/$X/m.log)
  while [ $seen -lt $n ]; do
    seen=$((seen+1))
    tag=$(grep "^checkpoint: routing" $O/$X/m.log | sed -n "${seen}p" | sed 's/^checkpoint: //; s/:.*//; s/[ ,]\+/_/g')
    mkdir -p $O/$X/keep/$tag; cp $O/$X/ck/*.ckpt $O/$X/keep/$tag/
  done
  sleep 1
done
wait $pid; echo "$(date +%T) $X end $?"
cmp -s $O/$X/m.ses $O/A/m.ses && echo "$X: SES THE SAME as A" || echo "$X: SES DIFFER from A"
