#!/bin/bash
# mb8.sh JAR NAME "PROPS" [ROUTER ARGS...]: the whole mainboard as t28/mbx.sh, but --heat 8 under -Xmx${X:-20g} (mb-n7-pa0
# ran out of an 8 GB heap in its third routing: we.pairs.again keeps the best result while it routes again)
cd REPO
E=build/eval-2026-11-17; JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
JAR=$1; NAME=$2; O=$E/$2; P=$3; shift 3; mkdir -p $O; cp $JAR $O/rr.jar; echo "$P $* (heat 8, ${X:-20g})" > $O/props.txt; git log --oneline -1 > $O/commit.txt
/usr/bin/time -v -o $O/time.txt $JAVA -Dwe.check.local=true $P -Xmx${X:-20g} -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -Xlog:gc:file=$O/gc.log \
  -cp $O/rr.jar to.etc.rr.bench.DumpRoute $O/mainboard.json boards-large/omnibone-mainboard.dsn -o $O/mainboard.ses \
  --workers 4 --portfolio 8 --heat 8 "$@" > $O/mainboard.log 2>&1; echo "$(date +%T) $NAME rc $?"
bash $E/tools/kicad_check.sh $O $O/mainboard.ses > $O/kicad_check.out 2>&1
grep -E 'connections routed' $O/mainboard.log; grep -E '^error|ratsnest' $O/kicad_check.out
echo "== mb8 done $(date '+%F %T')"
