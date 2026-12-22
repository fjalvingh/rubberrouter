#!/bin/bash
# hh (2026-12-14 04:15): rr-dg2 (scratch digest without the big caches). H1: from A's round 20, the checkpoint
# after the repair read back in-process (rr.reset=load), digest after that load; its checkpoints copied once the
# after-the-repair one is written. H2: a new process gone on (--go-on, the same jar) from that copy, digest after
# its take-up. The two digests compared both ways.
cd REPO
E=build/eval-2026-11-17; O=$E/day13/hh
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
mkdir -p $O/H1/ck $O/H2/ck
$J -Drr.reset=load -Drr.digest=$O/H1/dg -Dwe.check.local=true -Dwe.pairs=true -Dwe.pairs.others=10 -Xmx8g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O \
   -cp $O/rr.jar to.etc.rr.bench.DumpRoute $O/H1/m.json boards-large/omnibone-mainboard.dsn -o $O/H1/m.ses \
   --portfolio 1 --workers 2 --seed 0 --checkpoints $O/H1/ck --go-on-from $E/day13/mk3/A/keep/routing_2_variant_0_round_20 > $O/H1/m.log 2>&1 &
P=$!
while kill -0 $P 2>/dev/null && ! grep -q "^checkpoint: routing 2, variant 0, after the repair" $O/H1/m.log; do sleep 5; done
sleep 3; cp $O/H1/ck/*.ckpt $O/H2/ck/; echo "$(date +%T) copied"
$J -Drr.digest=$O/H2/dg -Dwe.check.local=true -Dwe.pairs=true -Dwe.pairs.others=10 -Xmx8g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O \
   -cp $O/rr.jar to.etc.rr.bench.DumpRoute $O/H2/m.json boards-large/omnibone-mainboard.dsn -o $O/H2/m.ses \
   --portfolio 1 --workers 2 --seed 0 --checkpoints $O/H2/ck --go-on > $O/H2/m.log 2>&1
echo "$(date +%T) H2 end: $(grep -m1 'connections routed' $O/H2/m.log | cut -c1-20)"
wait $P; echo "$(date +%T) H1 end: $(grep -m1 'connections routed' $O/H1/m.log | cut -c1-20)"
ls -la $O/H1/ $O/H2/ | grep dg
