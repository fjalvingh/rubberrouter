#!/bin/bash
# gap.sh: the night of 2026-12-06 to 07 (the user, 22:45: "make the most of the time available in the night").
# When the night's Glasgow run has ended and its mainboards still run, 16 GB are free until after.sh starts:
# Glasgow's corner at U8 with pairs (corner.nets, seed 0, 5 GB a run, about 40 min), jar u8/rr-ahead.jar =
# 0c584cd with u8/via-ahead.patch (-Dwe.pairs.viaAhead=COS: no via point for a joined pair at which the straight
# way in and the straight way on turn sharper than COS):
#   ca-off: the switch off (must give cp3's SES; the time under this load)   ca0: COS 0   ca5: COS -0.5
# after.sh waits for these. If the mainboards have ended first, nothing is started here (late.sh runs them).
cd REPO; E=build/eval-2026-11-17; S=$E/scratch-2026-12-06/u8
while pgrep -f 'java.*glasgow-n6-l/rr.jar' > /dev/null; do sleep 30; done
A=$(awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo)
echo "== $(date '+%F %T') Glasgow has ended, $A GB available"
if ! pgrep -f 'java.*mb-n6-l0/rr.jar' > /dev/null; then echo "the mainboards have ended: left to late.sh"; exit 0; fi
if [ $A -lt 20 ]; then echo "too little memory: left to late.sh"; exit 0; fi
bash $S/ahead.sh
echo "== done $(date '+%F %T')"
