#!/bin/bash
# seeds3.sh (2026-12-21, pere): ulx3s whole with we.planes.spokeTraces, the estimate as KiCad counts and the pass on the board as given (jar rr-t38d.jar, uncommitted), seeds 0 and 2 together
# Each: the session against day18/ulc-sN (wires and vias: only the new ones added?), KiCad's check, starved before -> after, other counts.
# One line a run in day21/t38/seeds3.out; end: day21/t38/seeds3.end.
cd REPO; E=build/eval-2026-11-17; T=$E/day21/t38; JAR=$T/rr-t38d.jar
one() { s=$1; O=$T/run3-s$s; mkdir -p $O
  /usr/bin/time -v ~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java -Dwe.planes.spokeTraces=true -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O \
    -cp $JAR to.etc.rr.bench.DumpRoute $O/ulx3s.json boards-large/ulx3s.dsn -o $O/ulx3s.ses --workers 4 --portfolio 8 --seed $s > $O/ulx3s.log 2> $O/time.txt < /dev/null
  added=$(diff <(grep '(wire\|(via' $E/day18/ulc-s$s/ulx3s.ses | sort) <(grep '(wire\|(via' $O/ulx3s.ses | sort) | grep -c '^>')
  gone=$(diff <(grep '(wire\|(via' $E/day18/ulc-s$s/ulx3s.ses | sort) <(grep '(wire\|(via' $O/ulx3s.ses | sort) | grep -c '^<')
  (cd $E && tools/kicad_check.sh day21/t38/run3-s$s day21/t38/run3-s$s/ulx3s.ses ulx3s > day21/t38/run3-s$s/kicad_check.out 2>&1)
  other=$(diff <(grep -v 'starved_thermal\|tracks,\|pairs:' $E/day18/ulc-s$s/kicad_check.out) <(grep -v 'starved_thermal\|tracks,\|pairs:' $O/kicad_check.out) | grep -c '^[<>]')
  echo "$(date '+%T') seed $s: $(grep -o 'spoke traces: .*' $O/time.txt) | session: $added lines added, $gone gone | KiCad starved $(grep -o 'starved_thermal *[0-9]*' $E/day18/ulc-s$s/kicad_check.out | awk '{print $2}') -> $(grep -o 'starved_thermal *[0-9]*' $O/kicad_check.out | awk '{print $2}'), other lines differing: $other | $(grep -o 'ratsnest.*' $O/kicad_check.out) | $(grep -o 'Elapsed.*' $O/time.txt | sed 's/.*: //'), $(grep -o 'Maximum resident.*' $O/time.txt | sed 's/.*: //') KB" >> $T/seeds3.out
}
one 0 & one 2 & wait
echo done > $T/seeds3.end
