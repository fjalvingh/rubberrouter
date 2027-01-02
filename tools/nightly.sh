#!/bin/bash
# usage: nightly.sh DIR     (from cron on chatelet; by hand the same command takes an unfinished set on)
# The mainboard's guard (the user, 2027-01-01 and 2027-01-02): five whole mainboards, seeds 0 to 4, of what is in `main`,
# once a day late in the morning (the name is from when it ran at night; the hour: ~/RUNS.md).
#   DIR: a checkout that belongs to this script alone: it is put on origin's `main`, detached, at every set. The sets are
#   in DIR/runs/nightly:
#     DATE-COMMIT/   one set: main.jar, mb-s0 to mb-s4 (tools/run_board.sh), log.txt, compare.txt, END when it is done
#     log.txt        a line for every day, also for one with nothing to do
#     last           the commit of the last set that is whole: no set starts while the router, its build and the board are
#                    the same as there
#     current        the set begun last: without its END, and with the code unchanged, it is gone on with from its checkpoints
#     against        (by hand) the directory of the set a new one is read against, for compare.txt
#   environment, for a trial on a small board: BOARD, SEEDS, X, WORKERS, HEAT, URL (where `main` is fetched from), REF
{ # (read whole before it starts: the checkout changes under it)
T=$(dirname "$(readlink -f "$0")") # (cron runs a copy in DIR/runs/nightly, compare_sets.py beside it)
[ $# -eq 1 ] && cd "$1" || { sed -n 2,13p "$0"; exit 2; }
JDK=$(ls -d "$HOME"/.gradle/jdks/eclipse_adoptium-25-*.2 2> /dev/null | tail -1) # (cron has no java of its own on its PATH)
export JAVA=${JAVA:-$JDK/bin/java} JAVA_HOME=${JAVA_HOME:-$JDK}
BOARD=${BOARD:-omnibone-mainboard} SEEDS=${SEEDS:-0 1 2 3 4} REF=${REF:-main}
URL=${URL:-https://github.com/fjalvingh/rubberrouter}
N=$PWD/runs/nightly; mkdir -p "$N"
say() { echo "$(date '+%F %T') $*" >> "$N/log.txt"; }
exec 9> "$N/lock"; flock -n 9 || { say "the set before still runs: nothing started"; exit 0; }
[ -z "$(git status --porcelain --untracked-files=no)" ] || { say "FAILED: $PWD has changes of its own"; exit 1; }
git fetch -q "$URL" "$REF" 2>> "$N/log.txt" || { say "FAILED: no fetch from $URL"; exit 1; }
C=$(git rev-parse FETCH_HEAD)
same() { [ -n "$1" ] && git cat-file -e "$1^{commit}" 2> /dev/null && git diff --quiet "$1" "$C" -- src/main build.gradle settings.gradle gradle "boards-large/$BOARD.*" "boards/$BOARD.*"; }
S=$(cat "$N/current" 2> /dev/null)
if [ -n "$S" ] && [ -d "$N/$S" ] && [ ! -e "$N/$S/END" ] && [ -f "$N/$S/main.jar" ] && same "$(cat "$N/$S/commit")"; then
  say "$S is taken on"
elif same "$(cat "$N/last" 2> /dev/null)"; then
  say "nothing to do: the router in $REF ($(git log -1 --format=%h "$C")) is that of the last set ($(cut -c1-7 "$N/last"))"; exit 0
else
  git checkout -q --detach "$C" 2>> "$N/log.txt" || { say "FAILED: no checkout of $C"; exit 1; }
  rm -f build/libs/*-all.jar
  ./gradlew -q --no-daemon fatJar < /dev/null > "$N/build.out" 2>&1 || { say "FAILED: the jar was not built, see build.out"; exit 1; }
  S=$(date +%F)-$(git log -1 --format=%h); mkdir -p "$N/$S"; cp build/libs/*-all.jar "$N/$S/main.jar" || { say "FAILED: no jar"; exit 1; }
  echo "$C" > "$N/$S/commit"; echo "$S" > "$N/current"; say "$S starts: $(git log -1 --format=%s | cut -c1-100)"
fi
O=$N/$S; L=$O/log.txt
echo "$(date '+%F %T') start; $(sha256sum "$O/main.jar" | cut -c1-16)" >> "$L"
export X=${X:-7g} HEAT=${HEAT:-8} WORKERS=${WORKERS:-8} GC="-XX:+UseParallelGC -XX:ParallelGCThreads=8 -XX:NewRatio=5 -XX:+UseTransparentHugePages"
for s in $SEEDS; do
  R=$O/mb-s$s
  [ -f "$R/result.txt" ] && [ -f "$R/$BOARD.ses" ] && continue
  A=(--checkpoints "$R/ck"); ls "$R"/ck/*.ckpt > /dev/null 2>&1 && A+=(--go-on)
  mkdir -p "$R/ck"
  ( SEED=$s bash tools/run_board.sh "$O/main.jar" "$R" "$BOARD" "-Dwe.pairs.stop=false -Dwe.stageTimes=true" "${A[@]}" > "$R.out" 2>&1
    [ -f "$R/$BOARD.ses" ] && rm -rf "$R/ck"
    echo "$(date '+%F %T') seed $s: $(sha256sum "$R/$BOARD.ses" 2> /dev/null | cut -c1-16); $(tr '\n' ' ' < "$R/result.txt" | cut -c1-300); $(grep Elapsed "$R/time.txt" | sed 's/.*): //')" >> "$L" ) 9>&- & sleep 1
done; wait
for s in $SEEDS; do [ -f "$O/mb-s$s/$BOARD.ses" ] || { say "$S: FAILED, seed $s and maybe others have no session: taken on at the next start"; exit 1; }; done
cp "$O/commit" "$N/last"; date > "$O/END"
if [ -s "$N/against" ]; then "$T/compare_sets.py" before="$(cat "$N/against")" "$S=$O" > "$O/compare.txt" 2>&1; fi
say "$S is done$([ -f "$O/compare.txt" ] && grep -E "^(sum |$S - )" "$O/compare.txt" | sed 's/^/; /' | tr -d '\n')"
exit 0
}
