#!/bin/bash
# gls.sh (2026-12-18, chatelet): Glasgow whole with today's jar, leaveWays + boneOffMiddle WITHOUT keptNoBone (and without leavePads), seeds 0 to 2,
# two at a time, after day17/glr.sh (by its pid). Against glasgow-or-s0..s2: does leaveWays need keptNoBone?
cd ~/git/routing/WeaveEngine-java; N=build/eval-2026-11-17/day17; echo $$ > $N/gls.pid
say() { echo "$(date "+%F %T") $*"; }
while kill -0 $(cat $N/glr.pid) 2>/dev/null; do sleep 30; done
P="-Dwe.boneOffMiddle=true -Dwe.pairs.channel=true -Dwe.pairs.outward=true -Dwe.pairs.portLeads=true -Dwe.pairs.moveVias=true -Dwe.pairs.stop=false -Dwe.pairs.leaveWays=true"
G="--workers 8 --portfolio 8 --heat 8"
run() { say "start $1"; JAR=rr-o1.jar bash $N/brd2.sh $1 glasgow 20g "$P" $G --seed $2; say "end $1"; }
( run glasgow-os-s0 0; run glasgow-os-s2 2 ) &
run glasgow-os-s1 1 &
wait; say "all done" | tee $N/gls.end
