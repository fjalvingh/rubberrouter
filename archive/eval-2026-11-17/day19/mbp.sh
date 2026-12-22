#!/bin/bash
# mbp.sh (2026-12-19 13:35, chatelet): the mainboard whole with we.planes.offPads and we.pairs.takeBack on, jar day19/rr-t37.jar, seeds 0 to 4
# (day18/mbp-sN by day18/mb.sh, 16 GB each), against day18/mbg-s0..s4 (KiCad 11, 11, 12, 11, 11 open). Three streams, so that never more than three
# mainboards (48 GB) run: A (s0, s3) at once beside t37c.sh's mbd-s0 and its Glasgow pairs; B (s1, s4) when those Glasgow runs are done (day19/t37g.txt
# has three lines); C (s2) when t37c.sh has ended (day19/t37c.end). End: day19/mbp.end.
cd ~/git/routing/WeaveEngine-java; E=build/eval-2026-11-17; N=$E/day19; echo $$ > $N/mbp.pid
P="-Dwe.planes.offPads=true -Dwe.pairs.takeBack=true"
run() { bash $E/day18/mb.sh mbp-s$1 $N/rr-t37.jar "$P" $1; }
( run 0; run 3 ) &
( until [ "$(wc -l < $N/t37g.txt 2>/dev/null || echo 0)" -ge 3 ]; do sleep 60; done; run 1; run 4 ) &
( until [ -f $N/t37c.end ]; do sleep 60; done; run 2 ) &
wait; echo "$(date "+%F %T") all done" | tee $N/mbp.end
