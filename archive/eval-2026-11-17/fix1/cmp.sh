#!/bin/bash
# cmp.sh A B: the bench check: each board's SES of run directory A against B's (byte for byte), with the times of both.
cd REPO/build/eval-2026-11-17/fix1
for s in "$1"/*.ses; do
  n=$(basename "$s" .ses)
  if [ ! -f "$2/$n.ses" ]; then r="MISSING in $2"; elif cmp -s "$s" "$2/$n.ses"; then r="identical"; else r="DIFFERS"; fi
  ta=$(grep -F "$n rc=" "$1.out" | awk '{print $(NF-1)}'); tb=$(grep -F "$n rc=" "$2.out" | awk '{print $(NF-1)}')
  printf '%-22s %-10s %5s s -> %5s s\n' "$n" "$r" "$ta" "$tb"
done
