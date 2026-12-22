#!/bin/bash
# ulp.sh (2026-12-19 15:31, pere, daytime: two streams of 6 GB, the user: "leave some memory here for my work"): ulx3s whole with we.planes.offPads
# and we.pairs.takeBack on, jar day19/rr-t37.jar, seeds 0 to 4 (day18/ulp-sN by day18/ul.sh), against day18/ulc-s0..s4 (KiCad 6, 5, 5, 3, 4 open).
# End: day19/ulp.end.
cd REPO; E=build/eval-2026-11-17; N=$E/day19; echo $$ > $N/ulp.pid
P="-Dwe.planes.offPads=true -Dwe.pairs.takeBack=true"
( for s in 0 2 4; do bash $E/day18/ul.sh ulp-s$s $N/rr-t37.jar "$P" $s; done ) &
( for s in 1 3; do bash $E/day18/ul.sh ulp-s$s $N/rr-t37.jar "$P" $s; done ) &
wait; echo "$(date '+%F %T') all done" | tee $N/ulp.end
