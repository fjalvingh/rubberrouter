#!/bin/bash
# E (2026-12-13 23:55): rr-c10 (A's jar), --go-on (strict) from a copy of A's checkpoints at TAG; its SES against A's.
# runE.sh NAME TAG
cd REPO
E=build/eval-2026-11-17; O=$E/day13/mk3; JAR=$E/day13/rr-c10.jar; X=$1
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
mkdir -p $O/$X/ck; cp $O/A/keep/$2/*.ckpt $O/$X/ck/
$J -Dwe.check.local=true -Dwe.pairs=true -Dwe.pairs.others=10 -Xmx5g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O \
   -cp $JAR to.etc.rr.bench.DumpRoute $O/$X/m.json boards-large/omnibone-mainboard.dsn -o $O/$X/m.ses \
   --portfolio 1 --workers 2 --seed 0 --checkpoints $O/$X/ck --checkpoint-every 10 --go-on > $O/$X/m.log 2>&1
echo "$(date +%T) $X end $? ($(grep -m1 'connections routed' $O/$X/m.log | cut -c1-20))"
cmp -s $O/$X/m.ses $O/A/m.ses && echo "$X: SES THE SAME as A" || echo "$X: SES DIFFER from A"
