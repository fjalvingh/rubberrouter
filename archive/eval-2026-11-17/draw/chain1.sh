#!/bin/bash
# level, seeds 0-2: base, near1, near2+cap (we-cap2.jar), three at a time
R=REPO/build/eval-2026-11-17/draw/run.sh
run() { $R we-cap2.jar "$1" "$2" diag/level.nets $3 8; }
run base "" 0 & run base "" 1 & run base "" 2 & wait
run near1 "-Dwe.t1.near=1" 1 & run near1 "-Dwe.t1.near=1" 2 & run n2cap "-Dwe.t1.near=2 -Dwe.t1.cutCap=true" 0 & wait
run n2cap "-Dwe.t1.near=2 -Dwe.t1.cutCap=true" 1 & run n2cap "-Dwe.t1.near=2 -Dwe.t1.cutCap=true" 2 & wait
echo "$(date +%T) chain1 done"
