#!/bin/bash
# (mb-ck6, 2026-12-14: rr-c13, the drawing's maps in wire order) The mainboard as mb-ck1, killed after round 20 of its negotiation, gone on, killed after repair round 2, gone on, killed after the after-the-repair checkpoint, gone on;
# the SES compared with mb-ck5's.
cd REPO
E=build/eval-2026-11-17; O=$E/mb-ck6
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
go() { # $1: log name, $2: extra
  $J -Dwe.check.local=true -Dwe.pairs=true -Dwe.pairs.others=10 -Xmx5g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O \
     -cp $O/rr.jar to.etc.rr.bench.DumpRoute $O/mainboard.json boards-large/omnibone-mainboard.dsn -o $O/mainboard.ses \
     --portfolio 1 --workers 2 --seed 0 --checkpoints $O/ck $2 > $O/$1.log 2>&1 &
  PID=$!
}
killAfter() { # $1: log, $2: text of the checkpoint line; kill 120 s after it
  while kill -0 $PID 2>/dev/null && ! grep -q "$2" $O/$1.log; do sleep 10; done
  if kill -0 $PID 2>/dev/null; then sleep 120; echo "$(date +%T) kill $PID after '$2' + 120 s"; kill -9 $PID; fi
  wait $PID 2>/dev/null
}
echo "$(date +%T) start"
go a ""; killAfter a "routing 2, variant 0, round 20:"
go b "--go-on"; killAfter b "routing 2, variant 0, repair round 2:"
go c "--go-on"; killAfter c "routing 2, variant 0, after the repair:"
go d "--go-on"; wait $PID; echo "$(date +%T) end $?"
grep -h "went on" $O/b.log $O/c.log $O/d.log | head; grep -h "went on" $O/mainboard.json | head -2 >/dev/null
while ! grep -q " end " $E/mb-ck5/run.out; do sleep 30; done
cmp $O/mainboard.ses $E/mb-ck5/mainboard.ses && echo "SES THE SAME" || echo "SES DIFFER"
