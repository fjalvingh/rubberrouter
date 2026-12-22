#!/bin/bash
# night2.sh (2026-12-17, pere, the machine till 08:30): Glasgow whole with -Dwe.pairs.channel, outward and
# portLeads (stop off, heat 8, 18 GB, rr-o6.jar), seeds 0 to 2; each starts when one of the runs before it ends
# (night.sh's glasgow-cl-s0 and -s1, pids 129896 and 130216). Against night19's channel-only seeds (chatelet).
cd REPO; N=build/eval-2026-11-17/day17
say() { echo "$(date '+%F %T') $*"; }
P="-Dwe.pairs.channel=true -Dwe.pairs.outward=true -Dwe.pairs.portLeads=true -Dwe.pairs.stop=false"
G="--workers 8 --portfolio 8 --heat 8"
while kill -0 129896 2>/dev/null; do sleep 30; done
say "start s0, $(awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo) GB available"
JAR=rr-o6.jar bash $N/brd2.sh glasgow-ow-s0 glasgow 18g "$P" $G --seed 0 & A=$!
while kill -0 130216 2>/dev/null; do sleep 30; done
say "start s1, $(awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo) GB available"
JAR=rr-o6.jar bash $N/brd2.sh glasgow-ow-s1 glasgow 18g "$P" $G --seed 1 & B=$!
wait $A
say "start s2"
JAR=rr-o6.jar bash $N/brd2.sh glasgow-ow-s2 glasgow 18g "$P" $G --seed 2 & C=$!
wait $B $C
say "all done"
