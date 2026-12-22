#!/bin/bash
# night14.sh (prepared 2026-12-13, NOT started: for a night the user gives): the whole mainboard with rr-o5.jar at
# the price 0 (-Dwe.pairs.others=0; everything else as night13's neck-off runs, mb-n13-d0..d4: KiCad 18.0 open
# at price 10), seeds 0 to 4, heat 8, 8 workers, -Xmx16g, each with the KiCad check: whether the price is still
# needed. Then Glasgow whole with the pairs stage (rr-o5, price 10, pairs.loose, -Dwe.pairs.stop=false, seed 0,
# heat 8, -Xmx16g): what our J6 and the other pairs cost the rest, against glasgow-n10-v (3 open, no pairs) and
# glasgow-n10-hv (10 open, the designers' pairs locked). Queue day13/night14.queue; worker a now, worker b from 23:00.
# 2026-12-13 (the user): Glasgow first in the queue; worker a started at once (one run at a time, the rest of the
# memory for day tests); a second worker in this afternoon's window of about 5 hours (the whole machine) and tonight.
cd REPO; E=build/eval-2026-11-17
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
one() { RUN=$1; SEED=$2; EXTRA=$3; O=$E/$RUN; B=mainboard; D=omnibone-mainboard; case $RUN in glasgow*) B=glasgow; D=glasgow;; esac; mkdir -p $O; cp $E/day12/rr-o5.jar $O/rr.jar; echo "$SEED $EXTRA" > $O/props.txt
  echo "$(date '+%F %T') start $RUN ($(awk '/MemAvailable/{printf "%.0f", $2/1048576}' /proc/meminfo) GB available)"
  /usr/bin/time -v -o $O/time.txt $JAVA -Dwe.check.local=true -Dwe.pairs=true $EXTRA -Xmx16g \
    -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -Xlog:gc:file=$O/gc.log -cp $O/rr.jar to.etc.rr.bench.DumpRoute \
    $O/$B.json boards-large/$D.dsn -o $O/$B.ses --portfolio 8 --workers 8 --heat 8 --seed $SEED \
    > $O/$B.log 2>&1 < /dev/null
  echo "$(date '+%F %T') $RUN rc $?"
  $E/tools/kicad_check.sh $O $O/$B.ses $D > $O/kicad_check.out 2>&1
  echo "$RUN: $(grep -m1 -E 'connections routed' $O/$B.log | cut -c1-70) | $(grep -E 'laid alone' $O/$B.log | sed 's/.*laid alone/laid alone/' | cut -c1-200) | $(grep -E '^error|ratsnest' $O/kicad_check.out | tr '\n' ' ' | cut -c1-220) | $(grep -E 'Elapsed' $O/time.txt | sed 's/.*): //')"
  date > $O/run.end; }
# A worker takes runs from day13/night14.queue (RUN SEED EXTRA) under a lock; two workers (2 x 18 GB) only in the
# window the user gives (night13's was 23:00 to 09:00). No run starts after 07:15, so it ends by 09:00.
W=${1:-a}; Q=$E/day13/night14.queue; DAY=$(date +%F)
# (started in the day: the 07:15 rule holds from the next morning; a file day13/night14.stop ends a worker before its next run)
while true; do
  [ -e $E/day13/night14.stop ] && { echo "$(date '+%F %T') worker $W: stop file, no new run"; break; }
  [ $(date +%F) != $DAY ] && [ $(date +%H%M) -ge 0715 ] && [ $(date +%H%M) -lt 1200 ] && { echo "$(date '+%F %T') worker $W: past 07:15, no new run"; break; }
  LINE=$(flock $Q.lock bash -c "head -1 $Q; sed -i 1d $Q")
  [ -z "$LINE" ] && break
  set -- $LINE; one $1 $2 "${*:3}"
done
echo "$(date '+%F %T') worker $W done"; date > $E/day13/night14-$W.end
