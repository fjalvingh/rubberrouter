#!/bin/bash
# skip.sh (2026-12-18): the mainboard's pairs laid alone, jar rr-o2.jar, planes.offPads OFF, the plane vias numbered from K further on (a scratch Fanout,
# -Dfs.skip=K): nothing moves, only the vias' ids. Args: CLS TAG K... One line a run in day18/skip.txt; end: day18/skip-TAG.end.
cd ~/git/routing/WeaveEngine-java; N=build/eval-2026-11-17/day18; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java; CLS=$1; TAG=$2; shift 2
for k in "$@"; do O=$N/skip/k$k; mkdir -p $O
  $J -Dfs.skip=$k -Dwe.planes.offPads=false -Dwe.pairs.only=true -Xmx8g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $CLS:$N/rr-o2.jar to.etc.rr.bench.DumpRoute \
    $O/mb.json boards-large/omnibone-mainboard.dsn -o $O/mb.ses --workers 8 --portfolio 8 --heat 8 --seed 0 > $O/mb.log 2>&1 < /dev/null
  echo "$(date '+%T') skip $k: $(grep -a -o 'laid alone first[^;(]*' $O/mb.log | head -1) | $(grep -a '^  /.*not laid as a pair\|^  [A-Z_]*.*not laid as a pair' $O/mb.log | cut -c1-110 | tr '\n' ';') | $(md5sum < $O/mb.ses | cut -c1-8)" >> $N/skip.txt
done
echo done > $N/skip-$TAG.end
