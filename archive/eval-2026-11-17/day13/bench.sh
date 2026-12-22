#!/bin/bash
# bench.sh JAR OUT (2026-12-13): the nine bench boards with JAR, two at a time (2 x 6 GB), each SES compared with
# day10/bench11 (the reference the day12 checks matched byte for byte).
cd REPO; E=build/eval-2026-11-17; N=$E/day13; JAR=$1; O=$2; mkdir -p $O $N/hd
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
say() { echo "$(date '+%F %T') $*"; }
bench() { b=$1
  $JAVA $X -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$N/hd -cp $JAR to.etc.rr.bench.DumpRoute \
    "$O/$b.json" "boards/$b.dsn" -o "$O/$b.ses" --workers 4 --portfolio 8 --quiet ${A//@B@/$O/ck-${b// /_}} > "$O/$b.log" 2>&1 < /dev/null
  cmp -s "$O/$b.ses" "$E/day10/bench11/$b.ses" && say "$b: same" || say "$b: DIFFERS"; }
mapfile -t B < <(ls boards/*.dsn | xargs -n1 -d '\n' basename | sed 's/\.dsn$//')
for ((i=0; i<${#B[@]}; i+=2)); do bench "${B[i]}" & [ -n "${B[i+1]}" ] && bench "${B[i+1]}" & wait; done
say done
