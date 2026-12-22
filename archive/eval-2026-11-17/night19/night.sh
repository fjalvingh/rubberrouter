#!/bin/bash
# night.sh (2026-12-17, chatelet; the user: "Yes, build the fixed via-pair start in the channel"): -Dwe.pairs.channel=true (a far-row pair at a two-row
# part starts at a port on a layer below in the channel beside its pins), the jar of the working tree
# after 45d0556 (with leftLoose off and the name fix). Starts when night18 (pid 354362) has ended. Two streams:
# Glasgow whole (stop off, heat 8, 20 GB) seeds 0 to 2 against night17 15, 22, 13; the mainboard (heat 8, 16 GB)
# seeds 0 to 4 against day16-ck 11, 16, 15, 13, 16.
cd REPO; N=build/eval-2026-11-17/night19
say() { echo "$(date '+%F %T') $*"; }
while kill -0 354362 2>/dev/null; do sleep 60; done
say "start, $(awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo) GB available"
R="-Dwe.pairs.channel=true"
G="--workers 8 --portfolio 8 --heat 8"
M="omnibone-mainboard"
( bash $N/brd.sh glasgow-ch-s0 glasgow 20g "$R -Dwe.pairs.stop=false" $G --seed 0
  for s in 0 2 4; do bash $N/brd.sh mb-ch-s$s $M 16g "$R" $G --seed $s; done ) & A=$!
sleep 60
( bash $N/brd.sh glasgow-ch-s1 glasgow 20g "$R -Dwe.pairs.stop=false" $G --seed 1
  for s in 1 3; do bash $N/brd.sh mb-ch-s$s $M 16g "$R" $G --seed $s; done
  bash $N/brd.sh glasgow-ch-s2 glasgow 20g "$R -Dwe.pairs.stop=false" $G --seed 2 ) & B=$!
wait $A $B
say "all done"
