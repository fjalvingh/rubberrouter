#!/bin/bash
# z6.sh (2026-12-12, Glasgow's Z6; the user: "Yes"): after checks.sh, Glasgow's stage 1 with rr-o4.jar (boneFirst,
# viaAhead by default), pairs.loose, price 10, seed 0, without and with pairs.turn, side by side (2 x 6 GB).
# Against day12/glp10 (rr-o3, the same but for the drawing check by copper).
cd REPO; E=build/eval-2026-11-17; N=$E/day12; O=$N/z6; mkdir -p $O $N/hd
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
say() { echo "$(date '+%F %T') $*"; }
until [ -e $N/checks.end ]; do sleep 30; done
one() { # NAME PROPS
  /usr/bin/time -f "%e s %M KB" -o $O/$1.time $JAVA -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$N/hd \
    -Dwe.pairs=true -Dwe.pairs.only=true -Dwe.pairs.loose=true -Dwe.pairs.others=10 $2 -cp $N/rr-o4.jar to.etc.rr.bench.DumpRoute \
    $O/$1.json boards-large/glasgow.dsn -o $O/$1.ses --workers 4 --portfolio 8 --seed 0 > $O/$1.log 2>&1 < /dev/null
  say "$1 ($2): $(cat $O/$1.time) | $(grep -o 'laid alone first: .*' $O/$1.log | head -1 | cut -c1-300)"; }
say "start ($(awk '/MemAvailable/{printf "%d", $2/1048576}' /proc/meminfo) GB available)"
one g0 "" & one gt "-Dwe.pairs.turn=true" & wait
date > $N/z6.end
