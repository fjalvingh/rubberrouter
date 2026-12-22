#!/bin/bash
# pair.sh "NAME SEED|PROPS|ARGS" "NAME SEED|PROPS|ARGS": two mainboard runs side by side, then each one's figures beside its control
# (control: mainboard-p1<seed>, the defaults of the morning of 2026-12-01: padArcs, margin 0.001)
cd REPO; E=build/eval-2026-11-17
free -g | sed -n 2p
for spec in "$@"; do IFS='|' read ns props args <<< "$spec"; set -- $ns; bash $E/night2/mb.sh $1 $2 "$props" "$args" & done; wait
for spec in "$@"; do IFS='|' read ns props args <<< "$spec"; set -- $ns; echo "===== mainboard-$1 (seed $2) [$props $args]"
  bash $E/tools/mbeval.sh $E/mainboard-$1 $E/mainboard-p1$2 2>&1 | grep -E 'Elapsed|Maximum res|connections routed|^error|^warning +copper|ratsnest|open per variant|KiCad open|per variant against|causes|necked|no wider' | cut -c1-230
  grep -E '^measured' $E/mainboard-$1/mainboard.log | cut -c1-220; done
date +%T
