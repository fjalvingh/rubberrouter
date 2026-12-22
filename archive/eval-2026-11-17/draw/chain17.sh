#!/bin/bash
# after chain16: seed 0 again with the own-vias fix (we-ov.jar) and repLegal=try, against tl0's hole_to_hole
cd REPO; E=build/eval-2026-11-17
until grep -q "chain16 done" $E/chain16.out; do sleep 60; done
$E/draw/mb.sh $E/draw/we-ov.jar $E/mainboard-ov0 0 "-Dwe.t9.repLegal=try"
echo "$(date +%T) chain17 done"
