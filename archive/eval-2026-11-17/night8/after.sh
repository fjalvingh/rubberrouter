#!/bin/bash
# after.sh PID (2026-12-08): when face.sh (PID) has ended: (1) the J1604 subset (night8/j1604.nets, 51 nets: the nine
# pairs, the nets with a pad along the PCIe pairs' path x 137-150, y 83-126, and those whose copper crossed it in
# mb-n7-pa0b or mainboard-pairs4), plane vias, 4 GB: does the drawing put two pairs too near there (as on the
# whole board: "broke a rule there: spacing ... (pair)")? Pairs alone and with the three, seeds 0 to 2, two at a
# time. (2) The test suite (the faceApart change). The user's limit: 16 to 18 GB for all runs together.
cd REPO; N=build/eval-2026-11-17/night8; U=build/eval-2026-11-17/scratch-2026-12-06/u8
while [ -d /proc/$1 ]; do sleep 30; done
mkdir -p $N/j1604 $N/hd
echo "== start $(date '+%F %T') $(awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo) GB available"
P3="-Dwe.pairs.viaAhead=-0.5 -Dwe.pairs.boneFirst=true -Dwe.pairs.again=true -Dwe.pairs.again.passes=1"
one() { /usr/bin/time -f "%e s %M KB" -o $N/j1604/$1.time java -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$N/hd -Dwe.pairs=true -Dwe.pairs.debug=true -Dfanout=true $2 \
  -cp $U/cls2:$N/rr-face.jar to.etc.rr.bench.RouteSome $N/j1604/$1.ses $N/j1604.nets boards-large/omnibone-mainboard.dsn --workers 2 --portfolio 8 --seed $3 > $N/j1604/$1.log 2>&1
  echo "$1 ($2, seed $3): $(grep -E 'routed,' $N/j1604/$1.log | cut -d, -f1); $(grep -c '^  pair .*: routed as a pair' $N/j1604/$1.log) routed as a pair; $(cat $N/j1604/$1.time)"
  grep -E '^  unrouted' $N/j1604/$1.log | cut -c1-230; }
for s in 0 1 2; do one jp$s "" $s & one j3$s "$P3" $s & wait; done
echo "== j1604 done $(date '+%F %T')"
./gradlew -q test > $N/test.log 2>&1; echo "tests rc $?"
python3 -I -c "
import glob,re
t=f=e=0
for p in glob.glob('build/test-results/test/*.xml'):
    m=re.search(r'tests=\"(\d+)\" skipped=\"\d+\" failures=\"(\d+)\" errors=\"(\d+)\"',open(p).read(2000)); t+=int(m[1]); f+=int(m[2]); e+=int(m[3])
print('tests',t,'failures',f,'errors',e)"
echo "== after done $(date '+%F %T')"
