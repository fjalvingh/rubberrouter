#!/bin/bash
# glp.sh (2026-12-17, chatelet): Glasgow whole as glw.sh's lw runs, with pairs.leavePads too (rr-lp.jar), seeds 0 to 2,
# two at a time, after glw.sh (by its pid, glw.pid). Against glasgow-lw-s0..s2.
cd ~/git/routing/WeaveEngine-java; N=build/eval-2026-11-17/day17
say() { echo "$(date "+%F %T") $*"; }
while kill -0 $(cat $N/glw.pid) 2>/dev/null; do sleep 30; done
P="-Dwe.pairs.channel=true -Dwe.pairs.outward=true -Dwe.pairs.portLeads=true -Dwe.pairs.moveVias=true -Dwe.keptNoBone=true -Dwe.pairs.stop=false -Dwe.pairs.leaveWays=true -Dwe.pairs.leavePads=true"
G="--workers 8 --portfolio 8 --heat 8"
run() { say "start $1"; JAR=rr-lp.jar bash $N/brd2.sh $1 glasgow 18g "$P" $G --seed $2; say "end $1"; }
( run glasgow-lp-s0 0; run glasgow-lp-s2 2 ) &
run glasgow-lp-s1 1 &
wait; say "all done"
