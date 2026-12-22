#!/bin/bash
# night.sh (2026-12-16 evening, chatelet; the user: "Yes"): the large boards' baselines with pairs on by default,
# jar of HEAD 45d0556 (night17/rr.jar): Glasgow whole with -Dwe.pairs.stop=false (as night16's glasgow-on: seed 0,
# --workers 8 --heat 8, 20 GB), CPArti (12 GB; if its pairs stop it, once more with the stop off), ulx3s seeds 1 and 2
# (6 GB; seed 0 is day16-pairs/ulx3s-on on pere). All at once, about 44 GB.
cd REPO; N=build/eval-2026-11-17/night17
say() { echo "$(date '+%F %T') $*"; }
say "start, $(awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo) GB available"
bash $N/brd.sh glasgow-on glasgow 20g "-Dwe.pairs.stop=false" --workers 8 --portfolio 8 --heat 8 --seed 0 & A=$!
( bash $N/brd.sh cparti-on cparti 12g "" --workers 8 --portfolio 8
  if grep -q "^cparti-on rc 4" $N/results.txt; then say "CPArti stopped after its pairs; again with the stop off"
    bash $N/brd.sh cparti-ns cparti 12g "-Dwe.pairs.stop=false" --workers 8 --portfolio 8; fi ) & B=$!
bash $N/brd.sh ulx3s-s1 ulx3s 6g "" --workers 4 --portfolio 8 --seed 1 & C=$!
sleep 30; bash $N/brd.sh ulx3s-s2 ulx3s 6g "" --workers 4 --portfolio 8 --seed 2 & D=$!
wait $A $B $C $D
say "all done"
