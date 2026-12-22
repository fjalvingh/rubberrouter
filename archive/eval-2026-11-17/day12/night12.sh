#!/bin/bash
# night12.sh (2026-12-12, T8 step 4, the neck only where needed): the whole mainboard as whole.sh but the neck OFF,
# -Dwe.pairs.others=10, heat 8, 8 workers, -Xmx16g, day12/rr-o2.jar; seeds 1 and 2 one after the other, against mb-n12-o1/-o2
# (the neck on). The user, 2026-12-12 16:25: "Yes" to these two tonight; the start when the user says so.
cd REPO; E=build/eval-2026-11-17
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
one() {
O=$E/$RUN; mkdir -p $O; cp $E/day12/rr-o2.jar $O/rr.jar
echo "$(date '+%F %T') start $RUN ($(awk '/MemAvailable/{printf "%.0f", $2/1048576}' /proc/meminfo) GB available)"
/usr/bin/time -v -o $O/time.txt $JAVA -Dwe.check.local=true -Dwe.pairs=true -Dwe.pairs.neck=false -Dwe.pairs.others=10 -Xmx16g \
  -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -Xlog:gc:file=$O/gc.log -cp $O/rr.jar to.etc.rr.bench.DumpRoute \
  $O/mainboard.json boards-large/omnibone-mainboard.dsn -o $O/mainboard.ses --portfolio 8 --workers 8 --heat 8 --seed $SEED \
  > $O/mainboard.log 2>&1 < /dev/null
echo "$(date '+%F %T') $RUN rc $?"
$E/tools/kicad_check.sh $O $O/mainboard.ses > $O/kicad_check.out 2>&1
echo "$RUN: $(grep -m1 -E 'connections routed' $O/mainboard.log | cut -c1-70) | $(grep -E 'laid alone' $O/mainboard.log | sed 's/.*laid alone/laid alone/' | cut -c1-200) | $(grep -E '^error|ratsnest' $O/kicad_check.out | tr '\n' ' ' | cut -c1-220) | $(grep -E 'Elapsed' $O/time.txt | sed 's/.*): //')"
date > $O/run.end
}

for SEED in 1 2; do RUN=mb-n12-k$SEED; one; done
date > $E/day12/night12.end
