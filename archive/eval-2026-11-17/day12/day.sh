#!/bin/bash
# day.sh (2026-12-12 10:50; the user: "You can use the machine until 15:00, but leave the other running
# processes ... You can start night-like work now"). Two threads:
#  A: the bench byte for byte (bench15.sh), the whole test suite (2 forks), then stage 1 alone, one at a time:
#     the mainboard with boneFirst + viaAhead at price 0 and 10 (seed 0, 4 GB), Glasgow with gl2's switches at
#     price 0 and 10 (seed 0, 6 GB).
#  B: after mb-n12-o2 (its run.end), the whole mainboard at price 10, seed 1 (mb-n12-o1); then seed 0 (mb-n12-o0)
#     only if it can start by 13:25 (1:24 a run and the KiCad check: done before 15:00).
# Every start waits until enough memory is available: 24 GB for a whole run, 14 GB for a small one.
cd REPO; E=build/eval-2026-11-17; T=$E/day12
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
avail() { awk '/MemAvailable/{printf "%d", $2/1048576}' /proc/meminfo; }
need() { until [ "$(avail)" -ge "$1" ]; do sleep 30; done; }
say() { echo "$(date '+%F %T') $*"; }
stage1() { # NAME BOARD HEAP WORKERS SWITCHES...
  local n=$1 b=$2 h=$3 w=$4; shift 4
  need 14; say "start $n ($(avail) GB available)"
  /usr/bin/time -f "%e s %M KB" -o $T/$n.time $JAVA -Xmx$h -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$T/hd \
    -Dwe.pairs=true -Dwe.pairs.only=true "$@" -cp $T/rr-o3.jar to.etc.rr.bench.DumpRoute $T/$n.json $b -o $T/$n.ses \
    --workers $w --portfolio 8 --seed 0 > $T/$n.log 2>&1 < /dev/null
  say "$n: $(cat $T/$n.time) | $(grep -o 'laid alone first: .*' $T/$n.log | head -1 | cut -c1-260)"
}
threadA() {
  need 14; say "start bench15"; $T/bench15.sh > $T/bench15.out 2>&1; say "bench15: $(grep -c same $T/bench15.out) same, $(grep -c DIFFERS $T/bench15.out) differ"
  need 14; say "start tests"; ./gradlew test -Pforks=2 > $T/tests.out 2>&1; say "tests rc $?: $(grep -h -o 'tests="[0-9]*"\|failures="[0-9]*"\|errors="[0-9]*"' build/test-results/test/*.xml | sort | uniq -c | grep -v '"0"' | tr '\n' ' ')"
  stage1 bv0 boards-large/omnibone-mainboard.dsn 4g 2 -Dwe.pairs.neck=true -Dwe.pairs.boneFirst=true -Dwe.pairs.viaAhead=-0.5
  stage1 bv10 boards-large/omnibone-mainboard.dsn 4g 2 -Dwe.pairs.neck=true -Dwe.pairs.boneFirst=true -Dwe.pairs.viaAhead=-0.5 -Dwe.pairs.others=10
  stage1 glp0 boards-large/glasgow.dsn 6g 4 -Dwe.pairs.loose=true -Dwe.pairs.boneFirst=true -Dwe.pairs.viaAhead=-0.5
  stage1 glp10 boards-large/glasgow.dsn 6g 4 -Dwe.pairs.loose=true -Dwe.pairs.boneFirst=true -Dwe.pairs.viaAhead=-0.5 -Dwe.pairs.others=10
  say "thread A done"; date > $T/dayA.end
}
threadB() {
  until [ -e $E/mb-n12-o2/run.end ]; do sleep 30; done
  need 24; $T/whole.sh mb-n12-o1 1
  if [ "$(date +%H%M)" -le 1325 ]; then need 24; $T/whole.sh mb-n12-o0 0; else say "mb-n12-o0 not started: too late to end by 15:00"; fi
  say "thread B done"; date > $T/dayB.end
}
say "== day start ($(avail) GB available)"
threadA & threadB & wait
say "== day done"; date > $T/day.end
