#!/bin/bash
# bench10.sh (2026-12-10): the nine bench boards at the defaults with the jar of 34a6330 (day9/rr-h.jar, to
# bench10/h) and with the tree's jar after the tests (day9/rr-s.jar, to bench10/s), the two beside each other
# (2 x 6 GB), then the SES compared: the day's changes are off at the defaults, so every board must be the same.
cd REPO; N=build/eval-2026-11-17/day9
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
one() { # MODE JAR
  O=$N/bench10/$1; mkdir -p $O
  ls boards/*.dsn | while read f; do b=$(basename "$f" .dsn)
    /usr/bin/time -f "%e s %M KB" -o "$O/$b.time" $JAVA -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $2 to.etc.rr.bench.DumpRoute \
      "$O/$b.json" "boards/$b.dsn" -o "$O/$b.ses" --workers 4 --portfolio 8 --quiet > "$O/$b.log" 2>&1 < /dev/null
    echo "$(date +%T) $1 $b rc $? $(cat "$O/$b.time" | tr '\n' ' ') | $(grep -m1 'connections routed' "$O/$b.log" | cut -d' ' -f1)"
  done; }
echo "== bench10 start $(date '+%F %T')"
one h $N/rr-h.jar & one s $N/rr-s.jar & wait
for f in $N/bench10/h/*.ses; do b=$(basename "$f"); cmp -s "$f" "$N/bench10/s/$b" && echo "$b: same" || echo "$b: DIFFERS"; done
echo "== bench10 done $(date '+%F %T')"
date > $N/bench10.end
