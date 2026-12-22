#!/bin/bash
# T9: the repair rips the blockers only of the connections it opened (repBlk=new)
E=REPO/build/eval-2026-11-17
R=$E/draw/run.sh
$E/draw/mb.sh build/eval-2026-11-17/draw/we-bn.jar build/eval-2026-11-17/mainboard-bn0 0 "-Dwe.t9.repBlk=new" &
P='-Dwe.t9.replay=def;bn:repBlk=new'
$R we-bn.jar bn "$P" diag/level.nets 0 8 & $R we-bn.jar bn "$P" diag/level.nets 1 8 & $R we-bn.jar bn "$P" diag/level.nets 2 8 &
wait
echo "$(date +%T) chain14 done"
