#!/bin/bash
# night.sh (2026-12-18 night, pere, the machine mine 20:00 to 09:00): the mainboard whole, jar day18/rr-o1.jar, five seeds each of
# mbb = leaveWays + boneOffMiddle + keptNoBone, mbg = giveBack.rest; by mb.sh (heat 8, 16 GB), two at a time, against mbt-s0..s4.
# Starts at 20:00, when aft.sh has ended and 40 GB is available. End: day18/night.end.
cd REPO; E=build/eval-2026-11-17; N=$E/day18; JAR=$N/rr-o1.jar
echo $$ > $N/night.pid
say() { echo "$(date '+%F %T') $*"; }
B="-Dwe.pairs.leaveWays=true -Dwe.boneOffMiddle=true -Dwe.keptNoBone=true"; G="-Dwe.giveBack.rest=true"
w=$(( $(date -d 20:00 +%s) - $(date +%s) )); [ $w -gt 0 ] && sleep $w
until [ -f $N/aft.end ]; do sleep 60; done
until [ $(awk '/MemAvailable/ {print int($2/1048576)}' /proc/meminfo) -ge 40 ]; do say "waiting for memory: $(free -g | sed -n 2p)"; sleep 300; done
say "start: $(free -g | sed -n 2p)"
( bash $N/mb.sh mbb-s0 $JAR "$B" 0; bash $N/mb.sh mbg-s1 $JAR "$G" 1; bash $N/mb.sh mbb-s2 $JAR "$B" 2; bash $N/mb.sh mbg-s3 $JAR "$G" 3; bash $N/mb.sh mbb-s4 $JAR "$B" 4 ) &
( bash $N/mb.sh mbg-s0 $JAR "$G" 0; bash $N/mb.sh mbb-s1 $JAR "$B" 1; bash $N/mb.sh mbg-s2 $JAR "$G" 2; bash $N/mb.sh mbb-s3 $JAR "$B" 3; bash $N/mb.sh mbg-s4 $JAR "$G" 4 ) &
wait; say "all done" | tee $N/night.end
