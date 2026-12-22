#!/bin/bash
# drawn.sh JAR NAME "PROPS" [ARGS]: ulx3s, two variants, stopped after the first drawing, each violation listed; then a summary
cd REPO; E=build/eval-2026-11-17; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
JAR=$1; O=$E/t18/$2; P=$3; shift 3; mkdir -p $O; cp $JAR $O/we.jar
/usr/bin/time -v -o $O/time.txt $J $P -Dwe.stopAt=drawn -Dwe.t1.kinds=true -Dwe.t1.split=true -Dwe.t1.splitList=3000 -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O \
  -cp $O/we.jar to.etc.weaveengine.bench.DumpRoute $O/ulx3s.json boards-large/ulx3s.dsn -o $O/ulx3s.ses --workers 2 --portfolio 2 "$@" > $O/ulx3s.log 2>&1
python3 $E/t18/drawn.py $O/ulx3s.json
