#!/bin/bash
# noneck.sh (2026-12-12, for the talk on the neck only where needed): the mainboard's stage 1 alone without the
# neck, seed 0, at price 0 and 10 (4 GB, 2 workers, rr-o3.jar); against w0 / w10 (the neck on). Waits for 14 GB.
cd REPO; E=build/eval-2026-11-17; T=$E/day12
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
avail() { awk '/MemAvailable/{printf "%d", $2/1048576}' /proc/meminfo; }
for p in 0 10; do
  until [ "$(avail)" -ge 14 ]; do sleep 30; done
  echo "$(date '+%F %T') start n$p ($(avail) GB available)"
  /usr/bin/time -f "%e s %M KB" -o $T/n$p.time $JAVA -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$T/hd \
    -Dwe.pairs=true -Dwe.pairs.only=true -Dwe.pairs.others=$p -cp $T/rr-o3.jar to.etc.rr.bench.DumpRoute $T/n$p.json \
    boards-large/omnibone-mainboard.dsn -o $T/n$p.ses --workers 2 --portfolio 8 --seed 0 > $T/n$p.log 2>&1 < /dev/null
  echo "n$p: $(cat $T/n$p.time) | $(grep -o 'laid alone first: .*' $T/n$p.log | head -1 | cut -c1-300)"
done
date > $T/noneck.end
