#!/bin/bash
# night2.sh (2026-12-21/22, pere, the machine mine until 9:00), jar rr-t38f.jar (the three Glasgow mends), only with the switch on (the user:
# no runs with it off; the baselines are day18/ulc-sN and chatelet's day17/glasgow-ot-sN): 1. at once, beside gw.sh's run, ulx3s whole seeds 0..4
# (run4-sN; two at a time, then the fifth), each against day18/ulc-sN and the script's traces (tmatch.py, a5-ulc-sN.json); 2. after gw.sh,
# Glasgow seeds 1 and 2 with the switch (gwN-on), both at once; 3. the suite with it on. Each waits for the memory it needs. Lines in night.out,
# end night.end.
cd REPO; E=build/eval-2026-11-17; T=$E/day21/t38; JAR=$T/rr-t38f.jar; JV=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
say() { echo "$(date '+%T') $*" >> $T/night.out; }
room() { while [ $(free -g | awk '/^Mem:/{print $7}') -lt $1 ]; do sleep 60; done; }
ulx() { s=$1; O=$T/run4-s$s; mkdir -p $O
  /usr/bin/time -v $JV -Dwe.planes.spokeTraces=true -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $JAR to.etc.rr.bench.DumpRoute \
    $O/ulx3s.json boards-large/ulx3s.dsn -o $O/ulx3s.ses --workers 4 --portfolio 8 --seed $s > $O/ulx3s.log 2> $O/time.txt < /dev/null
  (cd $E && tools/kicad_check.sh day21/t38/run4-s$s day21/t38/run4-s$s/ulx3s.ses ulx3s > day21/t38/run4-s$s/kicad_check.out 2>&1)
  other=$(diff <(grep -v 'starved_thermal\|tracks,\|pairs:' $E/day18/ulc-s$s/kicad_check.out) <(grep -v 'starved_thermal\|tracks,\|pairs:' $O/kicad_check.out) | grep -c '^[<>]')
  say "ulx3s seed $s: $(grep -o 'spoke traces: .*' $O/time.txt) | KiCad starved $(grep -o 'starved_thermal *[0-9]*' $E/day18/ulc-s$s/kicad_check.out | awk '{print $2}') -> $(grep -o 'starved_thermal *[0-9]*' $O/kicad_check.out | awk '{print $2}'), other lines differing: $other | against the script: $(python3 $T/tmatch.py $E/day18/ulc-s$s/ulx3s.ses $O/ulx3s.ses $T/a5-ulc-s$s.json | head -1) | $(grep -o 'Elapsed.*' $O/time.txt | sed 's/.*: //'), $(grep -o 'Maximum resident.*' $O/time.txt | sed 's/.*: //') KB"
}
room 16; ulx 0 & ulx 1 & wait
room 16; ulx 2 & ulx 3 & wait
room 8; ulx 4
while [ ! -e $T/gw.end ]; do sleep 60; done
gl() { s=$1; n=$2; O=$T/gw$s-$n; mkdir -p $O; P="-Dwe.pairs.stop=false"; [ $n = on ] && P="$P -Dwe.planes.spokeTraces=true"
  /usr/bin/time -v $JV $P -Xmx18g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -Xlog:gc:file=$O/gc.log -cp $JAR to.etc.rr.bench.DumpRoute \
    $O/glasgow.json boards-large/glasgow.dsn -o $O/glasgow.ses --workers 8 --portfolio 8 --heat 8 --seed $s > $O/glasgow.log 2> $O/time.txt < /dev/null
  (cd $E && tools/kicad_check.sh day21/t38/gw$s-$n day21/t38/gw$s-$n/glasgow.ses glasgow > day21/t38/gw$s-$n/kicad_check.out 2>&1)
  say "glasgow seed $s $n: $(grep -o 'spoke traces: .*' $O/time.txt) | $(grep -o 'starved_thermal *[0-9]*' $O/kicad_check.out) | $(grep -o 'ratsnest.*' $O/kicad_check.out) | $(grep -o 'Elapsed.*' $O/time.txt | sed 's/.*: //'), $(grep -o 'Maximum resident.*' $O/time.txt | sed 's/.*: //') KB"
}
room 42; gl 1 on & gl 2 on & wait
room 18; JAVA_TOOL_OPTIONS=-Dwe.planes.spokeTraces=true ./gradlew -q test --rerun > $T/suite4-on.out 2>&1; say "suite on: exit $?"
echo done > $T/night.end
