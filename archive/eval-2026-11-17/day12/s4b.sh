#!/bin/bash
# s4b.sh (2026-12-12): as s4.sh, seeds 1 and 2 at prices 0 and 10.
# -Dwe.pairs.others = 0, 1, 3, 10; two at a time, 4 GB and 2 workers each.
cd REPO; E=build/eval-2026-11-17; T=$E/day12
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
one() { # NAME PRICE SEED
  /usr/bin/time -f "%e s %M KB" -o $T/$1.time $JAVA -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$T/hd \
    -Dwe.pairs=true -Dwe.pairs.neck=true -Dwe.pairs.only=true -Dwe.pairs.others=$2 \
    -cp $T/rr-o1.jar to.etc.rr.bench.DumpRoute $T/$1.json boards-large/omnibone-mainboard.dsn -o $T/$1.ses --workers 2 --portfolio 8 --seed $3 > $T/$1.log 2>&1
}
one s1w0 0 1 & one s1w10 10 1 & wait
one s2w0 0 2 & one s2w10 10 2 & wait
date > $T/s4b.end
