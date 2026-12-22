#!/bin/bash
# mbo.sh (2026-12-18, chatelet): the mainboard whole with -Dwe.planes.offPads=true, jar day18/rr-o1.jar, seeds 0 to 4, two at a time,
# against pere's day18/mbt-s0..s4. By day18/mb.sh (heat 8, 8 workers, 16 GB, KiCad's check); its end: day18/mbo.end.
cd ~/git/routing/WeaveEngine-java; N=build/eval-2026-11-17/day18; echo $$ > $N/mbo.pid
P="-Dwe.planes.offPads=true"
( for s in 0 1 2; do bash $N/mb.sh mbo-s$s $N/rr-o1.jar "$P" $s; done ) &
( for s in 3 4; do bash $N/mb.sh mbo-s$s $N/rr-o1.jar "$P" $s; done ) &
wait; echo "$(date '+%F %T') all done" | tee $N/mbo.end
