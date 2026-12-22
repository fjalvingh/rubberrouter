#!/bin/bash
# run.sh (2026-12-22, pere, 40 GB until 12:00): T38 finished. The suite with spokeTraces on (arcs now default), beside ulx3s whole seeds 0..2,
# then seeds 3 and 4 (peak about 36 GB), all with -Dwe.planes.spokeTraces=true on HEAD's jar (rr-t38def.jar = day22/rr-arcsdef.jar, 5ddb4b9). Each ulx3s run against
# day18/ulc-sN (DRC lines but starved and tracks) and the script's traces a8-ulc-sN.json (tmatch2.py). Lines in run.out, end run.end.
cd REPO; E=build/eval-2026-11-17; T=$E/day22/t38; JAR=$T/rr-t38def.jar; JV=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
say() { echo "$(date '+%T') $*" >> $T/run.out; }
ulx() { s=$1; O=$T/ul-s$s; mkdir -p $O
  /usr/bin/time -v $JV -Dwe.planes.spokeTraces=true -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $JAR to.etc.rr.bench.DumpRoute \
    $O/ulx3s.json boards-large/ulx3s.dsn -o $O/ulx3s.ses --workers 4 --portfolio 8 --seed $s > $O/ulx3s.log 2> $O/time.txt < /dev/null
  (cd $E && tools/kicad_check.sh day22/t38/ul-s$s day22/t38/ul-s$s/ulx3s.ses ulx3s > day22/t38/ul-s$s/kicad_check.out 2>&1)
  other=$(diff <(grep -v 'starved_thermal\|tracks,\|pairs:' $E/day18/ulc-s$s/kicad_check.out) <(grep -v 'starved_thermal\|tracks,\|pairs:' $O/kicad_check.out) | grep -c '^[<>]')
  say "ulx3s seed $s: $(grep -o 'spoke traces: .*' $O/time.txt) | KiCad starved $(grep -o 'starved_thermal *[0-9]*' $E/day18/ulc-s$s/kicad_check.out | awk '{print $2}') -> $(grep -o 'starved_thermal *[0-9]*' $O/kicad_check.out | awk '{print $2}'), other lines differing: $other | $(python3 $T/tmatch2.py $O/ulx3s.ses $E/day21/t38/a8-ulc-s$s.json) | $(grep -o 'Elapsed.*' $O/time.txt | sed 's/.*: //'), $(grep -o 'Maximum resident.*' $O/time.txt | sed 's/.*: //') KB"
}
say start
(JAVA_TOOL_OPTIONS=-Dwe.planes.spokeTraces=true ./gradlew -q test --rerun > $T/suite-on.out 2>&1; say "suite on (arcs default): exit $?") & SP=$!
ulx 0 & ulx 1 & ulx 2 &
wait $SP; ulx 3 & ulx 4 &
wait
echo done > $T/run.end
