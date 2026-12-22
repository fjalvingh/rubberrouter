#!/bin/bash
# cmp.sh A B: the .ses files of two bench directories under pairs2, byte for byte; and the result line of each.
P=REPO/build/eval-2026-11-17/pairs2
for f in "$P/$1"/*.ses; do
  n=$(basename "$f")
  if cmp -s "$f" "$P/$2/$n"; then r=identical; else r=DIFFERENT; fi
  a=$(grep -m1 "connections routed" "$P/$1/${n%.ses}.log" | sed 's/ -> .*//')
  b=$(grep -m1 "connections routed" "$P/$2/${n%.ses}.log" | sed 's/ -> .*//')
  echo "$r  ${n%.ses}"
  if [ "$r" = DIFFERENT ]; then echo "    $1: $a"; echo "    $2: $b"; fi
done
cat "$P/$2/done.txt"
