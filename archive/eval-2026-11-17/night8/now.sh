#!/bin/bash
# now.sh (2026-12-08): the queue of face.sh, after.sh, neck.sh and bench.sh at once, beside Glasgow, once the user
# gives the machine free (about 22:00). Four subset runs at a time (4 GB each) and the bench beside them (6 GB, one
# board at a time): about 22 GB besides Glasgow's 17. Most important first: faceApart and the neck on the pairs alone,
# then the J1604 subset (with and without the neck), then KiCad, the tests. The same output places as the queued
# scripts, so night8/read.py reads either.
cd REPO
N=build/eval-2026-11-17/night8; S=build/eval-2026-11-17/scratch-2026-12-06/round; U=build/eval-2026-11-17/scratch-2026-12-06/u8
B=build/eval-2026-11-17/scratch-2026-12-06/bench-cb; O=$N/neck
mkdir -p $N/hd $N/j1604 $O $S/hd
echo "== start $(date '+%F %T') $(awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo) GB available"
P3="-Dwe.pairs.viaAhead=-0.5 -Dwe.pairs.boneFirst=true -Dwe.pairs.again=true -Dwe.pairs.again.passes=1"
K="-Dwe.pairs.neck=true"
one() { # DIR NAME JAR PROPS SEED NETS
  /usr/bin/time -f "%e s %M KB" -o $1/$2.time java -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$N/hd -Dwe.pairs=true -Dwe.pairs.debug=true -Dfanout=true $4 \
    -cp $U/cls2:$3 to.etc.rr.bench.RouteSome $1/$2.ses $6 boards-large/omnibone-mainboard.dsn --workers 2 --portfolio 8 --seed $5 > $1/$2.log 2>&1
  echo "$(date +%T) $2 ($4, seed $5): $(grep -E 'routed,' $1/$2.log | cut -d, -f1); $(grep -c '^  pair .*: routed as a pair' $1/$2.log) routed as a pair; $(cat $1/$2.time)"; }
lane() { while [ "$(jobs -rp | wc -l)" -ge 5 ]; do wait -n; done; one "$@" & } # (4 lanes and the bench)
# the bench check of taking viaPitches.late out, beside the subsets (one board at a time, 6 GB)
( bash $B/run1.sh before at > /dev/null; bash $B/run1.sh nolate before > $N/bench.out 2>&1; echo "$(date +%T) bench done" ) &
for s in 0 1 2; do lane $S fc$s $N/rr-face.jar "" $s $S/mb18.nets; lane $S fk$s $N/rr-face.jar "-Dwe.pairs.faceApart=8" $s $S/mb18.nets; done
lane $O nkoff0 $N/rr-neck.jar "" 0 $S/mb18.nets
for s in 0 1 2; do lane $O nk$s $N/rr-neck.jar "$K" $s $S/mb18.nets; done
for s in 0 1 2; do lane $N/j1604 jp$s $N/rr-face.jar "" $s $N/j1604.nets; lane $O jn$s $N/rr-neck.jar "$K" $s $N/j1604.nets; done
for s in 0 1 2; do lane $N/j1604 j3$s $N/rr-face.jar "$P3" $s $N/j1604.nets; done
wait
if cmp -s $O/nkoff0.ses $S/fc0.ses; then echo "nkoff0: the same SES as fc0"; else echo "nkoff0: SES DIFFERS from fc0"; fi
for r in nk0 jn0; do echo "== KiCad $r"; mkdir -p $O/k-$r; bash build/eval-2026-11-17/tools/kicad_check.sh $O/k-$r $O/$r.ses 2>&1 | tail -25; done
./gradlew -q test > $N/test.log 2>&1; echo "tests rc $?"
python3 -I -c "
import glob,re
t=f=e=0
for p in glob.glob('build/test-results/test/*.xml'):
    m=re.search(r'tests=\"(\d+)\" skipped=\"\d+\" failures=\"(\d+)\" errors=\"(\d+)\"',open(p).read(2000)); t+=int(m[1]); f+=int(m[2]); e+=int(m[3])
print('tests',t,'failures',f,'errors',e)" | tee -a $N/after.out
echo "== now done $(date '+%F %T')"
