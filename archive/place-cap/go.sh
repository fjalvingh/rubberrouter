#!/bin/bash
# go.sh: the placements of runs/place-cap/s* routed one after the other, ulx3s first (three), then rp2350-pico2-bb48 (five).
# A run starts only with 10 GB available (its 6 GB heap and the 4 GB the machine keeps free). A run that has its line in
# results.txt is not done again, so the chain can be started anew after a stop. END when all are done.
E=$(cd "$(dirname "$0")" && pwd); cd "$E"; echo $$ > go.pid; rm -f END
one() {
  n=$1; d=$2; b=$3
  grep -q "^$n;" results.txt 2>/dev/null && return
  while [ "$(free -g | awk '/^Mem/{print $7}')" -lt 10 ]; do sleep 60; done
  echo "$(date '+%F %H:%M') $n starts" >> go.log
  ./route.sh $n $d $b
  echo "$(date '+%F %H:%M') $n done" >> go.log
}
for s in 0 1 2; do one ulx3s-s$s $E/s$s/ulx3s/placed ulx3s; done
for s in 0 1 2 3 4; do one rp2350-s$s $E/s$s/rp2350-pico2-bb48/placed rp2350-pico2-bb48; done
date '+%F %H:%M' > END
