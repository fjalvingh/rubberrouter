#!/bin/bash
# check_fixed2.sh RUNDIR BOARDDIR NAME (2026-12-10): KiCad's check of a run on a board with locked pairs
# (BOARDDIR/NAME.kicad_pcb, made by day10/pairs_fixed.py or own_fixed.py): as tools/kicad_check.sh, from that
# board. KiCad's session import keeps locked tracks; import_fixed.py says how many it had before and after.
cd REPO; E=build/eval-2026-11-17; N=$E/day10; T=$E/tools
O=$1; D=$2; B=$3; K=$O/kicad; P=$K/$B.kicad_pcb; OB=$B; [ $B = omnibone-mainboard ] && OB=mainboard
rm -rf "$K"; mkdir -p "$K"
for e in kicad_pcb kicad_pro kicad_dru; do [ -f $D/$B.$e ] && cp $D/$B.$e "$K/"; done
python3 $N/import_fixed.py "$P" $O/$OB.ses $D/pairs.json 2>/dev/null | grep -v swig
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
