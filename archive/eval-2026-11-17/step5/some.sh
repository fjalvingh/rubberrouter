#!/bin/bash
# usage: some.sh NAME JAR NETS [router options]   -> step5/NAME.ses, NAME.log  (RouteSome, plane vias on, 4 GB heap, heap dump in step5)
D=$(dirname "$(readlink -f "$0")"); ROOT=$(readlink -f "$D/../../.."); N=$1; JAR=$(readlink -f "$2"); NETS=$(readlink -f "$3"); shift 3
cd "$ROOT"
{ time ~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath="$D" -Dfanout=true $JOPT -cp "$D/../step4/classes:$JAR" to.etc.weaveengine.bench.RouteSome "$D/$N.ses" "$NETS" boards-large/omnibone-mainboard.dsn --workers 4 --portfolio 8 "$@" ; } > "$D/$N.log" 2>&1
