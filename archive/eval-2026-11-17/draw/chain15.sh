#!/bin/bash
# T9: an over-full gate first loses a wire that fits elsewhere (repLegal=try); level replays, then the mainboard seed 0 and the union subset once the mainboard runs are done
E=REPO/build/eval-2026-11-17
R=$E/draw/run.sh
P='-Dwe.t9.replay=def;tl:repLegal=try'
$R we-tl.jar tl "$P" diag/level.nets 0 8 & $R we-tl.jar tl "$P" diag/level.nets 1 8 & $R we-tl.jar tl "$P" diag/level.nets 2 8 &
until grep -q "mainboard-bn0 rc" $E/chain14.out && grep -q "mainboard-r82 rc" $E/mainboard-r82.out; do sleep 60; done
sleep 60
$E/draw/mb.sh build/eval-2026-11-17/draw/we-tl.jar build/eval-2026-11-17/mainboard-tl0 0 "-Dwe.t9.repLegal=try" &
XMX=8g $R we-tl.jar tl "$P" t1/union.nets 0 8 &
wait
echo "$(date +%T) chain15 done"
