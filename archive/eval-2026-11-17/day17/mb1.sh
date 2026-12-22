#!/bin/bash
# mb1.sh (2026-12-17): after o3.sh, the mainboard stage 1 (-Dwe.pairs.only, seed 0, 4 GB) without and with
# -Dwe.pairs.outward + portLeads, one at a time (rr-o6.jar)
cd ~/git/routing/WeaveEngine-java; D=build/eval-2026-11-17/day17; O=$D/out
while kill -0 $(cat $D/o3.pid) 2>/dev/null; do sleep 30; done
JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
one() {
  /usr/bin/time -f "%e s %M KB" -o $O/$1.time $JAVA -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D/hd -Dwe.pairs.only=true $2     -cp $D/rr-o6.jar to.etc.rr.bench.DumpRoute $O/$1.json boards-large/omnibone-mainboard.dsn -o $O/$1.ses --workers 4 --portfolio 8 --seed 0 > $O/$1.log 2>&1 < /dev/null
  echo "$(date "+%F %T") $1: $(cat $O/$1.time) | $(grep -o "laid alone first: [0-9]* of [0-9]*" $O/$1.log | head -1)"
}
one mb-ctl ""
one mb-ol "-Dwe.pairs.outward=true -Dwe.pairs.portLeads=true"
cmp $O/mb-ctl.ses $O/mb-ol.ses && echo "mb-ol same as mb-ctl"
echo done
