#!/bin/bash
# ulp2.sh (2026-12-19 15:40, pere; the user: "you can start two more, for around 24gb max"): the rest of ulp.sh, whose loops were stopped (its runs of
# seeds 0 and 1 go on, pids given as $1 and $2): seeds 2 and 3 at once, seed 4 when seed 0's run ($1) has ended; so four runs of 6 GB at most.
# End, when seed 1's run ($2) is done too: day19/ulp.end.
cd REPO; E=build/eval-2026-11-17; N=$E/day19; echo $$ > $N/ulp2.pid
P="-Dwe.planes.offPads=true -Dwe.pairs.takeBack=true"
bash $E/day18/ul.sh ulp-s2 $N/rr-t37.jar "$P" 2 &
bash $E/day18/ul.sh ulp-s3 $N/rr-t37.jar "$P" 3 &
( while kill -0 $1 2>/dev/null; do sleep 20; done; bash $E/day18/ul.sh ulp-s4 $N/rr-t37.jar "$P" 4 ) &
wait; while kill -0 $2 2>/dev/null; do sleep 20; done
echo "$(date '+%F %T') all done" | tee $N/ulp.end
