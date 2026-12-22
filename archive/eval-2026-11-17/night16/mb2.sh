#!/bin/bash
# mb2.sh SEED... (2026-12-16, 04:05): the mainboard from the start with -Dwe.t9.repSettle on, at night15's settings
# (pairs on, --portfolio 8 --workers 8 --heat 8, 16 GB), the seeds given side by side; against night15's sN.
# Seed 4 from the start (mb-on-s4) differed from the trial's seed 4, which went on from night15's routing 2: the
# switch changes routing 1 (the pairs laid alone) too, so a default is judged from the start.
cd REPO; N=build/eval-2026-11-17/night16
echo "$(date '+%F %T') seeds $* ($(awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo) GB available)"
P=""; for s in "$@"; do
  $N/brd.sh mb-on-s$s omnibone-mainboard 16g "-Dwe.check.local=true -Dwe.pairs=true -Dwe.t9.repSettle=true" \
    --portfolio 8 --workers 8 --heat 8 --seed $s & P="$P $!"; done
wait $P
grep '^mb-on' $N/results.txt
echo "$(date '+%F %T') all done"
