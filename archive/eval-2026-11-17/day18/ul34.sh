#!/bin/bash
# ul34.sh (2026-12-19, 07:20, pere, mine till 09:00): ulx3s whole, seeds 3 and 4, jar day18/rr-o1.jar: no switch (ulu), B2 = leaveWays + boneOffMiddle
# (ulc), B = B2 + keptNoBone (ulb). Why: on seeds 0 to 2 the variants' sums are 56, 57, 54 (baseline), 61, 58, 64 (B2), 44, 49, 50 (B). Six at once,
# 6 GB each. End: day18/ul34.end.
cd REPO; N=build/eval-2026-11-17/day18; JAR=$N/rr-o1.jar; echo $$ > $N/ul34.pid
B2="-Dwe.pairs.leaveWays=true -Dwe.boneOffMiddle=true"
for s in 3 4; do bash $N/ul.sh ulu-s$s $JAR "" $s & bash $N/ul.sh ulc-s$s $JAR "$B2" $s & bash $N/ul.sh ulb-s$s $JAR "$B2 -Dwe.keptNoBone=true" $s & done
wait; echo "$(date '+%F %T') all done" | tee $N/ul34.end
