#!/bin/bash
# repLegal=try on the mainboard seeds 1 and 2 (against r81, r82), both at once
cd REPO; E=build/eval-2026-11-17
$E/draw/mb.sh $E/draw/we-tl.jar $E/mainboard-tl1 1 "-Dwe.t9.repLegal=try" &
$E/draw/mb.sh $E/draw/we-tl.jar $E/mainboard-tl2 2 "-Dwe.t9.repLegal=try" &
wait; echo "$(date +%T) chain16 done"
