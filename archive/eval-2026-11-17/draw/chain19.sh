#!/bin/bash
# stage times: the mainboard seed 3 with repLegal=try; Glasgow once; PocketBeagle seeds 0 to 2 (default code + timestamps)
cd REPO; E=build/eval-2026-11-17; D=$E/draw
$D/mb.sh $D/we-st.jar $E/mainboard-st3 3 "-Dwe.stageTimes=true -Dwe.t9.repLegal=try" &
$D/brd.sh $D/we-st.jar $E/glasgow-st0 glasgow 0 16g "-Dwe.stageTimes=true" &
for s in 0 1 2; do $D/brd.sh $D/we-st.jar $E/pb-st$s pocketbeagle $s 8g "-Dwe.stageTimes=true"; done
wait; echo "$(date +%T) chain19 done"
