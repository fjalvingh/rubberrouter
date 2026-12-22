#!/bin/bash
# mbneck.sh PID (2026-12-08, 23:45; the user: the machine is mine till 09:00): when face2.sh (PID) has ended, the
# whole mainboard with pairs alone, without (mb-n8-p S) and with -Dwe.pairs.neck=true (mb-n8-k S), seeds 0 to 2,
# rr-neck.jar (19:21, both), --heat 8 under -Xmx16g (mb-n7-d0: 1:41, 18 GB), two at a time when 40 GB are free,
# else one after the other. ETH_TRD3 at J1603 was lost in 6 of 8 whole runs; the J1604 subset lays it with the neck.
cd REPO
E=build/eval-2026-11-17; N=$E/night8; JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
while [ -d /proc/$1 ]; do sleep 30; done
avail() { awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo; }
mb() { # NAME SEED PROPS
  O=$E/$1; mkdir -p $O; cp $N/rr-neck.jar $O/rr.jar; echo "$3 --seed $2 (heat 8, 16g)" > $O/props.txt; git log --oneline -1 > $O/commit.txt
  echo "$(date +%T) start $1 ($(avail) GB available)"
  /usr/bin/time -v -o $O/time.txt $JAVA -Dwe.check.local=true $3 -Xmx16g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -Xlog:gc:file=$O/gc.log \
    -cp $O/rr.jar to.etc.rr.bench.DumpRoute $O/mainboard.json boards-large/omnibone-mainboard.dsn -o $O/mainboard.ses \
    --workers 4 --portfolio 8 --heat 8 --seed $2 > $O/mainboard.log 2>&1; echo "$(date +%T) $1 rc $?"
  bash $E/tools/kicad_check.sh $O $O/mainboard.ses > $O/kicad_check.out 2>&1
  echo "$1: $(grep -E 'connections routed' $O/mainboard.log | cut -d' ' -f1) | $(grep -E '^error|ratsnest' $O/kicad_check.out | tr '\n' ' ')"
  grep -E '^ +\S[^:]*: routed as a pair|^ +\S[^:]*: (routed as two|not routed)' $O/mainboard.log | sed 's/^ *//' | cut -c1-110
  grep -E 'Maximum resident|Elapsed' $O/time.txt; }
P="-Dwe.pairs=true -Dwe.pairs.debug=true"
for s in 0 1 2; do
  if [ $(avail) -ge 40 ]; then mb mb-n8-p$s $s "$P" & mb mb-n8-k$s $s "$P -Dwe.pairs.neck=true" & wait
  else mb mb-n8-p$s $s "$P"; mb mb-n8-k$s $s "$P -Dwe.pairs.neck=true"; fi
done
echo "== mbneck done $(date '+%F %T')"
