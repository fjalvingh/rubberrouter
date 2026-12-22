#!/bin/bash
# bench15.sh (2026-12-12): the nine bench boards at the defaults with day12/rr-o3.jar (T8 step 4's pairs.others, off;
# the meander's low bump, pairs only; a via site with no room a refusal of its own, the commit's catch narrowed to it),
# one at a time (6 GB), compared with day10/bench11 (rr-t.jar, 83867b8): every SES must be the same.
cd REPO; E=build/eval-2026-11-17; N=$E/day12; O=$N/bench15; mkdir -p $O
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
ls boards/*.dsn | while read f; do b=$(basename "$f" .dsn)
  $JAVA -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $N/rr-o3.jar to.etc.rr.bench.DumpRoute \
    "$O/$b.json" "boards/$b.dsn" -o "$O/$b.ses" --workers 4 --portfolio 8 --quiet > "$O/$b.log" 2>&1 < /dev/null
  cmp -s "$O/$b.ses" "$E/day10/bench11/$b.ses" && echo "$b: same" || echo "$b: DIFFERS"
done
date > $N/bench15.end
