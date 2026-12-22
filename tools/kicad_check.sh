#!/bin/bash
# usage: kicad_check.sh OUTDIR session.ses [BOARD]
#   BOARD: a board's name in boards-large/ or boards/ (default omnibone-mainboard), or the path of a .kicad_pcb
#   whose .kicad_pro lies beside it.
# KiCad's own verdict on a session: copies the board's KiCad files to OUTDIR/kicad, imports the session, fills the
# zones, runs KiCad's DRC and the pad census (how many connections are really open). Never touches the board's
# own files. Prints the DRC's counts by kind, the census line and, where the board has differential pairs, how
# much of their length runs coupled. Left in OUTDIR/kicad: the board with the session in it, drc.json, conn.txt.
# Needs kicad-cli and a python3 with KiCad's pcbnew module.
set -e
T=$(dirname "$(readlink -f "$0")"); ROOT=$(readlink -f "$T/..")
[ $# -ge 2 ] || { sed -n 2,4p "$0"; exit 2; }
OUT=$1; SES=$(readlink -f "$2"); B=${3:-omnibone-mainboard}; K=$OUT/kicad
if [ -f "$B" ]; then SRC=$(dirname "$(readlink -f "$B")"); B=$(basename "$B" .kicad_pcb)
elif [ -f "$ROOT/boards-large/$B.kicad_pcb" ]; then SRC=$ROOT/boards-large
elif [ -f "$ROOT/boards/$B.kicad_pcb" ]; then SRC=$ROOT/boards
else echo "kicad_check.sh: no $B.kicad_pcb in boards-large/ or boards/" >&2; exit 2; fi
rm -rf "$K"; mkdir -p "$K"
for e in kicad_pcb kicad_pro kicad_dru; do if [ -f "$SRC/$B.$e" ]; then cp "$SRC/$B.$e" "$K/"; fi; done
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
python3 "$T/conn.py" "$P" --list > "$K/conn.txt" 2>/dev/null
grep -m1 ratsnest "$K/conn.txt"
# the differential pairs as routed: how much of their length runs coupled (tools/pairs.py)
# (from the run's own lines, which have no teardrops: its JSON is beside the session)
RJ=${SES%.ses}.json
if [ -f "$RJ" ] && [ -f "$T/names/$B.txt" ]; then echo "pairs: $(python3 "$T/pairs.py" "$RJ" "$T/names/$B.txt" "$P" 2>/dev/null | tail -1)"
else echo "pairs (with the teardrops' tracks, lengths too long): $(python3 "$T/pairs.py" "$P" 2>/dev/null | tail -1)"; fi
