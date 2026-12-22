#!/bin/bash
# bench.sh (2026-12-21, pere): the nine bench boards with jar day21/t38/rr-t38.jar, we.planes.spokeTraces off, two at a time; each against day18/bench/d2 byte for byte.
cd REPO; N=build/eval-2026-11-17; O=$N/day21/t38/bench-off; mkdir -p $O; JAR=$N/day21/t38/rr-t38.jar
ls boards/*.dsn | while read f; do basename "$f" .dsn; done | xargs -P 2 -I{} sh -c \
 '~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath="$1" -cp "$0" to.etc.rr.bench.DumpRoute "$1/{}.json" "boards/{}.dsn" -o "$1/{}.ses" --workers 4 --portfolio 8 --quiet > "$1/{}.log" 2>&1 < /dev/null; if cmp -s "$1/{}.ses" "$2/{}.ses"; then echo "{}: same as d2"; else echo "{}: DIFFERS from d2"; fi >> "$1/../bench-off.out"' "$JAR" "$O" "$N/day18/bench/d2"
echo done > $N/day21/t38/bench-off.end
