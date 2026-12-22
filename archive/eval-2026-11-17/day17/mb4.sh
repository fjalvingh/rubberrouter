#!/bin/bash
# mb4.sh (2026-12-17): the mainboard whole with channel+outward+portLeads+moveVias (rr-f2.jar, the channel fallback),
# heat 8, 8 workers, 16 GB, seeds 0 to 4, three at a time; against night16 mb-on-s0..s4 (KiCad 11, 16, 15, 13, 16)
cd ~/git/routing/WeaveEngine-java; N=build/eval-2026-11-17/day17
P="-Dwe.pairs.channel=true -Dwe.pairs.outward=true -Dwe.pairs.portLeads=true -Dwe.pairs.moveVias=true"
G="--workers 8 --portfolio 8 --heat 8"
say() { echo "$(date "+%F %T") $*"; }
( for s in 0 3; do say "start s$s"; JAR=rr-f2.jar bash $N/brd2.sh mb4-s$s omnibone-mainboard 16g "$P" $G --seed $s; done ) &
( for s in 1 4; do say "start s$s"; JAR=rr-f2.jar bash $N/brd2.sh mb4-s$s omnibone-mainboard 16g "$P" $G --seed $s; done ) &
( say "start s2"; JAR=rr-f2.jar bash $N/brd2.sh mb4-s2 omnibone-mainboard 16g "$P" $G --seed 2 ) &
wait; say "all done"
