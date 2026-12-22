#!/bin/bash
# (mb-ck5, 2026-12-14: rr-c13, the drawing's maps in wire order) The reference: the mainboard as mb-ck1, never stopped, checkpoints every 10.
cd REPO
E=build/eval-2026-11-17; O=$E/mb-ck5
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
echo "$(date +%T) start"
$J -Dwe.check.local=true -Dwe.pairs=true -Dwe.pairs.others=10 -Xmx5g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O \
   -cp $O/rr.jar to.etc.rr.bench.DumpRoute $O/mainboard.json boards-large/omnibone-mainboard.dsn -o $O/mainboard.ses \
   --portfolio 1 --workers 2 --seed 0 --checkpoints $O/ck > $O/mainboard.log 2>&1
echo "$(date +%T) end $?"
