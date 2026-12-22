#!/bin/bash
. $(dirname $0)/lib.sh
MBGATE=30
echo "$(date +%T) mb chain start"
mainboard $T/we-vroom.jar $E/mainboard-vr0 0
mainboard $T/we-vroom.jar $E/mainboard-vr1 1
echo "$(date +%T) mb chain done"
