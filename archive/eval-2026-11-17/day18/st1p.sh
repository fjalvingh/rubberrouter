#!/bin/bash
# st1p.sh (2026-12-18, chatelet): as st1o.sh, with the pairs code compiled with prints of moveVias' discs (~/pf-cls before the jar), after st1o.sh
cd ~/git/routing/WeaveEngine-java; N=build/eval-2026-11-17/day18; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
until [ -f $N/st1o.end ]; do sleep 20; done
for v in on off; do SW=false; [ $v = on ] && SW=true; O=$N/st1p-$v; mkdir -p $O
  $J -Dwe.planes.offPads=$SW -Dwe.pairs.only=true -Xmx8g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp ~/pf-cls:$N/rr-o1.jar to.etc.rr.bench.DumpRoute \
    $O/mb.json boards-large/omnibone-mainboard.dsn -o $O/mb.ses --workers 8 --portfolio 8 --heat 8 --seed 0 > $O/mb.log 2>&1 < /dev/null
  echo "$(date '+%F %T') $v done rc $?"
done
echo done > $N/st1p.end
