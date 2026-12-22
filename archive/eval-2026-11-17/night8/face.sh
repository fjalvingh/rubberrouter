#!/bin/bash
# face.sh (2026-12-08): -Dwe.pairs.faceApart=8 on the mainboard's nine pairs alone (round/mb18.nets, plane vias,
# 4 GB, 2.5 min a run), against the same jar without it, seeds 0 to 2. Starts when Glasgow (pid $1) has ended:
# the user's limit of 16 to 18 GB for all runs together. Two runs at a time (8 GB).
cd REPO; N=build/eval-2026-11-17/night8; S=build/eval-2026-11-17/scratch-2026-12-06/round
U=build/eval-2026-11-17/scratch-2026-12-06/u8
while [ -d /proc/$1 ]; do sleep 30; done
echo "== start $(date '+%F %T') $(awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo) GB available"
one() { /usr/bin/time -f "%e s %M KB" -o $S/$1.time java -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$S/hd -Dwe.pairs=true -Dwe.pairs.debug=true -Dfanout=true $2 \
  -cp $U/cls2:$N/rr-face.jar to.etc.rr.bench.RouteSome $S/$1.ses $S/mb18.nets boards-large/omnibone-mainboard.dsn --workers 2 --portfolio 8 --seed $3 > $S/$1.log 2>&1
  echo "$1 ($2, seed $3): $(grep -E 'routed,' $S/$1.log | cut -d, -f1); $(grep -c '^  pair .*: routed as a pair' $S/$1.log) routed as a pair; $(cat $S/$1.time)"
  grep -E '^  unrouted|^  pair /mpu/ETH_TRD[13]|^pair /mpu/ETH_TRD[0-3] end J1603|ends facing another' $S/$1.log | sed -E 's/ anchor .*//' | cut -c1-200; }
for s in 0 1 2; do one fc$s "" $s & one fk$s "-Dwe.pairs.faceApart=8" $s & wait; done
echo "== face done $(date '+%F %T')"
