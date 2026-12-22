#!/bin/bash
# after.sh: the second half of the night of 2026-12-06 to 07 (the user, 21:52: "The machine is yours"), started by
# after-go.sh when night.sh has ended. Jar night6/rr-0c584cd.jar = commit 0c584cd (the review's fixes).
# The same via switches as night.sh, so that its runs are the controls:
#   mb-n6-a0: seed 0, nothing more. Must give mb-n6-l0's SES byte for byte (the speed fixes on the mainboard), and is
#     the first mainboard run in which the local state check reports instead of being taken for a refused plan (T3):
#     if the state is ever inconsistent the run stops with an IllegalStateException, and so will x0 and x1.
#   mb-n6-x0, -x1: seeds 0 and 1 with the five corrections that are behind switches (T1, N1, C1, C5, T5),
#     against mb-n6-l0, -l1.
#   glasgow-n6-x: Glasgow with the same five (16 GB, heat 8), against glasgow-n6-l.
cd REPO; E=build/eval-2026-11-17; N=$E/night6; JAR=$N/rr-0c584cd.jar
P="-Dwe.viaPitches=46 -Dwe.viaPitches.late=8"; X="-Dwe.x.hist=true -Dwe.x.hold=true -Dwe.x.paths=true -Dwe.x.restore=true -Dwe.x.catchUp=true"
# 22:26: the night's Glasgow run was killed by the kernel for want of memory (my timing runs beside it) and started
# again at 22:28 outside night.sh: wait for it too. And start only what memory allows, with room to spare:
# all four take 45 GB, the three mainboards 27.
while pgrep -f 'java.*glasgow-n6-l/rr.jar' > /dev/null; do sleep 60; done
# 22:55: gap.sh runs three corner runs (15 GB, about 40 min) when Glasgow has ended before the mainboards: wait for them too
while pgrep -f 'night6/gap.sh' > /dev/null || pgrep -f 'u8/sub2.sh' > /dev/null; do sleep 60; done
# and for the tests of the comments' rewrite (test-go.sh, about 10 min after gap.sh)
sleep 150; while pgrep -f 'night6/test-go.sh' > /dev/null; do sleep 60; done
sleep 120; A=$(awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo)
echo "== start $(date '+%F %T') $A GB available"
if [ $A -lt 34 ]; then echo "too little memory for the three mainboards with room to spare: nothing started"; exit 1; fi
bash $E/t28/mbx.sh $JAR mb-n6-a0 "$P" --seed 0 > $N/mb-n6-a0.out 2>&1 &
bash $E/t28/mbx.sh $JAR mb-n6-x0 "$P $X" --seed 0 > $N/mb-n6-x0.out 2>&1 &
bash $E/t28/mbx.sh $JAR mb-n6-x1 "$P $X" --seed 1 > $N/mb-n6-x1.out 2>&1 &
if [ $A -ge 52 ]; then H=8 bash $E/night5/brd5.sh $JAR glasgow-n6-x glasgow 0 16g "$P $X" > $N/glasgow-x.out 2>&1 &
else echo "Glasgow with the corrections not started: $A GB available, 52 wanted for all four"; fi
wait
cmp -s $E/mb-n6-l0/mainboard.ses $E/mb-n6-a0/mainboard.ses && echo "mb-n6-a0 = mb-n6-l0, byte for byte" || echo "mb-n6-a0 DIFFERS from mb-n6-l0 (or one is missing)"
grep -l 'IllegalStateException' $E/mb-n6-a0/mainboard.log $E/mb-n6-x0/mainboard.log $E/mb-n6-x1/mainboard.log 2>/dev/null | sed 's/^/the state check stopped: /'
cat $N/glasgow-l.out $N/glasgow-x.out 2>/dev/null | cut -c1-300
bash $E/t28/sum.sh mb-n6-l0 mb-n6-a0 mb-n6-x0 mb-n6-l1 mb-n6-x1 2>&1
echo "== done $(date '+%F %T')"
