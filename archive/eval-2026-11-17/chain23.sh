#!/bin/bash
# chain23: mainboard seeds 1, 2 with cap 1000 + stall 40 (heat 4), then the base on seeds 1, 2 (heat 8); stopAt=drawn
cd REPO; E=build/eval-2026-11-17; J=$E/draw/we-neg.jar
P="-Dwe.stageTimes=true -Dwe.stopAt=drawn"
for s in 1 2; do bash $E/draw/mb4.sh $J $E/mainboard-ng-c1000s40-$s $s "$P -Dwe.t1.cap=1000 -Dwe.neg.stall=40" & done; wait
for s in 1 2; do bash $E/draw/mb.sh $J $E/mainboard-ng-base$s $s "$P" & done; wait
echo "chain23 done $(date +%T)"
