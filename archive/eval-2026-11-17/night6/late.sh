#!/bin/bash
# late.sh: after after.sh (about 06:30): the corner runs of gap.sh if they were not made, then the bench's times old
# against new, one run at a time (6 GB; fix1/quiet1.sh). Nothing else runs then unless the user has started work.
cd REPO; E=build/eval-2026-11-17; N=$E/night6; S=$E/scratch-2026-12-06/u8
sleep 600
while pgrep -f 'night6/(night|after|after-go|gap).sh' > /dev/null || pgrep -f 'java.*(mb-n6|glasgow-n6)' > /dev/null; do sleep 60; done
echo "== start $(date '+%F %T') $(awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo) GB available"
if [ ! -s $S/ca0.time ]; then bash $S/ahead.sh; fi
bash $E/fix1/quiet1.sh ALU Micromouse2026PCB "RAM Selector Tree" "Word of RAM" km11g-small omnibone-bareboard ulx3s km11g-big
echo "== done $(date '+%F %T')"
