#!/bin/bash
# T64/T8b, 2026-12-31: the short routing of the rest (five rounds and the settle) with the pairs as laid and without them, five seeds each, on every board with pairs. PAR at once, one thread and 4 GB each.
cd "$(dirname "$(readlink -f "$0")")"; export J=$HOME/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java; rm -f END
one() { n=$1; d=$2; c=$3; s=$4; o=out/$n-$c-$s; f=$c; [ $c = pairs ] && f=$n
  /usr/bin/time -f "%e s %M KB" -o $o.time $J -Dscore.seed=$s -Xmx4g -XX:+UseSerialGC -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=out -cp cls:rr.jar:../../build/classes/java/test to.etc.rr.plan.Score $d cu/$f.cu 5 > $o.txt 2> $o.err; }
export -f one
for s in 0 1 2 3 4; do for b in mb-s0 glasgow kintex cm5io-s0 ulx3s rp2040-devboard; do for c in pairs none; do echo $b $(grep "^$b " boards.txt | cut -d' ' -f2) $c $s; done; done; done | xargs -P ${PAR:-6} -L1 bash -c 'one $0 $1 $2 $3'
date > END
