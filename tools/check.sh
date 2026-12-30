#!/bin/bash
# The whole check of a change, one command: the test suite, the jar, the bench boards against the reference, and
# KiCad's check of what the bench made (tools/bench_kicad.sh).
#
# usage: tools/check.sh [OUTDIR]
#   OUTDIR  gets suite.log, bench.txt and what tools/bench.sh writes (default: runs/check-DATE-TIME)
# environment: as tools/bench.sh (BENCH_PAR, JAVA) and tools/bench_kicad.sh (KICAD_PAR), FORKS the suite's test JVMs at
#   once (default 4, up to 4 GB each), TOGETHER=1 runs the suite and the bench side by side (up to 28 GB at the
#   defaults; the same result sooner; give it only when that much memory is free)
#
# About thirteen minutes on 24 cores, ten with TOGETHER=1. Every test is run, also those Gradle holds as up to date.
# The bench is run even when a test fails, so that one run says all there is. Ends with 0 only if all passed (where
# there is no KiCad its part is left out, and said so), and says at the end what did not: the tests that failed, the
# boards that differ or are worse in KiCad. A change meant to alter the routing gives DIFF here: record the references
# anew with tools/bench.sh --record.
set -u
ROOT=$(cd "$(dirname "$(readlink -f "$0")")/.." && pwd)
case "${1:-}" in -*) sed -n 2,11p "$0"; exit 2 ;; esac
OUT=${1:-$ROOT/runs/check-$(date +%Y%m%d-%H%M%S)}
mkdir -p "$OUT"; OUT=$(readlink -f "$OUT")
cd "$ROOT" || exit 2
./gradlew -q fatJar > "$OUT/jar.log" 2>&1 || { cat "$OUT/jar.log"; echo "THE JAR DOES NOT BUILD: $OUT/jar.log"; exit 1; }
JAR=$OUT/rr-checked.jar
cp "$ROOT/build/libs/rr-$(sed -n "s/^version = '\(.*\)'/\1/p" build.gradle)-all.jar" "$JAR"
suite() {
  rm -rf build/test-results/test
  ./gradlew test --rerun "-Pforks=${FORKS:-4}" > "$OUT/suite.log" 2>&1; echo $? > "$OUT/suite.exit"
  python3 -I - build/test-results/test > "$OUT/suite.txt" <<'PY'
import glob, sys, xml.etree.ElementTree as E
n = bad = skip = 0
for f in glob.glob(sys.argv[1] + '/*.xml'):
    r = E.parse(f).getroot()
    n += int(r.get('tests')); skip += int(r.get('skipped'))
    for c in r.iter('testcase'):
        if c.find('failure') is not None or c.find('error') is not None:
            bad += 1; print('  FAILED', c.get('classname') + '.' + c.get('name'))
print(f'{n} tests, {bad} failed, {skip} skipped')
PY
  python3 kicad-plugin/test_core.py > "$OUT/plugin.log" 2>&1; echo $? > "$OUT/plugin.exit"
}
echo "the suite ... (log: $OUT/suite.log)"
# (the suite has no ticket of tools/room.py, as Gradle leaves a daemon: beside it the bench keeps to two boards)
[ "${TOGETHER:-0}" = 1 ] && export BENCH_PAR=${BENCH_PAR:-2}
if [ "${TOGETHER:-0}" = 1 ]; then suite & else suite; cat "$OUT/suite.txt"; fi
echo "the bench ... ($JAR)"
bash "$ROOT/tools/bench.sh" "$JAR" "$OUT" | tee "$OUT/bench.txt"; bench=${PIPESTATUS[0]}
if [ "${TOGETHER:-0}" = 1 ]; then wait; cat "$OUT/suite.txt"; fi
suite=$(cat "$OUT/suite.exit"); plugin=$(cat "$OUT/plugin.exit")
echo "KiCad's check of the bench ..."
bash "$ROOT/tools/bench_kicad.sh" "$OUT" | tee "$OUT/bench-kicad.txt"; kicad=${PIPESTATUS[0]}
[ $suite = 0 ] && echo "suite: passed" || echo "suite: FAILED (exit $suite, $OUT/suite.log)"
[ $plugin = 0 ] && echo "plugin: passed" || echo "plugin: FAILED (exit $plugin, $OUT/plugin.log)"
if [ "$bench" = 0 ]; then echo "bench: passed"
else echo "bench: FAILED: $(grep -E 'DIFF|NO SESSION|LEFT OUT|STOPPED' "$OUT/bench.txt" | awk '{print $1}' | paste -sd' ')"; fi
case "$kicad" in
  0) echo "KiCad: passed" ;;
  3) echo "KiCad: NOT CHECKED (no KiCad here)"; kicad=0 ;;
  *) echo "KiCad: FAILED: $(grep -E 'WORSE|NOT CHECKED|NOT IN' "$OUT/bench-kicad.txt" | awk '{print $1}' | paste -sd' ')" ;;
esac
[ $suite = 0 ] && [ $plugin = 0 ] && [ "$bench" = 0 ] && [ "$kicad" = 0 ]
