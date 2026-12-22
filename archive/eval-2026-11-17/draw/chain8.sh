#!/bin/bash
R=REPO/build/eval-2026-11-17/draw/run.sh
run() { $R we-drc.jar "$1" "$2" diag/level.nets $3 8; }
run drc8 "-Dwe.t1.drcRounds=8" 0 & run drc8 "-Dwe.t1.drcRounds=8" 1 & run drc8 "-Dwe.t1.drcRounds=8" 2 & wait
echo "$(date +%T) chain8 done"
