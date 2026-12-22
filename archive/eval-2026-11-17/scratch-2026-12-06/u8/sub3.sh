#!/bin/bash
# sub3.sh JAR NAME "PROPS" [SEED] [NETS]: as sub.sh, with the jar given (2026-12-08: RouteSome in cls2, compiled against the night7 jar, names a pair lead net)
cd REPO; S=build/eval-2026-11-17/scratch-2026-12-06/u8; R=$S
JAR=$1; shift
/usr/bin/time -f "%e s %M KB" -o $S/$1.time java -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$S/hd -Dfanout=true $2 -cp $R/cls2:$JAR to.etc.rr.bench.RouteSome $S/$1.ses $S/${4:-u8.nets} boards-large/glasgow.dsn --workers 2 --portfolio 8 --seed ${3:-0} > $S/$1.log 2>&1
echo "$1 ($2): $(grep -E 'routed,' $S/$1.log | cut -d, -f1); unrouted $(grep -c '  unrouted:' $S/$1.log), at U8 $(grep '  unrouted:' $S/$1.log | grep -c 'U8-'); pairs laid $(grep -c 'pair .*: routed as a pair, \(tuned\|not tuned\|from\|1 via\|[0-9] via\)' $S/$1.log); $(cat $S/$1.time)"
