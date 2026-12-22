#!/bin/bash
# go.sh: wait for 22:15 and for the bench check (run1.sh) to end, then night.sh
cd REPO
while [ $(date +%s) -lt $(date -d '2026-12-05 22:15' +%s) ] || pgrep -f 'bench-cb/run1.sh' > /dev/null; do sleep 30; done
bash build/eval-2026-11-17/night5/night.sh > build/eval-2026-11-17/night5/night.out 2>&1
