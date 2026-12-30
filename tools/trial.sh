#!/bin/bash
# usage: trial.sh JAR OUTDIR BASE MODE "PROPS" SEED...
#   BASE: the baseline's runs, BASE/mb-sN for seed N, each made by tools/run_board.sh with
#         "--checkpoints BASE/mb-sN/ck --checkpoint-every 5 --checkpoint-keep-repair"
#   MODE: tail   only each variant's repairs and what follows, gone on from the baseline's kept checkpoints: for a
#                trial that changes nothing before a variant's repairs (about half a run's time)
#         settle the settling, the drawing, the repairs and what follows, gone on from each variant's state as its
#                negotiation left it (a baseline made with --checkpoint-keep-settle too: BASE/mb-sN/ck/at-settle)
#         pairs  the whole routing, with the pairs as the baseline laid them alone: for a trial that leaves the pairs'
#                stage as it was
#         whole  everything
#   PROPS: the trial's own -D switches in one argument ("" for a control: MODE tail then gives the baseline's session
#          byte for byte, which is the proof that the jar routes as the baseline's did)
#   environment: PAR how many run at once at most (default: as many as the machine has room for, tools/room.py; 3 with ROOM=off); CK where seed N's kept checkpoints are, with %s for N, if they
#   are not at BASE/mb-sN/ck/at-repair (at-settle for MODE settle); JAVA;
#   UNTIL=drawn ends each variant at its first drawing (-Dwe.stopAt=drawn; not with MODE tail, which begins after it,
#   nor with MODE whole: the switch ends the pairs' own routings at their first drawing too, and the mainboard then
#   keeps 8 of its 9 pairs and is another routing from the start):
#   a screen of a change to the negotiation or the settling in a third of a run's time with MODE pairs (the mainboard,
#   2026-12-29: 55 minutes for 2:42), read against the baseline's own stage lines: no run of the baseline for it (the
#   baseline's jar gone on this way gives the baseline's stage lines, line for line); tools/trial_read.py says what
#   such a reading is worth
#   STOP=Z ends the set when the seeds still to come cannot turn it into a "yes": after each seed tools/trial_read.py
#   reckons what the rest would have to average (its --planned, the seeds given here) and writes that line to
#   OUTDIR/log.txt, always; with STOP, from the second seed on, when that is more than Z standard errors away (4 is
#   the careful choice) no further seed is started, those running are ended and the log says STOPPED. Only ever
#   for a "no"; without STOP the session reads the lines and decides.
# A trial of a change against a baseline's runs, seed by seed, in the baseline's own form: the heap, the collector,
# the heat, the workers and the switches of each run are read from BASE/mb-sN/props.txt, and PROPS is added. Each
# run is tools/run_board.sh's, in OUTDIR/mb-sN. OUTDIR/log.txt gets a line when a run ends (read every line as it
# comes: a set stops when its answer can no longer change), OUTDIR/pid this script's pid, OUTDIR/END its end.
# Started again it leaves the seeds that have a result. Read it with tools/trial_read.py BASE OUTDIR.
# The baseline for it: SEED=N X=10g HEAT=8 WORKERS=8 tools/run_board.sh JAR BASE/mb-sN BOARD "PROPS" --checkpoints BASE/mb-sN/ck
# --checkpoint-every 5 --checkpoint-keep-repair [--checkpoint-keep-settle] (a run of `whole` writes no checkpoints: its time is under the baseline's by what those cost).
# Each seed starts when the machine has room for it. With ROOM=off PAR times the baseline's heap must fit the machine
# (free -g, ~/RUNS.md).
{ # (read whole before it starts: an edit of this file during a run does not reach the run)
T=$(dirname "$(readlink -f "$0")")
[ $# -ge 6 ] || { sed -n 2,15p "$0"; exit 2; }
JAR=$(readlink -f "$1"); OUT=$2; BASE=$(readlink -f "$3"); MODE=$4; P=$5; shift 5
case $MODE in tail|settle|pairs|whole) ;; *) echo "trial.sh: MODE is tail, settle, pairs or whole, not $MODE" >&2; exit 2 ;; esac
AT=at-repair; [ $MODE = settle ] && AT=at-settle
case ${UNTIL:-} in '') ;; drawn) [ $MODE != tail ] || { echo "trial.sh: UNTIL=drawn does not go with MODE tail: the tail begins after the drawing" >&2; exit 2; }
    [ $MODE != whole ] || { echo "trial.sh: UNTIL=drawn does not go with MODE whole: -Dwe.stopAt=drawn would end the pairs' own routings at their first drawing too (use MODE pairs)" >&2; exit 2; }
    P="$P -Dwe.stopAt=drawn" ;;
  *) echo "trial.sh: UNTIL is drawn or not given, not $UNTIL" >&2; exit 2 ;; esac
for s in "$@"; do
  [ -f "$BASE/mb-s$s/props.txt" ] || { echo "trial.sh: no $BASE/mb-s$s/props.txt" >&2; exit 2; }
  # shellcheck disable=SC2059
  ck=$(printf "${CK:-$BASE/mb-s%s/ck/$AT}" "$s")
  # (a board whose pairs are not laid alone first has no pairs.ckpt)
  if [ $MODE = pairs ]; then [ -f "$ck/pairs.ckpt" ] || { echo "trial.sh: no pairs of seed $s in $ck" >&2; exit 2; }
  elif [ $MODE != whole ]; then ls "$ck"/routing*-variant0.ckpt > /dev/null 2>&1 || { echo "trial.sh: no kept checkpoints of seed $s in $ck" >&2; exit 2; }; fi
done
case ${STOP:-0} in *[!0-9.-]*) echo "trial.sh: STOP is a number of standard errors, not $STOP" >&2; exit 2 ;; esac
N=$#
[ "${ROOM:-}" = off ] && PAR=${PAR:-3}; PAR=${PAR:-$N}
mkdir -p "$OUT"; OUT=$(readlink -f "$OUT"); cp "$JAR" "$OUT/trial.jar"; echo $$ > "$OUT/pid"; rm -f "$OUT/END" "$OUT/STOP"
echo "$(date '+%F %T') start: jar $(sha256sum < "$OUT/trial.jar" | cut -c1-16), $MODE${UNTIL:+ until $UNTIL}${STOP:+, STOP=$STOP}, [$P], seeds $*, at most $PAR at once; $(free -g | sed -n 2p | tr -s ' ')" >> "$OUT/log.txt"
one() { # seed
  local s=$1 o=$OUT/mb-s$1 b=$BASE/mb-s$1 n ck props heat workers x gc
  n=$(basename "$(ls "$b"/*.ses | grep -v tidied | head -1)" .ses)
  # the baseline's line: PROPS | ARGS | -XmxN COLLECTOR
  props=$(cut -d'|' -f1 "$b/props.txt" | xargs); x=$(cut -d'|' -f3 "$b/props.txt" | xargs)
  gc=${x#* }; [ "$gc" = "$x" ] && gc=; x=${x%% *}; x=${x#-Xmx}
  heat=$(cut -d'|' -f2 "$b/props.txt" | sed -n 's/.*--heat \([0-9]*\).*/\1/p'); workers=$(cut -d'|' -f2 "$b/props.txt" | sed -n 's/.*--workers \([0-9]*\).*/\1/p')
  # shellcheck disable=SC2059
  ck=$(printf "${CK:-$BASE/mb-s%s/ck/$AT}" "$s")
  local from=()
  { [ $MODE = tail ] || [ $MODE = settle ]; } && from=(--go-on-from "$ck")
  [ $MODE = pairs ] && from=(--pairs-from "$ck")
  X=$x GC=$gc HEAT=$heat WORKERS=$workers SEED=$s bash "$T/run_board.sh" "$OUT/trial.jar" "$o" "$n" "$props $P" "${from[@]}" > "$o.out" 2>&1
  rm -f "$o/rr.jar"   # (the same as OUTDIR/trial.jar)
  echo "$(date '+%F %T') seed $s: $(tr '\n' ' ' < "$o/result.txt" | cut -c1-330); session $(sha256sum < "$o/$n.ses" | cut -c1-16) (the baseline's $(sha256sum < "$b/$n.ses" | cut -c1-16)); $(grep -a Elapsed "$o/time.txt" | sed 's/.*): //'), processor $(grep -a 'User time' "$o/time.txt" | sed 's/.*: //') s" >> "$OUT/log.txt"
  # what the seeds still to come would have to do for a "yes", and with STOP whether the set ends here
  python3 -I "$T/trial_read.py" "$BASE" "$OUT" --planned "$N" ${STOP:+--stop "$STOP"} > "$o.read" 2>&1; local rc=$?
  local line; line=$(grep '^after ' "$o.read")
  # (two seeds that end together reckon the same line: once is enough)
  [ -n "$line" ] && ! grep -qF "$line" "$OUT/log.txt" && echo "$(date '+%F %T') $line" >> "$OUT/log.txt"
  [ $rc = 3 ] && touch "$OUT/STOP"
}
tree() { local c; echo "$1"; for c in $(pgrep -P "$1"); do tree "$c"; done; }
ended() { # with STOP reached: the runs still going are ended, each with what it started
  [ -f "$OUT/STOP" ] || return 1
  [ -z "${SAID:-}" ] || return 0
  SAID=1
  local p all=
  for p in $(jobs -rp); do all="$all $(tree "$p" | tr '\n' ' ')"; done
  # shellcheck disable=SC2086
  [ -n "${all// /}" ] && kill $all 2> /dev/null
  echo "$(date '+%F %T') STOPPED: the seeds still to come cannot turn it into a \"yes\" (STOP=$STOP); the runs still going were ended, the seeds not begun are left" >> "$OUT/log.txt"
  return 0
}
for s in "$@"; do
  [ -s "$OUT/mb-s$s/result.txt" ] && ! grep -q "no result" "$OUT/mb-s$s/result.txt" && continue
  while [ "$(jobs -rp | wc -l)" -ge "$PAR" ]; do wait -n; ended && break 2; done
  [ -f "$OUT/STOP" ] && { ended; break; }
  one "$s" &
  sleep 0.5   # (they ask for room in the order given)
done
while [ -n "$(jobs -rp)" ]; do wait -n; ended && break; done
wait
date '+%F %T' > "$OUT/END"
exit 0
}
