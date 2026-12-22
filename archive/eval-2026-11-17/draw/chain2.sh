#!/bin/bash
R=REPO/build/eval-2026-11-17/draw/run.sh
run() { $R we-room.jar "$1" "$2" diag/level.nets $3 8; }
run room "-Dwe.t1.cutRoom=true" 0 & run room "-Dwe.t1.cutRoom=true" 1 & run room "-Dwe.t1.cutRoom=true" 2 & wait
run rr0 "-Dwe.t1.relaxRounds=0" 0 & run rr0 "-Dwe.t1.relaxRounds=0" 1 & run rr0 "-Dwe.t1.relaxRounds=0" 2 & wait
echo "$(date +%T) chain2 done"
