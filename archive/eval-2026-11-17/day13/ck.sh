#!/bin/bash
# ck.sh JAR BOARD OUT EVERY (2026-12-13): checkpoints, end to end. Run A writes checkpoints every EVERY rounds;
# run B goes on from A's last ones (a copy). Both SES are compared with the bench reference day10/bench11.
cd REPO; E=build/eval-2026-11-17; JAR=$1; b=$2; O=$3; EV=$4; mkdir -p $O $E/day13/hd
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
run() { $JAVA $X -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$E/day13/hd -cp $JAR to.etc.rr.bench.DumpRoute \
    "$O/$1.json" "boards/$b.dsn" -o "$O/$1.ses" --workers 4 --portfolio 8 --quiet "${@:2}" > "$O/$1.log" 2>&1 < /dev/null; }
run A --checkpoints $O/ckA --checkpoint-every $EV
cp -r $O/ckA $O/ckB
run B --checkpoints $O/ckB --checkpoint-every $EV --go-on
for r in A B; do cmp -s $O/$r.ses "$E/day10/bench11/$b.ses" && echo "$b every $EV run $r: same" || echo "$b every $EV run $r: DIFFERS"; done
ls -la $O/ckA | head; grep -c "went on from the checkpoint" $O/B.json 2>/dev/null
