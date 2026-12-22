#!/bin/bash
# base.sh: the mainboard at the plain default (viaPitches 46, no late, no pairs), seeds 0 and 1, heat 8 under 16 GB:
# the baselines the new default owes. Seed 1 starts when the corner runs cg5/cg6 have ended (memory).
cd REPO; E=build/eval-2026-11-17; N=$E/night7
X=16g bash $N/mb8x.sh $N/rr-195b257.jar mb-n7-d0 "" --seed 0 > $N/mb-n7-d0.out 2>&1 &
while pgrep -f '^java.*RouteSome .*u8/cg[56]\.ses' > /dev/null; do sleep 30; done
X=16g bash $N/mb8x.sh $N/rr-195b257.jar mb-n7-d1 "" --seed 1 > $N/mb-n7-d1.out 2>&1 &
wait
bash $E/t28/sum.sh mb-n6-l0 mb-n7-d0 mb-n6-l1 mb-n7-d1 2>&1 | cut -c1-200
echo "== base done $(date '+%F %T')"
