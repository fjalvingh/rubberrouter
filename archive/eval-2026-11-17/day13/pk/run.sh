#!/bin/bash
# The mainboard's pairs stage alone (-Dwe.pairs.only), with checkpoints every 2: a whole run, then runs killed
# after a given checkpoint line (+ 3 s) and gone on; each SES compared with the whole run's.
cd REPO
E=build/eval-2026-11-17; O=$E/day13/pk; JAR=$E/day13/rr-c7.jar
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
go() { # $1 dir, $2 log, $3 extra
  $J -Dwe.check.local=true -Dwe.pairs=true -Dwe.pairs.others=10 -Dwe.pairs.only=true -Xmx5g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O \
     -cp $JAR to.etc.rr.bench.DumpRoute $1/m.json boards-large/omnibone-mainboard.dsn -o $1/m.ses \
     --portfolio 1 --workers 2 --seed 0 --checkpoints $1/ck --checkpoint-every 2 $3 > $1/$2.log 2>&1 &
  PID=$!
}
mkdir -p $O/whole; go $O/whole a ""; wait $PID; echo "$(date +%T) whole done"
for at in "round 6:" "round 14:" "repair round 1:"; do
  D=$O/k$(echo $at | tr -dc 'a-z0-9'); rm -rf $D; mkdir -p $D
  go $D a ""
  while kill -0 $PID 2>/dev/null && ! grep -q "variant 0, $at" $D/a.log; do sleep 1; done
  sleep 3; kill -9 $PID 2>/dev/null; wait $PID 2>/dev/null
  go $D b "--go-on"; wait $PID
  cmp -s $D/m.ses $O/whole/m.ses && r=same || r=DIFFER
  echo "$(date +%T) killed after '$at': $r ($(grep -o 'went on from[^"]*' $D/m.json | head -1))"
done
