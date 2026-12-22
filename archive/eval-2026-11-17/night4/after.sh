#!/bin/bash
# after.sh: once the night (night3) and the mainboard-j2 rerun are done, Glasgow with and without pairs on 4474f68
# (side by side, --heat 8, 16 GB each), then CPArti the same (8 GB each).
cd REPO; E=build/eval-2026-11-17; N=$E/night4; JAR=$N/rr-4474f68.jar
until grep -q '^== done' $E/night3/night.out && ! pgrep -f 'mainboard-(g|j)[0-9]' > /dev/null; do sleep 120; done
echo "== glasgow $(date '+%F %T') $(free -g | awk 'NR==2{print $7" GB free"}')"
(H=8 bash $N/brd3.sh $JAR glasgow-p0 glasgow 0 16g "-Dwe.pairs=true" > $N/glasgow-p0.out 2>&1 &
 H=8 bash $N/brd3.sh $JAR glasgow-q0 glasgow 0 16g "" > $N/glasgow-q0.out 2>&1 & wait)
cat $N/glasgow-p0.out $N/glasgow-q0.out | cut -c1-300
echo "== cparti $(date '+%F %T') $(free -g | awk 'NR==2{print $7" GB free"}')"
(bash $N/brd3.sh $JAR cparti-p0 cparti 0 8g "-Dwe.pairs=true" > $N/cparti-p0.out 2>&1 &
 bash $N/brd3.sh $JAR cparti-q0 cparti 0 8g "" > $N/cparti-q0.out 2>&1 & wait)
cat $N/cparti-p0.out $N/cparti-q0.out | cut -c1-300
for b in glasgow-p0 glasgow-q0 cparti-p0 cparti-q0; do echo "-- $b"; grep -E '^pairs' $E/$b/kicad_check.out | cut -c1-250; grep -A40 '  differential pairs:' $E/$b/*.log | grep -cE 'routed as a pair[,;]|routed as a pair$'; done
echo "== after done $(date '+%F %T')"
