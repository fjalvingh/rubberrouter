#!/bin/bash
# the control for seed 2 (today's code, defaults), beside vo2 once vo0 and vo1 are done
E=REPO/build/eval-2026-11-17
until [ "$(grep -c 'mainboard .*mainboard-vo[01] rc' $E/mainboard-vo.out)" = 2 ]; do sleep 60; done
$E/draw/mb.sh build/eval-2026-11-17/draw/we-rr.jar build/eval-2026-11-17/mainboard-r82 2 ""
echo "$(date +%T) chain13 done"
