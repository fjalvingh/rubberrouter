#!/bin/bash
# neck4.sh (2026-12-09): neck3.sh on rr-f.jar (the own-wire stretches with flat ends). night8/neck2.sh again on day9/rr-f.jar (the day's correctness fixes): the pairs alone and
# the J1604 subset, with the neck and without, two at a time (4 GB each). Each SES against night8/neck2's.
cd REPO; N=build/eval-2026-11-17/night8; S=build/eval-2026-11-17/scratch-2026-12-06/round
U=build/eval-2026-11-17/scratch-2026-12-06/u8; D=build/eval-2026-11-17/day9; O=$D/neck4
mkdir -p $O $D/hd
echo "== start $(date '+%F %T') $(awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo) GB available"
one() { # NAME PROPS SEED NETS
  /usr/bin/time -f "%e s %M KB" -o $O/$1.time java -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D/hd -Dwe.pairs=true -Dwe.pairs.debug=true -Dfanout=true $2 \
    -cp $U/cls2:$D/rr-f.jar to.etc.rr.bench.RouteSome $O/$1.ses $4 boards-large/omnibone-mainboard.dsn --workers 2 --portfolio 8 --seed $3 > $O/$1.log 2>&1
  echo "$1 ($2, seed $3): $(grep -E 'routed,' $O/$1.log | cut -d, -f1); $(grep -c '^  pair .*: routed as a pair' $O/$1.log) routed as a pair; $(cat $O/$1.time)"
  grep -E '^  unrouted|^  pair .*(left open|not routed)' $O/$1.log | sed -E 's/ anchor .*//' | cut -c1-260; }
K="-Dwe.pairs.neck=true"
one nkoff0 "" 0 $S/mb18.nets & one nk0 "$K" 0 $S/mb18.nets & wait
one nk1 "$K" 1 $S/mb18.nets & one nk2 "$K" 2 $S/mb18.nets & wait
one jn0 "$K" 0 $N/j1604.nets & one jn1 "$K" 1 $N/j1604.nets & wait
one jn2 "$K" 2 $N/j1604.nets
for r in nkoff0 nk0 nk1 nk2 jn0 jn1 jn2; do if cmp -s $O/$r.ses $N/neck2/$r.ses; then echo "$r: the same SES as before"; else echo "$r: SES DIFFERS from before"; fi; done
echo "== neck4 done $(date '+%F %T')"
