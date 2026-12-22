#!/bin/bash
# chk4.sh TAG JAR CLASSES JAVAOPTS (2026-12-22, pere): chk3.sh on the stored CPArti runs day17/cparti-c0..c2, m1, m2.
# a copy of KiCad's board and checked; after.py. Lines in chk-TAG.out, end chk-TAG.end. One at a time, -Xmx4g.
cd REPO; E=build/eval-2026-11-17; T=$E/day21/t38; G=$1; J=$2:$3
for run in cparti:day17/cparti-c0 cparti:day17/cparti-c1 cparti:day17/cparti-c2 cparti:day17/cparti-m1 cparti:day17/cparti-m2; do
  N=${run%%:*}; R=${run#*:}; K=$G-$(basename $R)
  java $4 -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$T/hd -cp $J to.etc.rr.bench.StarvedList boards-large/$N.dsn $E/$R/$N.ses > $T/$K.tsv 2>/dev/null
  java $4 -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$T/hd -cp $J to.etc.rr.SpokeTry boards-large/$N.dsn $E/$R/$N.ses $T/$K.json > $T/$K.err 2>&1
  (cd $E && day21/t38/kcheck2.sh $N $R/kicad day21/t38/$K.json day21/t38/$K > day21/t38/$K.out 2>&1)
  (cd $E && python3 day21/t38/after.py $R/kicad day21/t38/$K day21/t38/$K.json day21/t38/$K.tsv > day21/t38/$K.after 2>&1)
  echo "$(date '+%T') $K: $(tail -1 $T/$K.err) | $(grep -v 'traces added' $T/$K.out | tr -s ' ' | tr '\n' ';') | $(grep -E '^[0-9]+ ' $T/$K.after | tr '\n' ';')" >> $T/chk-$G.out
done
echo done > $T/chk-$G.end
