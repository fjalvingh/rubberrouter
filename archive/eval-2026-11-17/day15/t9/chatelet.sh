#!/bin/bash
# chatelet.sh (2026-12-15 night, on chatelet): the trial -Dwe.t9.repSettle judged further.
# 1. the perturbed bench with rr-repsettle.jar, switch off (P-rs0) then on (P-rs), 5 jobs of 6 GB each (seed 4 of
#    the mainboard runs beside it, 14 GB); then P-rs0 -> P-rs.
# 2. the control: the mainboard seeds 0 and 1 from night15's checkpoints with the switch off, side by side
#    (rest.sh control ... "" 0 / 1), against night15's ends and the trial's times.
cd REPO; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
T=build/eval-2026-11-17/day15/t9; JAR=$PWD/$T/rr-repsettle.jar
set1() { N=$1; O=build/perturb/$N; mkdir -p $O; shift
  echo "== $N ($*) $(date '+%F %T')"
  $J -Xmx1g "$@" -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $JAR to.etc.rr.bench.Perturb --jobs 5 --heap 6g --out $O > $O.log 2>&1
  echo "== $N done $(date '+%F %T') exit $?"; tail -1 $O.log; grep '^\[' $O.log | grep -v ' 0 violations' | cut -c1-160; }
set1 P-rs0
set1 P-rs -Dwe.t9.repSettle=true
echo "-- P-rs0 -> P-rs"
$J -Xmx1g -cp $JAR to.etc.rr.bench.Perturb --compare build/perturb/P-rs0 build/perturb/P-rs 2>&1 | grep -v '^A = \|^$' | cut -c1-260
echo "== control starts $(date '+%F %T'), $(free -g | awk '/Mem/{print $7}') GB available"
$T/rest.sh control $JAR "" 0 & A=$!
$T/rest.sh control $JAR "" 1 & B=$!
wait $A $B
cat $T/control/ends.txt
echo "== all done $(date '+%F %T')"
