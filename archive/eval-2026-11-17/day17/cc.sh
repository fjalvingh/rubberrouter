#!/bin/bash
# cc.sh (2026-12-17, pere): rr-cc2.jar, we.t9.cutCopper on (off is byte for byte, bench-cc.sh: not run again).
# 1. ulx3s whole with pairs.leaveWays, seeds 0 to 2, two at a time, 8 GB, 4 workers; against ul-lw-s* (KiCad 5, 4, 5) and u4-s* (4, 3, 8)
# 2. the perturbed bench without ulx3s (its baseline is from before the pairs), jobs of 6 GB by the memory free, at most 6; against P-rs
cd REPO; N=build/eval-2026-11-17/day17; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
avail() { awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo; }
run() { echo "$(date '+%F %T') start s$1"; JAR=rr-cc2.jar bash $N/brd2.sh ul-cc-s$1 ulx3s 8g "-Dwe.pairs.leaveWays=true -Dwe.t9.cutCopper=true" --workers 4 --portfolio 8 --seed $1; echo "$(date '+%F %T') end s$1"; }
( run 0; run 1 ) & run 2 & wait
grep "^ul-cc\|^ul-lw" $N/results.txt
A=$(avail); K=$(( (A-6)/6 )); [ $K -gt 6 ] && K=6; [ $K -lt 1 ] && K=1
O=build/perturb/P-cc; mkdir -p $O; echo "$(date '+%F %T') P-cc, $K jobs, $A GB available"
$J -Xmx1g -Dwe.t9.cutCopper=true -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $N/rr-cc2.jar to.etc.rr.bench.Perturb --jobs $K --heap 6g --out $O \
  --boards "ALU,Micromouse2026PCB,RAM Selector Tree,Word of RAM,blinkSP1,km11g-big,km11g-small,omnibone-bareboard" > $O.log 2>&1
echo "$(date '+%F %T') P-cc done, exit $?"; tail -1 $O.log; grep '^\[' $O.log | grep -v ' 0 violations' | cut -c1-160
$J -Xmx1g -cp $N/rr-cc2.jar to.etc.rr.bench.Perturb --compare build/perturb/P-rs $O 2>&1 | grep -v '^A = \|^$' | cut -c1-260
echo "$(date '+%F %T') all done"
