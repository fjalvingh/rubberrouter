#!/bin/bash
# sub.sh (2026-12-18): the mainboard's pairs laid alone (-Dwe.pairs.only), jar rr-o2.jar, planes.offPads on but only for the pads whose name matches a pattern
# (a scratch Fanout, -Dfs.only=REGEX, classes in CLS): which moved via costs /mpu/ETH_TRD2. Args: CLS TAG then NAME REGEX pairs, one run at a time (8 GB).
# One line a run in day18/sub.txt; end: day18/sub-TAG.end.
cd ~/git/routing/WeaveEngine-java; N=build/eval-2026-11-17/day18; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java; CLS=$1; TAG=$2; shift 2
while [ $# -gt 1 ]; do name=$1; re=$2; shift 2; O=$N/sub/$name; mkdir -p $O
  $J -Dfs.only="$re" -Dwe.planes.offPads=true -Dwe.pairs.only=true -Xmx8g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $CLS:$N/rr-o2.jar to.etc.rr.bench.DumpRoute \
    $O/mb.json boards-large/omnibone-mainboard.dsn -o $O/mb.ses --workers 8 --portfolio 8 --heat 8 --seed 0 > $O/mb.log 2>&1 < /dev/null
  echo "$(date '+%T') $name ($re): $(grep -a -o 'laid alone first[^;(]*' $O/mb.log | head -1) | $(grep -a '^  /.*not laid as a pair\|^  [A-Z_]*.*not laid as a pair' $O/mb.log | cut -c1-110 | tr '\n' ';') | $(md5sum < $O/mb.ses | cut -c1-8)" >> $N/sub.txt
done
echo done > $N/sub-$TAG.end
