#!/bin/bash
# chatelet.sh (2026-12-16 night, on chatelet): when seed 4 of the trial (rest.sh, pid given) has ended, Glasgow with
# pairs (as glasgow-n14-t0: -Dwe.pairs, .loose, .stop=false; others=10 is the default now), the trial switch off
# against on, side by side, seed 0, --workers 8 --heat 8, 20 GB each. brd.sh's KiCad check runs here too.
cd REPO; N=build/eval-2026-11-17/night16
while kill -0 $1 2>/dev/null; do sleep 60; done
echo "$(date '+%F %T') Glasgow with pairs, off and on ($(awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo) GB available)"
PP="-Dwe.pairs=true -Dwe.pairs.loose=true -Dwe.pairs.stop=false"
$N/brd.sh glasgow-p-off glasgow 20g "$PP" --workers 8 --portfolio 8 --heat 8 --seed 0 & A=$!
$N/brd.sh glasgow-p-on glasgow 20g "$PP -Dwe.t9.repSettle=true" --workers 8 --portfolio 8 --heat 8 --seed 0 & B=$!
wait $A $B
cat $N/results.txt
echo "$(date '+%F %T') all done"
