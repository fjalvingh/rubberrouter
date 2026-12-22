#!/bin/bash
# st1b.sh (2026-12-18, chatelet): the mainboard pairs laid alone with set B (leaveWays + boneOffMiddle + keptNoBone), jar rr-o1.jar as tonight on pere:
# does the pairs stage lay nine of nine, or would the night runs mbb-s* stop? End: day18/st1b.end.
cd ~/git/routing/WeaveEngine-java; N=build/eval-2026-11-17/day18; O=$N/st1b; mkdir -p $O
~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java -Dwe.pairs.leaveWays=true -Dwe.boneOffMiddle=true -Dwe.keptNoBone=true -Dwe.pairs.only=true -Xmx8g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $N/rr-o1.jar to.etc.rr.bench.DumpRoute \
  $O/mb.json boards-large/omnibone-mainboard.dsn -o $O/mb.ses --workers 8 --portfolio 8 --heat 8 --seed 0 > $O/mb.log 2>&1 < /dev/null
grep -a "laid alone first\|not laid as a pair\|STOPPED" $O/mb.log | cut -c1-700 > $N/st1b.end
