#!/bin/bash
# base (2026-12-14 06:35): the committed jar (139f219), the mainboard as the baseline runs (pairs on, price 10 by
# default, --portfolio 8 --workers 8 --heat 8, -Xmx16g), seeds 0 and 1, with checkpoints every 10 rounds. Kept per
# seed: each variant's checkpoint of routing 2 at its first repair round (the negotiation ended, nothing drawn) and
# after the repair: the starting points of T9's drawing experiments (--go-on-from).
cd REPO
E=build/eval-2026-11-17; O=$E/day14/base
J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java
run() { # $1 seed
  local D=$O/s$1; mkdir -p $D/ck $D/keep
  /usr/bin/time -v -o $D/time.txt $J -Dwe.check.local=true -Dwe.pairs=true -Xmx16g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$D \
     -cp $O/rr.jar to.etc.rr.bench.DumpRoute $D/mainboard.json boards-large/omnibone-mainboard.dsn -o $D/mainboard.ses \
     --portfolio 8 --workers 8 --heat 8 --seed $1 --checkpoints $D/ck --checkpoint-every 10 > $D/mainboard.log 2>&1 &
  local pid=$! seen=0
  while kill -0 $pid 2>/dev/null; do
    n=$(grep -c "^checkpoint: routing" $D/mainboard.log)
    while [ $seen -lt $n ]; do
      seen=$((seen+1))
      line=$(grep "^checkpoint: routing" $D/mainboard.log | sed -n "${seen}p")
      if [[ "$line" =~ ^checkpoint:\ routing\ 2,\ variant\ ([0-9]+),\ (repair\ round\ 1|after\ the\ repair): ]]; then
        v=${BASH_REMATCH[1]}; tag=$(echo "${BASH_REMATCH[2]}" | tr ' ' '_')
        mkdir -p $D/keep/$tag; cp $D/ck/routing2-variant$v.ckpt $D/keep/$tag/
      fi
    done
    sleep 1
  done
  wait $pid; echo "$(date +%T) seed $1 end $?: $(grep -m1 'connections routed' $D/mainboard.log | cut -c1-20)"
}
echo "$(date +%T) start"
run 0 & sleep 60; run 1 & wait
echo "$(date +%T) end"
