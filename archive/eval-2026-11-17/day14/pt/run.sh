#!/bin/bash
# run.sh: the perturbed bench for the kernel fix (RelaxKernel.inside, 0ca681a), 2026-12-14 night, on pere.
# rr-fix.jar = HEAD b13826b; rr-ctl.jar = the same with RelaxKernel.class of 0ca681a^ (the only class that differs).
# P-ctl starts at once with 2 jobs (the user works until about 23:15: 16 GB); P-fix starts at 23:15 or later with
# jobs of 6 GB by the memory then available (at most 6). Then P-ctl -> P-fix.
cd REPO; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java; D=build/eval-2026-11-17/day14/pt
avail() { awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo; }
set1() { N=$1; W=$2; JOBS=$3; O=build/perturb/$N; mkdir -p $O
  echo "== $N with $W, $JOBS jobs, $(date '+%F %T'), $(avail) GB available"
  $J -Xmx1g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $D/$W to.etc.rr.bench.Perturb --jobs $JOBS --heap 6g --out $O > $O.log 2>&1
  echo "== $N done $(date '+%F %T') exit $?"; tail -1 $O.log; grep '^\[' $O.log | grep -v ' 0 violations' | cut -c1-160; }
set1 P-ctl rr-ctl.jar 2 > $D/ctl.out 2>&1 &
C=$!
while [ $(date +%H%M) -lt 2315 ] && [ $(date +%H) -ge 12 ]; do sleep 60; done
A=$(avail); JF=$(( (A-5)/6 )); [ $JF -gt 6 ] && JF=6; [ $JF -lt 1 ] && JF=1
set1 P-fix rr-fix.jar $JF > $D/fix.out 2>&1
wait $C
cat $D/ctl.out $D/fix.out
echo "-- P-ctl -> P-fix"
$J -Xmx1g -cp $D/rr-fix.jar to.etc.rr.bench.Perturb --compare build/perturb/P-ctl build/perturb/P-fix 2>&1 | grep -v '^A = \|^$' | cut -c1-260
echo "== all done $(date '+%F %T')"
