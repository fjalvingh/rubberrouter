#!/bin/bash
R=REPO/build/eval-2026-11-17/draw/run.sh
run() { $R we-wd.jar "$1" "$2" diag/level.nets $3 8; }
run wd "-Dwe.t1.withdraw=true" 0 & run wd "-Dwe.t1.withdraw=true" 1 & run wd "-Dwe.t1.withdraw=true" 2 & wait
echo "$(date +%T) chain4 done"
