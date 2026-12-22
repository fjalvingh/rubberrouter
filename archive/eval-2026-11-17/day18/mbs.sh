#!/bin/bash
# mbs.sh (2026-12-18 night, chatelet): the mainboard whole with set B without keptNoBone (leaveWays + boneOffMiddle), jar day18/rr-o1.jar
# (as pere night.sh mbb-s*, which has keptNoBone), seeds 0 to 4, three at a time as day17/mb4.sh; against pere day18/mbt-s0..s4 and mbb-s0..s4.
# Why: Glasgow, three seeds, KiCad 9, 5, 7 open without keptNoBone against 12, 8, 9 with it (gls, glr). By day18/mb.sh; its end: day18/mbs.end.
cd ~/git/routing/WeaveEngine-java; N=build/eval-2026-11-17/day18; echo $$ > $N/mbs.pid
P="-Dwe.pairs.leaveWays=true -Dwe.boneOffMiddle=true"
( for s in 0 3; do bash $N/mb.sh mbs-s$s $N/rr-o1.jar "$P" $s; done ) &
( for s in 1 4; do bash $N/mb.sh mbs-s$s $N/rr-o1.jar "$P" $s; done ) &
( bash $N/mb.sh mbs-s2 $N/rr-o1.jar "$P" 2 ) &
wait; echo "$(date "+%F %T") all done" | tee $N/mbs.end
