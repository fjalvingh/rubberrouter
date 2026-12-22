#!/bin/bash
# rs (2026-12-14 03:30): rr-rs (rr-c13 and the scratch -Drr.reset at the after-the-repair point), four runs gone on
# from A's round 20 (--go-on-from, mk3/A/keep): control, barrier, caches, load. Each SES compared with mb-ck5's
# (1217/1243) and mb-ck6's (1215/1244, the run killed and gone on).
cd REPO
E=build/eval-2026-11-17; O=$E/day13/rs
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
go() { # NAME RESET
  mkdir -p $O/$1/ck
  $J -Drr.reset=$2 -Dwe.check.local=true -Dwe.pairs=true -Dwe.pairs.others=10 -Xmx5g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O \
     -cp $O/rr.jar to.etc.rr.bench.DumpRoute $O/$1/m.json boards-large/omnibone-mainboard.dsn -o $O/$1/m.ses \
     --portfolio 1 --workers 2 --seed 0 --checkpoints $O/$1/ck --go-on-from $E/day13/mk3/A/keep/routing_2_variant_0_round_20 > $O/$1/m.log 2>&1
  r="$(date +%T) $1: $(grep -m1 'connections routed' $O/$1/m.log | cut -c1-20)"
  cmp -s $O/$1/m.ses $E/mb-ck5/mainboard.ses && r="$r = mb-ck5" || { cmp -s $O/$1/m.ses $E/mb-ck6/mainboard.ses && r="$r = mb-ck6 (killed)" || r="$r = neither"; }
  echo "$r"
}
echo "$(date +%T) start"
go control "" & go barrier barrier & go caches caches & go load load & wait
echo "$(date +%T) end"
