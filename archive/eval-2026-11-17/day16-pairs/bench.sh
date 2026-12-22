#!/bin/bash
# bench.sh (2026-12-16): pairs on by default (the working tree after 0c107d7: PairNets.ON, a locked pair not routed again).
# 1. The eight bench boards without pairs, base run each, against P-rs's base SES (byte for byte expected).
# 2. ulx3s's bench copy (13 pairs), its nine perturbations, against P-rs (pairs off then).
# Two jobs of 6 GB (the user works: about 16 GB in all with the meander runs).
cd REPO; E=build/eval-2026-11-17; O=$E/day16-pairs
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
$J -Xmx1g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O/hd -cp $O/rr.jar to.etc.rr.bench.Perturb \
  --boards ALU,Micromouse2026PCB,"RAM Selector Tree","Word of RAM",blinkSP1,km11g-big,km11g-small,omnibone-bareboard \
  --runs base --jobs 2 --heap 6g --out build/perturb/Q-pairs8 > $O/bench8.out 2>&1
for f in build/perturb/Q-pairs8/*__base.ses; do b=$(basename "$f"); cmp -s "$f" "build/perturb/P-rs/$b" && echo "same $b" || echo "DIFFERENT $b"; done
echo "$(date '+%F %T') eight done"
$J -Xmx1g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O/hd -cp $O/rr.jar to.etc.rr.bench.Perturb \
  --boards ulx3s --jobs 2 --heap 6g --out build/perturb/Q-pairs > $O/ulx3s.out 2>&1
$J -Xmx1g -cp $O/rr.jar to.etc.rr.bench.Perturb --compare build/perturb/P-rs build/perturb/Q-pairs 2>&1 | grep -i -A3 ulx3s
echo "$(date '+%F %T') all done"
