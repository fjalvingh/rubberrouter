#!/bin/bash
# pt.sh NAME "PROPS" [extra DumpRoute args...]: the perturbed bench (81 runs, 7 jobs of 6 GB) into build/perturb/NAME,
# then its comparison with Z-p1 (the defaults of the morning of 2026-12-01) and with Z2-def where that exists
cd REPO; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java; W=${W:-build/eval-2026-11-17/night2/we-n.jar}
N=$1; P=$2; shift 2; O=build/perturb/$N; mkdir -p $O; free -g | sed -n 2p
$J $P -Xmx1g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $W to.etc.weaveengine.bench.Perturb --jobs ${JOBS:-7} --heap 6g --out $O ${1:+-- "$@"} > $O.log 2>&1
tail -1 $O.log; grep '^\[' $O.log | grep -v ' 0 violations' | cut -c1-120
for A in Z-p1 Z2-def; do [ -d build/perturb/$A ] && [ $A != $N ] && { echo "== $A -> $N"; $J -Xmx1g -cp $W to.etc.weaveengine.bench.Perturb --compare build/perturb/$A $O 2>&1 | grep '^| ' | cut -d'|' -f2-12 | cut -c1-230; }; done
date +%T
