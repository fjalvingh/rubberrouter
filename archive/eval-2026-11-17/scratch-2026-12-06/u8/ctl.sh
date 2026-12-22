#!/bin/bash
# ctl.sh (2026-12-08): the control cg5/cg6 lacked: the three without pairs.loose on the same jar (rr-195b257),
# seeds 0 and 1. cg1/cg3 (the three) were of an older jar (170 pitches), so cg5/cg6 against them mixed the jar with loose.
cd REPO; U=build/eval-2026-11-17/scratch-2026-12-06/u8; JAR=build/eval-2026-11-17/night7/rr-195b257.jar
P3="-Dwe.pairs=true -Dwe.pairs.viaAhead=-0.5 -Dwe.pairs.boneFirst=true -Dwe.pairs.again=true"
bash $U/sub3.sh $JAR cg7 "$P3" 0 corner.nets &
bash $U/sub3.sh $JAR cg8 "$P3" 1 corner.nets &
wait
for a in "cg5 cg7" "cg6 cg8"; do set -- $a; cmp -s $U/$1.ses $U/$2.ses && echo "$1 = $2 byte for byte" || echo "$1 != $2"; done
echo "== ctl done $(date '+%F %T')"
