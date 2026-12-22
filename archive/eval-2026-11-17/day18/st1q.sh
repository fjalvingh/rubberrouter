#!/bin/bash
# st1q.sh (2026-12-18, chatelet): the mainboard's pairs laid alone, planes.offPads on, Fanout and PairsFirst compiled with prints (~/fo-cls, ~/pf-cls)
cd ~/git/routing/WeaveEngine-java; N=build/eval-2026-11-17/day18; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java; O=$N/st1q-on; mkdir -p $O
$J -Dwe.planes.offPads=true -Dwe.pairs.only=true -Xmx8g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp ~/fo-cls:~/pf-cls:$N/rr-o1.jar to.etc.rr.bench.DumpRoute \
    $O/mb.json boards-large/omnibone-mainboard.dsn -o $O/mb.ses --workers 8 --portfolio 8 --heat 8 --seed 0 > $O/mb.log 2>&1 < /dev/null
echo "$(date '+%F %T') done rc $?" > $N/st1q.end
