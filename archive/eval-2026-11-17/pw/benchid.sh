#!/bin/bash
# benchid.sh OLDJAR NEWJAR OUT: the nine bench boards with both jars, SES compared
cd REPO; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java; OUT=$3
for tag in old new; do mkdir -p $OUT/$tag; done; cp $1 $OUT/old.jar; cp $2 $OUT/new.jar
run() { tag=$1; n=$2; $J -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$OUT/$tag -cp $OUT/$tag.jar to.etc.weaveengine.bench.DumpRoute \
  "$OUT/$tag/$n.json" "boards/$n.dsn" -o "$OUT/$tag/$n.ses" --workers 4 --portfolio 8 --quiet > "$OUT/$tag/$n.log" 2>&1; }
export -f run; export J OUT
for n in ALU Micromouse2026PCB "RAM Selector Tree" "Word of RAM" blinkSP1 km11g-big km11g-small omnibone-bareboard ulx3s; do
  for tag in old new; do echo "$tag|$n"; done; done | xargs -P 6 -d '\n' -I{} bash -c 'IFS="|" read t n <<< "{}"; run "$t" "$n"'
for n in ALU Micromouse2026PCB "RAM Selector Tree" "Word of RAM" blinkSP1 km11g-big km11g-small omnibone-bareboard ulx3s; do
  cmp -s "$OUT/old/$n.ses" "$OUT/new/$n.ses" && echo "same  $n" || echo "DIFF  $n"; done
