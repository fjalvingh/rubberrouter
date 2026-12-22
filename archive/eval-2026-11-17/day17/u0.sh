#!/bin/bash
# u0.sh (2026-12-17, pere, till 08:30): ulx3s whole, the control of u4.sh: no pair switch (rr-f2.jar), seeds 0 to 2 at once,
# 8 GB, 4 workers; against day16-pairs/ulx3s-on, night17/ulx3s-s1, -s2 (KiCad 6, 7, 6)
cd REPO; N=build/eval-2026-11-17/day17
P=""
for s in 0 1 2; do JAR=rr-f2.jar bash $N/brd2.sh u0-s$s ulx3s 8g "$P" --workers 4 --portfolio 8 --seed $s & done
wait; echo "$(date '+%F %T') all done"
