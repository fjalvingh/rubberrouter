#!/bin/bash
# race.sh (2026-12-18): the mainboard's pairs laid alone, jar rr-o2.jar, a scratch Router that prints each variant's key and the one kept at every race
# (classes RC), with the subset Fanout (FS). Args: RC FS TAG then NAME REGEX pairs ("-" for the switch off). End: day18/race-TAG.end.
cd ~/git/routing/WeaveEngine-java; N=build/eval-2026-11-17/day18; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java; RC=$1; FS=$2; TAG=$3; shift 3
while [ $# -gt 1 ]; do name=$1; re=$2; shift 2; O=$N/race/$name; mkdir -p $O; SW="-Dwe.planes.offPads=true -Dfs.only=$re"; [ "$re" = "-" ] && SW="-Dwe.planes.offPads=false"
  $J $SW -Dwe.pairs.only=true -Xmx8g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $RC:$FS:$N/rr-o2.jar to.etc.rr.bench.DumpRoute \
    $O/mb.json boards-large/omnibone-mainboard.dsn -o $O/mb.ses --workers 8 --portfolio 8 --heat 8 --seed 0 > $O/mb.log 2>&1 < /dev/null
  echo "$(date '+%T') $name: $(md5sum < $O/mb.ses | cut -c1-8)" >> $N/race.txt
done
echo done > $N/race-$TAG.end
