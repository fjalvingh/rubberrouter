#!/bin/bash
# the main negotiation's price cap and stall limit on the mainboard, stopped after the first drawing (settled counts); seed 0
cd REPO; E=build/eval-2026-11-17; D=$E/draw
$D/mb.sh $D/we-neg.jar $E/mainboard-ng-base0 0 "-Dwe.stageTimes=true -Dwe.stopAt=drawn" &
$D/mb.sh $D/we-neg.jar $E/mainboard-ng-c1000s40-0 0 "-Dwe.stageTimes=true -Dwe.stopAt=drawn -Dwe.t1.cap=1000 -Dwe.neg.stall=40" &
wait; echo "$(date +%T) chain20 done"
