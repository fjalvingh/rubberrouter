#!/bin/bash
# night11.sh (2026-12-11, the user: "the mainboard runs are OK for the night"): T8 stage 2 checked against the night
# of 12-10/11's locked runs (mb-n10-o1, -o2: the router's own pairs, laid alone, locked by KiCad, then routed: KiCad
# 33 and 35 open). The whole mainboard with -Dwe.pairs (two stages in the router, b1df3b8, day11/rr-pf.jar) and the
# neck (as own/pN were laid), seeds 1 and 2, --workers 8 --heat 8 under -Xmx16g, two at a time; KiCad's check after.
cd REPO; E=build/eval-2026-11-17; N=$E/day11
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
one() { # RUN SEED
  O=$E/$1; mkdir -p $O; cp $N/rr-pf.jar $O/rr.jar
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
echo "== night11 start $(date '+%F %T')"
one mb-n11-a1 1 & one mb-n11-a2 2 & wait
echo "== night11 done $(date '+%F %T')"
date > $N/night11.end
