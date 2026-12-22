#!/bin/bash
# bench.sh JAR OUTDIR [board ...]: routes the bench boards, two at a time.
JAVA=$HOME/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
JAR=$1
OUT=$2
shift 2
WT=REPO/.claude/worktrees/agent-aef26997005e8158a
mkdir -p "$OUT"
one() {
  local name="$1"
  local heap=4g
  [ "$name" = "km11g-big" ] && heap=6g
  local t0=$(date +%s)
  "$JAVA" -Xmx$heap -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath="$OUT" -cp "$JAR" \
    to.etc.weaveengine.bench.DumpRoute "$OUT/$name.json" "$WT/boards/$name.dsn" \
    -o "$OUT/$name.ses" --workers 4 --portfolio 8 --quiet > "$OUT/$name.log" 2>&1
  echo "$name exit=$? $(( $(date +%s) - t0 )) s" >> "$OUT/done.txt"
}
if [ $# -gt 0 ]; then
  A=("$@")
  B=()
else
  A=("km11g-big" "ALU" "blinkSP1" "omnibone-bareboard")
  B=("RAM Selector Tree" "km11g-small" "ulx3s" "Micromouse2026PCB" "Word of RAM")
fi
( for b in "${A[@]}"; do one "$b"; done ) &
( for b in "${B[@]}"; do one "$b"; done ) &
wait
echo all done >> "$OUT/done.txt"
