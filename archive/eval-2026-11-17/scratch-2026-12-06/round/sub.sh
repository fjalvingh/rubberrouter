#!/bin/bash
# sub.sh NAME JAR "PROPS" [SEED]: the mainboard's nine pairs alone (mb18.nets, plane vias), 4 GB, 2 workers
cd REPO; S=build/eval-2026-11-17/scratch-2026-12-06/round
java -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$S/hd -Dwe.pairs=true -Dfanout=true $3 -cp $S/cls:$2 to.etc.rr.bench.RouteSome $S/$1.ses $S/mb18.nets boards-large/omnibone-mainboard.dsn --workers 2 --portfolio 8 --seed ${4:-0} > $S/$1.log 2>&1
echo "$1 ($3): $(grep -E 'routed,' $S/$1.log | cut -d, -f1) $(grep -c 'routed as a pair, tuned\|routed as a pair, from a port at one end, tuned\|, tuned\|not tuned' $S/$1.log) laid; TRD1: $(grep 'ETH_TRD1' $S/$1.log | sed 's/.*TRD1: //' | cut -c1-80)"
