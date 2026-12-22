#!/bin/bash
# ux.sh JAR NAME "PROPS": ulx3s with relaxWhy into draw/corr/NAME.*
cd REPO
D=build/eval-2026-11-17/draw; O=$D/corr; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
/usr/bin/time -f "%e" -o $O/$2.time $J -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -Dwe.t1.relaxWhy=true $3 -cp $D/$1 \
  to.etc.weaveengine.bench.DumpRoute $O/$2.json boards/ulx3s.dsn -o $O/$2.ses --workers 4 --portfolio 8 --quiet > $O/$2.log 2>&1
echo "$(date +%T) $2 rc $? $(cat $O/$2.time)s"
