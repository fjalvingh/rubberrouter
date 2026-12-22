#!/bin/bash
# bench12.sh (2026-12-10): the nine bench boards at the defaults with day10/rr-y.jar (the pairs' mends, the holes apart),
# one at a time (6 GB), compared with day10/bench11 (rr-t.jar, 83867b8): pairs are off and no bench board has
# vias with rings that narrow, so every SES must be the same.
cd REPO; E=build/eval-2026-11-17; N=$E/day10; O=$N/bench12; mkdir -p $O
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
ls boards/*.dsn | while read f; do b=$(basename "$f" .dsn)
  $JAVA -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $N/rr-y.jar to.etc.rr.bench.DumpRoute \
    "$O/$b.json" "boards/$b.dsn" -o "$O/$b.ses" --workers 4 --portfolio 8 --quiet > "$O/$b.log" 2>&1 < /dev/null
  cmp -s "$O/$b.ses" "$N/bench11/$b.ses" && echo "$b: same" || echo "$b: DIFFERS"
done
date > $N/bench12.end
