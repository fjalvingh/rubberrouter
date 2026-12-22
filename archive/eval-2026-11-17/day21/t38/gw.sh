#!/bin/bash
# gw.sh (2026-12-21, pere, from 18:00): Glasgow whole, seed 0, today's defaults (-Dwe.pairs.stop=false as the Glasgow baselines), --workers 8
# --portfolio 8 --heat 8, -Xmx18g, jar rr-t38e.jar (6691aac, the pass's vias with their hole clearance, trace ends in pieces of 1 mm^2 or more): gw-off without, gw-on with we.planes.spokeTraces; both at once, or "seq" one after
# the other. Then KiCad's check of each, the sessions compared, after.py. One line a run in gw.out; end gw.end.
cd REPO; E=build/eval-2026-11-17; T=$E/day21/t38; JAR=$T/rr-t38e.jar
one() { n=$1; O=$T/gw-$n; mkdir -p $O; P="-Dwe.pairs.stop=false"; [ $n = on ] && P="$P -Dwe.planes.spokeTraces=true"
  /usr/bin/time -v ~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java $P -Xmx18g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O \
    -Xlog:gc:file=$O/gc.log -cp $JAR to.etc.rr.bench.DumpRoute $O/glasgow.json boards-large/glasgow.dsn -o $O/glasgow.ses \
    --workers 8 --portfolio 8 --heat 8 --seed 0 > $O/glasgow.log 2> $O/time.txt < /dev/null
  (cd $E && tools/kicad_check.sh day21/t38/gw-$n day21/t38/gw-$n/glasgow.ses glasgow > day21/t38/gw-$n/kicad_check.out 2>&1)
  echo "$(date '+%T') $n: $(grep -o 'spoke traces: .*' $O/time.txt) | $(grep -o 'starved_thermal *[0-9]*' $O/kicad_check.out) | $(grep -o 'ratsnest.*' $O/kicad_check.out) | $(grep -o 'Elapsed.*' $O/time.txt | sed 's/.*: //'), $(grep -o 'Maximum resident.*' $O/time.txt | sed 's/.*: //') KB" >> $T/gw.out
}
if [ "$1" = seq ]; then one off; one on; else one off & one on & wait; fi
added=$(diff <(grep '(wire\|(via' $T/gw-off/glasgow.ses | sort) <(grep '(wire\|(via' $T/gw-on/glasgow.ses | sort) | grep -c '^>')
gone=$(diff <(grep '(wire\|(via' $T/gw-off/glasgow.ses | sort) <(grep '(wire\|(via' $T/gw-on/glasgow.ses | sort) | grep -c '^<')
other=$(diff <(grep -v 'starved_thermal\|tracks,' $T/gw-off/kicad_check.out) <(grep -v 'starved_thermal\|tracks,' $T/gw-on/kicad_check.out) | grep -c '^[<>]')
echo "$(date '+%T') on against off: session $added lines added, $gone gone; KiCad other lines differing: $other" >> $T/gw.out
echo done > $T/gw.end
