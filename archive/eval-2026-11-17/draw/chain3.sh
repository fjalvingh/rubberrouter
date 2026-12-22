#!/bin/bash
R=REPO/build/eval-2026-11-17/draw/run.sh
run() { $R we-gentle.jar "$1" "$2" diag/level.nets $3 8; }
run gentle "-Dwe.t1.gentle=true" 0 & run gentle "-Dwe.t1.gentle=true" 1 & run gentle "-Dwe.t1.gentle=true" 2 & wait
echo "$(date +%T) chain3 done"
