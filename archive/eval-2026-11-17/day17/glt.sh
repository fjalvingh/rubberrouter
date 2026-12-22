#!/bin/bash
# glt.sh (2026-12-19 07:57, chatelet): Glasgow whole, jar rr-o1.jar, as gls.sh (leaveWays + boneOffMiddle) with giveBack.rest on as well, seeds 0 to 2,
# two at a time. The two candidate defaults together, which Glasgow has not had; against glasgow-os-s0..s2 (KiCad 9, 5, 7 open). End: day17/glt.end.
cd ~/git/routing/WeaveEngine-java; N=build/eval-2026-11-17/day17; echo $$ > $N/glt.pid
say() { echo "$(date "+%F %T") $*"; }
P="-Dwe.boneOffMiddle=true -Dwe.pairs.channel=true -Dwe.pairs.outward=true -Dwe.pairs.portLeads=true -Dwe.pairs.moveVias=true -Dwe.pairs.stop=false -Dwe.pairs.leaveWays=true -Dwe.giveBack.rest=true"
G="--workers 8 --portfolio 8 --heat 8"
run() { say "start $1"; JAR=rr-o1.jar bash $N/brd2.sh $1 glasgow 20g "$P" $G --seed $2; say "end $1"; }
( run glasgow-ot-s0 0; run glasgow-ot-s2 2 ) &
run glasgow-ot-s1 1 &
wait; say "all done" | tee $N/glt.end
