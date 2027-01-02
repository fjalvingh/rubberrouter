#!/bin/bash
# tools/small.sh JAR OUTDIR [BOARD...]: the small boards of the board collection, one run each (one variant), KiCad's check
# after each. With BOARDs (a part of the name will do) those alone; without, the boards of tools/small-boards.txt, which
# route in under a minute. Ends with what is open against the reference (REF, a CSV of the collection's _evaluation/baselines)
# and the boards that differ. OPTS: switches for java ("-Dwe.x=true"); JOBS: how many at once (12), each waits for room
# (tools/room.py). One run is one draw: a board's change of a few connections may be chance.
set -e
[ $# -ge 2 ] || { sed -n 2,7p "$0"; exit 2; }
HERE=$(cd "$(dirname "$0")/.." && pwd); JAR=$(readlink -f "$1"); mkdir -p "$2"; OUT=$(readlink -f "$2"); shift 2
COLL=${COLL:-$HOME/git/routing/board-collection}; REF=${REF:-$COLL/_evaluation/baselines/557823c.csv}
[ ! -e "$OUT/result.csv" ] || { echo "small.sh: $OUT has a result already" >&2; exit 2; }
cp "$JAR" "$OUT/rr.jar" # (a rebuild during the run must not replace it)
LIST=$OUT/boards.txt
if [ $# -eq 0 ]; then cp "$HERE/tools/small-boards.txt" "$LIST"; else
  : > "$LIST"
  for b in "$@"; do
    python3 -I -c 'import json,sys; s=json.load(open(sys.argv[1])); m=[x for x in s if x==sys.argv[2]] or [x for x in s if sys.argv[2] in x]; print(*m, sep="\n")' "$COLL/_sources/set.json" "$b" | grep . >> "$LIST" \
      || { echo "small.sh: no board named $b" >&2; exit 2; }
  done
  sort -u -o "$LIST" "$LIST"
fi
T0=$(date +%s)
echo board,commit,date,seconds,unconnected,copper_errors,errors,vias,length_mm,designer_vias,designer_length_mm,failed > "$OUT/result.csv"
export JAVA_TOOL_OPTIONS="$OPTS"
xargs -P "${JOBS:-12}" -I{} python3 -I "$HERE/tools/room.py" --mem 3.5 --cpu 1 --name "small {}" -- \
  python3 -I "$COLL/_tools/trial.py" --jar "$OUT/rr.jar" --src "$HERE" --out "$OUT" --csv "$OUT/result.csv" {} < "$LIST" > "$OUT/batch.log" 2>&1 || true
python3 -I - "$REF" "$OUT/result.csv" $(( $(date +%s) - T0 )) <<'P'
import csv, sys
def rd(f): return {r['board']: r for r in csv.DictReader(open(f))}
a, b = rd(sys.argv[1]), rd(sys.argv[2]); n = lambda r, k: int(r[k] or 0)
bad = [x for x in b if b[x]['failed']]; both = [x for x in b if x in a and not b[x]['failed'] and not a[x]['failed']]
print('%d boards in %s s; open %d -> %d, clean %d -> %d, copper errors %d -> %d' % (len(both), sys.argv[3],
    sum(n(a[x], 'unconnected') for x in both), sum(n(b[x], 'unconnected') for x in both),
    *(sum(n(r[x], 'unconnected') + n(r[x], 'copper_errors') == 0 for x in both) for r in (a, b)),
    sum(n(a[x], 'copper_errors') for x in both), sum(n(b[x], 'copper_errors') for x in both)))
d = lambda x: n(b[x], 'unconnected') - n(a[x], 'unconnected')
for x in sorted((x for x in both if d(x) or n(a[x], 'copper_errors') != n(b[x], 'copper_errors')), key=d):
    print('  %+d  %s: open %s -> %s, copper errors %s -> %s' % (d(x), x, a[x]['unconnected'], b[x]['unconnected'], a[x]['copper_errors'], b[x]['copper_errors']))
for x in bad: print('  FAILED', x, b[x]['failed'])
P
