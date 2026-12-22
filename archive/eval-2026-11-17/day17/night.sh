#!/bin/bash
# night.sh (2026-12-17, pere, the machine till 08:30): Glasgow whole with -Dwe.pairs.channel=true and
# -Dwe.pairs.leftLoose=true together (stop off, heat 8, 18 GB), seeds 0 and 1 side by side, then seed 2;
# against night17 15, 22, 13 (neither) and the chatelet runs of each alone. Jar: day17/rr-cl.jar.
cd REPO; N=build/eval-2026-11-17/day17
say() { echo "$(date '+%F %T') $*"; }
say "start, $(awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo) GB available"
P="-Dwe.pairs.channel=true -Dwe.pairs.leftLoose=true -Dwe.pairs.stop=false"
G="--workers 8 --portfolio 8 --heat 8"
bash $N/brd.sh glasgow-cl-s0 glasgow 18g "$P" $G --seed 0 & A=$!
sleep 60; bash $N/brd.sh glasgow-cl-s1 glasgow 18g "$P" $G --seed 1 & B=$!
wait $A; bash $N/brd.sh glasgow-cl-s2 glasgow 18g "$P" $G --seed 2 & C=$!
wait $B $C
say "all done"
