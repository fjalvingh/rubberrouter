#!/bin/bash
# mb4.sh JAR NAME SEEDS... : mainboard runs one after another within the daytime memory limit (--heat 4, -Xmx8g, about 9.5 GB
# resident), each into mainboard-NAME<seed>, then KiCad's check and the figures beside mainboard-g<seed> (the defaults of 4f0a8de)
cd REPO
E=build/eval-2026-11-17; JAVA=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java; JAR=$1; NAME=$2; shift 2
for s in "$@"; do OUT=$E/mainboard-$NAME$s; mkdir -p $OUT; cp $JAR $OUT/we.jar; date +%T > $OUT/start.txt
  /usr/bin/time -v -o $OUT/time.txt $JAVA -Dwe.check.local=true -Xmx8g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$OUT -Xlog:gc:file=$OUT/gc.log \
    -cp $OUT/we.jar to.etc.weaveengine.bench.DumpRoute $OUT/mainboard.json boards-large/omnibone-mainboard.dsn -o $OUT/mainboard.ses \
    --workers 4 --portfolio 8 --heat 4 --seed $s > $OUT/mainboard.log 2>&1; echo "$(date +%T) mainboard $OUT rc $?"
  bash $E/tools/kicad_check.sh $OUT $OUT/mainboard.ses > $OUT/kicad_check.out 2>&1
  echo "===== mainboard-$NAME$s (seed $s)"
  bash $E/tools/mbeval.sh $OUT $E/mainboard-g$s 2>&1 | grep -E 'Elapsed|connections routed|^error|ratsnest|open per variant|KiCad open|per variant against|causes' | cut -c1-230
  grep -E '^measured' $OUT/mainboard.log | cut -c1-220
done; date +%T
