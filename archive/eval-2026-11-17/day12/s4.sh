#!/bin/bash
# s4.sh (2026-12-12, T8 step 4): stage 1 alone (-Dwe.pairs.only), the mainboard, seed 0, the neck on, at
# -Dwe.pairs.others = 0, 1, 3, 10; two at a time, 4 GB and 2 workers each.
cd REPO; E=build/eval-2026-11-17; T=$E/day12
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
one() { # NAME PRICE
  /usr/bin/time -f "%e s %M KB" -o $T/$1.time $JAVA -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$T/hd \
    -Dwe.pairs=true -Dwe.pairs.neck=true -Dwe.pairs.only=true -Dwe.pairs.others=$2 \
    -cp $T/rr-o1.jar to.etc.rr.bench.DumpRoute $T/$1.json boards-large/omnibone-mainboard.dsn -o $T/$1.ses --workers 2 --portfolio 8 --seed 0 > $T/$1.log 2>&1
}
one w0 0 & one w1 1 & wait
one w3 3 & one w10 10 & wait
date > $T/s4.end
