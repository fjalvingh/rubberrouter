#!/bin/bash
# usage: pw.sh JAR OUTDIR [PAR] [ROUTER ARGS...]
#   PAR: boards at once (default 4; a run takes up to 3 GB)
#   environment: PCBWORLD the benchmark's checkout (default ../examples/autorouter-bench beside the repository),
#   with its boards fetched under work/pcbworld; JAVA (default java)
# The 109 small real boards of PCBWorld-Bench, each routed and scored by the benchmark's own score.py (KiCad's DRC
# with the zones refilled; a clean pass is no error and nothing unconnected). Per board: tools/export_dsn.py of the
# guide board (tracks and vias off, pours kept), DumpRoute, the session imported into a copy of the stripped
# board. The benchmark's tree is only read. In OUTDIR: x/ (the exports and the routing), r/ (the routed boards),
# routes.txt (a line a board), score.json, summary.txt. About 7 minutes at 8 boards at once.
T=$(dirname "$(readlink -f "$0")"); ROOT=$(readlink -f "$T/..")
[ $# -ge 2 ] || { sed -n 2,5p "$0"; exit 2; }
JAR=$(readlink -f "$1"); O=$2; PAR=${3:-4}; shift 2; [ $# -gt 0 ] && shift; ARGS="$*"
BENCH=$(readlink -f "${PCBWORLD:-$ROOT/../examples/autorouter-bench}"); B=$BENCH/work/pcbworld
[ -f "$B/boards.json" ] || { echo "pw.sh: no $B/boards.json (set PCBWORLD to the benchmark's checkout)" >&2; exit 2; }
mkdir -p "$O/x" "$O/r"; O=$(readlink -f "$O"); cp "$JAR" "$O/rr.jar"
J=${JAVA:-java}
export O J B T ARGS
one() {
  d=$1; s=$O/x/src/$d; x=$O/x/$d; r=$O/r/$d
  mkdir -p "$s" "$x" "$r"
  cp "$B/boards/$d/circuit.reference.kicad_pcb" "$s/$d.kicad_pcb"; cp "$B/boards/$d/circuit.kicad_pro" "$s/$d.kicad_pro"
  python3 -I "$T/export_dsn.py" "$s" "$d" "$x" > "$x/export.log" 2>&1 || { echo "$d export-failed"; return; }
  t0=$(date +%s.%N)
  # shellcheck disable=SC2086
  $J -Xmx3g -XX:+HeapDumpOnOutOfMemoryError "-XX:HeapDumpPath=$x" -cp "$O/rr.jar" to.etc.rr.bench.DumpRoute \
     "$x/route.json" "$x/$d.dsn" -o "$x/$d.ses" --workers 2 --portfolio 8 $ARGS > "$x/route.log" 2>&1; rc=$?
  t1=$(date +%s.%N)
  cp "$x/$d.kicad_pcb" "$r/$d.kicad_pcb"; cp "$x/$d.kicad_pro" "$r/$d.kicad_pro"
  [ -f "$x/$d.ses" ] && python3 -I "$T/import_ses.py" "$r/$d.kicad_pcb" "$x/$d.ses" > "$r/import.log" 2>&1
  printf "%s rc %s %.1fs %s\n" "$d" "$rc" "$(echo "$t1 - $t0" | bc)" "$(grep -m1 'connections routed\|differential pairs laid' "$x/route.log" | cut -d' ' -f1)"
}
export -f one
python3 -I -c "import json,sys;[print(b['dir']) for b in json.load(open(sys.argv[1]))]" "$B/boards.json" | xargs -P "$PAR" -I{} bash -c 'one {}' > "$O/routes.txt" 2>&1
python3 -I "$BENCH/pcbworld/score.py" "$B/boards.json" "$O/r" "$O/score.json" > "$O/score.out" 2>&1
tail -2 "$O/score.out" | tee "$O/summary.txt"
