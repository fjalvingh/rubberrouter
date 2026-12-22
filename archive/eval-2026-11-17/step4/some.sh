#!/bin/bash
# usage: some.sh NAME NETS [router options]   -> step4/NAME.ses, NAME.log
D=$(dirname "$(readlink -f "$0")"); ROOT=$(readlink -f "$D/../../.."); N=$1; NETS=$(readlink -f "$2"); shift 2
cd "$ROOT"
{ time ~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java -Xmx8g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath="$D" $JOPT -cp "$D/classes:$D/we.jar" to.etc.weaveengine.bench.RouteSome "$D/$N.ses" "$NETS" boards-large/omnibone-mainboard.dsn --workers 4 --portfolio 8 "$@" ; } > "$D/$N.log" 2>&1
