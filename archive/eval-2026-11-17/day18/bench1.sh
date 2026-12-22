#!/bin/bash
# bench1.sh JAR TAG "PROPS" [REF] (2026-12-18, pere): the nine bench boards one after the other (6 GB), beside two
# mainboard runs, into day18/bench/TAG; with REF (a directory of .ses) each compared byte for byte
cd REPO; D=build/eval-2026-11-17/day18; O=$D/bench/$2; mkdir -p "$O" $D/hd
J=$1; P=$3; R=$4
for n in km11g-big blinkSP1 ALU "RAM Selector Tree" km11g-small "Word of RAM" ulx3s Micromouse2026PCB omnibone-bareboard; do
  /usr/bin/time -f "%e s %M KB" -o "$O/$n.time" ~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java $P -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D/hd -cp $J to.etc.rr.bench.DumpRoute "$O/$n.json" "boards/$n.dsn" -o "$O/$n.ses" --workers 4 --portfolio 8 --quiet > "$O/$n.log" 2>&1 < /dev/null
  s=""; [ -n "$R" ] && { cmp -s "$R/$n.ses" "$O/$n.ses" && s="same" || s="DIFFERS"; }
  echo "$(date +%T) $n: $(cat "$O/$n.time") $s | $(grep -a -o '[0-9]*/[0-9]* connections routed' "$O/$n.log") | $(grep -a -o 'mm; .*' "$O/$n.log" | tail -1) | $(grep -a 'the pass took\|corners rounded\|straight pieces' "$O/$n.log" | sed 's/tidy: //' | tr '\n' ';')"
done
echo "$(date +%T) $2 done"
