#!/bin/bash
# T127's first set on chatelet: which pads get a via, and the designer's sizes on two boards
cd $(dirname $0); J=$PWD/x11.jar; COLL=$HOME/git/routing/board-collection; M=jay-waghmare--machxo2-kicad-board; E=dcmcshan--meerya-dev
for b in fpga-notab fpga; do ./fast.sh $J linuxboot--flashkeeper--$b "$b.outer=-Dwe.x.onPads=all,plane,outer" "$b.bare=-Dwe.x.onPads=all,plane,outer,bare" & done
for p in "$E meerya" "michalvarsanyi--voxlink--voxsense voxsense" "ocean-discovery-league--maka-niu-design-files--wireless-charger charger"; do set -- $p
 ./fast.sh $J $1 "$2.all=-Dwe.x.onPads=all,plane" "$2.balls=-Dwe.x.onPads=balls,plane" "$2.array=-Dwe.x.onPads=array,plane" & done
C=$COLL RA="--via 0.25 0.15" ./fast.sh $J $M "mx.via=-Dwe.x.onPads=none" &
C=$PWD/boards RA="--via 0.25 0.15" ./fast.sh $J $M "mx.viadru=-Dwe.x.onPads=none" &
C=$PWD/boards RA="" ./fast.sh $J $M "mx.dru=-Dwe.x.onPads=none" &
C=$COLL RA="--via 0.25 0.15" ./fast.sh $J $E "me.via=-Dwe.x.onPads=none" &
C=$PWD/boards RA="--via 0.25 0.15" ./fast.sh $J $E "me.viadru=-Dwe.x.onPads=none" "me.viadruarray=-Dwe.x.onPads=array,plane" "me.viadruballs=-Dwe.x.onPads=balls,plane" &
wait; echo "end $(date +%T)"
