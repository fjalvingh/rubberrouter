#!/bin/bash
# mainboard with the squeeze rule (we-squeeze.jar, default 3), seeds 0 and 1, after the union runs end
source REPO/build/eval-2026-11-17/t1/lib.sh
while kill -0 3896925 2>/dev/null; do sleep 60; done
echo "$(date +%T) union done"
MBGATE=22 mainboard $T/we-squeeze.jar $E/mainboard-sq0 0 &
sleep 600
MBGATE=26 mainboard $T/we-squeeze.jar $E/mainboard-sq1 1 &
wait; echo "$(date +%T) sq chain done"
