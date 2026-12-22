#!/bin/bash
# whole.sh RUN SEED [WAITFILE] (2026-12-12, T8 step 4): the whole mainboard with the pairs laid first and
# -Dwe.pairs.others=10, the neck on, as night11b.sh (heat 8, 8 workers, -Xmx16g), day12/rr-o2.jar (the meander fix in); against
# mb-n11-b<SEED>. Waits for WAITFILE first if given (the stage-1 runs of s4b.sh). The user, 2026-12-12: one now.
cd REPO; E=build/eval-2026-11-17
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
if [ -n "$3" ]; then until [ -e "$3" ]; do sleep 20; done; fi
O=$E/$1; mkdir -p $O; cp $E/day12/rr-o2.jar $O/rr.jar
echo "$(date '+%F %T') start $1 ($(awk '/MemAvailable/{printf "%.0f", $2/1048576}' /proc/meminfo) GB available)"
/usr/bin/time -v -o $O/time.txt $JAVA -Dwe.check.local=true -Dwe.pairs=true -Dwe.pairs.neck=true -Dwe.pairs.others=10 -Xmx16g \
  -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -Xlog:gc:file=$O/gc.log -cp $O/rr.jar to.etc.rr.bench.DumpRoute \
  $O/mainboard.json boards-large/omnibone-mainboard.dsn -o $O/mainboard.ses --portfolio 8 --workers 8 --heat 8 --seed $2 \
  > $O/mainboard.log 2>&1 < /dev/null
echo "$(date '+%F %T') $1 rc $?"
$E/tools/kicad_check.sh $O $O/mainboard.ses > $O/kicad_check.out 2>&1
echo "$1: $(grep -m1 -E 'connections routed' $O/mainboard.log | cut -c1-70) | $(grep -E 'laid alone' $O/mainboard.log | sed 's/.*laid alone/laid alone/' | cut -c1-200) | $(grep -E '^error|ratsnest' $O/kicad_check.out | tr '\n' ' ' | cut -c1-220) | $(grep -E 'Elapsed' $O/time.txt | sed 's/.*): //')"
date > $O/run.end
