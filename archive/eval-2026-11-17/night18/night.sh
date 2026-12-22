#!/bin/bash
# night.sh (2026-12-16 night, chatelet): the jar of the working tree after 45d0556 with Pair.named's same-name fix and
# -Dwe.pairs.leftLoose (a pair left out is routed loose in stage 1, not left as copper of no net).
# Glasgow whole, leftLoose, -Dwe.pairs.stop=false, seeds 0 to 2 (as night17: heat 8, workers 8, 20 GB);
# ulx3s, leftLoose, seeds 0 to 2 (6 GB); CPArti, pairs on, the name fix (12 GB).
cd REPO; N=build/eval-2026-11-17/night18
say() { echo "$(date '+%F %T') $*"; }
say "start, $(awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo) GB available"
G="--workers 8 --portfolio 8 --heat 8"
LL="-Dwe.pairs.leftLoose=true"
( bash $N/brd.sh glasgow-ll-s0 glasgow 20g "$LL -Dwe.pairs.stop=false" $G --seed 0
  bash $N/brd.sh glasgow-ll-s2 glasgow 20g "$LL -Dwe.pairs.stop=false" $G --seed 2 ) & A=$!
sleep 60; bash $N/brd.sh glasgow-ll-s1 glasgow 20g "$LL -Dwe.pairs.stop=false" $G --seed 1 & B=$!
( bash $N/brd.sh ulx3s-ll-s0 ulx3s 6g "$LL" --workers 4 --portfolio 8 --seed 0
  bash $N/brd.sh ulx3s-ll-s1 ulx3s 6g "$LL" --workers 4 --portfolio 8 --seed 1
  bash $N/brd.sh ulx3s-ll-s2 ulx3s 6g "$LL" --workers 4 --portfolio 8 --seed 2 ) & C=$!
wait $B
bash $N/brd.sh cparti-on cparti 12g "" --workers 8 --portfolio 8 & D=$!
wait $A $C $D
say "all done"
