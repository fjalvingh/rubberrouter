#!/bin/bash
R=REPO/build/eval-2026-11-17/draw/run.sh
run() { $R we-drc.jar "$1" "$2" diag/level.nets $3 8; }
P="-Dwe.t1.drcRounds=8 -Dwe.t1.withdraw=true"
run wd8r "$P" 0 & run wd8r "$P" 1 & run wd8r "$P" 2 & wait
echo "$(date +%T) chain9 done"
