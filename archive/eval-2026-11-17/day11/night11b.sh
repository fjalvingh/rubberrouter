#!/bin/bash
# night11b.sh (2026-12-12 00:14): night11 again with the two faults of T8 stage 2 fixed (kept pair copper one
# obstacle a segment, as KiCad checks an area rule; kept traces at stage 1's widths). Seeds 2 then 1, one at a
# time (night11 had them side by side: seed 1 killed by the kernel for memory at 22:24). day11/rr-pf4.jar.
cd REPO; E=build/eval-2026-11-17; N=$E/day11
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
one() { # RUN SEED
  O=$E/$1; mkdir -p $O; cp $N/rr-pf4.jar $O/rr.jar
  echo "$(date '+%F %T') start $1 ($(awk '/MemAvailable/{printf "%.0f", $2/1048576}' /proc/meminfo) GB available)"
  /usr/bin/time -v -o $O/time.txt $JAVA -Dwe.check.local=true -Dwe.pairs=true -Dwe.pairs.neck=true -Xmx16g \
    -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -Xlog:gc:file=$O/gc.log -cp $O/rr.jar to.etc.rr.bench.DumpRoute \
    $O/mainboard.json boards-large/omnibone-mainboard.dsn -o $O/mainboard.ses --portfolio 8 --workers 8 --heat 8 --seed $2 \
    > $O/mainboard.log 2>&1 < /dev/null
  echo "$(date '+%F %T') $1 rc $?"
  $E/tools/kicad_check.sh $O $O/mainboard.ses > $O/kicad_check.out 2>&1
  echo "$1: $(grep -m1 -E 'connections routed' $O/mainboard.log | cut -c1-70) | $(grep -E 'laid alone' $O/mainboard.log | sed 's/.*laid alone/laid alone/' | cut -c1-90) | $(grep -E '^error|ratsnest' $O/kicad_check.out | tr '\n' ' ' | cut -c1-220) | $(grep -E 'Elapsed' $O/time.txt | sed 's/.*): //')"
  date > $O/run.end
}
echo "== night11b start $(date '+%F %T')"
one mb-n11-b2 2; one mb-n11-b1 1
echo "== night11b done $(date '+%F %T')"
date > $N/night11b.end
