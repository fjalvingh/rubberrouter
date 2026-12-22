#!/bin/bash
cd REPO
while [ $(date +%s) -lt $(date -d '2026-12-06 22:15' +%s) ]; do sleep 30; done
bash build/eval-2026-11-17/night6/night.sh > build/eval-2026-11-17/night6/night.out 2>&1
