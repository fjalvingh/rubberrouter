#!/bin/bash
# glo.sh (2026-12-17, chatelet): Glasgow whole with boneOffMiddle (rr-om.jar), two at a time, after glp.sh (by its pid, glp.pid):
# om-off = pairs off, seeds 0 and 1 (against night16/glasgow-on and chatelet/glasgow-s1-on: KiCad 3, 4);
# om = glp.sh's switches and boneOffMiddle, seeds 0 to 2 (against glasgow-lp-s0..s2).
cd ~/git/routing/WeaveEngine-java; N=build/eval-2026-11-17/day17
say() { echo "$(date "+%F %T") $*"; }
while kill -0 $(cat $N/glp.pid) 2>/dev/null; do sleep 30; done
P="-Dwe.boneOffMiddle=true -Dwe.pairs.channel=true -Dwe.pairs.outward=true -Dwe.pairs.portLeads=true -Dwe.pairs.moveVias=true -Dwe.keptNoBone=true -Dwe.pairs.stop=false -Dwe.pairs.leaveWays=true -Dwe.pairs.leavePads=true"
Q="-Dwe.boneOffMiddle=true -Dwe.pairs=false"
G="--workers 8 --portfolio 8 --heat 8"
run() { say "start $1"; JAR=rr-om.jar bash $N/brd2.sh $1 glasgow 20g "$2" $G --seed $3; say "end $1"; }
( run glasgow-om-off-s0 "$Q" 0; run glasgow-om-s0 "$P" 0; run glasgow-om-s2 "$P" 2 ) &
( run glasgow-om-off-s1 "$Q" 1; run glasgow-om-s1 "$P" 1 ) &
wait; say "all done"
