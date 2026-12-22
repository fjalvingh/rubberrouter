#!/bin/bash
# mb4s.sh (2026-12-19 04:55, chatelet): seed 4 of pere night.sh (mbb-s4 = leaveWays + boneOffMiddle + keptNoBone, mbg-s4 = giveBack.rest),
# moved here (chatelet idle after mbs.sh) because pere would have run them past 09:00; pere skips them by day18/mbX-s4.over. End: day18/mb4s.end.
cd ~/git/routing/WeaveEngine-java; N=build/eval-2026-11-17/day18; echo $$ > $N/mb4s.pid
bash $N/mb.sh mbb-s4 $N/rr-o1.jar "-Dwe.pairs.leaveWays=true -Dwe.boneOffMiddle=true -Dwe.keptNoBone=true" 4 &
bash $N/mb.sh mbg-s4 $N/rr-o1.jar "-Dwe.giveBack.rest=true" 4 &
wait; echo "$(date "+%F %T") all done" | tee $N/mb4s.end
