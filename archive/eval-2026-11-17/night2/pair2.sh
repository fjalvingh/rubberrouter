#!/bin/bash
# pair2.sh "NAME|SEED|PROPS|ARGS|JAR" ...: mainboard runs side by side (--heat 8, 16 GB each; JAR default night2/we-n.jar),
# then each one's figures beside its control mainboard-p1<seed> (the defaults of the morning of 2026-12-01)
cd REPO; E=build/eval-2026-11-17
free -g | sed -n 2p
for spec in "$@"; do IFS='|' read n s props args jar <<< "$spec"
  bash $E/draw/mb2.sh ${jar:-$E/night2/we-n.jar} $E/mainboard-$n $s "$props" "$args" & done; wait
for spec in "$@"; do IFS='|' read n s props args jar <<< "$spec"
  echo "===== mainboard-$n (seed $s) [$props $args]"
  bash $E/tools/mbeval.sh $E/mainboard-$n $E/mainboard-p1$s 2>&1 | grep -E 'Elapsed|connections routed|^error|ratsnest|open per variant|KiCad open|per variant against|causes|necked|no wider' | cut -c1-230
  grep -E '^measured' $E/mainboard-$n/mainboard.log | cut -c1-220; done
date +%T
