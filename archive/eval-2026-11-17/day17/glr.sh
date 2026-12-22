#!/bin/bash
# glr.sh (2026-12-18, chatelet): Glasgow whole with TODAY's jar (day17/rr-o1.jar = day18/rr-o1.jar: the code of 2026-12-17 evening, tidy on), without pairs.leavePads: leaveWays + boneOffMiddle (+ keptNoBone),
# seeds 0 to 2, two at a time, after day18/mbo.sh (by its pid, day18/mbo.pid). Against glasgow-om-s0..s2 (KiCad 6, 10, 11) and glasgow-lw-s0..s2 (10, 10, 11).
cd ~/git/routing/WeaveEngine-java; N=build/eval-2026-11-17/day17; echo $$ > $N/glr.pid
say() { echo "$(date "+%F %T") $*"; }
while kill -0 $(cat build/eval-2026-11-17/day18/mbo.pid) 2>/dev/null; do sleep 30; done
P="-Dwe.boneOffMiddle=true -Dwe.pairs.channel=true -Dwe.pairs.outward=true -Dwe.pairs.portLeads=true -Dwe.pairs.moveVias=true -Dwe.keptNoBone=true -Dwe.pairs.stop=false -Dwe.pairs.leaveWays=true"
G="--workers 8 --portfolio 8 --heat 8"
run() { say "start $1"; JAR=rr-o1.jar bash $N/brd2.sh $1 glasgow 20g "$P" $G --seed $2; say "end $1"; }
( run glasgow-or-s0 0; run glasgow-or-s2 2 ) &
run glasgow-or-s1 1 &
wait; say "all done" | tee $N/glr.end
