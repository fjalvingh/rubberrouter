#!/bin/bash
# night2.sh (2026-12-16 evening, chatelet; the user: "Yes to both"): Glasgow whole with pairs on, -Dwe.pairs.stop=false,
# seeds 1 and 2 (as night17's glasgow-on: --workers 8 --heat 8, 20 GB each, side by side), jar of 45d0556.
cd REPO; N=build/eval-2026-11-17/night17
say() { echo "$(date '+%F %T') $*"; }
say "start, $(awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo) GB available"
bash $N/brd.sh glasgow-on-s1 glasgow 20g "-Dwe.pairs.stop=false" --workers 8 --portfolio 8 --heat 8 --seed 1 & A=$!
sleep 60; bash $N/brd.sh glasgow-on-s2 glasgow 20g "-Dwe.pairs.stop=false" --workers 8 --portfolio 8 --heat 8 --seed 2 & B=$!
wait $A $B
say "all done"
