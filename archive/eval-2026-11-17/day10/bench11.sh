#!/bin/bash
# bench11.sh (2026-12-10): the nine bench boards at the defaults with day10/rr-t.jar (kept traces join their
# pads), one at a time (6 GB), compared with day9/bench10/s (day9/rr-s.jar, 7e699b3): no bench board has a
# kept trace, so every SES must be the same.
cd REPO; E=build/eval-2026-11-17; N=$E/day10; O=$N/bench11; mkdir -p $O
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
ls boards/*.dsn | while read f; do b=$(basename "$f" .dsn)
  $JAVA -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $N/rr-t.jar to.etc.rr.bench.DumpRoute \
    "$O/$b.json" "boards/$b.dsn" -o "$O/$b.ses" --workers 4 --portfolio 8 --quiet > "$O/$b.log" 2>&1 < /dev/null
  cmp -s "$O/$b.ses" "$E/day9/bench10/s/$b.ses" && echo "$b: same" || echo "$b: DIFFERS"
done
date > $N/bench11.end
