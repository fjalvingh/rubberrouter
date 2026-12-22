#!/bin/bash
# bench.sh PID (2026-12-08): when neck.sh (PID) has ended, the bench check of taking viaPitches.late out: every
# bench board with the jar before (bench-cb/before.jar = night8/rr-neck.jar) and after (bench-cb/nolate.jar), one
# at a time (6 GB), the SES compared board by board (run1.sh).
cd REPO; B=build/eval-2026-11-17/scratch-2026-12-06/bench-cb
while [ -d /proc/$1 ]; do sleep 30; done
echo "== start $(date '+%F %T')"
bash $B/run1.sh before at > /dev/null
bash $B/run1.sh nolate before
echo "== bench done $(date '+%F %T')"
