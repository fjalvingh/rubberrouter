#!/bin/bash
# night.sh (2026-12-15 night to 12-16, pere; the user: the machine until 18:00): -Dwe.t9.repSettle off against on
# with the same jar, each pair side by side; then the mainboard seed 4 from the start, on, alone (the time).
cd REPO; E=build/eval-2026-11-17; N=$E/night16; RS=-Dwe.t9.repSettle=true
say() { echo "$(date '+%F %T') $* ($(awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo) GB available)"; }
say "1 PCBWorld"
JOPTS="" $N/pw2.sh $N/rr.jar n16-off 6 > $N/pw-off.out 2>&1 & A=$!
JOPTS="$RS" $N/pw2.sh $N/rr.jar n16-on 6 > $N/pw-on.out 2>&1 & B=$!
wait $A $B; cat $E/pw/n16-off/summary.txt $E/pw/n16-on/summary.txt
say "2 ulx3s"
$N/brd.sh ulx3s-off ulx3s 6g "" --workers 4 --portfolio 8 & A=$!
$N/brd.sh ulx3s-on ulx3s 6g "$RS" --workers 4 --portfolio 8 & B=$!
wait $A $B
say "3 Glasgow"
$N/brd.sh glasgow-off glasgow 20g "" --workers 8 --portfolio 8 --heat 8 --seed 0 & A=$!
$N/brd.sh glasgow-on glasgow 20g "$RS" --workers 8 --portfolio 8 --heat 8 --seed 0 & B=$!
wait $A $B
say "4 CPArti"
$N/brd.sh cparti-off cparti 12g "" --workers 8 --portfolio 8 & A=$!
$N/brd.sh cparti-on cparti 12g "$RS" --workers 8 --portfolio 8 & B=$!
wait $A $B
say "5 the mainboard, seed 4, on, alone (night15's settings; its s4 ran alone: 1:12:17)"
mkdir -p $N/mb-on-s4/ck
$N/brd.sh mb-on-s4 omnibone-mainboard 16g "-Dwe.check.local=true -Dwe.pairs=true $RS" --portfolio 8 --workers 8 --heat 8 --seed 4 --checkpoints $N/mb-on-s4/ck --checkpoint-every 10
cat $N/results.txt
say "all done"
