#!/bin/bash
# bench9.sh (2026-12-10): the nine bench boards with day9/rr-trial.jar, one board at a time (6 GB), when the
# night's runs have ended: at the defaults (bench9/d), with --fanout-last (bench9/l), and with T10's trial,
# --fanout-last -Dwe.planes.stubs=true (bench9/s). Whether the trial holds on the easier boards: routed, the
# plane pads left, the measure.
cd REPO; N=build/eval-2026-11-17/day9
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
until [ -f $N/night9.end ]; do sleep 20; done
cp $N/rr-trial.jar $N/bench9.jar
one() { # MODE PROPS ARGS
  O=$N/bench9/$1; mkdir -p $O
  ls boards/*.dsn | while read f; do b=$(basename "$f" .dsn)
    /usr/bin/time -f "%e s %M KB" -o "$O/$b.time" $JAVA -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O $2 -cp $N/bench9.jar to.etc.rr.bench.DumpRoute \
      "$O/$b.json" "boards/$b.dsn" -o "$O/$b.ses" --workers 4 --portfolio 8 --quiet $3 > "$O/$b.log" 2>&1 < /dev/null
    echo "$(date +%T) $1 $b rc $? $(cat "$O/$b.time" | tr '\n' ' ') | $(grep -m1 'connections routed' "$O/$b.log" | cut -d' ' -f1)"
  done; }
echo "== bench9 start $(date '+%F %T')"
one s "-Dwe.planes.stubs=true -Dwe.planes.stubs.debug=true" "--fanout-last"
one d "" ""
one l "" "--fanout-last"
echo "== bench9 done $(date '+%F %T')"
date > $N/bench9.end
