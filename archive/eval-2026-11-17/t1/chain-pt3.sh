#!/bin/bash
. $(dirname $0)/lib.sh
PTGATE=26
while ! grep -q "pt2 chain done" /tmp/claude-1000/-REPO/8c54e0cf-c42e-4a97-83ea-e9e5a029f8f6/tasks/b1f4nqd8o.output; do sleep 60; done
echo "$(date +%T) pt3 chain start"
perturb $T/we-squeeze.jar build/perturb/N-squeeze
$JAVA -cp $T/we-head.jar to.etc.weaveengine.bench.Perturb --compare build/perturb/K-padedge build/perturb/N-squeeze > $T/perturb-compare-squeeze.txt 2>&1; tail -12 $T/perturb-compare-squeeze.txt
echo "$(date +%T) pt3 chain done"
