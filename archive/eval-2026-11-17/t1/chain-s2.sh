#!/bin/bash
# a third seed: squeeze now, the base (pe0's jar) after the u4 subset runs
source REPO/build/eval-2026-11-17/t1/lib.sh
MBGATE=22 mainboard $T/we-squeeze.jar $E/mainboard-sq2 2 &
U4=$(pgrep -f chain-u4.sh | head -1); while [ -n "$U4" ] && kill -0 $U4 2>/dev/null; do sleep 60; done
cp $E/mainboard-pe0/we.jar $T/we-pe.jar
MBGATE=22 mainboard $T/we-pe.jar $E/mainboard-pe2 2 &
wait; echo "$(date +%T) s2 chain done"
