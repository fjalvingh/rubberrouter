#!/bin/bash
# mb2.sh JAR OUT SEED "PROPS" "ROUTER ARGS": a mainboard run (--heat 8, 16 GB) with the night's switches, then KiCad's check
cd REPO
E=build/eval-2026-11-17; JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
OUT=$2; mkdir -p $OUT; cp $1 $OUT/we.jar; date +%T > $OUT/start.txt; echo "$4" > $OUT/props.txt
/usr/bin/time -v -o $OUT/time.txt $JAVA -Dwe.check.local=true $4 -Xmx16g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$OUT -Xlog:gc:file=$OUT/gc.log \
  -cp $OUT/we.jar to.etc.weaveengine.bench.DumpRoute $OUT/mainboard.json boards-large/omnibone-mainboard.dsn -o $OUT/mainboard.ses \
  --workers 24 --portfolio 8 --heat 8 --seed $3 $5 > $OUT/mainboard.log 2>&1; echo "$(date +%T) mainboard $OUT rc $?"
bash $E/tools/kicad_check.sh $OUT $OUT/mainboard.ses > $OUT/kicad_check.out 2>&1; tail -3 $OUT/kicad_check.out
