#!/bin/bash
# (mb-ck7, 2026-12-14 03:00) rr-c13: gone on (--go-on) from a copy of mb-ck5's own checkpoints (routing 2 after the
# repair); the SES compared with mb-ck5's.
cd REPO
E=build/eval-2026-11-17; O=$E/mb-ck7
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
echo "$(date +%T) start"
$J -Dwe.check.local=true -Dwe.pairs=true -Dwe.pairs.others=10 -Xmx5g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O \
   -cp $O/rr.jar to.etc.rr.bench.DumpRoute $O/mainboard.json boards-large/omnibone-mainboard.dsn -o $O/mainboard.ses \
   --portfolio 1 --workers 2 --seed 0 --checkpoints $O/ck --go-on > $O/mainboard.log 2>&1
echo "$(date +%T) end $?"
cmp $O/mainboard.ses $E/mb-ck5/mainboard.ses && echo "SES THE SAME" || echo "SES DIFFER"
