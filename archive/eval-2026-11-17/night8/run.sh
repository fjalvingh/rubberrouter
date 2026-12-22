#!/bin/bash
# run.sh (2026-12-08 evening): when the corner's control (ctl.sh, pid 214822) has ended, Glasgow whole with the four:
# pairs, viaAhead -0.5, boneFirst, again (1 further routing, as glasgow-n7-pa), loose; the via at the plain default
# (46, no late). Against glasgow-n5-v (no pairs, the default via) and glasgow-n7-pa (the three, late 8).
# 15 GB heap at heat 8 (glasgow-n7-pa: 18.5 GB resident under 16 GB), inside the user's 16 to 18 GB.
cd REPO; N=build/eval-2026-11-17/night8
while [ -d /proc/214822 ]; do sleep 30; done
echo "== start $(date '+%F %T') $(awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo) GB available"
P4="-Dwe.pairs=true -Dwe.pairs.viaAhead=-0.5 -Dwe.pairs.boneFirst=true -Dwe.pairs.again=true -Dwe.pairs.again.passes=1 -Dwe.pairs.loose=true -Dwe.pairs.debug=true"
bash $N/glasgow.sh $N/rr-685d00e.jar glasgow-n8-p4 0 15g "$P4"
