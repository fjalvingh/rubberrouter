#!/bin/bash
# The whole check of a change, one command: the test suite, the jar, then the bench boards against the reference.
#
# usage: tools/check.sh [OUTDIR]
#   OUTDIR  gets suite.log, bench.txt and what tools/bench.sh writes (default: runs/check-DATE-TIME)
# environment: as tools/bench.sh (BENCH_PAR, JAVA), FORKS the suite's test JVMs at once (default 4)
#
# About nine minutes on 24 cores. Every test is run, also those Gradle holds as up to date. The bench is run even
# when a test fails, so that one run says all there is. Ends with 0 only if both passed, and says at the end what
# did not: the tests that failed, the boards that differ. A change meant to alter the routing gives DIFF here: record
# the reference anew with tools/bench.sh --record.
set -u
ROOT=$(cd "$(dirname "$(readlink -f "$0")")/.." && pwd)
case "${1:-}" in -*) sed -n 2,11p "$0"; exit 2 ;; esac
OUT=${1:-$ROOT/runs/check-$(date +%Y%m%d-%H%M%S)}
mkdir -p "$OUT"; OUT=$(readlink -f "$OUT")
cd "$ROOT" || exit 2
echo "the suite ... (log: $OUT/suite.log)"
rm -rf build/test-results/test
./gradlew test --rerun "-Pforks=${FORKS:-4}" > "$OUT/suite.log" 2>&1; suite=$?
python3 -I - build/test-results/test <<'PY'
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
python3 kicad-plugin/test_core.py > "$OUT/plugin.log" 2>&1; plugin=$?
./gradlew -q fatJar >> "$OUT/suite.log" 2>&1 || { echo "THE JAR DOES NOT BUILD: $OUT/suite.log"; exit 1; }
JAR=$ROOT/build/libs/rr-$(sed -n "s/^version = '\(.*\)'/\1/p" build.gradle)-all.jar
echo "the bench ... ($JAR)"
bash "$ROOT/tools/bench.sh" "$JAR" "$OUT" | tee "$OUT/bench.txt"; bench=${PIPESTATUS[0]}
[ $suite = 0 ] && echo "suite: passed" || echo "suite: FAILED (exit $suite, $OUT/suite.log)"
[ $plugin = 0 ] && echo "plugin: passed" || echo "plugin: FAILED (exit $plugin, $OUT/plugin.log)"
if [ "$bench" = 0 ]; then echo "bench: passed"
else echo "bench: FAILED: $(grep -E 'DIFF|NO SESSION|LEFT OUT|STOPPED' "$OUT/bench.txt" | awk '{print $1}' | paste -sd' ')"; fi
[ $suite = 0 ] && [ $plugin = 0 ] && [ "$bench" = 0 ]
