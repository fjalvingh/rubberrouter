#!/bin/bash
# night.sh: the night of 2026-12-06 to 07. Jar night6/rr-via.jar: c7eb7ea (= rr-pairs.jar's code, bfc3be2) with
#   night6/via-late.patch alone (the review's R5/N4, 2026-12-06 evening, the user: "have the night run include it"):
#   the cheap via also where a negotiation ends before round K, and in the steps after the race on the kept result.
#   At the defaults byte-identical to c7eb7ea on the nine bench boards (fix1/viajar against fix1/base).
#   All four runs use it (was: rr-late.jar for the three via runs, rr-pairs.jar for the pairs run; night.sh.before-via-fix).
# -Dwe.viaPitches=46 -Dwe.viaPitches.late=8 (the dear via until round 8 of the main negotiation, then 46 pitches):
#   the mainboard seeds 0 and 1 (8 GB, heat 4) side by side, Glasgow (16 GB, heat 8) beside them.
# Controls of night5: mainboard-n5-c0/c1 (dear via), -n5-v0/v1 (46 from the start); glasgow-n5-c, -n5-v.
cd REPO; E=build/eval-2026-11-17; N=$E/night6; JAR=$N/rr-via.jar; P="-Dwe.viaPitches=46 -Dwe.viaPitches.late=8"
echo "== start $(date '+%F %T') $(free -g | awk 'NR==2{print $7" GB free"}')"
bash $E/t28/mbx.sh $JAR mb-n6-l0 "$P" --seed 0 > $N/mb-n6-l0.out 2>&1 &
bash $E/t28/mbx.sh $JAR mb-n6-l1 "$P" --seed 1 > $N/mb-n6-l1.out 2>&1 &
# added 2026-12-06 (the user): the whole mainboard with pairs on, today's code (rr-via.jar; rr-pairs.jar was rr-late.jar +
#   round meanders + ETH_TRD1's fixes: pairs.startTurn, PairCheck by copper and by circles, bfc3be2), the same via switches;
#   compare mainboard-pairs5 (seed 0, pairs, dear via)
bash $E/t28/mbx.sh $JAR mb-n6-p0 "$P -Dwe.pairs=true" --seed 0 > $N/mb-n6-p0.out 2>&1 &
H=8 bash $E/night5/brd5.sh $JAR glasgow-n6-l glasgow 0 16g "$P" > $N/glasgow-l.out 2>&1 &
wait
cat $N/glasgow-l.out | cut -c1-300
bash $E/t28/sum.sh mb-n5-c0 mb-n5-v0 mb-n6-l0 mb-n5-c1 mb-n5-v1 mb-n6-l1 mainboard-pairs5 mb-n6-p0 2>&1
grep -E "pair " $E/mb-n6-p0/mainboard.log | cut -c1-200
echo "== done $(date '+%F %T')"
