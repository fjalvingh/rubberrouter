#!/bin/bash
R=REPO/build/eval-2026-11-17/draw/run.sh
run() { $R we-ord.jar "$1" "$2" diag/level.nets $3 8; }
run ord "-Dwe.t1.repairOrder=true" 0 & run ord "-Dwe.t1.repairOrder=true" 1 & run ord "-Dwe.t1.repairOrder=true" 2 & wait
echo "$(date +%T) chain6 done"
