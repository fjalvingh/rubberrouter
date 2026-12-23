#!/bin/bash
# KiCad's own check of the bench's sessions: what the routing adds to the bare board's findings, and what is open.
#
# usage: tools/bench_kicad.sh OUTDIR [--record]
#   OUTDIR    a directory tools/bench.sh wrote (NAME.ses a board); gets kicad/NAME.txt and the boards with the session
#   --record  writes the result over the reference, tools/bench-kicad.txt
# environment: KICAD_PAR boards at once (default 4: each takes about 2 GB for some seconds)
#
# Every board of boards/ that has a .kicad_pcb is checked, routed and bare. Counted are KiCad's errors of every kind,
# and findings on copper also where the board's project calls them a warning; "added" is what
# the routed board has and the bare one has not, place by place. A place KiCad names several times is counted
# once. Of the solder mask's bridges only those of a track or a via count: a board may have hundreds between its own
# pads, and KiCad lists at most 199 of a kind, not the same ones every time: a kind that reached that is named, not counted. Ends with 1 when a board has
# more open or more added than the reference says, or could not be checked; with 3 where there is no KiCad.
set -u
ROOT=$(cd "$(dirname "$(readlink -f "$0")")/.." && pwd); T=$ROOT/tools; REF=$T/bench-kicad.txt
[ $# -ge 1 ] && [ -d "$1" ] || { sed -n 2,7p "$0"; exit 2; }
OUT=$(readlink -f "$1"); RECORD=0
case "${2:-}" in --record) RECORD=1 ;; "") ;; *) echo "unknown argument: $2" >&2; exit 2 ;; esac
if ! command -v kicad-cli > /dev/null || ! python3 -c 'import pcbnew' 2> /dev/null; then
  echo "NOT CHECKED BY KICAD: no kicad-cli, or no python3 with its pcbnew module"; exit 3; fi
rm -rf "$OUT/kicad"; mkdir -p "$OUT/kicad"
export ROOT T OUT
one() {
  n=$1; k=$OUT/kicad; mkdir -p "$k/$n-bare"
  for e in kicad_pcb kicad_pro kicad_dru; do [ -f "$ROOT/boards/$n.$e" ] && cp "$ROOT/boards/$n.$e" "$k/$n-bare/"; done
  kicad-cli pcb drc --severity-all --format json --refill-zones -o "$k/$n-bare/drc.json" "$k/$n-bare/$n.kicad_pcb" > "$k/$n-bare/drc.out" 2>&1
  [ -f "$OUT/$n.ses" ] && bash "$T/kicad_check.sh" "$k/$n" "$OUT/$n.ses" "$ROOT/boards/$n.kicad_pcb" > "$k/$n.txt" 2>&1
}
export -f one
NAMES=$(cd "$ROOT/boards" && ls ./*.kicad_pcb | sed 's|^\./||; s/\.kicad_pcb$//')
echo "$NAMES" | xargs -P "${KICAD_PAR:-4}" -I{} bash -c 'one {}'
# shellcheck disable=SC2086
python3 -I - "$OUT/kicad" "$REF" "$RECORD" $NAMES <<'PY'
import collections, json, os, re, sys
k, ref, record, names = sys.argv[1], sys.argv[2], sys.argv[3] == '1', sys.argv[4:]
COPPER = {'clearance', 'hole_clearance', 'copper_edge_clearance', 'track_width', 'shorting_items', 'tracks_crossing', 'annular_width', 'drill_out_of_range'}
LIMIT = 199  # KiCad lists no more of a kind
def places(f):
    """The findings, each a kind and the things it is about, once however often it is named; and the kinds KiCad stopped counting."""
    vs = [v for v in json.load(open(f))['violations'] if v['severity'] == 'error' or v['type'] in COPPER]
    mine = [v for v in vs if v['type'] != 'solder_mask_bridge' or any(re.match('Track|Via|Arc', i['description']) for i in v['items'])]
    return {(v['type'], tuple(sorted(i['uuid'] for i in v['items']))) for v in mine}, {t for t, n in collections.Counter(v['type'] for v in vs).items() if n >= LIMIT}
def read(line):
    n, o, *a = line.split()
    return n, int(o), {x.split('=')[0]: int(x.split('=')[1]) for x in a if '=' in x}
try: want = {r[0]: r for r in (read(l) for l in open(ref) if l.strip() and not l.startswith('#'))}
except FileNotFoundError: want = {}
bad, lines = 0, []
for n in names:
    if not os.path.exists(f'{k}/../{n}.ses'):
        print(f'{n:24} NOT CHECKED (no session)'); bad = 1; continue
    try:
        (routed, full), (bare, _) = places(f'{k}/{n}/kicad/drc.json'), places(f'{k}/{n}-bare/drc.json')
        added = collections.Counter(t for t, _ in routed - bare if t not in full)
        o = int(re.search(r'(\d+) open in', open(f'{k}/{n}.txt').read()).group(1))
    except (OSError, AttributeError, KeyError, ValueError) as e:
        print(f'{n:24} NOT CHECKED ({type(e).__name__}: {e}; {k}/{n}.txt)'); bad = 1; continue
    a = ' '.join(f'{t}={c}' for t, c in sorted(added.items())) or 'none'
    lines.append(f'{n} {o} {a}')
    say = ''
    if not record:
        if n not in want: say, bad = 'NOT IN THE REFERENCE', 1
        else:
            _, wo, wa = want[n]
            worse = o > wo or any(c > wa.get(t, 0) for t, c in added.items())
            less = o < wo or any(added.get(t, 0) < c for t, c in wa.items())
            was = f"(was {wo} open, added {' '.join(f'{t}={c}' for t, c in wa.items()) or 'none'})"
            say = 'WORSE ' + was if worse else 'better ' + was if less else 'as recorded'
            bad |= worse
    limit = f"  (not counted, KiCad stops listing at {LIMIT}: {', '.join(sorted(full))})" if full else ''
    print(f'{n:24} {o:3} open, added by the routing: {a}  {say}{limit}')
if record and not bad:
    with open(ref, 'w') as f:
        f.write('# KiCad on the bench boards as recorded by tools/bench_kicad.sh --record: board, connections open, and what the\n'
                '# routing adds to the findings the bare board has (KIND=COUNT, or none).\n' + '\n'.join(lines) + '\n')
    print('recorded:', ref)
sys.exit(1 if bad else 0)
PY
