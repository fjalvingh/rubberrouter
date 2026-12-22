#!/bin/bash
# after-go.sh: waits for night.sh to end (its "== done" line in night.out, written after 22:15), then runs after.sh
cd REPO; N=build/eval-2026-11-17/night6
while [ $(date +%s) -lt $(date -d '2026-12-06 22:16' +%s) ]; do sleep 30; done
until grep -q '^== done' $N/night.out 2>/dev/null && ! pgrep -f night6/night.sh > /dev/null; do sleep 60; done
bash $N/after.sh > $N/after.out 2>&1
