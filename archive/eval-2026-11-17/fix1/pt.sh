#!/bin/bash
# pt.sh NAME "PROPS": the perturbed bench (81 runs, up to 7 jobs of 6 GB) with fix1/new3.jar into build/perturb/NAME,
# then its comparison with each of CTRL (default: R-def, the same jar at the defaults)
cd REPO; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java; W=${W:-build/eval-2026-11-17/fix1/new3.jar}
N=$1; P=$2; O=build/perturb/$N; mkdir -p $O; echo "== $N ($P) $(date +%T) $(free -g | awk 'NR==2{print $7" GB available"}')"
$J $P -Xmx1g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $W to.etc.rr.bench.Perturb --jobs ${JOBS:-7} --heap 6g --out $O > $O.log 2>&1
tail -1 $O.log; grep '^\[' $O.log | grep -v ' 0 violations' | cut -c1-120
for A in ${CTRL:-R-def}; do [ -d build/perturb/$A ] && [ $A != $N ] && { echo "-- $A -> $N"; $J -Xmx1g -cp $W to.etc.rr.bench.Perturb --compare build/perturb/$A $O 2>&1 | grep -v '^A = \|^$\|^Routed' | cut -c1-260; }; done
echo "== $N done $(date +%T)"
