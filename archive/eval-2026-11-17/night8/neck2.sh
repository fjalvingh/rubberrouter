#!/bin/bash
# neck2.sh (2026-12-09, 05:00): neck.sh again on rr-neck2.jar, the pair check drawing another pair's wide trace narrow in its neck (mb-n8-k1: ETH_TRD2 left open at J1601). Each SES against neck/; nkoff0 against fc0. Starts when the jar is there.
# on night8/rr-neck.jar. Starts when after.sh (PID) has ended (the user's limit: 16 to 18 GB for all runs; two
# 4 GB runs at a time). (1) nkoff0: the switch off, the nine pairs alone, seed 0: its SES must be the same as
# face.sh's fc0 (rr-face.jar). (2) nk0 to nk2: the nine pairs alone with the switch (against fc0 to fc2).
# (3) jn0 to jn2: the J1604 subset with the switch (against after.sh's jp0 to jp2). KiCad's check of nk0 and jn0.
cd REPO; N=build/eval-2026-11-17/night8; S=build/eval-2026-11-17/scratch-2026-12-06/round
U=build/eval-2026-11-17/scratch-2026-12-06/u8; O=$N/neck2
while [ ! -f $N/rr-neck2.jar ]; do sleep 30; done; sleep 30 # (the copy done)
mkdir -p $O $N/hd
echo "== start $(date '+%F %T') $(awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo) GB available"
one() { # NAME PROPS SEED NETS
  /usr/bin/time -f "%e s %M KB" -o $O/$1.time java -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$N/hd -Dwe.pairs=true -Dwe.pairs.debug=true -Dfanout=true $2 \
    -cp $U/cls2:$N/rr-neck2.jar to.etc.rr.bench.RouteSome $O/$1.ses $4 boards-large/omnibone-mainboard.dsn --workers 2 --portfolio 8 --seed $3 > $O/$1.log 2>&1
  echo "$1 ($2, seed $3): $(grep -E 'routed,' $O/$1.log | cut -d, -f1); $(grep -c '^  pair .*: routed as a pair' $O/$1.log) routed as a pair; $(cat $O/$1.time)"
  grep -E '^  unrouted|^  pair .*(left open|not routed)' $O/$1.log | sed -E 's/ anchor .*//' | cut -c1-220; }
K="-Dwe.pairs.neck=true"
one nkoff0 "" 0 $S/mb18.nets & one nk0 "$K" 0 $S/mb18.nets & wait
if cmp -s $O/nkoff0.ses $S/fc0.ses; then echo "nkoff0: the same SES as fc0"; else echo "nkoff0: SES DIFFERS from fc0"; fi
one nk1 "$K" 1 $S/mb18.nets & one nk2 "$K" 2 $S/mb18.nets & wait
one jn0 "$K" 0 $N/j1604.nets & one jn1 "$K" 1 $N/j1604.nets & wait
one jn2 "$K" 2 $N/j1604.nets

for r in nk0 nk1 nk2 jn0 jn1 jn2; do if cmp -s $O/$r.ses $N/neck/$r.ses; then echo "$r: the same SES as before"; else echo "$r: SES DIFFERS from before"; fi; done
echo "== neck2 done $(date '+%F %T')"
