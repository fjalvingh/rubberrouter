#!/bin/bash
# t37.sh (2026-12-19, pere): T37's switch we.pairs.takeBack on the mainboard's losing cases of 2026-12-18 (notes/16-drawing.md, 19:20), the pairs laid
# alone (-Dwe.pairs.only), jar day19/rr-t37.jar. Args: NAME REGEX pairs ("+": planes.offPads on for all pads; else on for the pads matching, by the
# scratch Fanout of scratchpad/fs compiled against this jar into day19/fs-cls). The runs go side by side (8 GB, 8 workers each).
# One line a run in day19/t37.txt; end: day19/t37.end.
cd REPO; N=build/eval-2026-11-17/day19; JH=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin; JAR=$N/rr-t37.jar
one() { name=$1; re=$2; O=$N/t37/$name; mkdir -p $O; CP=$JAR; SW="-Dwe.planes.offPads=true"; [ "$re" != "+" ] && { CP=$N/fs-cls:$JAR; SW="$SW -Dfs.only=$re"; }
  $JH/java $SW -Dwe.pairs.takeBack=true -Dwe.pairs.only=true -Xmx8g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $CP to.etc.rr.bench.DumpRoute \
    $O/mb.json boards-large/omnibone-mainboard.dsn -o $O/mb.ses --workers 8 --portfolio 8 --heat 8 --seed 0 > $O/mb.log 2>&1 < /dev/null
  echo "$(date '+%T') $name: $(grep -a -o 'laid alone first[^;(]*' $O/mb.log | head -1) | $(grep -a -o 'necks given for another[^;]*' $O/mb.log | head -1) | $(md5sum < $O/mb.ses | cut -c1-8)" >> $N/t37.txt
}
while [ $# -gt 1 ]; do one "$1" "$2" & shift 2; done
wait
echo done > $N/t37.end
