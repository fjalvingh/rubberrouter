#!/bin/bash
# bench.sh JAR TAG "PROPS" [REF] (2026-12-22, pere, the user at work: two streams, 12 GB): the nine bench boards, two at a time, 6 GB each,
# into day18/bench/TAG; with REF (a directory of .ses) each compared byte for byte
cd REPO; D=build/eval-2026-11-17/day22; O=$D/bench/$2; mkdir -p "$O" $D/hd
one() { n=$1
  /usr/bin/time -f "%e" -o "$O/$n.time" ~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java $P -Xmx6g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D/hd -cp $J to.etc.rr.bench.DumpRoute "$O/$n.json" "boards/$n.dsn" -o "$O/$n.ses" --workers 4 --portfolio 8 --quiet > "$O/$n.log" 2>&1 < /dev/null
  s=""; [ -n "$R" ] && { cmp -s "$R/$n.ses" "$O/$n.ses" && s="same" || s="DIFFERS"; }
  echo "$(date +%T) $n: $(cat "$O/$n.time") s $s | $(grep -a -o '[0-9]*/[0-9]* connections routed' "$O/$n.log") | $(grep -a -o 'mm; .*' "$O/$n.log" | tail -1) | $(grep -a 'the pass took' "$O/$n.log" | sed 's/tidy: //')"; }
J=$1; P=$3; R=$4
( one km11g-big; one blinkSP1; one ALU; one Micromouse2026PCB; one omnibone-bareboard ) &
( one "RAM Selector Tree"; one km11g-small; one "Word of RAM"; one ulx3s ) &
wait; echo "$(date +%T) $2 done"
