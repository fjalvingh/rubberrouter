#!/bin/bash
# chk3.sh TAG JAR CLASSES JAVAOPTS (chk.sh with the scratch classes given) (2026-12-21, pere): T38's traces by script on the stored runs (Glasgow day17/glasgow-ow-s0..2, ulx3s day18/ulc-s0..4), each added to
# a copy of KiCad's board and checked; after.py. Lines in chk-TAG.out, end chk-TAG.end. One at a time, -Xmx4g.
cd REPO; E=build/eval-2026-11-17; T=$E/day21/t38; G=$1; J=$2:$3
for run in glasgow:day17/glasgow-ow-s0 glasgow:day17/glasgow-ow-s1 glasgow:day17/glasgow-ow-s2 ulx3s:day18/ulc-s0 ulx3s:day18/ulc-s1 ulx3s:day18/ulc-s2 ulx3s:day18/ulc-s3 ulx3s:day18/ulc-s4; do
  N=${run%%:*}; R=${run#*:}; K=$G-$(basename $R)
  java $4 -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$T/hd -cp $J to.etc.rr.bench.StarvedList boards-large/$N.dsn $E/$R/$N.ses > $T/$K.tsv 2>/dev/null
  java $4 -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$T/hd -cp $J to.etc.rr.SpokeTry boards-large/$N.dsn $E/$R/$N.ses $T/$K.json > $T/$K.err 2>&1
  (cd $E && day21/t38/kcheck2.sh $N $R/kicad day21/t38/$K.json day21/t38/$K > day21/t38/$K.out 2>&1)
  (cd $E && python3 day21/t38/after.py $R/kicad day21/t38/$K day21/t38/$K.json day21/t38/$K.tsv > day21/t38/$K.after 2>&1)
  echo "$(date '+%T') $K: $(tail -1 $T/$K.err) | $(grep -v 'traces added' $T/$K.out | tr -s ' ' | tr '\n' ';') | $(grep -E '^[0-9]+ ' $T/$K.after | tr '\n' ';')" >> $T/chk-$G.out
done
echo done > $T/chk-$G.end
