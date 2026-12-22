#!/bin/bash
# after the mainboard squeeze runs: squeeze on the union seed 1, squeeze + cap100 on union and level
source REPO/build/eval-2026-11-17/t1/lib.sh
while kill -0 3911660 2>/dev/null; do sleep 60; done
gate 20
cd $T
printf '%s\n' "squeeze3|-Dwe.t1.squeeze=3|t1/union.nets|1" "sqcap|-Dwe.t1.squeeze=3 -Dwe.t1.cap=100|t1/union.nets|0" \
  "sqcap|-Dwe.t1.squeeze=3 -Dwe.t1.cap=100|t1/union.nets|1" "sqcap|-Dwe.t1.squeeze=3 -Dwe.t1.cap=100|rep/level.nets|0" \
  "sqcap|-Dwe.t1.squeeze=3 -Dwe.t1.cap=100|rep/level.nets|1" "sqcap|-Dwe.t1.squeeze=3 -Dwe.t1.cap=100|rep/level.nets|2" > jobs-u4.txt
cat jobs-u4.txt | xargs -d '\n' -P 2 -I{} bash -c 'IFS="|" read n p f s <<< "{}"; ./one-t1h.sh "$n" "$p" "$f" "$s"'
echo "$(date +%T) u4 done"
