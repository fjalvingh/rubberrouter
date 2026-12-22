#!/bin/bash
# face2.sh PID (2026-12-08, 23:10): when bench.sh (PID) has ended: faceApart where ETH_TRD3 is lost. The J1604
# subset (night8/j1604.nets) loses ETH_TRD3 at J1603 on every seed, pairs alone (jp) and with the three (j3);
# the nine pairs alone do not (face.sh: the same SES with and without). Here jf: pairs alone with
# -Dwe.pairs.faceApart=8, seeds 0 to 2, against jp0 to jp2; 4 GB a run, two at a time (5 min a run).
cd REPO; N=build/eval-2026-11-17/night8; U=build/eval-2026-11-17/scratch-2026-12-06/u8
while [ -d /proc/$1 ]; do sleep 30; done
mkdir -p $N/j1604 $N/hd
echo "== start $(date '+%F %T') $(awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo) GB available"
one() { /usr/bin/time -f "%e s %M KB" -o $N/j1604/$1.time java -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$N/hd -Dwe.pairs=true -Dwe.pairs.debug=true -Dfanout=true $2 \
  -cp $U/cls2:$N/rr-face.jar to.etc.rr.bench.RouteSome $N/j1604/$1.ses $N/j1604.nets boards-large/omnibone-mainboard.dsn --workers 2 --portfolio 8 --seed $3 > $N/j1604/$1.log 2>&1
  echo "$1 ($2, seed $3): $(grep -E 'routed,' $N/j1604/$1.log | cut -d, -f1); $(grep -c '^  pair .*: routed as a pair' $N/j1604/$1.log) routed as a pair; $(cat $N/j1604/$1.time)"
  grep -E '^  unrouted' $N/j1604/$1.log | cut -c1-230; }
one jf0 "-Dwe.pairs.faceApart=8" 0 & one jf1 "-Dwe.pairs.faceApart=8" 1 & wait
one jf2 "-Dwe.pairs.faceApart=8" 2
echo "== face2 done $(date '+%F %T')"
