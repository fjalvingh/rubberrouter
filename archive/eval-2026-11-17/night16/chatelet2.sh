#!/bin/bash
# chatelet2.sh (2026-12-16, 01:40, on chatelet): a second seed for the boards of night16 seen on one seed only.
# Glasgow at the defaults, seed 1, the trial switch off against on, side by side (20 GB each); beside them, one at a
# time, ulx3s (boards-large) seeds 1 and 2 off and on (6 GB): ulx3s had one more open with the switch on at seed 0.
cd REPO; N=build/eval-2026-11-17/night16; RS="-Dwe.t9.repSettle=true"
echo "$(date "+%F %T") second seeds ($(awk "/MemAvailable/{print int(\$2/1048576)}" /proc/meminfo) GB available)"
$N/brd.sh glasgow-s1-off glasgow 20g "" --workers 8 --portfolio 8 --heat 8 --seed 1 & A=$!
$N/brd.sh glasgow-s1-on glasgow 20g "$RS" --workers 8 --portfolio 8 --heat 8 --seed 1 & B=$!
( for s in 1 2; do $N/brd.sh ulx3s-s$s-off ulx3s 6g "" --workers 4 --portfolio 8 --seed $s
                   $N/brd.sh ulx3s-s$s-on ulx3s 6g "$RS" --workers 4 --portfolio 8 --seed $s; done ) & C=$!
wait $A $B $C
cat $N/results.txt
echo "$(date "+%F %T") all done"
