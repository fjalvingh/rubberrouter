#!/bin/bash
. $(dirname $0)/lib.sh
PTGATE=24
sleep 600
echo "$(date +%T) pt chain start"
perturb $T/we-vroom.jar build/perturb/L-vroom
$JAVA -cp $T/we-head.jar to.etc.weaveengine.bench.Perturb --compare build/perturb/K-padedge build/perturb/L-vroom > $T/perturb-compare-vroom.txt 2>&1; tail -12 $T/perturb-compare-vroom.txt
echo "$(date +%T) pt chain done"
