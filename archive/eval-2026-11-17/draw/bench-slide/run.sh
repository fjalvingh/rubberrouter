#!/bin/bash
# each bench board with we-pl2.jar (old) and we-slide.jar (new), side by side
cd REPO
D=build/eval-2026-11-17/draw; B=$D/bench-slide; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
for f in boards/*.dsn; do n=$(basename "$f" .dsn)
  for v in old new; do jar=$D/we-pl2.jar; [ $v = new ] && jar=$D/we-slide.jar
    $J -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$B/$v -cp $jar to.etc.weaveengine.bench.DumpRoute "$B/$v/$n.json" "$f" -o "$B/$v/$n.ses" --workers 4 --portfolio 8 --quiet > "$B/$v/$n.log" 2>&1 &
  done; wait
  if cmp -s "$B/old/$n.ses" "$B/new/$n.ses"; then echo "$(date +%T) $n identical"; else echo "$(date +%T) $n DIFFERS"; fi
done; echo bench done
