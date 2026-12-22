#!/bin/bash
. $(dirname $0)/lib.sh
PTGATE=26
echo "$(date +%T) pt2 chain start"
perturb $T/we-brep.jar build/perturb/M-brep
$JAVA -cp $T/we-head.jar to.etc.weaveengine.bench.Perturb --compare build/perturb/K-padedge build/perturb/M-brep > $T/perturb-compare-brep.txt 2>&1; tail -12 $T/perturb-compare-brep.txt
echo "$(date +%T) pt2 chain done"
