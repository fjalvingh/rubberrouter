#!/bin/bash
# the stirred runs of three boards, jar o1, without and with -Dwe.planes.offPads (2 jobs, 6 GB each)
cd REPO; D=build/eval-2026-11-17/day18; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
for v in off on; do SW=false; [ $v = on ] && SW=true
  echo "$v start $(date +%H:%M)"
  $J -Dwe.planes.offPads=$SW -Xmx1g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D/hd -cp $D/rr-o1.jar to.etc.rr.bench.Perturb --boards km11g-small,km11g-big,ulx3s --jobs 2 --heap 6g --out build/perturb/S-o1$v > $D/stir-o1$v.log 2>&1 < /dev/null
  echo "$v done $(date +%H:%M) rc $?"
done
$J -Xmx1g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D/hd -cp $D/rr-o1.jar to.etc.rr.bench.Perturb --compare build/perturb/S-o1off build/perturb/S-o1on > $D/stir-o1.cmp 2>&1
echo "end $(date +%H:%M)" > $D/stir-o1.end
