#!/bin/bash
# usage: bench1.sh JAR OUT -- the nine bench boards one at a time (little memory beside mainboard runs)
JAR=$(readlink -f "$1"); mkdir -p "$2"; OUT=$(readlink -f "$2")
cd REPO
for f in boards/*.dsn; do n=$(basename "$f" .dsn)
  ~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java -Xmx5g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath="$OUT" -cp "$JAR" to.etc.weaveengine.bench.DumpRoute "$OUT/$n.json" "$f" -o "$OUT/$n.ses" --workers 4 --portfolio 8 --quiet > "$OUT/$n.log" 2>&1
done
