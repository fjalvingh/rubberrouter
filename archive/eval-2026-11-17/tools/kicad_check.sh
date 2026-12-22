#!/bin/bash
# usage: kicad_check.sh OUTDIR session.ses [BOARD]   (BOARD: a name in boards-large, default omnibone-mainboard)
# Copies the board's KiCad files to OUTDIR/kicad, imports the session, fills the zones,
# runs KiCad's DRC and the pad census. Never touches boards-large.
set -e
T=$(dirname "$(readlink -f "$0")"); ROOT=$(readlink -f "$T/../../..")
OUT=$1; SES=$(readlink -f "$2"); B=${3:-omnibone-mainboard}; K=$OUT/kicad
rm -rf "$K"; mkdir -p "$K"
for e in kicad_pcb kicad_pro kicad_dru; do if [ -f "$ROOT/boards-large/$B.$e" ]; then cp "$ROOT/boards-large/$B.$e" "$K/"; fi; done
P=$K/$B.kicad_pcb
python3 "$T/import_ses.py" "$P" "$SES" 2>/dev/null
python3 "$T/fill.py" "$P" 2>/dev/null
kicad-cli pcb drc --severity-all --format json --refill-zones -o "$K/drc.json" "$P" > "$K/drc.out" 2>&1 || true
python3 - "$K/drc.json" <<'PY'
import json, sys, collections
d = json.load(open(sys.argv[1]))
c = collections.Counter((v['severity'], v['type']) for v in d.get('violations', []))
for (s, t), n in sorted(c.items()): print(f'{s:8} {t:28} {n}')
print('unconnected_items (capped):', len(d.get('unconnected_items', [])))
PY
python3 ~/.claude/skills/kicad-verify/scripts/conn.py "$P" --list > "$K/conn.txt" 2>/dev/null
grep -m1 ratsnest "$K/conn.txt"
# the differential pairs as routed: how much of their length runs coupled (tools/pairs.py)
# (from the run's own lines, which have no teardrops: its JSON is beside the session)
RJ=$(ls "$(dirname "$SES")"/*.json 2>/dev/null | head -1)
if [ -n "$RJ" ] && [ -f "$T/names/$B.txt" ]; then echo "pairs: $(python3 "$T/pairs.py" "$RJ" "$T/names/$B.txt" "$P" 2>/dev/null | tail -1)"
else echo "pairs (with the teardrops' tracks, lengths too long): $(python3 "$T/pairs.py" "$P" 2>/dev/null | tail -1)"; fi
