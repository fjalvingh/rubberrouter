#!/bin/bash
# bv2.sh (2026-12-12 12:10): as bv.sh, seed 0 with the neck, the price swept: 3, 5, 20 (bv10 is 10).
# with the neck (as bv10 on seed 0), and seed 0 without it; 4 GB, 2 workers, rr-o3.jar; waits for 14 GB each.
cd REPO; E=build/eval-2026-11-17; T=$E/day12
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
avail() { awk '/MemAvailable/{printf "%d", $2/1048576}' /proc/meminfo; }
one() { # NAME SEED SWITCHES...
  local n=$1 s=$2; shift 2
  until [ "$(avail)" -ge 14 ]; do sleep 30; done
  echo "$(date '+%F %T') start $n ($(avail) GB available)"
  /usr/bin/time -f "%e s %M KB" -o $T/$n.time $JAVA -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$T/hd \
    -Dwe.pairs=true -Dwe.pairs.only=true -Dwe.pairs.boneFirst=true -Dwe.pairs.viaAhead=-0.5 "$@" \
    -cp $T/rr-o3.jar to.etc.rr.bench.DumpRoute $T/$n.json boards-large/omnibone-mainboard.dsn -o $T/$n.ses --workers 2 --portfolio 8 --seed $s > $T/$n.log 2>&1 < /dev/null
  echo "$n: $(cat $T/$n.time) | $(grep -o 'laid alone first: .*' $T/$n.log | head -1 | cut -c1-330) | over: $(grep -c OVER $T/$n.log)"
}
one bv3 0 -Dwe.pairs.neck=true -Dwe.pairs.others=3
one bv5 0 -Dwe.pairs.neck=true -Dwe.pairs.others=5
one bv20 0 -Dwe.pairs.neck=true -Dwe.pairs.others=20
date > $T/bv2.end
