#!/bin/bash
# the two boards with the designer's sizes again, the session's vias of the size routed
cd $(dirname $0); J=$PWD/x12.jar; M=jay-waghmare--machxo2-kicad-board; E=dcmcshan--meerya-dev
C=$PWD/boards RA="--via 0.25 0.15" ./fast.sh $J $M "mx2.viadru=-Dwe.x.onPads=none" &
C=$PWD/boards RA="--via 0.25 0.15" ./fast.sh $J $E "me2.viadru=-Dwe.x.onPads=none" "me2.viadruarray=-Dwe.x.onPads=array,plane" "me2.viadruall=-Dwe.x.onPads=all,plane" "me2.viadruarrayonly=-Dwe.x.onPads=array" &
C=$PWD/boards RA="" ./fast.sh $J $E "me2.dru=-Dwe.x.onPads=none" &
./fast.sh $J michalvarsanyi--voxlink--voxsense "voxsense2.none=-Dwe.x.onPads=none" &
wait; echo "end $(date +%T)"
