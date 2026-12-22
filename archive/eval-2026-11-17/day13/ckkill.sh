#!/bin/bash
# ckkill.sh JAR BOARD OUT EVERY SECS... (2026-12-13): a run with checkpoints killed after SECS seconds (its own
# pid), then gone on from; for each SECS. The SES of the run that went on is compared with day10/bench11.
cd REPO; E=build/eval-2026-11-17; JAR=$1; b=$2; O=$3; EV=$4; mkdir -p $O $E/day13/hd
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
for T in "${@:5}"; do
  D=$O/k$T; rm -rf $D; mkdir -p $D
  $JAVA -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$E/day13/hd -cp $JAR to.etc.rr.bench.DumpRoute \
    "$D/A.json" "boards/$b.dsn" -o "$D/A.ses" --workers 4 --portfolio 8 --quiet --checkpoints $D/ck --checkpoint-every $EV > "$D/A.log" 2>&1 < /dev/null &
  P=$!; sleep $T; kill $P 2>/dev/null; wait $P 2>/dev/null
  rounds=$(for f in $D/ck/*.ckpt; do [ -f "$f" ] && echo -n "$(basename $f .ckpt | sed 's/routing//;s/-variant/v/'):$(od -An -j0 -N400 -c $f >/dev/null; echo) "; done)
  $JAVA -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$E/day13/hd -cp $JAR to.etc.rr.bench.DumpRoute \
    "$D/B.json" "boards/$b.dsn" -o "$D/B.ses" --workers 4 --portfolio 8 --quiet --checkpoints $D/ck --checkpoint-every $EV --go-on > "$D/B.log" 2>&1 < /dev/null
  went=$(grep -o "went on from the checkpoint at round [0-9]*" $D/B.json | sed 's/.* //' | tr '\n' ',')
  [ -f $D/A.ses ] && a="A finished" || a="A killed"
  cmp -s $D/B.ses "$E/day10/bench11/$b.ses" && r=same || r=DIFFERS
  echo "$b every $EV killed at ${T}s ($a; went on from rounds $went): $r"
done
