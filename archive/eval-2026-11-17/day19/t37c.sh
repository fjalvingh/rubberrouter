#!/bin/bash
# t37c.sh (2026-12-19, chatelet, beside glt.sh's last Glasgow run: 20 GB of 60 in use): jar day19/rr-t37.jar (the new defaults, we.pairs.takeBack off).
# (1) Glasgow's pairs laid alone (-Dwe.pairs.only) with we.pairs.takeBack on, seeds 0 to 2 one after another, 12 GB: does it act there, and is its
#     laying kept; one line a run in day19/t37g.txt. (2) Beside it the mainboard whole, seed 0, no switch (day18/mbd-s0, by day18/mb.sh): to be the
#     routing of day18/mbg-s0 (jar o1 with giveBack.rest given). End: day19/t37c.end.
cd ~/git/routing/WeaveEngine-java; E=build/eval-2026-11-17; N=$E/day19; J=~/.gradle/jdks/eclipse_adoptium-25-amd64-linux.2/bin/java; echo $$ > $N/t37c.pid
( for s in 0 1 2; do O=$N/t37g/s$s; mkdir -p $O
    $J -Dwe.pairs.takeBack=true -Dwe.pairs.only=true -Dwe.pairs.stop=false -Xmx12g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$O -cp $N/rr-t37.jar to.etc.rr.bench.DumpRoute \
      $O/glasgow.json boards-large/glasgow.dsn -o $O/glasgow.ses --workers 8 --portfolio 8 --heat 8 --seed $s > $O/glasgow.log 2>&1 < /dev/null
    echo "$(date '+%T') s$s rc $?: $(grep -a -o 'laid alone first[^;(]*' $O/glasgow.log | head -1) | $(grep -a -o 'necks given for another[^;]*' $O/glasgow.log | head -1) | $(md5sum < $O/glasgow.ses | cut -c1-8)" >> $N/t37g.txt
  done ) &
bash $E/day18/mb.sh mbd-s0 $N/rr-t37.jar "" 0 > $N/mbd-s0.out 2>&1 &
wait; echo "$(date '+%F %T') all done" | tee $N/t37c.end
