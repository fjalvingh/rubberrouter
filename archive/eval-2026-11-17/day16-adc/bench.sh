#!/bin/bash
# bench.sh (2026-12-16, 21:30): the working tree with Pair.named's same-name fix and -Dwe.pairs.leftLoose (off).
# 1. the eight bench boards, base, switch off, against Q-pairs8 (pairs on, a0c6617): byte for byte expected
# 2. ulx3s base, switch off, against Q-pairs: byte for byte expected
# 3. ulx3s, nine perturbations, -Dwe.pairs.leftLoose=true, against Q-pairs
# Two jobs of 6 GB (the user works).
cd REPO; E=build/eval-2026-11-17; O=$E/day16-adc; JAR=$O/rr-ll.jar
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
while ! grep -q "^rc=" $O/test.out 2>/dev/null; do sleep 15; done
echo "$(date '+%F %T') start, tests: $(tail -1 $O/test.out)"
$J -Xmx1g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O/hd -cp $JAR to.etc.rr.bench.Perturb \
  --boards ALU,Micromouse2026PCB,"RAM Selector Tree","Word of RAM",blinkSP1,km11g-big,km11g-small,omnibone-bareboard,ulx3s \
  --runs base --jobs 2 --heap 6g --out build/perturb/R-ll0 > $O/bench-off.out 2>&1
for f in build/perturb/R-ll0/*__base.ses; do b=$(basename "$f"); r=build/perturb/Q-pairs8/$b; [ -f "$r" ] || r=build/perturb/Q-pairs/$b; cmp -s "$f" "$r" && echo "same $b" || echo "DIFFERENT $b"; done
echo "$(date '+%F %T') switch off done"
$J -Dwe.pairs.leftLoose=true -Xmx1g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O/hd -cp $JAR to.etc.rr.bench.Perturb \
  --boards ulx3s --jobs 2 --heap 6g --out build/perturb/R-ll > $O/bench-ll.out 2>&1
$J -Xmx1g -cp $JAR to.etc.rr.bench.Perturb --compare build/perturb/Q-pairs build/perturb/R-ll 2>&1 | grep -i -A3 ulx3s
echo "$(date '+%F %T') all done"
