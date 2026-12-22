#!/bin/bash
# T9: the mainboard with violators first in the repair, seeds 0 and 1 (same first drawing as r80 / r81), then 2
M=REPO/build/eval-2026-11-17/draw/mb.sh
E=build/eval-2026-11-17
P=-Dwe.t9.repOrder=viol
$M $E/draw/we-rr.jar $E/mainboard-vo0 0 "$P" & $M $E/draw/we-rr.jar $E/mainboard-vo1 1 "$P" & wait
$M $E/draw/we-rr.jar $E/mainboard-vo2 2 "$P"
echo "$(date +%T) chain12 done"
