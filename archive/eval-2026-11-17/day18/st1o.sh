#!/bin/bash
# st1o.sh (2026-12-18, chatelet): the mainboard's pairs laid alone (-Dwe.pairs.only), with the pairs' debug lines, planes.offPads on then off, one at a time (8 GB)
cd ~/git/routing/WeaveEngine-java; N=build/eval-2026-11-17/day18; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java; echo $$ > $N/st1o.pid
for v in on off; do SW=false; [ $v = on ] && SW=true; O=$N/st1o-$v; mkdir -p $O
  $J -Dwe.planes.offPads=$SW -Dwe.pairs.only=true -Dwe.pairs.debug=true -Xmx8g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $N/rr-o1.jar to.etc.rr.bench.DumpRoute \
    $O/mb.json boards-large/omnibone-mainboard.dsn -o $O/mb.ses --workers 8 --portfolio 8 --heat 8 --seed 0 > $O/mb.log 2>&1 < /dev/null
  echo "$(date '+%F %T') $v done rc $?"
done
echo done > $N/st1o.end
