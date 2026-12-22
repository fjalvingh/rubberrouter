#!/bin/bash
# bench2.sh JAR OUT "JAVAPROPS" [ROUTER ARGS...]: the nine bench boards once, routed count and the SES measure
cd REPO; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
JAR=$1; OUT=$2; PROPS=$3; shift 3; ARGS="$*"; mkdir -p $OUT; cp $JAR $OUT/we.jar
export J OUT PROPS ARGS
run() { n=$1; $J $PROPS -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$OUT -cp $OUT/we.jar to.etc.weaveengine.bench.DumpRoute \
  "$OUT/$n.json" "boards/$n.dsn" -o "$OUT/$n.ses" --workers 4 --portfolio 8 $ARGS > "$OUT/$n.log" 2>&1; }
export -f run
printf '%s\n' ALU Micromouse2026PCB "RAM Selector Tree" "Word of RAM" blinkSP1 km11g-big km11g-small omnibone-bareboard ulx3s | xargs -P 5 -d '\n' -I{} bash -c 'run "{}"'
for n in ALU Micromouse2026PCB "RAM Selector Tree" "Word of RAM" blinkSP1 km11g-big km11g-small omnibone-bareboard ulx3s; do
  r=$(grep -m1 "connections routed" "$OUT/$n.log" | cut -d' ' -f1); m=$(grep -m1 "^measured" "$OUT/$n.log" | sed 's/.*-> //'); x=$(grep -m1 "^exact" "$OUT/$n.log" | cut -c8-60)
  printf "%-20s %-9s %-11s %s\n" "$n" "$r" "$m" "$x"; done
