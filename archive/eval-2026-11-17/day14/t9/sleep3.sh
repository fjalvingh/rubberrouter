#!/bin/bash
# sleep3.sh (2026-12-14 night): as sleep2.sh, a pair cut counting only the wires that cross it, with each over-full pair cut's gate (its capacity, load, wires) beside the cut.
# between two pieces of copper that the map measures through a sleeping via site (Cuts' pair-asleep), and how many
# sleeping sites each layer holds. Variant 0 of seeds 0 and 1, redrawn (as redraw.sh) from go-s0 / go-s1 with
# rr-sleep3.jar (HEAD b13826b with the pair-asleep tag in Cuts). One at a time, 6 GB each.
cd REPO; T=build/eval-2026-11-17/day14/t9
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
P="-Dwe.t1.split=true -Dwe.t1.splitPairs=4 -Dwe.t1.splitList=200"
for s in 0 1; do
  O=$T/sleep3-s$s; mkdir -p $O
  /usr/bin/time -f "%e s %M KB" -o $O/time $J -Dwe.t9.redraw=true -Dwe.check.local=true -Dwe.pairs=true $P -Xmx6g \
    -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $T/rr-sleep3.jar to.etc.rr.bench.DumpRoute $O/m.json \
    boards-large/omnibone-mainboard.dsn -o $O/m.ses --portfolio 8 --workers 1 --heat 8 --seed $s --go-on-from $T/go-s$s > $O/m.log 2>&1 < /dev/null
  echo "seed $s: $(cat $O/time) | $(grep '^redraw at' $O/m.log)"
  grep '^split: split' $O/m.log
done
