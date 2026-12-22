#!/bin/bash
# some.sh NAME JAR CLASSES NETS [router options]: RouteSome on the mainboard with the nets of NETS.
J=$HOME/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin
P=REPO/build/eval-2026-11-17/pairs2
NAME=$1
JAR=$2
CLASSES=$3
NETS=$4
shift 4
mkdir -p "$P/$NAME"
t0=$(date +%s)
"$J/java" -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath="$P/$NAME" $JOPTS -cp "$CLASSES:$JAR" \
  to.etc.weaveengine.bench.RouteSome "$P/$NAME/out.ses" "$NETS" \
  REPO/boards-large/omnibone-mainboard.dsn --workers 4 --portfolio 1 "$@" \
  > "$P/$NAME/out.log" 2> "$P/$NAME/err.log"
echo "$NAME exit=$? $(( $(date +%s) - t0 )) s" >> "$P/done-some.txt"
