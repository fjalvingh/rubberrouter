#!/bin/bash
# cp2.sh (2026-12-17, pere, the machine till 08:30): CPArti whole, channel+outward+portLeads, with moveVias (seeds 1, 2;
# seed 0 on chatelet: day17/cparti-m) and without (stop off: its USB pair then left to stage 2; seeds 0 to 2),
# rr-f1.jar, 12 GB, 8 workers. A job starts when 14 GB are available and fewer than 3 of its own run (2 while night2.sh runs).
cd REPO; N=build/eval-2026-11-17/day17
say() { echo "$(date '+%F %T') $*"; }
T="-Dwe.pairs.channel=true -Dwe.pairs.outward=true -Dwe.pairs.portLeads=true"
JOBS=("cparti-c0|$T -Dwe.pairs.stop=false|0" "cparti-m1|$T -Dwe.pairs.moveVias=true|1"
      "cparti-c1|$T -Dwe.pairs.stop=false|1" "cparti-m2|$T -Dwe.pairs.moveVias=true|2" "cparti-c2|$T -Dwe.pairs.stop=false|2")
PIDS=()
avail() { awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo; }
running() { local n=0; for p in "${PIDS[@]}"; do kill -0 $p 2>/dev/null && n=$((n+1)); done; echo $n; }
for j in "${JOBS[@]}"; do
  IFS='|' read -r name props seed <<< "$j"
  while [ "$(running)" -ge $(kill -0 138752 2>/dev/null && echo 2 || echo 3) ] || [ "$(avail)" -lt 14 ]; do sleep 60; done
  say "start $name, $(avail) GB available"
  JAR=rr-f1.jar bash $N/brd2.sh $name cparti 12g "$props" --workers 8 --portfolio 8 --seed $seed & PIDS+=($!)
  sleep 300
done
wait
say "all done"
