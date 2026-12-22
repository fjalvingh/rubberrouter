#!/bin/bash
# glw.sh (2026-12-17, chatelet): Glasgow whole, stop off, heat 8, 18 GB, rr-lw2.jar, two at a time, after mb4.sh (by its pid):
# lw = the four pair switches + keptNoBone + pairs.leaveWays, seeds 0 to 2; kb = the same without leaveWays, seeds 0 to 2.
# Against glasgow-ow-s0..s2 (channel, outward, portLeads): KiCad 19, 17, 12 open; none 15, 22, 13; pairs off 3, 4.
cd ~/git/routing/WeaveEngine-java; N=build/eval-2026-11-17/day17
say() { echo "$(date "+%F %T") $*"; }
while kill -0 $(cat $N/mb4.pid) 2>/dev/null; do sleep 30; done
P="-Dwe.pairs.channel=true -Dwe.pairs.outward=true -Dwe.pairs.portLeads=true -Dwe.pairs.moveVias=true -Dwe.keptNoBone=true -Dwe.pairs.stop=false"
G="--workers 8 --portfolio 8 --heat 8"
run() { say "start $1"; JAR=rr-lw2.jar bash $N/brd2.sh $1 glasgow 18g "$2" $G --seed $3; say "end $1"; }
( run glasgow-lw-s0 "$P -Dwe.pairs.leaveWays=true" 0; run glasgow-lw-s2 "$P -Dwe.pairs.leaveWays=true" 2; run glasgow-kb-s1 "$P" 1 ) &
( run glasgow-lw-s1 "$P -Dwe.pairs.leaveWays=true" 1; run glasgow-kb-s0 "$P" 0; run glasgow-kb-s2 "$P" 2 ) &
wait; say "all done"
