#!/bin/bash
# usage: run_board.sh JAR OUTDIR BOARD ["PROPS"] [ROUTER ARGS...]
#   BOARD: a board's name in boards-large/ or boards/, or the path of a .dsn
#   PROPS: the -D switches of the run, in one argument ("-Dwe.check.local=true -Dwe.tidy=false")
#   environment: X the heap (default 8g, omnibone-mainboard 12g), GC the collector's options (default: the parallel one with
#   8 threads, which on the mainboard takes 3 s for 100 s of routing where Java's own choice took 47; T72; and large pages for the
#   heap, 3 % of a mainboard variant's cycles, the same result: 2026-12-28), HEAT the --heat (default: the router's), SEED the --seed (default: the
#   router's), WORKERS (default 4), JAVA (default java)
#   The router starts when the machine has room for it (tools/room.py; wait.txt says how long it waited, time.txt is the run's
#   own): it asks MEM GB (default: the heap and 1.7, what a mainboard takes) and WORKERS threads; ALONE=1 for a run whose
#   time is measured; ROOM=off starts it at once
# Routes one board whole and has KiCad check the result. In OUTDIR, which is made: rr.jar (a copy: a rebuild
# during the run does not replace it), props.txt (the switches and arguments), commit.txt (the commit of the
# tree), time.txt (time and memory), gc.log, NAME.log, NAME.json (the dump), NAME.ses, NAME.notes.json (the notes on the result), kicad_check.out and kicad/
# (tools/kicad_check.sh, where the board has its .kicad_pcb), result.txt (the line printed at the end).
# A heap dump goes to OUTDIR on out-of-memory. Never give it a time limit: a run that takes longer is to be told.
{ # (read whole before it starts: an edit of this file during a run does not reach the run)
T=$(dirname "$(readlink -f "$0")"); ROOT=$(readlink -f "$T/..")
[ $# -ge 3 ] || { sed -n 2,6p "$0"; exit 2; }
JAR=$(readlink -f "$1"); OUT=$2; B=$3; P=${4:-}; shift 3; [ $# -gt 0 ] && shift
if [ -f "$B" ]; then DSN=$(readlink -f "$B"); B=$(basename "$B" .dsn)
elif [ -f "$ROOT/boards-large/$B.dsn" ]; then DSN=$ROOT/boards-large/$B.dsn
elif [ -f "$ROOT/boards/$B.dsn" ]; then DSN=$ROOT/boards/$B.dsn
else echo "run_board.sh: no $B.dsn in boards-large/ or boards/" >&2; exit 2; fi
mkdir -p "$OUT"; OUT=$(readlink -f "$OUT"); cp "$JAR" "$OUT/rr.jar"
ARGS=(--workers "${WORKERS:-4}" --portfolio 8)
[ "$B" = omnibone-mainboard ] && X=${X:-12g}
case " $P" in *" -XX:+Use"*GC*) GC= ;; *) GC=${GC--XX:+UseParallelGC -XX:ParallelGCThreads=8 -XX:+UseTransparentHugePages} ;; esac # (PROPS may name a collector itself)
[ -n "$HEAT" ] && ARGS+=(--heat "$HEAT")
[ -n "$SEED" ] && ARGS+=(--seed "$SEED")
ARGS+=("$@")
echo "$P | ${ARGS[*]} | -Xmx${X:-8g} $GC" > "$OUT/props.txt"
{ git -C "$ROOT" log --oneline -1; git -C "$ROOT" status --porcelain --untracked-files=no | sed 's/^/  changed: /'; } > "$OUT/commit.txt" 2>/dev/null
echo "$(date '+%F %T') $B start in $OUT"
MEM=${MEM:-$(python3 -I -c 'import sys; x = sys.argv[1].lower(); print(float(x[:-1]) / {"g": 1, "m": 1024}[x[-1]] + 1.7)' "${X:-8g}")} || exit 2
# shellcheck disable=SC2086
"$T/room.py" --mem "$MEM" --cpu "${WORKERS:-4}" ${ALONE:+--alone} --name "$B $OUT" --waited "$OUT/wait.txt" -- /usr/bin/time -v -o "$OUT/time.txt" "${JAVA:-java}" $P $GC "-Xmx${X:-8g}" -XX:+HeapDumpOnOutOfMemoryError "-XX:HeapDumpPath=$OUT" "-Xlog:gc:file=$OUT/gc.log" \
  -cp "$OUT/rr.jar" to.etc.rr.bench.DumpRoute "$OUT/$B.json" "$DSN" -o "$OUT/$B.ses" "${ARGS[@]}" > "$OUT/$B.log" 2>&1 < /dev/null
rc=$?
PCB=${DSN%.dsn}.kicad_pcb
# (a run ended at a stage, -Dwe.stopAt, has no board to check: its result is a drawing that may break rules)
case " $P" in *" -Dwe.stopAt="*) PCB= ;; esac
if [ -f "$OUT/$B.ses" ] && [ -f "$PCB" ]; then bash "$T/kicad_check.sh" "$OUT" "$OUT/$B.ses" "$PCB" > "$OUT/kicad_check.out" 2>&1; fi
python3 -I - "$OUT" "$B" "$rc" <<'PY' | tee "$OUT/result.txt"
import json, os, sys
o, b, rc = sys.argv[1:]
try:
    j = json.load(open(o + '/' + b + '.json')); st = j['stats']; r = st['race']
    head = ('STOPPED after the pairs (status %s), ' % j.get('status') if j.get('stopped') else '') + f"routed {st['routed']} / {st['connections']}, per variant {sum(x['open'] for x in r)} {[x['open'] for x in r]}, vias {st['vias']}, wall {j['wall']:.0f}s"
except Exception as e:
    head = f"no result ({e})"
kicad = 'not checked by KiCad'
if os.path.exists(o + '/kicad_check.out'):
    k = open(o + '/kicad_check.out').read().splitlines()
    err = ', '.join(' '.join(l.split()[1:]) for l in k if l.startswith('error')) or 'no error'
    # (a project may call a clearance a warning: copper that breaks a rule is named whatever its severity)
    copper = ('clearance', 'hole_clearance', 'copper_edge_clearance', 'track_width', 'shorting_items', 'tracks_crossing', 'annular_width', 'drill_out_of_range')
    warn = ', '.join(' '.join(l.split()[1:]) for l in k if l.startswith('warning') and l.split()[1] in copper)
    err += f'; WARNINGS ON COPPER: {warn}' if warn else ''
    rat = [l for l in k if 'ratsnest' in l]
    kicad = f"KiCad: {err} | {rat[0] if rat else 'no count'}"
print(f"{os.path.basename(o)}: exit {rc}, {head} | {kicad}")
PY
grep -E "^STOPPED|-> VIOLATIONS|variant [0-9]+ of [0-9]+ failed" "$OUT/$B.log" | cut -c1-200
echo "$(date '+%F %T') $B done"
exit $rc
}
