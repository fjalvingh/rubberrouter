#!/bin/bash
# night13.sh (prepared 2026-12-12, NOT started: for a night the user gives): the whole mainboard with rr-o5.jar (rr-o4 and the fix of the zero-length piece)
# (boneFirst, viaAhead=-0.5 by default with pairs; Drc by copper; pairs.neckNeeded; the neck off), the pairs laid
# first at price 10, heat 8, 8 workers, -Xmx16g, one run after the other (18 GB), each with the KiCad
# check. The neck off (pairs.neckNeeded: on the mainboard no pair needs it) and on (pairs.neck=true), seeds 1 and 2,
# 4 x 1.5 h. Against mb-n12-k1, -k2 (neck off) and mb-n12-o1, -o2 (neck on), rr-o2: no boneFirst / viaAhead, Drc by
# the centre line. Changed 2026-12-12 19:50 (the user: "Do both") after the neck off cost 7 open on rr-o2.
cd REPO; E=build/eval-2026-11-17
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
one() { RUN=$1; SEED=$2; EXTRA=$3; O=$E/$RUN; mkdir -p $O; cp $E/day12/rr-o5.jar $O/rr.jar
  echo "$(date '+%F %T') start $RUN ($(awk '/MemAvailable/{printf "%.0f", $2/1048576}' /proc/meminfo) GB available)"
  /usr/bin/time -v -o $O/time.txt $JAVA -Dwe.check.local=true -Dwe.pairs=true -Dwe.pairs.others=10 $EXTRA -Xmx16g \
    -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -Xlog:gc:file=$O/gc.log -cp $O/rr.jar to.etc.rr.bench.DumpRoute \
    $O/mainboard.json boards-large/omnibone-mainboard.dsn -o $O/mainboard.ses --portfolio 8 --workers 8 --heat 8 --seed $SEED \
    > $O/mainboard.log 2>&1 < /dev/null
  echo "$(date '+%F %T') $RUN rc $?"
  $E/tools/kicad_check.sh $O $O/mainboard.ses > $O/kicad_check.out 2>&1
  echo "$RUN: $(grep -m1 -E 'connections routed' $O/mainboard.log | cut -c1-70) | $(grep -E 'laid alone' $O/mainboard.log | sed 's/.*laid alone/laid alone/' | cut -c1-200) | $(grep -E '^error|ratsnest' $O/kicad_check.out | tr '\n' ' ' | cut -c1-220) | $(grep -E 'Elapsed' $O/time.txt | sed 's/.*): //')"
  date > $O/run.end; }
# A worker takes runs from day12/night13.queue (RUN SEED EXTRA) under a lock; from 23:00 a second worker (the user:
# "You will be able to run more in parallel when I'm done with the PC, which I expect will be around 23:00. You will
# then be able to use it until around 9:00"). No run starts after 07:15, so it ends by 09:00.
W=${1:-a}; Q=$E/day12/night13.queue
while true; do
  [ $(date +%H%M) -ge 0715 ] && [ $(date +%H%M) -lt 1200 ] && { echo "$(date '+%F %T') worker $W: past 07:15, no new run"; break; }
  LINE=$(flock $Q.lock bash -c "head -1 $Q; sed -i 1d $Q")
  [ -z "$LINE" ] && break
  set -- $LINE; one $1 $2 "${*:3}"
done
echo "$(date '+%F %T') worker $W done"; date > $E/day12/night13-$W.end
