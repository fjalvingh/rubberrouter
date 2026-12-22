#!/bin/bash
# check_fixed.sh RUNDIR (2026-12-10): KiCad's check of a run on the board with the locked pairs (day10/mbp):
# as tools/kicad_check.sh, with the pairs put back after the session's import (day10/import_fixed.py).
cd REPO; E=build/eval-2026-11-17; N=$E/day10; T=$E/tools
O=$1; K=$O/kicad; B=omnibone-mainboard; P=$K/$B.kicad_pcb
rm -rf "$K"; mkdir -p "$K"
for e in kicad_pcb kicad_pro kicad_dru; do cp $N/mbp/$B.$e "$K/"; done
python3 $N/import_fixed.py "$P" $O/mainboard.ses $N/mbp/pairs.json 2>/dev/null
python3 $T/fill.py "$P" 2>/dev/null
kicad-cli pcb drc --severity-all --format json --refill-zones -o "$K/drc.json" "$P" > "$K/drc.out" 2>&1 || true
python3 -I - "$K/drc.json" <<'PY'
import json, sys, collections
d = json.load(open(sys.argv[1]))
c = collections.Counter((v['severity'], v['type']) for v in d.get('violations', []))
for (s, t), n in sorted(c.items()): print(f'{s:8} {t:28} {n}')
print('unconnected_items (capped):', len(d.get('unconnected_items', [])))
PY
python3 ~/.claude/skills/kicad-verify/scripts/conn.py "$P" --list > "$K/conn.txt" 2>/dev/null
grep -m1 ratsnest "$K/conn.txt"
echo "pairs (from the board): $(python3 $T/pairs.py "$P" 2>/dev/null | tail -1)"
