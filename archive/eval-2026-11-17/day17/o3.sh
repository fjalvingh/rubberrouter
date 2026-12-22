#!/bin/bash
# o3.sh (2026-12-17): Glasgow stage 1 with channel + outward + portLeads, seeds 0 and 1 side by side, then 2 (rr-o6.jar, 6 GB each)
cd ~/git/routing/WeaveEngine-java/build/eval-2026-11-17/day17
P="-Dwe.pairs.channel=true -Dwe.pairs.outward=true -Dwe.pairs.portLeads=true -Dwe.pairs.debug=true"
export JAR=build/eval-2026-11-17/day17/rr-o6.jar
bash s1.sh p-s0 "$P" --seed 0 & A=$!
bash s1.sh p-s1 "$P" --seed 1 & B=$!
wait $A; bash s1.sh p-s2 "$P" --seed 2; wait $B
echo done
