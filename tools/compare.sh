#!/bin/bash
# Routes boards with this router and with Freerouting, side by side, for the documentation's comparison
# (docs/comparison/): the same DSN, the same number of cores, both results judged by KiCad.
#
# usage: tools/compare.sh RR.jar FREEROUTING.jar OUTDIR BOARD.dsn...
#   BOARD.dsn   with its .kicad_pcb and .kicad_pro beside it
#   OUTDIR      gets BOARD/rr, BOARD/fr and BOARD/frd (the session, the log, time.txt, kicad/) and BOARD/bare (KiCad's check of the
#               board unrouted). A result that is there is not made again: delete its directory for that
# environment: LANES the cores of each run at once, a list a lane (default "0-3 4-7": two at a time, four cores each),
#   X the heap of a run (default 6g), ONLY some of the programs ("rr fr", default "rr fr frd"), JAVA the java to use (default: java),
#   FRLIMIT the longest a Freerouting run may take, as HH:MM:SS (default: its own, 12 hours),
#   SWITCHES more -Dwe.* switches for this router's runs (written to run.txt)
#
# Then tools/compare_table.py OUTDIR writes the tables.
#
# The router gets -Dwe.pairs.stop=false (without it a board whose pairs cannot all be laid stops after them) and
# --no-ses-teardrops (a teardrop comes into KiCad as a fan of tracks, which would count as trace length). Freerouting is
# run twice: "fr" is given the limits of the board's KiCad project, which a DSN does not carry and this router reads
# from the project itself (the least track width, for its necks; the clearances of holes and of the edge); "frd" is
# Freerouting at its defaults. Its window, servers and telemetry are off, and a proxy that does not exist keeps it from the
# network. Its own limit is 12 hours a board, FRLIMIT sets another (its router.job_timeout: it stops by itself and
# writes the session it has); this router's runs have no time limit.
set -u
[ $# -ge 4 ] || { sed -n 2,14p "$0"; exit 2; }
T=$(dirname "$(readlink -f "$0")"); RR=$(readlink -f "$1"); FR=$(readlink -f "$2"); OUT=$3; shift 3
mkdir -p "$OUT"; OUT=$(readlink -f "$OUT")
cmp -s "$RR" "$OUT/rr.jar" || cp "$RR" "$OUT/rr.jar"; cmp -s "$FR" "$OUT/fr.jar" || cp "$FR" "$OUT/fr.jar"
git -C "$T" log --oneline -1 > "$OUT/commit.txt" 2> /dev/null
read -r -a LANE <<< "${LANES:-0-3 4-7}"
export T OUT JAVA=${JAVA:-java} X=${X:-6g} LANES="${LANE[*]}" FRLIMIT=${FRLIMIT:-} SWITCHES=${SWITCHES:-}
# (seconds this machine has slept since it started: a run that spans a sleep has no time to compare)
slept() { python3 -I -c 'import time; print(round(time.clock_gettime(time.CLOCK_BOOTTIME) - time.clock_gettime(time.CLOCK_MONOTONIC)))'; }
one() {
  p=$1; dsn=$2; n=$(basename "$dsn" .dsn); o=$OUT/$n/$p; read -r -a lane <<< "$LANES"; cores=${lane[$SLOT]}
  [ -f "$o/kicad/drc.json" ] && { echo "$n $p: there already"; return; }
  mkdir -p "$o"
  # (a run cut off, the machine switched off say, has no "exit 0": it is made again, whatever it left)
  if [ ! -f "$o/$n.ses" ] || ! grep -q '^exit 0' "$o/run.txt" 2> /dev/null; then
    rm -f "$o/$n.ses"; echo "$(date '+%F %T') cores $cores, heap $X, load before: $(cut -d' ' -f1-3 /proc/loadavg)" > "$o/run.txt"
    if [ "$p" = rr ]; then
      [ -n "$SWITCHES" ] && echo "switches: $SWITCHES" >> "$o/run.txt"
      set -- -Dwe.pairs.stop=false $SWITCHES -cp "$OUT/rr.jar" to.etc.rr.bench.DumpRoute "$o/$n.json" "$dsn" -o "$o/$n.ses" --workers 4 --portfolio 8 --quiet --no-ses-teardrops
    else
      mkdir -p "$o/userdata"; limits=
      [ "$p" = fr ] && limits=$(python3 -I - "${dsn%.dsn}.kicad_pro" <<'PY'
import json, sys
r = json.load(open(sys.argv[1]))['board']['design_settings']['rules']
# (a least width of 0 says nothing: Freerouting's own neck stays)
for k, f in (('min_track_width', 'neck_width_um'), ('min_hole_clearance', 'hole_clearance_um'), ('min_hole_to_hole', 'hole_to_hole_um'), ('min_copper_edge_clearance', 'copper_to_edge_clearance_um')):
    v = r.get(k)
    if v is not None and not (v == 0 and k == 'min_track_width'): print(f'--router.{f}={v * 1000:g}')
PY
)
      echo "limits: $(echo $limits)" >> "$o/run.txt"
      [ -n "$FRLIMIT" ] && { limits="$limits --router.job_timeout=$FRLIMIT"; echo "time limit: $FRLIMIT" >> "$o/run.txt"; }
      set -- -Dhttp.proxyHost=127.0.0.1 -Dhttp.proxyPort=9 -Dhttps.proxyHost=127.0.0.1 -Dhttps.proxyPort=9 -jar "$OUT/fr.jar" -de "$dsn" -do "$o/$n.ses" \
        "--user_data_path=$o/userdata" --gui.enabled=false --api_server.enabled=false --mcp_server.enabled=false \
        --usage_and_diagnostic_data.disable_analytics=true --profile.allow_telemetry=false "--router.result_json=$o/$n.json" $limits
    fi
    s0=$(slept)
    ( cd "$o" && taskset -c "$cores" /usr/bin/time -v -o time.txt "$JAVA" "-Xmx$X" -XX:+HeapDumpOnOutOfMemoryError "-XX:HeapDumpPath=$o" "$@" > "$n.log" 2>&1 < /dev/null )
    rc=$?; echo "exit $rc, load after: $(cut -d' ' -f1-3 /proc/loadavg), slept: $(( $(slept) - s0 )) s" >> "$o/run.txt"
  fi
  if [ ! -f "$o/$n.ses" ]; then echo "$n $p: NO SESSION, see $o/$n.log"; return; fi
  bash "$T/kicad_check.sh" "$o" "$o/$n.ses" "${dsn%.dsn}.kicad_pcb" > "$o/kicad_check.out" 2>&1
  echo "$n $p: $(grep -h Elapsed "$o/time.txt" | sed 's/.*: //') $(grep -h ratsnest "$o/kicad_check.out")"
}
bare() {
  dsn=$1; n=$(basename "$dsn" .dsn); o=$OUT/$n/bare; [ -f "$o/drc.json" ] && return; mkdir -p "$o"
  for e in kicad_pcb kicad_pro kicad_dru; do [ -f "${dsn%.dsn}.$e" ] && cp "${dsn%.dsn}.$e" "$o/"; done
  kicad-cli pcb drc --severity-all --format json --refill-zones -o "$o/drc.json" "$o/$n.kicad_pcb" > "$o/drc.out" 2>&1
}
export -f one bare slept
B=(); for d in "$@"; do B+=("$(readlink -f "$d")"); done
printf '%s\n' "${B[@]}" | xargs -P 2 -I{} bash -c 'bare {}'
for d in "${B[@]}"; do for p in ${ONLY:-rr fr frd}; do echo "$p $d"; done; done |
  xargs -P "${#LANE[@]}" -L 1 --process-slot-var=SLOT bash -c 'one "$0" "$1"'
