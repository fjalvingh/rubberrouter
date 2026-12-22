#!/bin/bash
# bench.sh JAR OUT (2026-12-13): the nine bench boards with JAR, one at a time (2026-12-14: beside two mainboard runs), each SES compared with
# day10/bench11 (the reference the day12 checks matched byte for byte).
cd REPO; E=build/eval-2026-11-17; N=$E/day14/t9; JAR=$1; O=$2; mkdir -p $O $N/hd
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
say() { echo "$(date '+%F %T') $*"; }
bench() { b=$1
  $JAVA $X -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$N/hd -cp $JAR to.etc.rr.bench.DumpRoute \
    "$O/$b.json" "boards/$b.dsn" -o "$O/$b.ses" --workers 4 --portfolio 8 --quiet ${A//@B@/$O/ck-${b// /_}} > "$O/$b.log" 2>&1 < /dev/null
  cmp -s "$O/$b.ses" "$E/day10/bench11/$b.ses" && say "$b: same" || say "$b: DIFFERS"; }
mapfile -t B < <(ls boards/*.dsn | xargs -n1 -d '\n' basename | sed 's/\.dsn$//')
for b in "${B[@]}"; do bench "$b"; done
say done
