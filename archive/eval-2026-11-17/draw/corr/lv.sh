#!/bin/bash
# lv.sh NAME...: per run of the level subset, drawn violations and finished open summed over the variants
cd REPO/build/eval-2026-11-17/draw
for n in "$@"; do tot=0; line="$n:"; for s in 0 1 2; do f=runs/$n/level-s$s/out.log; [ -f $f ] || continue
  d=$(grep -oE "drawn open [0-9]+ over [0-9]+ violations [0-9]+" $f | awk '{s+=$NF} END{print s+0}')
  o=$(grep -oE "finished open [0-9]+" $f | awk '{s+=$NF} END{print s+0}'); tot=$((tot+o))
  line="$line s$s drawn $d finished $o ($(cat runs/$n/level-s$s/time.txt 2>/dev/null)s);"; done; echo "$line total finished $tot"; done
