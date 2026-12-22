#!/bin/bash
# usage: bench.sh JAR OUT  -- routes the nine bench boards, three at a time; a heap dump in OUT on out-of-memory
JAR=$(readlink -f "$1"); mkdir -p "$2"; OUT=$(readlink -f "$2")
cd "$(dirname "$(readlink -f "$0")")/../../.."
ls boards/*.dsn | while read f; do basename "$f" .dsn; done | xargs -P 3 -I{} sh -c \
 '~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath="$1" -cp "$0" to.etc.weaveengine.bench.DumpRoute "$1/{}.json" "boards/{}.dsn" -o "$1/{}.ses" --workers 4 --portfolio 8 --quiet > "$1/{}.log" 2>&1' "$JAR" "$OUT"
