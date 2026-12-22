#!/bin/bash
# prenight.sh (2026-12-12 20:30): the full suite and the J1604 subset with rr-o5 (the fix of the zero-length
# piece); night13 starts only if the suite passes (the user's "Yes" to night13 tonight).
cd REPO; E=build/eval-2026-11-17; N=$E/day12; O=$N/chk
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
say() { echo "$(date '+%F %T') $*"; }
$JAVA -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$N/hd -Dwe.pairs=true -Dfanout=true \
  -cp $E/scratch-2026-12-06/u8/cls2:$N/rr-o5.jar to.etc.rr.bench.RouteSome $O/j5.ses $E/night8/j1604.nets boards-large/omnibone-mainboard.dsn --workers 2 --portfolio 8 --seed 0 > $O/j5.log 2>&1 < /dev/null &
J=$!
./gradlew -q test -Pforks=3 > $O/suite5.out 2>&1; RC=$?
T=$(python3 -c "
import glob,re
t=f=e=0
for p in glob.glob('build/test-results/test/*.xml'):
    s=open(p).read(); m=re.search(r'tests=\"(\d+)\" skipped=\"\d+\" failures=\"(\d+)\" errors=\"(\d+)\"',s)
    if m: t+=int(m.group(1)); f+=int(m.group(2)); e+=int(m.group(3))
print(t,f,e)")
say "suite rc $RC: tests failures errors $T"
wait $J
say "j5: $(grep -E 'routed,' $O/j5.log | cut -d, -f1) | $(grep -o 'laid alone first[^;]*; [^;]*' $O/j5.log | head -1 | cut -c1-200)"
if [ $RC -ne 0 ]; then say "suite failed: night13 not started"; exit 1; fi
say "starting night13 (worker a; worker b from 23:00)"
$N/night13b.sh > $N/night13b.out 2>&1 &
$N/night13.sh a > $N/night13.out 2>&1
wait
