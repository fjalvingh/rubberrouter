#!/bin/bash
# bench.sh JAR OUT [JOBS]: routes every board of boards/ with JAR into OUT (the bench check of CLAUDE.md), JOBS at a time.
cd REPO
JAR=$1; OUT=$2; J=${3:-2}
mkdir -p "$OUT"
one() {
  n=$(basename "$1" .dsn)
  s=$(date +%s)
  java -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath="$OUT" -cp "$JAR" to.etc.rr.bench.DumpRoute "$OUT/$n.json" "$1" \
       -o "$OUT/$n.ses" --workers 4 --portfolio 8 --quiet > "$OUT/$n.log" 2>&1
  echo "$n rc=$? $(( $(date +%s) - s )) s"
}
export -f one; export JAR OUT
ls -S boards/*.dsn | tr '\n' '\0' | xargs -0 -P "$J" -I{} bash -c 'one "$@"' _ {}
echo "== done $(date '+%T')"
