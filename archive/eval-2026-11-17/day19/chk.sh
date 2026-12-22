#!/bin/bash
# chk.sh (2026-12-19, pere, daytime: two streams of 6 GB): the jar with the new defaults (day19/rr-d19.jar: leaveWays, boneOffMiddle, giveBack.rest on;
# keptNoBone, leavePads out), no switch given. The bench against day18/bench/d2 (to be byte for byte); ulx3s whole seed 0 against day18/ulc-s0
# (the same switches given on rr-o1.jar; to be the same file). End: day19/chk.end.
cd REPO; E=build/eval-2026-11-17; N=$E/day19; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java; JAR=$N/rr-d19.jar
echo $$ > $N/chk.pid; mkdir -p $N/bench/d19 $N/hd $N/ul-s0
( for f in boards/*.dsn; do n=$(basename "$f" .dsn)
    $J -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$N/hd -cp $JAR to.etc.rr.bench.DumpRoute "$N/bench/d19/$n.json" "$f" -o "$N/bench/d19/$n.ses" --workers 4 --portfolio 8 --quiet > "$N/bench/d19/$n.log" 2>&1 < /dev/null
    cmp -s "$E/day18/bench/d2/$n.ses" "$N/bench/d19/$n.ses" && echo "$n: same as d2" || echo "$n: differs from d2"; done > $N/bench-d19.out 2>&1 ) &
( $J -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$N/hd -cp $JAR to.etc.rr.bench.DumpRoute $N/ul-s0/ulx3s.json boards-large/ulx3s.dsn -o $N/ul-s0/ulx3s.ses --workers 4 --portfolio 8 --seed 0 > $N/ul-s0/ulx3s.log 2>&1 < /dev/null
  cmp -s $E/day18/ulc-s0/ulx3s.ses $N/ul-s0/ulx3s.ses && echo "ulx3s seed 0: same as ulc-s0" || echo "ulx3s seed 0: differs from ulc-s0" ) > $N/ul-d19.out 2>&1 &
wait; echo "$(date '+%F %T') all done" | tee $N/chk.end
