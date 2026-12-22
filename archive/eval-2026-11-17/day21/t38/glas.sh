#!/bin/bash
# glas.sh (2026-12-21, pere): T38's estimate and traces on Glasgow's stored sessions (day17/glasgow-ow-s0..s2), jar rr-t38d.jar (= 6691aac):
# StarvedList (st-gN.tsv), SpokeTry (try-gN.json), the traces added to copies of KiCad's boards (kg-N), after.py (after-gN.txt). One at a time.
cd REPO; E=build/eval-2026-11-17; T=$E/day21/t38; J=$T/rr-t38d.jar:$T/cls
for s in 0 1 2; do
  R=$E/day17/glasgow-ow-s$s
  java -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$T/hd -cp $J to.etc.rr.bench.StarvedList boards-large/glasgow.dsn $R/glasgow.ses > $T/st-g$s.tsv 2> $T/st-g$s.err
  java -Xmx4g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=$T/hd -cp $J to.etc.rr.SpokeTry boards-large/glasgow.dsn $R/glasgow.ses $T/try-g$s.json > $T/try-g$s.err 2>&1
  (cd $E && day21/t38/kcheck2.sh glasgow day17/glasgow-ow-s$s/kicad day21/t38/try-g$s.json day21/t38/kg-$s > day21/t38/kg-$s.out 2>&1)
  (cd $E && python3 day21/t38/after.py day17/glasgow-ow-s$s/kicad day21/t38/kg-$s day21/t38/try-g$s.json day21/t38/st-g$s.tsv > day21/t38/after-g$s.txt 2>&1)
  echo "$(date '+%T') seed $s: $(tail -1 $T/try-g$s.err) | $(tr '\n' ' ' < $T/kg-$s.out)" >> $T/glas.out
done
echo done > $T/glas.end
