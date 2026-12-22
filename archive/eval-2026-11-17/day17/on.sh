#!/bin/bash
# on.sh PID (2026-12-17, pere; agreed with the user 17:10): when cc.sh (PID) has ended, the whole test suite; if it passes,
# ulx3s whole with pairs.leaveWays (the place kept reaching past a way out's end) and t9.cutCopper, rr-on2.jar, seeds 0 to 2, two at a time;
# against ul-cc-s* (KiCad 7, 7, 2), ul-lw-s* (5, 4, 5), u4-s* (4, 3, 8)
cd REPO; N=build/eval-2026-11-17/day17
while kill -0 $1 2>/dev/null; do sleep 5; done
echo "$(date '+%F %T') tests"; ./gradlew -q test --rerun > $N/on-test.log 2>&1; rc=$?
echo "$(date '+%F %T') tests done, exit $rc: $(cat build/test-results/test/*.xml | grep -o '<testsuite [^>]*' | awk '{for(i=1;i<=NF;i++){split($i,a,"\"");if($i~/^tests=/)t+=a[2];if($i~/^(failures|errors)=/)f+=a[2]}}END{print t" tests, "f" failed"}')"
[ $rc -eq 0 ] || exit $rc
run() { echo "$(date '+%F %T') start s$1"; JAR=rr-on2.jar bash $N/brd2.sh ul-on-s$1 ulx3s 8g "-Dwe.pairs.leaveWays=true -Dwe.t9.cutCopper=true" --workers 4 --portfolio 8 --seed $1; echo "$(date '+%F %T') end s$1"; }
( run 0; run 1 ) & run 2 & wait
grep "^ul-on" $N/results.txt; echo "$(date '+%F %T') all done"
