#!/bin/bash
# night13b.sh: at 23:00 a second worker for night13.queue, if 22 GB are free.
E=REPO/build/eval-2026-11-17
while [ $(date +%H%M) -lt 2300 ] && [ $(date +%H%M) -ge 1200 ]; do sleep 60; done
FREE=$(awk '/MemAvailable/{printf "%.0f", $2/1048576}' /proc/meminfo)
echo "$(date '+%F %T') $FREE GB available"
if [ $FREE -lt 22 ]; then echo "too little memory, no second worker"; exit 0; fi
$E/day12/night13.sh b
