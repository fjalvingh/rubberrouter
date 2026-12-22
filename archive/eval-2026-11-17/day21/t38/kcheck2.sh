#!/bin/bash
# kcheck2.sh NAME SRC_KICAD_DIR TRACES.json OUTDIR : kcheck.sh for any board NAME; copies a run's checked KiCad board, adds the traces (spokeadd.py), KiCad's check again; counts
set -e; N=$1; shift
T=$(dirname "$(readlink -f "$0")"); E=$(readlink -f "$T/../..")
rm -rf "$3"; mkdir -p "$3"; cp "$1"/$N.kicad_pcb "$1"/$N.kicad_pro "$3"/; [ -f "$1"/$N.kicad_dru ] && cp "$1"/$N.kicad_dru "$3"/ || true
python3 "$E/tools/spokeadd.py" "$3/$N.kicad_pcb" "$2" 2>/dev/null
kicad-cli pcb drc --severity-all --format json --refill-zones -o "$3/drc.json" "$3/$N.kicad_pcb" > "$3/drc.out" 2>&1 || true
python3 - "$1/drc.json" "$3/drc.json" <<'PY'
import json, sys, collections
c = [collections.Counter(v['type'] for v in json.load(open(f))['violations']) for f in sys.argv[1:3]]
u = [len(json.load(open(f)).get('unconnected_items', [])) for f in sys.argv[1:3]]
for t in sorted(set(c[0]) | set(c[1])):
    if c[0][t] != c[1][t] or t == 'starved_thermal': print(f'  {t:28} {c[0][t]:5} -> {c[1][t]}')
print(f'  unconnected                  {u[0]:5} -> {u[1]}')
PY
