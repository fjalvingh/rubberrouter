#!/bin/bash
# The wide set: four real boards by others that are measured and never tuned on (notes/boards.md). They are not in
# the repository; "fetch" makes them again from their pinned sources.
#
# usage: tools/wide.sh fetch [BOARD...]            the boards into WIDE, exported unrouted with their zones and own rules
#        tools/wide.sh run JAR OUTDIR [BOARD...]   each routed once and checked by KiCad (tools/run_board.sh)
#   the boards: seven (6 minutes), buildbotics-controller (19), kintex-pcie (41), cm5io (40 to 80)
# environment: WIDE where the boards are (default baselines/wide/boards), BENCH the checkout of
#   github.com/Koppar-AI/autorouter-bench that fetches them (default ../examples/autorouter-bench; the set was made
#   with its commit 2616717), PAR runs at once (default 2: up to 10 GB each), SEED, PROPS more -D switches
#
# cm5io and kintex-pcie stop after their pairs at the defaults, so every board is routed with -Dwe.pairs.stop=false.
# One seed says little: cm5io gave 12 to 22 open over six seeds of one program. Never tune on these boards: a fault
# found here is mended for every board and judged on others.
set -u
T=$(dirname "$(readlink -f "$0")"); ROOT=$(readlink -f "$T/..")
WIDE=${WIDE:-$ROOT/baselines/wide/boards}; BENCH=${BENCH:-$ROOT/../examples/autorouter-bench}
ALL="buildbotics-controller kintex-pcie cm5io seven"
export T ROOT WIDE BENCH
fetch() {
  n=$1; W=$WIDE/../in/$n; set=zap25; [ "$n" = cm5io ] && set=
  mkdir -p "$W/src"
  BENCH_WORK=$(readlink -f "$W"); export BENCH_WORK PYTHONDONTWRITEBYTECODE=1 KICAD_PYTHON=${KICAD_PYTHON:-/usr/bin/python3}
  BOARD_SET=$set python3 "$BENCH/scripts/fetch_boards.py" "$n" > "$W/fetch.log" 2>&1 || { echo "$n: FETCH FAILED: $(tail -1 "$W/fetch.log")"; return 1; }
  o=$W/boards/$n; cp "$o/circuit.reference.kicad_pcb" "$W/src/$n.kicad_pcb"
  # (cm5io is of the collection's own eight, whose rules it changes: the upstream project is taken)
  if [ -z "$set" ]; then cp "$W/upstream/$n/board.kicad_pro" "$W/src/$n.kicad_pro"; else cp "$o/circuit.kicad_pro" "$W/src/$n.kicad_pro"; fi
  [ -f "$o/circuit.kicad_dru" ] && cp "$o/circuit.kicad_dru" "$W/src/$n.kicad_dru"
  python3 "$T/export_dsn.py" "$W/src" "$n" "$WIDE" > "$W/export.log" 2>&1 || { echo "$n: EXPORT FAILED: $(tail -1 "$W/export.log")"; return 1; }
  # (without its first line, which names the file by its path)
  if grep -q "^$(tail -n +2 "$WIDE/$n.dsn" | sha256sum | cut -c1-64)  $n.dsn\$" "$T/wide-boards.sha256"; then echo "$n: fetched, the DSN as measured"
  else echo "$n: fetched, THE DSN IS NOT THE ONE MEASURED (another KiCad or export?)"; return 1; fi
}
run() {
  [ -f "$WIDE/$1.dsn" ] || { echo "$1: not there: tools/wide.sh fetch $1"; return 1; }
  X=${X:-8g} bash "$T/run_board.sh" "$OUT/rr.jar" "$OUT/$1" "$WIDE/$1.dsn" "-Dwe.pairs.stop=false ${PROPS:-}" > "$OUT/$1.out" 2>&1
  grep "^$1: exit" "$OUT/$1.out" | tee -a "$OUT/results.txt"
}
export -f fetch run
cmd=${1:-}; [ $# -gt 0 ] && shift
case "$cmd" in
  fetch) mkdir -p "$WIDE"; [ $# -gt 0 ] || set -- $ALL
    printf '%s\n' "$@" | xargs -P 4 -I{} bash -c 'fetch {}' ;;
  run) [ $# -ge 2 ] || { sed -n 5,16p "$0"; exit 2; }
    mkdir -p "$2"; OUT=$(readlink -f "$2"); export OUT; cmp -s "$1" "$OUT/rr.jar" || cp "$1" "$OUT/rr.jar"; shift 2; [ $# -gt 0 ] || set -- $ALL
    printf '%s\n' "$@" | xargs -P "${PAR:-2}" -I{} bash -c 'run {}' ;;
  *) sed -n 5,16p "$0"; exit 2 ;;
esac
