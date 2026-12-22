#!/bin/bash
# tb.sh (2026-12-18, pere): T37's first probe. The mainboard's pairs laid alone, jar rr-o2.jar, with a scratch PairsFirst (-Dtb=true, classes TB): after
# the stages, a neck given to a laid pair for the sake of a pair that still fails is taken back and the pairs laid once more; kept if more pairs are laid.
# With the race-printing Router (RC) and the subset Fanout (FS). Args: TB RC FS WAITPID then NAME REGEX pairs ("-": the switch off; "+": on for all).
# One line a run in day18/tb.txt; end: day18/tb.end.
cd REPO; N=build/eval-2026-11-17/day18; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java; TB=$1; RC=$2; FS=$3; W=$4; shift 4
while kill -0 $W 2>/dev/null; do sleep 10; done
while [ $# -gt 1 ]; do name=$1; re=$2; shift 2; O=$N/tb/$name; mkdir -p $O; SW="-Dwe.planes.offPads=true -Dfs.only=$re"; [ "$re" = "-" ] && SW="-Dwe.planes.offPads=false"; [ "$re" = "+" ] && SW="-Dwe.planes.offPads=true"
  $J $SW -Dtb=true -Dwe.pairs.only=true -Xmx8g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $TB:$RC:$FS:$N/rr-o2.jar to.etc.rr.bench.DumpRoute \
    $O/mb.json boards-large/omnibone-mainboard.dsn -o $O/mb.ses --workers 8 --portfolio 8 --heat 8 --seed 0 > $O/mb.log 2>&1 < /dev/null
  echo "$(date '+%T') $name: $(grep -a -o 'laid alone first[^;(]*' $O/mb.log | head -1) | $(grep -a '^TB laid\|^TB again' $O/mb.log | tr '\n' ';') | $(md5sum < $O/mb.ses | cut -c1-8)" >> $N/tb.txt
done
echo done > $N/tb.end
