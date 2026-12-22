#!/bin/bash
# brd.sh JAR OUT BOARD SEED XMX "PROPS": a large board (--portfolio 8 --heat 8), then KiCad's check
cd REPO
E=build/eval-2026-11-17; JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
OUT=$2; B=$3; mkdir -p $OUT; cp $1 $OUT/we.jar; echo "$6" > $OUT/props.txt
/usr/bin/time -v -o $OUT/time.txt $JAVA $6 -Xmx$5 -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$OUT \
  -cp $OUT/we.jar to.etc.weaveengine.bench.DumpRoute $OUT/$B.json boards-large/$B.dsn -o $OUT/$B.ses \
  --workers 8 --portfolio 8 --heat 8 --seed $4 > $OUT/$B.log 2>&1; echo "$(date +%T) $B $OUT rc $?"
bash $E/tools/kicad_check.sh $OUT $OUT/$B.ses > $OUT/kicad_check.out 2>&1; tail -1 $OUT/kicad_check.out
