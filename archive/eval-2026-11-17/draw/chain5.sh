#!/bin/bash
R=REPO/build/eval-2026-11-17/draw/run.sh
run() { $R we-wd2.jar "$1" "$2" diag/level.nets $3 8; }
run blk1 "-Dwe.t1.blockers=1" 0 & run blk1 "-Dwe.t1.blockers=1" 1 & run blk1 "-Dwe.t1.blockers=1" 2 & wait
run blk1wd "-Dwe.t1.blockers=1 -Dwe.t1.withdraw=true" 0 & run blk1wd "-Dwe.t1.blockers=1 -Dwe.t1.withdraw=true" 1 & run blk1wd "-Dwe.t1.blockers=1 -Dwe.t1.withdraw=true" 2 & wait
echo "$(date +%T) chain5 done"
