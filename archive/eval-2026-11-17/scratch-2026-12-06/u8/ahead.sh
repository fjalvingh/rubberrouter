#!/bin/bash
# ahead.sh: the three corner runs of we.pairs.viaAhead side by side (see night6/gap.sh); 15 GB
cd REPO; S=build/eval-2026-11-17/scratch-2026-12-06/u8; P="-Dwe.pairs=true -Dwe.placeLog=true"
bash $S/sub2.sh $S/rr-ahead.jar ca-off "$P" 0 corner.nets &
bash $S/sub2.sh $S/rr-ahead.jar ca0 "$P -Dwe.pairs.viaAhead=0" 0 corner.nets &
bash $S/sub2.sh $S/rr-ahead.jar ca5 "$P -Dwe.pairs.viaAhead=-0.5" 0 corner.nets &
wait
cmp -s $S/cp3.ses $S/ca-off.ses && echo "ca-off = cp3, byte for byte" || echo "ca-off DIFFERS from cp3"
for r in ca-off ca0 ca5; do echo "$r: $(cat $S/$r.time)"; grep -A60 'placeLog:' $S/$r.log | grep 'own via' | awk '{n=$1; $1=""; k=($0 ~ /placed/)?"placed":($0 ~ /refused/)?(($0 ~ /\?|no reason/)?"refused, turning back":"refused, other"):"given up"; s[k]+=n} END{for(k in s) printf "  %s %d;", k, s[k]; print ""}'; done
