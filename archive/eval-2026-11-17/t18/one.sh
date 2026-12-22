#!/bin/bash
# one.sh JAR BOARD(4 digits) "PROPS" [ARGS]: one PCBWorld board from pw/d30-def's exported DSN; the routed line, what is open, per-variant stages
cd REPO; E=build/eval-2026-11-17; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
JAR=$1; B=$2; P=$3; shift 3; D=$(ls -d $E/pw/d30-def/x/${B}_*); N=$(basename $D); O=$E/t18/one/$B; mkdir -p $O
$J $P -Xmx3g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $JAR to.etc.weaveengine.bench.DumpRoute $O/route.json $D/$N.dsn -o $O/$N.ses --workers 2 --portfolio 8 "$@" > $O/route.log 2>&1
grep -E "connections routed|unrouted|^measured" $O/route.log | sed 's/ -> .*ses$//' | cut -c1-250
