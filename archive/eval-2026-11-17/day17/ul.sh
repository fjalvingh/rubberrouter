#!/bin/bash
# ul.sh (2026-12-17, pere): ulx3s whole with pairs.leaveWays (rr-def.jar: the four pair switches are the default), seeds 0 to 2,
# two at a time, 8 GB, 4 workers; against u4-s0..s2 (KiCad 4, 3, 8)
cd REPO; N=build/eval-2026-11-17/day17
run() { echo "$(date '+%F %T') start s$1"; JAR=rr-def.jar bash $N/brd2.sh ul-lw-s$1 ulx3s 8g "-Dwe.pairs.leaveWays=true" --workers 4 --portfolio 8 --seed $1; echo "$(date '+%F %T') end s$1"; }
( run 0; run 1 ) & run 2 & wait; echo "$(date '+%F %T') all done"; grep "^ul-lw\|^u4-s" $N/results.txt
