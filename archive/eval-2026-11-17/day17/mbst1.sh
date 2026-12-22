#!/bin/bash
# mbst1.sh (2026-12-17, pere; agreed with the user 18:13): the mainboard's pairs stage alone with pairs.leaveWays (no cutCopper), rr-on2.jar, seed 0,
# the settings of chatelet's mb4-s0: does the stage shut in any ball? None: leaveWays changes nothing on the mainboard.
cd REPO; D=build/eval-2026-11-17/day17; O=$D/out; N=mb-on-s0
date '+%F %T start'
/usr/bin/time -f "%e s %M KB" -o $O/$N.time ~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java -Xmx8g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D/hd \
  -Dwe.pairs.only=true -Dwe.pairs.leaveWays=true -cp $D/rr-on2.jar to.etc.rr.bench.DumpRoute $O/$N.json boards-large/omnibone-mainboard.dsn -o $O/$N.ses \
  --workers 8 --portfolio 8 --heat 8 --seed 0 > $O/$N.log 2>&1 < /dev/null
echo "$(date '+%F %T') end, exit $?: $(cat $O/$N.time)"
grep -o "laid alone first[^;]*" $O/$N.log | head -2; grep -o "ways kept free for the balls.*left, [0-9.]* s)" $O/$N.log || echo "no 'ways kept free' line: no ball shut in"
grep "routed as a pair" $O/$N.log | cut -c1-260
