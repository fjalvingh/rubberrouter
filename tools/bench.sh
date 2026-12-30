#!/bin/bash
# Routes the bench boards (boards/README.md) once with a jar and compares the sessions with the reference.
#
# usage: tools/bench.sh JAR OUTDIR [--record] [-- ROUTER ARGS...]
#   JAR       the router's jar; it is copied into OUTDIR first, so a rebuild during the run does no harm
#   OUTDIR    gets NAME.ses, NAME.json, NAME.log a board, and ses.sha256
#   --record  writes OUTDIR/ses.sha256 over the reference, tools/bench-reference.sha256, then KiCad's part of it (tools/bench_kicad.sh)
# environment: BENCH_PAR boards at once at most (default: as many as the machine has room for, tools/room.py, a board asking 4 GB
#   and 4 threads; 2 with ROOM=off), JAVA the java to use (default: java),
#   BENCH_PROPS -D switches for every board (a run with any is not compared with the reference),
#   BENCH_ONLY only the boards named ("km11g-small pico-vga"), for a quick look: not with --record
#
# Prints a line a board: routed, vias, seconds, the router's own measure, and "same" or "DIFF" against the
# reference. Ends with 1 when a session differs from the reference, a variant was left out, the router stopped
# after the pairs, or a board has no session. The reference holds for the defaults of the commit it was recorded at: record it anew when a default
# changes the routing, and say so in the commit.
set -u
ROOT=$(cd "$(dirname "$(readlink -f "$0")")/.." && pwd)
REF=$ROOT/tools/bench-reference.sha256
[ $# -ge 2 ] || { sed -n 2,13p "$0"; exit 2; }
JAR=$(readlink -f "$1"); OUT=$2; shift 2
RECORD=0; ARGS=""
while [ $# -gt 0 ]; do case "$1" in --record) RECORD=1 ;; --) shift; ARGS="$*"; break ;; *) echo "unknown argument: $1" >&2; exit 2 ;; esac; shift; done
mkdir -p "$OUT"; OUT=$(readlink -f "$OUT"); cp "$JAR" "$OUT/rr.jar"
# The boards, the long ones first (so none of them runs on alone at the end); after the bar the switches a board is given.
# A board's own arguments are in boards/NAME.args, which bench.Perturb reads too (ulx3s: one variant, 7 minutes, where
# the race of eight takes 25 and more).
# rp2040-minimal and rp2350-pico2-bb48: at the defaults the router stops after the pairs (the USB pair cannot
# be laid as asked, at the connector); the switch routes the rest all the same, which is what the bench is to
# compare.
BOARDS='ulx3s|
km11g-big|
stm32h7-hdmi-sodimm|
rp2350-pico2-bb48|-Dwe.pairs.stop=false
km11g-small|
rp2040-devboard|
rp2040-devboard-locked|
rp2040-minimal|-Dwe.pairs.stop=false
lily58-pro|
juno-chorus|
pico-vga|
pic-programmer|'
if [ -n "${BENCH_ONLY:-}" ]; then
  [ $RECORD = 0 ] || { echo "BENCH_ONLY does not go with --record: the reference is of every board" >&2; exit 2; }
  BOARDS=$(for b in $BENCH_ONLY; do echo "$BOARDS" | grep "^$b|" || { echo "no bench board $b" >&2; exit 2; }; done) || exit 2
fi
export ROOT OUT ARGS BOARDS JAVA=${JAVA:-java} BENCH_PROPS=${BENCH_PROPS:-}
run() {
  IFS='|' read -r n props <<< "$1"
  own=$(cat "$ROOT/boards/$n.args" 2>/dev/null)
  # (the boards ask for room in the order of the list: the long ones first)
  [ "${ROOM:-}" = off ] || sleep "$(echo "$BOARDS" | awk -F'|' -v n="$n" '$1 == n { print (NR - 1) * 0.3 }')"
  # (4 GB: at -Xmx6g the boards took 1.2 to 2.9 on 2026-12-30)
  cd "$ROOT" && tools/room.py --mem 4 --cpu 4 --name "bench $n $OUT" --waited "$OUT/$n.wait" -- /usr/bin/time -f "%e s wall, %M kB" -o "$OUT/$n.time" "$JAVA" $props $BENCH_PROPS -Xmx6g -XX:+HeapDumpOnOutOfMemoryError \
    -XX:HeapDumpPath="$OUT" -cp "$OUT/rr.jar" to.etc.rr.bench.DumpRoute "$OUT/$n.json" "boards/$n.dsn" -o "$OUT/$n.ses" \
    --workers 4 --portfolio 8 --quiet $own $ARGS > "$OUT/$n.log" 2>&1
  echo $? > "$OUT/$n.exit"
}
export -f run
[ "${ROOM:-}" = off ] && PAR=2 || PAR=12
echo "$BOARDS" | xargs -P "${BENCH_PAR:-$PAR}" -d '\n' -I{} bash -c 'run "{}"'
( cd "$OUT" && : > ses.sha256 && for n in $(echo "$BOARDS" | cut -d'|' -f1); do [ -f "$n.ses" ] && sha256sum "$n.ses" >> ses.sha256; done )
bad=0
compare=1; [ -n "$BENCH_PROPS$ARGS" ] && compare=0
for n in $(echo "$BOARDS" | cut -d'|' -f1); do
  r=$(grep -m1 "connections routed" "$OUT/$n.log" | sed -E 's/ connections routed.*//')
  v=$(grep -m1 "connections routed" "$OUT/$n.log" | grep -oE '[0-9]+ vias' | head -1)
  m=$(grep -m1 "^measured" "$OUT/$n.log" | sed 's/.*-> //' | cut -c1-40)
  t=$(cut -d' ' -f1 "$OUT/$n.time" 2>/dev/null | tail -1)
  # (the dump's own list: the pairs' stage counted too; no dump, no session either)
  left=$(python3 -I -c 'import json, sys; print(len(json.load(open(sys.argv[1]))["stats"]["dropped"]))' "$OUT/$n.json" 2>/dev/null || echo 0)
  s="-"
  if [ ! -f "$OUT/$n.ses" ] || [ "$(cat "$OUT/$n.exit")" != 0 ]; then s="NO SESSION (exit $(cat "$OUT/$n.exit"))"; bad=1
  elif [ $compare = 1 ] && [ $RECORD = 0 ] && [ -f "$REF" ]; then
    if grep -q "^$(sha256sum "$OUT/$n.ses" | cut -c1-64)  $n.ses\$" "$REF"; then s=same; else s=DIFF; bad=1; fi
  fi
  [ "$left" != 0 ] && { s="$s, $left VARIANT(S) LEFT OUT"; bad=1; }
  # (a changed router may take more than the 4 GB a board asks)
  took=$(grep -o "took .* and had asked .*" "$OUT/$n.wait" 2>/dev/null) && s="$s, MEMORY: $took GB"
  grep -q "^STOPPED" "$OUT/$n.log" && { s="$s, STOPPED AFTER THE PAIRS"; bad=1; }
  printf "%-20s %-9s %-9s %6ss  %-12s %s\n" "$n" "${r:-?}" "${v:--}" "${t:-?}" "${m:-?}" "$s"
done
if [ $RECORD = 1 ]; then
  [ $compare = 1 ] || { echo "not recorded: the run was given switches or arguments" >&2; exit 2; }
  [ $bad = 0 ] || { echo "not recorded: see above" >&2; exit 1; }
  { echo "# The bench's reference: sha256 of each board's session, by tools/bench.sh --record."
    echo "# Recorded at commit $(cd "$ROOT" && git rev-parse --short HEAD)$(cd "$ROOT" && git diff --quiet -- src build.gradle || echo ' with uncommitted changes of the source')."
    cat "$OUT/ses.sha256"; } > "$REF"
  echo "recorded: $REF"
  bash "$ROOT/tools/bench_kicad.sh" "$OUT" --record || { echo "KICAD'S PART OF THE REFERENCE IS NOT RECORDED: tools/bench_kicad.sh $OUT --record" >&2; exit 1; }
elif [ $compare = 1 ] && [ ! -f "$REF" ]; then echo "no reference to compare with ($REF): record one with --record"
fi
exit $bad
